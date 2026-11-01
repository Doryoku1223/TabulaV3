package com.liangqing.photos.ui

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liangqing.photos.app.QuarantineUiState
import com.liangqing.photos.app.QuarantineViewModel
import com.liangqing.photos.nas.QuarantinedItem
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 手机端恢复请求的 requestCode（系统弹窗自己完成，这里不读结果）。 */
const val PHONE_RESTORE_REQUEST = 4021

/**
 * NAS 隔离区：与「NAS 多 / 手机多 / 大小不同」共用同一套全屏整理页。
 *
 * 「还原后是否也在手机端恢复」单独再问一次 —— 还原只搬 NAS 上的文件；
 * 手机相册里那一份要不要从回收站捞回来是另一件事，不该替用户合并成一个动作。
 */
@Composable
fun QuarantineScreen(onBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as Application
    val vm: QuarantineViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))
    val context = LocalContext.current

    var confirmDelete by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<QuarantinedItem?>(null) }
    var pendingDelete by remember { mutableStateOf<List<QuarantinedItem>>(emptyList()) }
    // 网格里已经解出来的位图复用给查看器，点开立刻有画面
    val frames = remember { androidx.compose.runtime.mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(Unit) { vm.refresh() }

    val listing = (vm.state as? QuarantineUiState.Listed)?.listing
    val items = listing?.items.orEmpty()
    val byId = remember(items) { items.associateBy { it.path.value } }

    // 根容器：查看器覆盖层（SwipeableViewerOverlay）需要显式叠在整理页之上。
    Box(Modifier.fillMaxSize()) {
    CollectionScreen(
        title = "NAS 隔离区",
        subtitle = "被同步删除的照片会先搬到这里。还原 = 搬回原路径；删除 = 永久删除，无法撤销。",
        entries = remember(items) {
            items.map { item ->
                CollectionEntry(
                    id = item.path.value,
                    title = item.displayName,
                    subtitle = folderOf(item) + " · " + item.month + " · " + formatBytes(item.sizeBytes ?: 0L) +
                        " · " + formatStamp(item.lastModifiedMillis),
                    isVideo = isVideoName(item.displayName),
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis,
                    relativePath = item.path.value,
                    mimeType = mimeFromName(item.displayName)
                )
            }
        },
        emptyText = when {
            vm.state is QuarantineUiState.Loading -> "读取中…"
            vm.state is QuarantineUiState.MissingConfiguration -> "还没配好 NAS 地址、账号或共享路径。"
            vm.state is QuarantineUiState.Failed -> "失败：${(vm.state as QuarantineUiState.Failed).message}"
            else -> "隔离区是空的。"
        },
        onBack = onBack,
        onOpen = { id -> viewing = byId[id] },
        notice = {
            vm.lastActionMessage?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E8E93),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            vm.lastRestoreFailure?.let { message ->
                Text(
                    "上一次操作失败：$message",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            listing?.incompleteBecause?.forEach { reason ->
                Text(
                    "读取不完整：$reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        },
        actions = { selected ->
            val picked = items.filter { it.path.value in selected }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.restoreMany(picked) },
                    enabled = picked.isNotEmpty() && !vm.working,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("还原 ${picked.size}", fontSize = 13.sp) }
                Button(
                    onClick = {
                        pendingDelete = picked
                        confirmDelete = true
                    },
                    enabled = picked.isNotEmpty() && !vm.working,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF3B30),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFFF3B30).copy(alpha = 0.38f),
                        disabledContentColor = Color.White.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("删除 ${picked.size}", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        },
        thumbnail = { entry, thumbModifier ->
            byId[entry.id]?.let { item ->
                QuarantineThumbnail(item, vm, thumbModifier) { bitmap -> frames[item.path.value] = bitmap }
            }
        }
    )

    // 查看器统一（B1-2）：隔离区从单项 MediaViewerOverlay 切到 SwipeableViewerOverlay 远端分支，
    // 获得与图库一致的左右翻页/页码指示器；网格位图随条目传入当预览。
    viewing?.let { item ->
        val items = listing?.items.orEmpty()
        val initialIndex = items.indexOfFirst { it.path.value == item.path.value }.coerceAtLeast(0)
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = initialIndex,
                remoteItems = items.map { entry ->
                    RemoteViewerEntry(
                        key = entry.path.value,
                        displayName = entry.displayName,
                        url = vm.thumbnailUrl(entry),
                        authHeader = vm.authHeader(),
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = entry.displayName,
                            sizeBytes = entry.sizeBytes,
                            modifiedMillis = entry.lastModifiedMillis,
                            folder = folderOf(entry),
                            path = entry.path.value
                        ),
                        preview = frames[entry.path.value]
                    )
                }
            ),
            onDismiss = { viewing = null }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("永久删除 ${pendingDelete.size} 项？") },
            text = { Text("这会从 NAS 隔离区里删掉文件，删掉后无法恢复；手机上的照片不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteMany(pendingDelete)
                    pendingDelete = emptyList()
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } }
        )
    }

    if (vm.phoneRestorePrompt.isNotEmpty()) {
        val prompt = vm.phoneRestorePrompt
        AlertDialog(
            onDismissRequest = { vm.dismissPhoneRestorePrompt() },
            title = { Text("手机上也要恢复吗？") },
            text = { Text("已把 ${prompt.size} 项还原到 NAS。手机相册里如果还留着它们的回收站记录，可以一并恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    val sender = vm.buildPhoneRestoreSender(prompt)
                    vm.dismissPhoneRestorePrompt()
                    val activity = context as? Activity
                    if (sender != null && activity != null) {
                        activity.startIntentSenderForResult(sender, PHONE_RESTORE_REQUEST, null, 0, 0, 0)
                    }
                }) { Text("去手机端恢复") }
            },
            dismissButton = { TextButton(onClick = { vm.dismissPhoneRestorePrompt() }) { Text("不用了") } }
        )
    }
    }
}

