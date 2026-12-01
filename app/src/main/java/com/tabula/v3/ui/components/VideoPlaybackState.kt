package com.tabula.v3.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.tabula.v3.R
import kotlinx.coroutines.delay

/**
 * r846（P1-03）：播放器从平台 `VideoView` 迁到 Media3 ExoPlayer。
 *
 * 两处播放面共用这一份引擎与状态：
 * ① 牌堆卡片内的循环播放（`ImageCard.kt` 的 `VideoSurface`，小窗、自动循环、无控制栏）；
 * ② 查看器全屏播放器（`MediaInfoSheet.kt` 的 `VideoPlayerSurface`，本地页与远端页各调用一次）。
 *
 * 为什么迁：`VideoView` 不支持 HDR 元数据 / 字幕 / 倍速 / 缓冲进度，铺满卡片还得手写 `fitCover`
 * 改 layoutParams；这些在 Media3 里都是现成的（`PlayerView.resizeMode`、`bufferedPosition`、
 * `setPlaybackSpeed`）。播放语义不变：卡片仍自动循环并在离屏时释放，查看器仍自绘控制栏。
 */

/**
 * 倍速档位（用户 r846 拍板：0.5 / 1 / 1.5 / 2）。
 *
 * 顺序按「点一下加速」排：默认 1.0，再点 1.5 → 2.0 → 0.5 → 回到 1.0。
 * 单按钮循环而不是弹菜单：控制栏高度只有 30dp，弹层会盖住画面，循环点四下即可回到原速。
 */
internal val VIDEO_PLAYBACK_SPEEDS = listOf(1f, 1.5f, 2f, 0.5f)

/**
 * 一处播放面的全部可变状态。
 *
 * `player` 只在生命周期两个时点写（建好 / 释放），不参与每帧刷新；进度与播放态用下面这些
 * 派生态驱动界面。它必须是 `mutableStateOf`：渲染面在组合期先拿到 null，播放器在
 * `DisposableEffect` 里建好后靠这一次状态变更把 player 送进 `PlayerView`。
 */
@Stable
internal class VideoPlaybackState {

    internal var player by mutableStateOf<ExoPlayer?>(null)

    var playing by mutableStateOf(false)
    var durationMs by mutableLongStateOf(0L)
    var positionMs by mutableLongStateOf(0L)
    var bufferedMs by mutableLongStateOf(0L)

    /** 是否已经拿到首帧（看门狗用它区分「还在加载」与「文件根本打不开」）。 */
    var prepared by mutableStateOf(false)

    /** 真实宽高比；0 表示还没拿到，调用方按 16:9 兜底。 */
    var aspectRatio by mutableFloatStateOf(0f)

    var errorText by mutableStateOf<String?>(null)

    /** 当前倍速，同时驱动按钮文案与 `Player` 的实际速率。 */
    var speed by mutableFloatStateOf(VIDEO_PLAYBACK_SPEEDS.first())

    /** 拉到最新进度。Media3 有回调式进度，但保留 250ms 轮询让进度条行为与旧版逐帧一致。 */
    fun syncProgress() {
        val current = player ?: return
        positionMs = current.currentPosition.coerceAtLeast(0L)
        durationMs = current.duration.coerceAtLeast(0L)
        bufferedMs = current.bufferedPosition.coerceAtLeast(0L)
    }

    /** 播放 / 暂停，按钮文案由 [playing] 驱动。 */
    fun togglePlay() {
        val current = player ?: return
        if (current.isPlaying) {
            current.pause()
            return
        }
        // r846 设备实测：播到末尾后点播放键**没有任何反应**。
        // ExoPlayer 在 STATE_ENDED 下 `play()` 不会自己回到开头（旧版 `VideoView.start()` 也一样），
        // 进度条钉在末尾 ⇒ 一播就又结束。先 seek 回起点再播，按钮语义才是用户期待的「重播」。
        if (current.playbackState == Player.STATE_ENDED) current.seekTo(0)
        current.play()
    }

    fun seekTo(position: Long) {
        player?.seekTo(position.coerceAtLeast(0L))
        positionMs = position.coerceAtLeast(0L)
    }

    /** 循环到下一档倍速；`Player` 已经释放时只更新文案，不会崩。 */
    fun cycleSpeed() {
        val index = VIDEO_PLAYBACK_SPEEDS.indexOf(speed).let { if (it < 0) 0 else it }
        val next = VIDEO_PLAYBACK_SPEEDS[(index + 1) % VIDEO_PLAYBACK_SPEEDS.size]
        speed = next
        player?.setPlaybackSpeed(next)
    }
}

