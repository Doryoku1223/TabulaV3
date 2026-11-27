// task: split-deckscreen
package com.tabula.v3.ui.screens

import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.components.TAGS_PER_ROW

/**
 * Deck 屏幕状态
 */
internal enum class DeckState {
    BROWSING,     // 浏览中
    COMPLETED,    // 一组完成
    EMPTY         // 无图片
}

/**
 * 相册归类相关的一组参数。
 *
 * **为什么打包**：`DeckScreen` 的参数已经到 77 个（+ Composer + 11 个 changed 位 = 89 个 ins），
 * 单个函数的 dex 寄存器数超过 ART 的 255 上限，运行时会
 * `VerifyError: Verifier rejected class DeckScreenKt` 直接拒绝加载整个类 —— 表现为"装了打不开、闪退"。
 * 把成组的低频回调收进一个对象，是既能继续加功能、又不必大改调用方的最小做法。
 */
data class DeckAlbumArgs(
    val albums: List<Album> = emptyList(),
    val systemBuckets: List<LocalImageRepository.SystemBucket> = emptyList(),
    val onAlbumSelect: (imageId: Long, imageUri: String, albumId: String) -> Unit = { _, _, _ -> },
    val onCreateAlbum: (name: String, color: Long?, emoji: String?) -> Unit = { _, _, _ -> },
    val onCreateAlbumAndClassify: (name: String, color: Long?, emoji: String?, ImageFile) -> Unit =
        { _, _, _, _ -> },
    val onUndoAlbumAction: () -> Unit = {},
    val onCommitArchive: () -> Unit = {},
    val onReorderAlbums: (List<String>) -> Unit = {},
    val onSystemBucketClick: (String) -> Unit = {}
)

/**
 * 推荐算法 / 深扫特征 / 卡片显示 这一组参数。
 *
 * 同 [DeckAlbumArgs] 的理由：`DeckScreen` 单函数寄存器数必须压在 ART 的 255 上限以下，
 * 否则 VerifyError 拒绝加载整个类（"装了打不开"）。这一组全是低频配置与回调，打包后
 * 调用方只需一个命名参数。
 */
data class DeckFeatureArgs(
    val mediaFeatures: com.tabula.v3.data.model.MediaFeatureLookup =
        com.tabula.v3.data.model.MediaFeatureLookup.NONE,
    val featureScan: com.tabula.v3.data.media.FeatureScanUiState =
        com.tabula.v3.data.media.FeatureScanUiState(),
    val onScanFeatures: () -> Unit = {},
    val featureVersion: Int = 0,
    val videosBlockedByPermission: Boolean = false,
    val onCleanupScopeChange: () -> Unit = {},
    val recommendModeRefreshKey: Int = 0,
    val recommendMode: com.tabula.v3.data.preferences.RecommendMode? = null,
    val onRemoveFromCooldown: (List<String>) -> Unit = {},
    /**
     * r666：已看过（保留过）的键 —— NAS 牌堆与手机牌堆同一套「保留后不再出现」口径。
     * 用 provider 而不是快照：同一进程里保留后立刻再进牌堆也要拿到最新集合。
     */
    val seenKeysProvider: () -> Set<String> = { emptySet() }
)

/**
 * 卡片显示 / 手势 / 标签 这一组参数。
 *
 * 同 [DeckAlbumArgs]：`DeckScreen` 单函数寄存器必须压在 ART 的 255 上限以下（超了直接 VerifyError，
 * App 装上去打不开）。这一组只影响"怎么显示"，与业务状态无关，打包最安全。
 */
data class DeckDisplayArgs(
    val showHdrBadges: Boolean = false,
    val showMotionBadges: Boolean = false,
    val showCardMetadata: Boolean = true,
    val showCardLocation: Boolean = false,
    val playMotionSound: Boolean = true,
    val motionSoundVolume: Int = 100,
    val enableSwipeHaptics: Boolean = true,
    val isAdaptiveCardStyle: Boolean = false,
    val swipeStyle: SwipeStyle = SwipeStyle.SHUFFLE,
    val tagSelectionMode: TagSelectionMode = TagSelectionMode.SWIPE_AUTO,
    val tagsPerRow: Int = TAGS_PER_ROW,
    val tagSwitchSpeed: Float = 1.0f
)
