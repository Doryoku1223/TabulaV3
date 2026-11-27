package com.tabula.v3.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 视频瓦片的画面：Coil 不解码视频 URI（回收站实测），所以取首帧自己解码，
 * 再叠一枚居中播放角标 —— 与回收站视频瓦片同一形态，两个宫格页共用这一份。
 *
 * 取不到首帧就只留角标和底下的占位色，不画破图。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun VideoTileFrame(uri: Uri, displayName: String) {
    val context = LocalContext.current
    var frame by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        frame = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.frameAtTime
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        frame?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = stringResource(R.string.common_video),
            tint = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
