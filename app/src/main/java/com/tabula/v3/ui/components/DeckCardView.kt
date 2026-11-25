package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.liangqing.photos.deck.DeckItem
import com.liangqing.photos.deck.DeckMetaText
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.util.CardMetadata
import com.tabula.v3.ui.util.rememberCardPlace

/**
 * 牌堆「卡片绘制」层（r857 从 `CardStack.kt` 搬出，纯搬移、零逻辑改动）。
 *
 * 为什么单独成文件：`CardStack.kt` 3632 行里混着三件事 —— 手势引擎、抽屉动画、卡片绘制。
 * 只有「这一张卡长什么样」（[DeckCardView] + 元数据两行 + 宽高比分档 + 视频旋转换算）
 * 是**只读**的绘制层，改它的风险和改手势引擎完全不同，放在一起每次都要读 3000 行上下文。
 *
 * 内部 `SwipeableParams` 因此从 `private` 放宽到 `internal`（同一模块内可见），
 * `DeckCardView` 与两行元数据随之 `internal`；[calculateCardAspectRatio] /
 * [aspectRatioAppliesToCurrentCard] 原本就是 internal（`NasDeckScreen` 与测试在调），未改可见性。
 */

/**
 * 当前卡底部的两行元数据。只给最上面那张算 —— 侧漏的下一张卡不需要，
 * 而且地名要读 EXIF，多算一张就多一次文件 I/O。
 */
@Composable
internal fun rememberCardMetadataLines(
    image: ImageFile?,
    enabled: Boolean,
    withLocation: Boolean
): Pair<String?, String?> {
    if (image == null || !enabled) return null to null

    val place = rememberCardPlace(image, withLocation)
    val dateText = remember(image.id) { CardMetadata.dateText(CardMetadata.captureMillis(image)) }

    return CardMetadata.line1(dateText, place) to
        CardMetadata.line2(image.bucketDisplayName, image.size)
}

/**
 * r657：当前卡底部的两行元数据 —— 本机走 [rememberCardMetadataLines]（含 EXIF 地名），
 * NAS 走 [DeckMetaText.linesFor]（与手机同一套时间/大小格式化），地名由调用方通过
 * `nasMetadataFor` 注入（它要拉文件头读 GPS，不能在这里隐式发请求）。
 */
@Composable
internal fun rememberItemMetadataLines(
    item: DeckItem?,
    p: SwipeableParams
): Pair<String?, String?> {
    if (item is DeckItem.Local) {
        return rememberCardMetadataLines(item.image, p.showCardMetadata, p.showCardLocation)
    }
    if (item is DeckItem.Nas) {
        if (!p.showCardMetadata) return null to null
        return p.nasMetadataFor?.invoke(item) ?: DeckMetaText.linesFor(item.media)
    }
    return null to null
}

/**
 * r657：牌堆卡片的外观分派 —— 几何（圆角/阴影/宽高比/位移）全部由调用方传入，
 * 两种来源共用同一套；差异只在“图像从哪里来”与“来源角标”。
 */
@Composable
internal fun DeckCardView(
    item: DeckItem,
    p: SwipeableParams,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 16.dp,
    elevation: androidx.compose.ui.unit.Dp = 8.dp,
    metadataLines: Pair<String?, String?> = null to null,
    videoPlaying: Boolean = false,
    onTogglePlay: (() -> Unit)? = null
) {
    when (item) {
        is DeckItem.Local -> {
            val badgeInfo = rememberImageBadges(item.image, p.showHdrBadges, p.showMotionBadges)
            ImageCard(
                imageFile = item.image,
                modifier = modifier,
                cornerRadius = cornerRadius,
                elevation = elevation,
                badges = badgeInfo.textBadges,
                isLive = badgeInfo.isLive,
                metadataLines = metadataLines,
                videoPlaying = videoPlaying,
                onTogglePlay = onTogglePlay
            )
        }
        is DeckItem.Nas -> {
            com.liangqing.photos.ui.NasDeckCard(
                item = item.media,
                urlFor = p.nasUrlFor ?: { "" },
                authHeader = p.nasAuthHeader ?: { "" },
                // r763（用户报障「NAS 牌堆里部分横版照片会变成竖版」）：三层卡都会加载自己的图，
                // 每张加载完都会回调实测宽高比；以前三个回调写同一个 state，
                // 邻卡（竖版下一张）后加载完就把当前横版卡改成了竖版。只认当前卡的比例。
                onAspectRatio = { ratio ->
                    if (aspectRatioAppliesToCurrentCard(item.key, p.items.getOrNull(p.currentIndex)?.key)) {
                        p.onNasCardAspectRatio?.invoke(ratio)
                    }
                },
                modifier = modifier,
                cornerRadius = cornerRadius,
                elevation = elevation,
                metadataLines = metadataLines
            )
        }
    }
}

/**
 * r763（用户报障「NAS 牌堆里部分横版照片会变成竖版」）：三层卡各自会加载图并回报实测宽高比，
 * 但牌堆只有一个宽高比 state —— 邻卡（竖版下一张）后加载完会把当前横版卡顶成竖版。
 * 只有**当前卡**的比例允许改牌堆几何。
 */
internal fun aspectRatioAppliesToCurrentCard(cardKey: String, currentKey: String?): Boolean =
    currentKey != null && cardKey == currentKey

internal fun calculateCardAspectRatio(imageAspectRatio: Float, isAdaptive: Boolean): Float {
    if (!isAdaptive) return 3f / 4f  // 固定模式：3:4

    // 自适应模式：根据图片比例分档
    // 分档原则：卡片比例尽量接近图片比例，减少裁剪
    return when {
        imageAspectRatio < 0.5f -> 9f / 16f    // 超长竖图（手机截屏）→ 9:16 卡片 (0.5625)
        imageAspectRatio < 0.67f -> 2f / 3f    // 长竖图 → 2:3 卡片 (0.67)
        imageAspectRatio < 0.9f -> 3f / 4f     // 标准竖图 → 3:4 卡片 (0.75)
        imageAspectRatio < 1.1f -> 1f          // 接近正方形 → 1:1 卡片 (1.0)
        imageAspectRatio < 1.4f -> 4f / 3f     // 标准横图 → 4:3 卡片 (1.33)
        else -> 16f / 9f                        // 宽横图（横屏拍照）→ 16:9 卡片 (1.78)
    }
}

/**
 * 视频的显示宽高比（旋转已换算）。MediaStore 给的宽高对部分视频是 0、且不含旋转信息，
 * 照片的 EXIF 换算对视频不生效 —— 不补这一步，自适应样式下视频永远落在固定比例的分档里。
 * 牌堆一次只显一张，逐个读一次元数据的代价可以接受；读不到返回 null，调用方回退原逻辑。
 */
@Composable
internal fun rememberVideoDisplayAspectRatio(image: ImageFile?, enabled: Boolean): Float? {
    if (!enabled || image == null || !image.isVideo) return null
    val context = androidx.compose.ui.platform.LocalContext.current
    var aspect by remember(image.key) { mutableStateOf<Float?>(null) }
    LaunchedEffect(image.key, enabled) {
        aspect = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, image.uri)
                    val width = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    val height = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    val rotation = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    if (width <= 0 || height <= 0) null
                    else if (rotation == 90 || rotation == 270) height.toFloat() / width
                    else width.toFloat() / height
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }
    return aspect
}
