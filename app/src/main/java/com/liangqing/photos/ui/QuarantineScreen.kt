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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.liangqing.photos.app.restoreFailureText
import com.liangqing.photos.nas.QuarantinedItem
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerSwipeHints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.theme.LqColor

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
    // r267：「去手机端恢复」要查 MediaStore 全表，放进协程而不是点击回调的 UI 线程。
    val restoreScope = rememberCoroutineScope()

    var confirmDelete by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<QuarantinedItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    var pendingDelete by remember { mutableStateOf<List<QuarantinedItem>>(emptyList()) }
    // r304：查看器里上滑删除 / 下滑还原掉的条目，先从查看器序列里摘除 ——
    // 远端 MOVE/DELETE 有往返，listing 刷新前不能让画面停在已处置的那张上。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 网格里已经解出来的位图复用给查看器，点开立刻有画面
    val frames = remember { androidx.compose.runtime.mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(Unit) { vm.refresh() }

    // 下拉刷新：重新 PROPFIND 隔离区。带最短停留，避免本地几十毫秒返回后指示器一闪而过。
    // 圈要转到 PROPFIND 真结束才收：refresh 内部是 launch 不挂起（r150 在 NAS 四清单
    // 修过同款问题，隔离区是第 6 处被漏的）。
    val quarantineRefresh = com.tabula.v3.ui.components.rememberRefreshAction {
        vm.refresh()
        vm.awaitSettled()
    }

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
        // 下拉刷新 = 真的重新拉一遍隔离区清单（PROPFIND），不是重画旧列表。
        onRefresh = quarantineRefresh.second,
        refreshing = quarantineRefresh.first,
        onOpen = { id, rect -> viewing = byId[id]; viewingRect = rect },
        notice = {
            vm.lastActionMessage?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = LqColor.secondaryText(),
                    modifier = Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
                )
            }
            vm.lastRestoreFailure?.let { message ->
                Column(Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)) {
                    Text(
                        "上一次操作失败：" + restoreFailureText(message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    // 412 之类是"改完同名文件就能重试"的确定性失败，不能让用户重新勾一遍清单。
                    if (vm.lastFailedItems.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val failed = vm.lastFailedItems
                                vm.restoreMany(failed)
                            },
                            enabled = !vm.working,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) { Text("只重试失败项（${vm.lastFailedItems.size}）") }
                    }
                }
            }
            listing?.incompleteBecause?.forEach { reason ->
                Text(
                    "读取不完整：$reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
                )
            }
        },
        actions = { selected ->
            val picked = items.filter { it.path.value in selected }
            // 外壳（渐变底 + SpaceEvenly）由 CollectionScreen 的 BatchActionBar 统一提供，
            // 这里只放动作项，与回收站 / 相册页一致，不再自带一层 BatchActionRow。
            BatchActionItem(
                icon = Icons.Outlined.Restore,
                label = "还原",
                tint = com.tabula.v3.ui.theme.TabulaColors.SuccessGreen,
                onClick = { if (picked.isNotEmpty() && !vm.working) vm.restoreMany(picked) }
            )
            BatchActionItem(
                icon = Icons.Outlined.Delete,
                label = "删除",
                tint = com.tabula.v3.ui.theme.TabulaColors.DangerRed,
                onClick = {
                    if (picked.isNotEmpty() && !vm.working) {
                        pendingDelete = picked
                        confirmDelete = true
                    }
                }
            )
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
        val items = listing?.items.orEmpty().filter { it.path.value !in viewerRemovedKeys }
        val initialIndex = items.indexOfFirst { it.path.value == item.path.value }.coerceAtLeast(0)
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = initialIndex,
                sourceRect = viewingRect,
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
            onDismiss = { viewing = null },
            // r304（用户 2026-11-09 拍板）：上滑 = 彻底删除、下滑 = 还原。
            // ⚠️ 删除是**不可逆**的（NAS 上没有第二层回收站），用户明确选了「松手即删、
            // 不加二次确认」—— 护栏只有 180px 阈值 + 红色提示条「松手彻底删除」。
            // 以后要加确认框请先问用户，别按「批量删除有确认框」的直觉改回去。
            swipeHints = ViewerSwipeHints.Quarantine,
            onDeleteEntry = { entry ->
                byId[entry.key]?.let { target ->
                    if (!vm.working) {
                        vm.deleteMany(listOf(target))
                        viewerRemovedKeys = viewerRemovedKeys + entry.key
                    }
                }
            },
            onClassifyEntry = { entry ->
                byId[entry.key]?.let { target ->
                    if (!vm.working) {
                        vm.restoreMany(listOf(target))
                        viewerRemovedKeys = viewerRemovedKeys + entry.key
                    }
                }
            }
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
                    vm.dismissPhoneRestorePrompt()
                    restoreScope.launch {
                        // r267：VM 内部切 IO 查 MediaStore，回到这里（Main）再发系统 IntentSender。
                        val sender = vm.buildPhoneRestoreSender(prompt)
                        val activity = context as? Activity
                        if (sender != null && activity != null) {
                            activity.startIntentSenderForResult(sender, PHONE_RESTORE_REQUEST, null, 0, 0, 0)
                        }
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
        modifier.background(LqColor.secondaryText().copy(alpha = 0.12f)),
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
                tint = LqColor.secondaryText(),
                modifier = Modifier.size(26.dp)
            )

            else -> Icon(
                Icons.Outlined.Image,
                contentDescription = "照片",
                tint = LqColor.secondaryText(),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

private fun folderOf(item: QuarantinedItem): String =
    item.originalPath.value.trimEnd('/').substringBeforeLast('/').split('/').takeLast(2).joinToString("/")