/**
 * 建播放器。
 *
 * 远端 NAS 的视频不走普通 `setMediaItem`：WebDAV 需要 `Authorization` 头才给数据，
 * 旧版是用 `VideoView.setVideoURI(uri, headers)` 传的，这里换成 `DefaultHttpDataSource` 的默认请求头。
 * 本地 `content://` 直接给 MediaItem，不挂 HTTP 工厂（否则会被当成网络源）。
 */
// media3 把 DataSource / MediaSource 的工厂标成 @UnstableApi（1.x 内 API 仍可能变），
// 这里显式 opt-in 而不是压 lint：升级 media3 时编译器会在这里提醒复核。
@androidx.annotation.OptIn(UnstableApi::class)
internal fun buildVideoPlayer(context: Context, url: String, authHeader: String?): ExoPlayer {
    val player = ExoPlayer.Builder(context).build()
    val item = MediaItem.fromUri(url.toUri())
    if (authHeader.isNullOrBlank()) {
        player.setMediaItem(item)
    } else {
        val factory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("Authorization" to authHeader))
        player.setMediaSource(ProgressiveMediaSource.Factory(factory).createMediaSource(item))
    }
    player.prepare()
    return player
}

/**
 * 建播放器 + 挂监听 + 组合销毁时释放。
 *
 * 离屏停声是硬约束（旧版 `VideoView.stopPlayback()` 的位置）：牌堆划走这张卡、查看器关闭、
 * Pager 换成别的页，任一情况都必须立刻 `release()`，否则上一段视频的声音会跟着下一张。
 *
 * @param loop 卡片播放传 true（自动循环）；查看器传 false（放完停在末尾，控制栏回来）。
 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing")
internal fun rememberVideoPlayback(
    url: String,
    authHeader: String?,
    loop: Boolean,
    onAspectRatio: (Float) -> Unit = {},
    onError: (String) -> Unit = {},
    onComplete: () -> Unit = {}
): VideoPlaybackState {
    val context = LocalContext.current
    val latestOnAspectRatio by rememberUpdatedState(onAspectRatio)
    val latestOnError by rememberUpdatedState(onError)
    val latestOnComplete by rememberUpdatedState(onComplete)
    val state = remember(url, authHeader) { VideoPlaybackState() }

    DisposableEffect(url, authHeader) {
        // 建播放器可能抛（URL 畸形 / 无可用解码器）。旧版 setVideoURI 外面套了 runCatching，
        // 这里同样兜住：宁可显示"打不开"，也不该让整页崩掉。
        val player = runCatching { buildVideoPlayer(context, url, authHeader) }.getOrElse { error ->
            val text = error.message ?: context.getString(R.string.vps_player_create_failed)
            state.errorText = text
            latestOnError(text)
            return@DisposableEffect onDispose {}
        }
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        // 用户可能在加载中就点了倍速：按钮文案已经变了，播放器建好后要跟上，不能停在 1.0。
        player.setPlaybackSpeed(state.speed)
        player.playWhenReady = true
        state.player = player

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    state.prepared = true
                    state.errorText = null
                    state.durationMs = player.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    // 播完把进度条钉在末尾：暂停后轮询就停了，不补这一下会停在最后 250ms 之前。
                    state.positionMs = state.durationMs
                    state.playing = false
                    latestOnComplete()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.playing = isPlaying
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width <= 0 || videoSize.height <= 0) return
                val ratio = videoSize.width.toFloat() / videoSize.height
                state.aspectRatio = ratio
                latestOnAspectRatio(ratio)
            }

            override fun onPlayerError(error: PlaybackException) {
                // 保留旧版「沉默的黑屏是最糟的结果」口径：把错误码摊开给用户看。
                val text = error.errorCodeName + (error.message?.let { "：$it" } ?: "")
                state.errorText = text
                latestOnError(text)
            }
        }
        player.addListener(listener)

        onDispose {
            player.removeListener(listener)
            player.release()
            state.player = null
            state.playing = false
        }
    }

    // 播放中每 250ms 拉一次进度（暂停时不写状态，省掉无意义的重组）。
    LaunchedEffect(state) {
        while (true) {
            if (state.playing) state.syncProgress()
            delay(250)
        }
    }

    return state
}
