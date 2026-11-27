// task: split-deckscreen
package com.tabula.v3.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.components.GenieEffectOverlay
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableCardStack
import com.tabula.v3.ui.components.TagPosition
import com.tabula.v3.ui.components.TopBar
import com.tabula.v3.ui.components.rememberGenieAnimationController
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import kotlinx.collections.immutable.toImmutableList

/**
 * Deck 内容布局
 */
@Composable
// r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面。
// task: split-deckscreen：ComposableParamOrder 的 baseline 按「文件名$函数名」锚定，跨文件后旧锚点失配，就地压制（违规项本身未变）。
@Suppress("UnusedParameter", "ComposableParamOrder")
internal fun DeckContent(
    images: List<ImageFile>,
    currentIndex: Int,
    topBarDisplayMode: TopBarDisplayMode,
    displayArgs: DeckDisplayArgs,
    albums: List<Album>,
    onIndexChange: (Int) -> Unit,
    onRemove: (ImageFile) -> Unit,
    onCardClick: (ImageFile, SourceRect) -> Unit,
    onTrashClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAlbumClick: (Album) -> Unit,
    onAddAlbumClick: (ImageFile?) -> Unit,  // 可选参数：待归档的图片
    onAlbumsClick: () -> Unit,
    isAlbumMode: Boolean = false,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层（主函数牌堆卡片录制层），转发给 DeckTagModeArea。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    onModeChange: (Boolean) -> Unit = {},
    // 下滑归类专用回调（携带图片信息，避免异步回调时 currentImage 变化的问题）
    onSwipeClassifyToAlbum: (ImageFile, Album) -> Unit = { _, album -> onAlbumClick(album) },
    // 下滑归类模式状态回调
    onClassifyModeChange: (Boolean) -> Unit = {},
    // 固定标签点击模式的归类回调
    onFixedTagAlbumClick: (Album) -> Unit = onAlbumClick,
    // LIST_POPUP 模式：下滑触发弹层回调
    onShowAlbumSelectionSheet: (() -> Unit)? = null,
    // r832：按 ComposeParameterOrder 真修 —— 这两个带默认值的原来夹在无默认值参数之间/之前
    //（videosLoading 是老债，onUndoKeep 是 r831 我加错位置）。挪到默认值区末尾，调用点全命名参数。
    videosLoading: Boolean = false,
    /** r831（无障碍）：撤销上一张时撤掉那张的「已看过」。 */
    onUndoKeep: (String) -> Unit = {},
    // 图集清理模式参数
    cleanupArgs: DeckCleanupArgs = DeckCleanupArgs(),
    /** r848：查看器是否打开 —— 透传给牌堆，用于「打开大图即停卡片播放」。 */
    viewerOpen: Boolean = false
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDarkTheme)

    // r520：hasPrev 从未读取（翻上张按钮的可用性走别的判定），删除。
    // r903：hasNext 同样从未被本函数读取（翻下张按钮走别处判定），一并删除。
    // r880：与卡片角标同一口径（包含手里这张），否则首张永远差 1。
    val remaining = com.liangqing.photos.deck.DeckProgress.remaining(images.size, currentIndex)
    val currentImage = images.getOrNull(currentIndex)
    // r657：牌堆已改成统一模型 `DeckItem`——本机这批包成 `DeckItem.Local` 传入，
    // NAS 牌堆包成 `DeckItem.Nas`，卡片几何 / 手势 / 动画共用一份实现。
    val deckItems = remember(images) {
        // r822：SwipeableCardStack 吃 ImmutableList —— 在既有 remember 里转，不新增局部量。
        images.map { com.liangqing.photos.deck.DeckItem.Local(it) }.toImmutableList()
    }

    // 下滑归类模式状态
    var isClassifyMode by remember { mutableStateOf(false) }
    // 默认选中第一个相册（索引1），因为索引0是新建按钮
    var selectedAlbumIndex by remember(albums) { mutableIntStateOf(if (albums.isNotEmpty()) 1 else 0) }

    // 标签位置映射（索引 -> TagPosition）
    // 使用 mutableStateMapOf 代替 mutableStateOf<Map>，避免每次更新单个标签位置时触发整体重组
    val tagPositions = remember { mutableStateMapOf<Int, TagPosition>() }

    // 回收站按钮位置（用于上滑删除的 Genie 动画目标点）
    var trashButtonBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val genieController = rememberGenieAnimationController()

    // 固定标签点击模式：触发 Genie 动画的目标索引和相册
    var fixedTagTriggerIndex by remember { mutableStateOf<Int?>(null) }
    var pendingFixedTagAlbum by remember { mutableStateOf<Album?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 顶部栏（显示时间或索引）
            TopBar(
                currentIndex = currentIndex,
                totalCount = images.size,
                currentImage = currentImage,
                displayMode = topBarDisplayMode,
                onTrashClick = onTrashClick,
                onSettingsClick = onSettingsClick,
                onTrashButtonBoundsChanged = { bounds ->
                    trashButtonBounds = bounds
                },
                // 图集清理模式参数（打包见 DeckCleanupArgs，r141）
                isAlbumCleanupMode = cleanupArgs.isAlbumCleanupMode,
                albumCleanupName = cleanupArgs.albumCleanupName,
                albumCleanupTotalGroups = cleanupArgs.albumCleanupTotalGroups,
                albumCleanupRemainingGroups = cleanupArgs.albumCleanupRemainingGroups,
                albumCleanupTotalImages = cleanupArgs.albumCleanupTotalImages,
                albumCleanupRemainingImages = cleanupArgs.albumCleanupRemainingImages,
                batchSize = cleanupArgs.batchSize,
                albumCleanupDisplayMode = cleanupArgs.albumCleanupDisplayMode,
                onAlbumCleanupDisplayModeToggle = cleanupArgs.onAlbumCleanupDisplayModeToggle,
                onAlbumCleanupClick = cleanupArgs.onAlbumCleanupClick,
                onDuplicateCleanupClick = cleanupArgs.onDuplicateCleanupClick
            )

            // 卡片堆叠区域
            // 固定标签模式下有双行标签，卡片位置较高；其他模式卡片可以更靠下
            val cardTopPadding = if (displayArgs.tagSelectionMode == TagSelectionMode.FIXED_TAP) 32.dp else 48.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = cardTopPadding),  // 卡片向下移动
                contentAlignment = Alignment.Center
            ) {
                if (images.isNotEmpty() && currentIndex < images.size) {
                    SwipeableCardStack(
                        items = deckItems,
                        currentIndex = currentIndex,
                        onIndexChange = onIndexChange,
                        onRemove = { item -> item.localImage?.let(onRemove) },
                        onCardClick = { item, rect -> item.localImage?.let { onCardClick(it, rect) } },
                        // r831（无障碍）：撤销上一张 = 回退索引 + 撤掉上一张的「已看过」。
                        // 两步必须一起做：只回退索引，那张照片已被 markSeen 永久排除，用户会以为撤销成功却再也见不到它。
                        onUndoPrevious = {
                            val prevIndex = currentIndex - 1
                            if (prevIndex >= 0) {
                                images.getOrNull(prevIndex)?.let { onUndoKeep(it.key) }
                                onIndexChange(prevIndex)
                            }
                        },
                        showHdrBadges = displayArgs.showHdrBadges,
                        showMotionBadges = displayArgs.showMotionBadges,
                        showCardMetadata = displayArgs.showCardMetadata,
                        showCardLocation = displayArgs.showCardLocation,
                        enableSwipeHaptics = displayArgs.enableSwipeHaptics,
                        // r784：宽屏（平板/折叠/横屏）把卡片收到 520dp 并居中；
                        // 外层 Box 的 contentAlignment=Center 负责居中，这里只负责收宽。
                        modifier = if (com.tabula.v3.ui.components.LqResponsive.deckCardMaxWidth() != null) {
                            // ⚠️ 顺序：必须先 widthIn 再 fillMaxWidth —— 反过来 fillMaxWidth 会把
                            // 宽度钉成父约束（720dp），widthIn 收不动（r784 真机踩到：卡片仍铺满）。
                            Modifier
                                .widthIn(max = com.tabula.v3.ui.components.LqResponsive.deckCardMaxWidth()!!)
                                .fillMaxWidth()
                        } else {
                            Modifier.fillMaxSize()
                        },
                        isAdaptiveCardStyle = displayArgs.isAdaptiveCardStyle,
                        // r848：查看器打开时让牌堆把卡片播放器停掉（否则卡片与大图两实例共存）。
                        viewerOpen = viewerOpen,
                        swipeStyle = displayArgs.swipeStyle,
                        // 下滑归类相关参数
                        // SWIPE_AUTO: 启用下滑归类手势
                        // FIXED_TAP: 禁用下滑手势
                        // LIST_POPUP: 禁用下滑归类，但通过 onDownSwipeTrigger 触发弹层
                        enableDownSwipeClassify = displayArgs.tagSelectionMode == TagSelectionMode.SWIPE_AUTO,
                        onDownSwipeTrigger = if (displayArgs.tagSelectionMode == TagSelectionMode.LIST_POPUP) onShowAlbumSelectionSheet else null,
                        albums = albums,
                        onClassifyToAlbum = { image, album ->
                            // 将图片添加到图集（使用新的下滑归类回调）
                            onSwipeClassifyToAlbum(image, album)
                        },
                        onCreateNewAlbum = { image ->
                            // 打开新建图集对话框，并传递待归档的图片
                            onAddAlbumClick(image)
                        },
                        onClassifyModeChange = { mode ->
                            isClassifyMode = mode
                            onClassifyModeChange(mode)  // 同步到外部
                            if (mode) {
                                // 进入归类模式时，默认选中第一个标签（新建后面的）
                                selectedAlbumIndex = if (albums.isNotEmpty()) 1 else 0
                            }
                        },
                        onSelectedIndexChange = { index ->
                            selectedAlbumIndex = index
                        },
                        // 传递标签位置
                        tagPositions = tagPositions,
                        // 每行标签数量和切换速度
                        tagsPerRow = displayArgs.tagsPerRow,
                        tagSwitchSpeed = displayArgs.tagSwitchSpeed,
                        // 传递回收站按钮位置（用于上滑删除的 Genie 动画）
                        trashButtonBounds = trashButtonBounds,
                        // 固定标签点击模式：外部触发 Genie 动画
                        fixedTagTriggerIndex = fixedTagTriggerIndex,
                        onFixedTagAnimationComplete = {
                            // 动画完成后，执行归类回调
                            pendingFixedTagAlbum?.let { album ->
                                currentImage?.let { image ->
                                    onSwipeClassifyToAlbum(image, album)
                                }
                            }
                            // 重置状态
                            fixedTagTriggerIndex = null
                            pendingFixedTagAlbum = null
                        },
                        genieController = genieController
                    )
                }
            }

            // 底部固定高度区域 - 保持布局稳定，避免下滑时整体移动
            // （三模式标签 UI 已抽到 DeckTagModeArea.kt，r133 —— DeckContent 寄存器 253 贴线降压）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp) // 固定高度（增加高度以避免标签被遮挡）
            ) {
                DeckTagModeArea(
                    tagSelectionMode = displayArgs.tagSelectionMode,
                    isClassifyMode = isClassifyMode,
                    isAlbumCleanupMode = cleanupArgs.isAlbumCleanupMode,
                    remaining = remaining,
                    videosLoading = videosLoading,
                    textColor = textColor,
                    albums = albums,
                    selectedAlbumIndex = selectedAlbumIndex,
                    currentImage = currentImage,
                    tagPositions = tagPositions,
                    tagsPerRow = displayArgs.tagsPerRow,
                    onPickFixedTagAlbum = { album, albumIndex ->
                        pendingFixedTagAlbum = album
                        fixedTagTriggerIndex = albumIndex
                    },
                    onSwipeClassifyToAlbum = onSwipeClassifyToAlbum,
                    onAddAlbumClick = onAddAlbumClick,
                    backdropLayer = backdropLayer
                )
            }
        }

        // 底部模式切换器已移至 DeckScreen 顶层，确保在图片和图集模式下都可见
        if (genieController.isAnimating) {
            GenieEffectOverlay(
                bitmap = genieController.bitmap,
                sourceBounds = genieController.sourceBounds,
                targetX = genieController.targetX,
                targetY = genieController.targetY,
                progress = genieController.progress,
                screenHeight = genieController.screenHeight,
                direction = genieController.direction,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
