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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.ui.theme.LqColor

/** 宫格缩略图的解码目标尺寸。查看器取首帧时必须用同一档，否则缓存键对不上。 */
internal const val THUMB_TARGET_DP = 220

/**
 * NAS 原路径的缩略图。与隔离区共用同一套取图逻辑（远端字节 + 降采样 + 字节计量缓存），
 * 只是路径来源不同：这里是备份目录下的原路径，不是隔离区里的路径。
 */
@Composable
internal fun RemoteNasThumbnail(
    path: String?,
    displayName: String,
    vm: NasSyncViewModel,
    modifier: Modifier = Modifier,
    /**
     * r646：小格子（列表里 60dp 一行）传 true —— 只拉文件头取 EXIF 内嵌缩略图，
     * 不再为了一张小图下载整份原图。宫格仍走完整图（大图放内嵌缩略图会糊）。
     */
    preferEmbedded: Boolean = false,
    /** 解码目标边长（dp）。小格子传自己的真实边长，别按宫格的 220dp 去解码。 */
    targetDp: Int = THUMB_TARGET_DP
) {
    val isVideo = isVideoName(displayName)
    val targetPx = with(LocalDensity.current) { targetDp.dp.toPx().toInt() }
    var frame by remember(path) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(path) {
        if (path == null) return@LaunchedEffect
        val url = vm.urlFor(path)
        val auth = vm.authHeader()
        if (isVideo) {
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadVideoFrame(url, auth, targetPx) }
        } else {
            // r457（用户报障）：去掉「先出上半张」的两级加载（与 QuarantineThumbnail 同修）——
            // 快速滑动时每格闪变；直接完整图 + ThumbCache 缓存，回滚命中零闪变。
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loadImageThumbnail(
                    url = url,
                    authHeader = auth,
                    targetPx = targetPx,
                    prefixOnly = false,
                    preferEmbedded = preferEmbedded
                )
            }
        }
    }

    Box(
        modifier.background(LqColor.secondaryText().copy(alpha = 0.12f)),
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
            // task: i18n-tail-3：占位的类型描述进资源。
            isVideo -> Icon(
                Icons.Outlined.PlayCircleOutline,
                contentDescription = stringResource(com.tabula.v3.R.string.nthumb_video),
                tint = LqColor.secondaryText()
            )
            else -> Icon(
                Icons.Outlined.Image,
                contentDescription = stringResource(com.tabula.v3.R.string.nthumb_photo),
                tint = LqColor.secondaryText()
            )
        }
    }
}
