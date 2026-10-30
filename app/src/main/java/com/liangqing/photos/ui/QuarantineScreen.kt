package com.liangqing.photos.ui

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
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
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 手机端恢复请求的 requestCode（系统弹窗自己完成，这里不读结果）。 */
const val PHONE_RESTORE_REQUEST = 4021

/**
 * NAS 隔离区：宫格/列表两种视图、多选、批量还原与批量删除。
 *
 * 「还原后是否也在手机端恢复」单独再问一次 —— 还原只搬 NAS 上的文件；
 * 手机相册里那一份要不要从回收站捞回来是另一件事，不该替用户合并成一个动作。
 */
@Composable
fun QuarantineScreen(onBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as Application
    val vm: QuarantineViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))
    val context = LocalContext.current

    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val cardColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color.Black
    val secondaryTextColor = Color(0xFF8E8E93)

    var mode by remember { mutableStateOf(MediaViewMode.GRID) }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<QuarantinedItem?>(null) }
    // 网格里已经解出来的位图复用给查看器，点开立刻有画面
    val frames = remember { androidx.compose.runtime.mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(Unit) { vm.refresh() }

    val listing = (vm.state as? QuarantineUiState.Listed)?.listing
    val items = listing?.items.orEmpty()
    // 清单变了要裁掉已消失的勾选，否则按钮会显示"已选 3"却一项都动不了。
    LaunchedEffect(items) {
        val alive = items.mapTo(HashSet()) { it.path.value }
        if (!alive.containsAll(selected)) selected = selected.filter { it in alive }.toSet()
    }
    val selectedItems = items.filter { it.path.value in selected }

    Column(
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                "NAS 隔离区",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
            Box(Modifier.align(Alignment.CenterEnd)) {
                ViewModeToggle(mode, textColor) { mode = it }
            }
        }

        Text(
            "被同步删除的照片会先搬到这里。还原是把文件搬回原路径；删除是永久删除，无法撤销。",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        vm.lastActionMessage?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        vm.lastRestoreFailure?.let {
            Text(
                "上一次操作失败：$it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        listing?.incompleteBecause?.takeIf { it.isNotEmpty() }?.forEach {
            Text(
                "读取不完整：$it",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        when {
            vm.state is QuarantineUiState.Loading -> Text(
                "读取中…",
                color = textColor,
                modifier = Modifier.padding(16.dp)
            )

            vm.state is QuarantineUiState.MissingConfiguration -> Text(
                "还没配好 NAS 地址、账号或共享路径。",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )

            vm.state is QuarantineUiState.Failed -> Text(
                "失败：${(vm.state as QuarantineUiState.Failed).message}",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )

            items.isEmpty() -> Text(
                "隔离区是空的。",
                color = secondaryTextColor,
                modifier = Modifier.padding(16.dp)
            )

            else -> {
                SelectionBar(
                    total = items.size,
                    selectedCount = selectedItems.size,
                    textColor = textColor,
                    selectionMode = selectionMode,
                    onExitSelection = { selectionMode = false },
                    onToggleAll = {
                        selectionMode = true
                        selected = if (selected.size == items.size) {
                            emptySet()
                        } else {
                            items.mapTo(HashSet()) { it.path.value }
                        }
                    }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.restoreMany(selectedItems) },
                            enabled = selectedItems.isNotEmpty() && !vm.working,
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("还原 ${selectedItems.size}", fontSize = 13.sp) }
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            enabled = selectedItems.isNotEmpty() && !vm.working,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("删除 ${selectedItems.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                val byId = remember(items) { items.associateBy { it.path.value } }
                MediaBrowser(
                    items = items.map { item ->
                        BrowserItem(
                            id = item.path.value,
                            title = item.displayName,
                            subtitle = folderOf(item) + "　·　" + item.month +
                                item.sizeBytes?.let { "　·　${it / 1000} KB" }.orEmpty(),
                            isVideo = isVideoName(item.displayName)
                        )
                    },
                    mode = mode,
                    selected = selected,
                    selectionMode = selectionMode,
                    onSelect = { id ->
                        selectionMode = true
                        selected = selected + id
                    },
                    onToggle = { id ->
                        selectionMode = true
                        selected = if (id in selected) selected - id else selected + id
                    },
                    onOpen = { id -> viewing = byId[id] },
                    tileColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                ) { browserItem, thumbModifier ->
                    byId[browserItem.id]?.let { item -> RemoteThumbnail(item, vm, thumbModifier, isDarkTheme) { frames[item.path.value] = it } }
                }
            }
        }

        Spacer(Modifier.height(8.dp).navigationBarsPadding())
    }

    viewing?.let { item ->
        MediaViewerOverlay(
            title = item.displayName,
            subtitle = folderOf(item) + "　·　" + item.month,
            preview = frames[item.path.value],
            videoUrl = if (isVideoName(item.displayName)) vm.thumbnailUrl(item) else null,
            videoAuthHeader = vm.authHeader(),
            loadOriginal = { withContext(Dispatchers.IO) { loadOriginalBitmap(vm.thumbnailUrl(item), vm.authHeader()) } },
            onDismiss = { viewing = null }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("永久删除 ${selectedItems.size} 项？") },
            text = { Text("这会从 NAS 隔离区里删掉文件，删掉后无法恢复；手机上的照片不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteMany(selectedItems)
                    selected = emptySet()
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

/**
 * 缩略图：自己取字节再降采样（见 [loadImageThumbnail] 的原因说明），
 * 取不到时退回类型图标 —— 至少一眼能分清"这是一段视频"，而不是让人猜哪格是空的。
 */
@Composable
private fun RemoteThumbnail(
    item: QuarantinedItem,
    vm: QuarantineViewModel,
    modifier: Modifier,
    isDarkTheme: Boolean,
    onLoaded: (Bitmap) -> Unit = {}
) {
    val isVideo = isVideoName(item.displayName)
    val targetPx = with(LocalDensity.current) { 220.dp.toPx().toInt() }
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
        modifier.background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFEFEFF1)),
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
