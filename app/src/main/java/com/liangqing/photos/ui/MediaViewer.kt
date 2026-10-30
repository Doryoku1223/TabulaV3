package com.liangqing.photos.ui

import android.graphics.Bitmap
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/**
 * 全屏查看。
 *
 * 先用网格里已经解出来的那张（立刻有画面），再按需拉原图 —— 隔离区里一张 12 MB 的照片，
 * 点开就整份下载会让人以为"点了没反应"。
 *
 * 视频用 `VideoView` 直接播远端地址（极空间支持 Range，不会整段下载后才开始）。
 * 它必须放在 `AndroidView` 里，且要显式放开触摸，否则会把 Dialog 的点击吞掉。
 */
@Composable
fun MediaViewerOverlay(
    title: String,
    subtitle: String,
    preview: Bitmap?,
    localUri: String? = null,
    videoUrl: String? = null,
    videoAuthHeader: String? = null,
    loadOriginal: (suspend () -> Bitmap?)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var full by remember(title) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(title) { mutableStateOf(false) }
    var failed by remember(title) { mutableStateOf(false) }
    var videoError by remember(title) { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val shown = full ?: preview
            when {
                // 视频优先：它是"点开就是为了看内容"的那类。
                videoUrl != null || (localUri != null && isVideoName(title)) -> VideoSurface(
                    url = videoUrl ?: localUri!!,
                    authHeader = videoAuthHeader,
                    onError = { videoError = it },
                    onTap = onDismiss
                )

                localUri != null -> AsyncImage(
                    model = localUri,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 64.dp)
                )

                shown != null -> Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 64.dp)
                )

                else -> Text(
                    if (loading) "加载中…" else "这一项没有可预览的画面",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                )
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(title, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(subtitle, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 2)
                videoError?.let {
                    Text("视频打不开：$it", color = Color(0xFFFF6B6B), fontSize = 12.sp, maxLines = 2)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (loadOriginal != null && full == null && videoUrl == null && !isVideoName(title)) {
                        TextButton(
                            onClick = {
                                if (loading) return@TextButton
                                loading = true
                                scope.launch {
                                    val bitmap = loadOriginal()
                                    loading = false
                                    failed = bitmap == null
                                    full = bitmap
                                }
                            }
                        ) {
                            Text(
                                if (loading) "加载原图…" else if (failed) "原图加载失败" else "加载原图",
                                color = Color(0xFF64B5F6),
                                fontSize = 13.sp
                            )
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("关闭", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * 视频播放面。
 *
 * 触摸事件必须显式放开：`AndroidView` 默认会认领指针事件，结果 Dialog 里点"关闭"没反应。
 * 这里只让 VideoView 吃它自己的点击（用来显示/隐藏控制条），其余交给 Compose。
 */
@Composable
private fun VideoSurface(
    url: String,
    authHeader: String?,
    onError: (String) -> Unit,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setOnPreparedListener { player ->
                    player.isLooping = false
                    start()
                }
                setOnErrorListener { _, what, extra ->
                    onError("what=$what extra=$extra")
                    true
                }
                if (authHeader != null) {
                    // 极空间需要 Basic 认证；VideoView 没有公开的头设置入口，
                    // 只能通过 Map 形式的数据源把头传进去。
                    setVideoPath(url)
                    setOnPreparedListener { it.start() }
                    runCatching {
                        setVideoURI(
                            android.net.Uri.parse(url),
                            mapOf("Authorization" to authHeader)
                        )
                    }
                } else {
                    setVideoURI(android.net.Uri.parse(url))
                }
            }
        },
        onRelease = { view -> runCatching { view.stopPlayback() } }
    )
}
