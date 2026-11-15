@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import com.tabula.v3.data.model.MotionPhotoInfo
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * r354（B13）：点按 LIVE 后的自动收尾延时，从 **onPrepared** 起算。
 * spec 352 实测解码器 1.87s 才 ready，原来从「点击」起算固定 2500ms ⇒ 可见播放窗口 <0.2s。
 * 这里保证至少播完一遍（视频时长 + 300ms 余量），同时不低于原 2500ms 口径。
 */
object LivePlaybackTiming {
    fun autoStopDelayMs(durationMs: Int): Long =
        maxOf(2500L, durationMs.coerceAtLeast(0).toLong() + 300L)
}

@Composable
fun MotionPhotoPlayer(
    imageUri: Uri,
    motionInfo: MotionPhotoInfo,
    modifier: Modifier = Modifier,
    playWhen: Boolean = false,
    playAudio: Boolean = true,
    volumePercent: Int = 100,
    /** r354：解码 ready 后回报视频时长（ms），供查看器从 prepared 起算收尾。 */
    onPrepared: ((Int) -> Unit)? = null,
    /** r354：播放器报错时回报 what/extra，让点按态能及时收回静态图。 */
    onPlaybackError: ((Int, Int) -> Unit)? = null
) {
    val onPreparedState = rememberUpdatedState(onPrepared)
    val onPlaybackErrorState = rememberUpdatedState(onPlaybackError)
    val context = LocalContext.current
    var surface by remember { mutableStateOf<Surface?>(null) }
    val mediaPlayer = remember { MediaPlayer() }
    var dataSource by remember { mutableStateOf<MotionPhotoDataSource?>(null) }
    var isPrepared by remember { mutableStateOf(false) }

    LaunchedEffect(surface, imageUri, motionInfo) {
        val targetSurface = surface ?: return@LaunchedEffect

        mediaPlayer.reset()
        isPrepared = false
        dataSource?.close()
        // r316：openFileDescriptor 是 binder IPC，原来在 LaunchedEffect 的主线程上下文里开——
        // 挪到 Dispatchers.IO，数据源回写留主线程（r315 同款）。
        val source = withContext(Dispatchers.IO) {
            MotionPhotoDataSource(
                context = context,
                uri = imageUri,
                videoStart = motionInfo.videoStart,
                videoLength = motionInfo.videoLength
            )
        }
        if (!source.isValid) {
            source.close()
            return@LaunchedEffect
        }
        dataSource = source
        mediaPlayer.setDataSource(source)
        mediaPlayer.setSurface(targetSurface)
        mediaPlayer.isLooping = true
        val volume = if (playAudio) (volumePercent.coerceIn(0, 100) / 100f) else 0f
        mediaPlayer.setVolume(volume, volume)
        mediaPlayer.setOnPreparedListener { player ->
            isPrepared = true
            val durationMs = runCatching { player.duration }.getOrDefault(0)
            onPreparedState.value?.invoke(durationMs)
            if (playWhen) {
                player.start()
            }
        }
        mediaPlayer.setOnErrorListener { _, what, extra ->
            // r354（B13）：原来静默吞错，spec 352 提到的 -38/-19 一直无法定位。
            android.util.Log.w("MotionPhotoPlayer", "MediaPlayer error what=$what extra=$extra")
            onPlaybackErrorState.value?.invoke(what, extra)
            true
        }
        mediaPlayer.prepareAsync()
    }

    LaunchedEffect(playWhen, isPrepared) {
        if (!isPrepared) return@LaunchedEffect
        if (playWhen) {
            if (!mediaPlayer.isPlaying) {
                mediaPlayer.start()
            }
        } else {
            if (mediaPlayer.isPlaying) {
                mediaPlayer.pause()
            }
            mediaPlayer.seekTo(0)
        }
    }

    LaunchedEffect(playAudio, volumePercent, isPrepared) {
        if (!isPrepared) return@LaunchedEffect
        val volume = if (playAudio) (volumePercent.coerceIn(0, 100) / 100f) else 0f
        mediaPlayer.setVolume(volume, volume)
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer.reset()
            isPrepared = false
            mediaPlayer.release()
            dataSource?.close()
            dataSource = null
            surface?.release()
            surface = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false  // 设置为半透明，让底层 HDR 图片可以透过来
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        surface = Surface(surfaceTexture)
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        surface?.release()
                        surface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private class MotionPhotoDataSource(
    context: Context,
    uri: Uri,
    private val videoStart: Long,
    private val videoLength: Long
) : MediaDataSource() {
    private val parcelFd = context.contentResolver.openFileDescriptor(uri, "r")
    private val channel = parcelFd?.let { FileInputStream(it.fileDescriptor).channel }
    val isValid: Boolean = channel != null

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= videoLength) return -1
        val available = min(size.toLong(), videoLength - position).toInt()
        val byteBuffer = ByteBuffer.wrap(buffer, offset, available)
        val actualPos = videoStart + position
        val read = channel?.read(byteBuffer, actualPos) ?: -1
        return read
    }

    override fun getSize(): Long = videoLength

    override fun close() {
        channel?.close()
        parcelFd?.close()
    }
}
