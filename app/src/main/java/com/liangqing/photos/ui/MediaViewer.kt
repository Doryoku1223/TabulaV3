package com.liangqing.photos.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tabula.v3.data.repository.MediaInfoReader
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.LandscapeFullscreenEffect
import com.tabula.v3.ui.components.MediaInfo
import com.tabula.v3.ui.components.MediaInfoBuilders
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.components.MediaInfoSheet
import com.tabula.v3.ui.components.VideoPlayerSurface
import kotlinx.coroutines.launch

/**
 * 全屏查看（NAS 清单与本地清单共用）。
 *
 * 先用网格里已经解出来的那张顶着（立刻有画面），同时自己把原图拉回来替换 ——
 * 隔离区里一张 12 MB 的照片，只给一个"加载原图"按钮的话，点开就是一片黑，像"打不开"。
 *
 * **信息面板默认收起**：底部一枚胶囊（时间 · 分辨率 · 大小），点开是半屏抽屉。
 * 空字段不显示，读不到就不写"未知"。
 *
 * **视频控制条**：自绘、位于画面下方独立一栏，不再用系统 `MediaController`
 * —— 后者的进度条浮在画面底部，会盖住内容。全屏进横屏沉浸。
 */
@Composable
fun MediaViewerOverlay(
    title: String,
    subtitle: String,
    preview: Bitmap?,
    localUri: String? = null,
    videoUrl: String? = null,
    videoAuthHeader: String? = null,
    /** 远端图片的完整 URL（与 videoUrl 分开，图片要看文件头解析 EXIF）。 */
    remoteImageUrl: String? = null,
    /** 远端文件（NAS）的大小/修改时间等已知事实，用于信息面板。 */
    remoteFacts: FileFacts? = null,
    /** 本机媒体的补充事实（拍摄时间、相册、大小）。 */
    localFacts: FileFacts? = null,
    loadOriginal: (suspend () -> Bitmap?)? = null,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var full by remember(title) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(title) { mutableStateOf(false) }
    var failed by remember(title) { mutableStateOf(false) }
    var videoError by remember(title) { mutableStateOf<String?>(null) }
    var infoExpanded by remember(title) { mutableStateOf(false) }
    var info by remember(title) { mutableStateOf<MediaInfo?>(null) }
    var fullscreen by remember(title) { mutableStateOf(false) }

    val isVideo = videoUrl != null || (localUri != null && isVideoName(title))
    val needsOriginal = loadOriginal != null && !isVideo

    suspend fun fetchOriginal() {
        val loader = loadOriginal ?: return
        loading = true
        val bitmap = loader()
        loading = false
        failed = bitmap == null
        bitmap?.let { full = it }
    }

    // 点开就自己拉原图。之前要再点一次"加载原图"才有画面，看起来就是"图片打不开"。
    LaunchedEffect(title) {
        if (needsOriginal) fetchOriginal()
    }

    // 信息面板：图片读 EXIF，视频读 MediaMetadataRetriever。远端只取文件头，不整段下载。
    LaunchedEffect(title, isVideo) {
        val facts = remoteFacts ?: localFacts ?: FileFacts(name = title)
        info = when {
            isVideo -> {
                val url = videoUrl ?: localUri
                if (url == null) {
                    null
                } else if (videoAuthHeader != null) {
                    val snapshot = MediaInfoReader.readRemoteVideo(url, videoAuthHeader, facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.video(
                        snapshot, facts,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                } else {
                    val (snapshot, merged) = MediaInfoReader.readVideo(context, android.net.Uri.parse(url), facts)
                    val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                    MediaInfoBuilders.video(
                        snapshot, merged,
                        placeName = place,
                        placeDisabled = MediaInfoReader.placeNameDisabled(context)
                    )
                }
            }
            // 远端图片：只拉文件头解析 EXIF。
            remoteImageUrl != null && videoAuthHeader != null -> {
                val snapshot = MediaInfoReader.readRemoteImage(remoteImageUrl, videoAuthHeader, facts)
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.image(
                    snapshot, facts,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            }
            localUri != null -> {
                val (snapshot, merged) = MediaInfoReader.readImage(context, android.net.Uri.parse(localUri), facts)
                val place = MediaInfoReader.placeNameIfEnabled(context, snapshot.latitude, snapshot.longitude)
                MediaInfoBuilders.image(
                    snapshot, merged,
                    placeName = place,
                    placeDisabled = MediaInfoReader.placeNameDisabled(context)
                )
            }
            else -> null
        }
    }

    // 全屏时锁定横屏、隐藏系统栏；退出恢复。
    LandscapeFullscreenEffect(enabled = fullscreen)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val shown = full ?: preview
            when {
                isVideo -> VideoPlayerSurface(
                    url = videoUrl ?: localUri!!,
                    authHeader = videoAuthHeader,
                    onError = { videoError = it },
                    onRequestFullscreen = { fullscreen = !fullscreen },
                    trailing = {
                        MediaInfoPill(
                            info = info,
                            expanded = infoExpanded,
                            onToggle = { infoExpanded = !infoExpanded },
                            compact = true,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    },
                    autoHideMillis = if (fullscreen) 3000L else 0L,
                    bottomInset = if (infoExpanded) 380.dp else 0.dp
                )

                localUri != null -> coil.compose.AsyncImage(
                    model = localUri,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                shown != null -> Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                else -> Text(
                    if (loading) "加载中…" else "这一项没有可预览的画面",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // 图片：底部胶囊 + 标题。视频的胶囊在控制栏里。
            if (!isVideo) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaInfoPill(
                        info = info,
                        expanded = infoExpanded,
                        onToggle = { infoExpanded = !infoExpanded }
                    )
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    videoError?.let {
                        Text("视频打不开：$it", color = Color(0xFFFF6B6B), fontSize = 12.sp, maxLines = 2)
                    }
                    if (needsOriginal) {
                        when {
                            loading -> Text("正在加载原图…", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            failed -> TextButton(onClick = { scope.launch { fetchOriginal() } }) {
                                Text("原图加载失败，点此重试", color = Color(0xFFFF6B6B), fontSize = 13.sp)
                            }
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("关闭", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                }
            }

            // 信息抽屉：从底部滑入
            AnimatedVisibility(
                visible = infoExpanded && info != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                MediaInfoSheet(info = info, onDismiss = { infoExpanded = false })
            }

            // 视频顶部：标题 + 关闭（不压控制栏）
            if (isVideo) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Text("关闭", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
