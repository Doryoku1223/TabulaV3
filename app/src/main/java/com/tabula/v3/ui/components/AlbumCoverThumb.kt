package com.tabula.v3.ui.components

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor

/**
 * 相册封面缩略图 —— 全 App 只有这一份实现（r661）。
 *
 * 用户两轮报障「存储统计里相册的缩略图还没做到和图库里的样式统一」。根因不是参数没对上，
 * 而是**两份实现**：图库瓦片 [DraggableAlbumsGrid] 里的 `AlbumGridItem` 一套，
 * 存储统计的相册行 `StatisticsScreen.AlbumStorageRow` 另一套 —— 圆角、底色、取不到封面时的
 * 兜底图、加载参数四样都能各自漂移。r657 只是把统计行「照着调参」，所以第二版仍然不像。
 *
 * 现在两边都调这个函数：图库瓦片传满格尺寸，统计行传 48dp —— 皮肤只有一份，改一次两边一起变。
 * 兜底统一用图库瓦片那张占位图（统计行原来是个蓝色文件夹图标，同一张空相册在两个页面长得不同）。
 */
@Composable
fun AlbumCoverThumb(
    /** MediaStore 图片 id（`Album.coverImageId` / `AlbumStorageInfo.coverImageId`）。 */
    coverImageId: Long?,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    /** 圆角，默认与图库瓦片一致（20dp）。 */
    cornerRadius: Dp = 20.dp,
    /**
     * 图库那边手上已有现成的 `ImageFile.uri`；统计页只有 id。两者指向同一张图，
     * 有 uri 就优先用 uri（与图库原来的取图口径完全一致）。
     */
    coverUri: Uri? = null
) {
    val context = LocalContext.current
    // 同一张封面失败过就不再重试（照片被删 / id 过期），直接退回占位图，不留白。
    var loadFailed by remember(coverImageId, coverUri) { mutableStateOf(false) }
    val model: Any? = coverUri
        ?: coverImageId?.let {
            ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it)
        }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(LqColor.card(isDarkTheme))
    ) {
        if (model != null && !loadFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { loadFailed = true }
            )
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.act_empty_album_cover),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
