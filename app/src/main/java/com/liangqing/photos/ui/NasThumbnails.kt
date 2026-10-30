package com.liangqing.photos.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.liangqing.photos.app.NasSyncViewModel

/** 宫格缩略图的解码目标尺寸。查看器取首帧时必须用同一档，否则缓存键对不上。 */
internal const val THUMB_TARGET_DP = 220

/**
 * 查看器点开的第一帧：网格里刚解出来的那张。读不到就返回 null，让它直接从原图开始 ——
 * 这一格只是"立刻有画面"，不参与任何判断。
 */
@Composable
internal fun rememberCachedThumbnail(path: String?, vm: NasSyncViewModel): Bitmap? {
    val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    return remember(path) { path?.let { cachedThumbnail(vm.urlFor(it), targetPx) } }
}

/**
 * NAS 原路径的缩略图。与隔离区共用同一套取图逻辑（远端字节 + 降采样 + 字节计量缓存），
 * 只是路径来源不同：这里是备份目录下的原路径，不是隔离区里的路径。
 */
@Composable
internal fun RemoteNasThumbnail(
    path: String?,
    displayName: String,
    vm: NasSyncViewModel,
    modifier: Modifier
) {
    val isVideo = isVideoName(displayName)
    val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    var frame by remember(path) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(path) {
        if (path == null) return@LaunchedEffect
        val url = vm.urlFor(path)
        val auth = vm.authHeader()
        if (isVideo) {
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadVideoFrame(url, auth, targetPx) }
        } else {
            // 两级：先取头部出"上半张"当占位，稍后换完整图。只取头部会把大图显示成半张。
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = true)
            }
            kotlinx.coroutines.delay(300)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = false)
            }?.let { frame = it }
        }
    }

    Box(
        modifier.background(Color(0xFF8E8E93).copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            isVideo -> Icon(Icons.Outlined.PlayCircleOutline, contentDescription = "视频", tint = Color(0xFF8E8E93))
            else -> Icon(Icons.Outlined.Image, contentDescription = "照片", tint = Color(0xFF8E8E93))
        }
    }
}