/**
 * 缩略图：自己取字节再降采样（见 [loadImageThumbnail] 的原因说明），
 * 取不到时退回类型图标 —— 至少一眼能分清"这是一段视频"，而不是让人猜哪格是空的。
 */
@Composable
private fun QuarantineThumbnail(
    item: QuarantinedItem,
    vm: QuarantineViewModel,
    modifier: Modifier,
    onLoaded: (Bitmap) -> Unit = {}
) {
    val isVideo = isVideoName(item.displayName)
    val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    var frame by remember(item.path.value) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.path.value) {
        val url = vm.thumbnailUrl(item)
        val auth = vm.authHeader()
        if (isVideo) {
            frame = withContext(Dispatchers.IO) { loadVideoFrame(url, auth, targetPx) }
        } else {
            // 两级：先取头部出"上半张"当占位（很快），停下 300ms 再换完整图。
            // 只取头部直接当缩略图会把大图显示成半张（实测），所以第二级必须来。
            frame = withContext(Dispatchers.IO) { loadImageThumbnail(url, auth, targetPx, prefixOnly = true) }
            kotlinx.coroutines.delay(300)
            withContext(Dispatchers.IO) { loadImageThumbnail(url, auth, targetPx, prefixOnly = false) }
                ?.let { frame = it }
        }
        frame?.let(onLoaded)
    }

    Box(
        modifier.background(Color(0xFF8E8E93).copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = if (isVideo) "视频缩略图" else "照片缩略图",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            isVideo -> Icon(
                Icons.Outlined.PlayCircleOutline,
                contentDescription = "视频",
                tint = Color(0xFF8E8E93),
                modifier = Modifier.size(26.dp)
            )

            else -> Icon(
                Icons.Outlined.Image,
                contentDescription = "照片",
                tint = Color(0xFF8E8E93),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

private fun folderOf(item: QuarantinedItem): String =
    item.originalPath.value.trimEnd('/').substringBeforeLast('/').split('/').takeLast(2).joinToString("/")
