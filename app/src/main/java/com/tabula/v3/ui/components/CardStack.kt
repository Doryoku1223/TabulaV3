package com.tabula.v3.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.IntSize
import coil.imageLoader
import coil.memory.MemoryCache
import com.tabula.v3.BuildConfig
import com.liangqing.photos.deck.DeckItem
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.di.PreloadingManager
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

private const val CARD_STACK_DEBUG_TAG = "CardStackDebug"

// r858：抽屉（摸牌）动画已搬到 `DrawModeParams.kt`，那边也要用日志与方向枚举
// ⇒ 两个符号由 private 放宽到 internal（包内可见，不对外暴露）。
internal fun debugCardStackLog(message: String) {
    if (BuildConfig.DEBUG) {
        Log.d(CARD_STACK_DEBUG_TAG, message)
    }
}

/**
 * 手势方向判定
 */
internal enum class SwipeDirection {
    NONE,
    HORIZONTAL,  // 左右滑 → 洗牌
    UP,          // 上滑 → 删除
    DOWN         // 下滑 → 归类到图集
}

/*
 * r857（P1-02 第六块）：卡片绘制层已搬到 `DeckCardView.kt`（纯搬移、零逻辑改动）——
 * `rememberCardMetadataLines` / `rememberItemMetadataLines` / `DeckCardView` /
 * `aspectRatioAppliesToCurrentCard` / `calculateCardAspectRatio` / `rememberVideoDisplayAspectRatio`。
 * r858（第七块）：抽屉（摸牌）动画 `DrawModeParams` / `DrawModeCardStack` 已搬到 `DrawModeParams.kt`。
 * 本文件现在**只剩洗牌手势引擎**（`SwipeableCardStack` / `SwipeableCardStackContent`）。
 */
/**
 * r611：SwipeableCardStack 的 29 个参数收容器（同 r608/r609 口径）。
 *
 * 公开签名保持不动（DeckScreen 的调用点不碰），重的函数体换成收容器的版本。
 * 普通 class、不标 @Immutable：参数里有 List/Map，标成稳定会改变重组跳过语义。
 */
internal class SwipeableParams(
    val items: List<DeckItem>,
    val currentIndex: Int,
    val onIndexChange: (Int) -> Unit,
    val onRemove: (DeckItem) -> Unit,
    val onCardClick: ((DeckItem, SourceRect) -> Unit)? = null,
    /** r831：无障碍「撤销上一张」（只有本机牌堆接）。 */
    val onUndoPrevious: (() -> Unit)? = null,
    val showHdrBadges: Boolean = false,
    val showMotionBadges: Boolean = false,
    val showCardMetadata: Boolean = false,
    val showCardLocation: Boolean = false,
    val enableSwipeHaptics: Boolean = true,
    val modifier: Modifier = Modifier,
    val cardAspectRatio: Float = 3f / 4f,
    // 卡片样式模式（固定/自适应）
    val isAdaptiveCardStyle: Boolean = false,
    // 卡片切换样式（切牌/摸牌）
    val swipeStyle: SwipeStyle = SwipeStyle.SHUFFLE,
    // 是否启用下滑归类手势（固定标签点击模式下禁用）
    val enableDownSwipeClassify: Boolean = true,
    // 下滑触发弹层回调（LIST_POPUP 模式使用）
    // 当 enableDownSwipeClassify = false 但此回调非空时，下滑会触发此回调
    val onDownSwipeTrigger: (() -> Unit)? = null,
    // 下滑归类相关参数
    val albums: List<Album> = emptyList(),
    val onClassifyToAlbum: ((ImageFile, Album) -> Unit)? = null,
    val onCreateNewAlbum: ((ImageFile) -> Unit)? = null,
    // 归类模式状态回调
    val onClassifyModeChange: ((Boolean) -> Unit)? = null,
    val onSelectedIndexChange: ((Int) -> Unit)? = null,
    // 标签位置映射（索引 -> 屏幕坐标）
    val tagPositions: Map<Int, TagPosition> = emptyMap(),
    // 每行标签数量（用于下滑归类的2D选择）
    val tagsPerRow: Int = TAGS_PER_ROW,
    // 标签切换速度（数值越大越灵敏，默认1.0）
    val tagSwitchSpeed: Float = 1.0f,
    // 回收站按钮位置（用于上滑删除的Genie动画目标点）
    val trashButtonBounds: Rect = Rect.Zero,
    // 滑动起点回调（用于快捷按钮的拇指侧检测）
    val onSwipeStart: ((xRatio: Float, yRatio: Float) -> Unit)? = null,
    // 固定标签点击模式：外部触发 Genie 动画的目标索引（非 null 时触发）
    val fixedTagTriggerIndex: Int? = null,
    // 固定标签 Genie 动画完成回调
    val onFixedTagAnimationComplete: (() -> Unit)? = null,
    val genieController: GenieAnimationController,
    /** r657：NAS 条目的取数回调。本机牌堆传 null —— NAS 卡的缩略图、元数据全靠这三个。 */
    val nasUrlFor: ((String) -> String)? = null,
    val onNasCardAspectRatio: ((Float) -> Unit)? = null,
    val nasAuthHeader: (() -> String)? = null,
    val nasMetadataFor: ((DeckItem.Nas) -> Pair<String?, String?>)? = null,
    /** r848：查看器是否打开（打开即停卡片播放，见公开签名注释）。 */
    val viewerOpen: Boolean = false
)


@Composable
// r519（ComposeModifierReused 审查）：本函数内 modifier 挂在两个**互斥分支**——
// DRAW 分支透传给 DrawModeCardStack、SHUFFLE 分支挂根 Box，同帧只挂一个节点，
// 非 r479「同帧双挂」崩溃模式（那个已在本文件外 CategorizedAlbumsView 真修）。
// 静态分析看不出分支互斥，显式抑制并留证。
@Suppress("ComposeModifierReused")
fun SwipeableCardStack(
    /** r657：本机与 NAS 共用的统一牌堆模型（`DeckItem.Local` / `DeckItem.Nas`）。 */
    // r822（性能审计 §五）：牌堆条目是每张牌翻动都会重组的入参 —— 吃不可变类型。
    items: ImmutableList<DeckItem>,
    currentIndex: Int,
    onIndexChange: (Int) -> Unit,
    onRemove: (DeckItem) -> Unit,
    // ComposeParameterOrder：无默认值的参数必须全部在 modifier 之前 —— genieController 不能再放到签名末尾。
    genieController: GenieAnimationController,
    modifier: Modifier = Modifier,
    onCardClick: ((DeckItem, SourceRect) -> Unit)? = null,
    /**
     * r831（无障碍）：撤销「上一张」。只由本机牌堆接 —— 语义是**回到上一张 + 撤掉它的「已看过」标记**，
     * 光回退索引不撤标记会让那张照片永久消失（见 `AppPreferences.unmarkSeen` 注释）。
     */
    onUndoPrevious: (() -> Unit)? = null,
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    showCardMetadata: Boolean = false,
    showCardLocation: Boolean = false,
    enableSwipeHaptics: Boolean = true,
    cardAspectRatio: Float = 3f / 4f,
    // 卡片样式模式（固定/自适应）
    isAdaptiveCardStyle: Boolean = false,
    // 卡片切换样式（切牌/摸牌）
    swipeStyle: SwipeStyle = SwipeStyle.SHUFFLE,
    // 是否启用下滑归类手势（固定标签点击模式下禁用）
    enableDownSwipeClassify: Boolean = true,
    // 下滑触发弹层回调（LIST_POPUP 模式使用）
    // 当 enableDownSwipeClassify = false 但此回调非空时，下滑会触发此回调
    onDownSwipeTrigger: (() -> Unit)? = null,
    // 下滑归类相关参数
    albums: List<Album> = emptyList(),
    onClassifyToAlbum: ((ImageFile, Album) -> Unit)? = null,
    onCreateNewAlbum: ((ImageFile) -> Unit)? = null,
    // 归类模式状态回调
    onClassifyModeChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
    // 标签位置映射（索引 -> 屏幕坐标）
    tagPositions: Map<Int, TagPosition> = emptyMap(),
    // 每行标签数量（用于下滑归类的2D选择）
    tagsPerRow: Int = TAGS_PER_ROW,
    // 标签切换速度（数值越大越灵敏，默认1.0）
    tagSwitchSpeed: Float = 1.0f,
    // 回收站按钮位置（用于上滑删除的Genie动画目标点）
    trashButtonBounds: Rect = Rect.Zero,
    // 滑动起点回调（用于快捷按钮的拇指侧检测）
    onSwipeStart: ((xRatio: Float, yRatio: Float) -> Unit)? = null,
    // 固定标签点击模式：外部触发 Genie 动画的目标索引（非 null 时触发）
    fixedTagTriggerIndex: Int? = null,
    // 固定标签 Genie 动画完成回调
    onFixedTagAnimationComplete: (() -> Unit)? = null,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /** r719：NAS 卡实测宽高比回调（自适应样式用；手机卡走宽高列不需要）。 */
    onNasCardAspectRatio: ((Float) -> Unit)? = null,
    nasMetadataFor: ((DeckItem.Nas) -> Pair<String?, String?>)? = null,
    /**
     * r848（用户拍板 A）：查看器（大图）是否打开。
     *
     * 查看器是浮层，牌堆卡片仍在组合里 —— 不主动停，卡片那个 ExoPlayer 会一直播，
     * 与大图里的实例同时解码同一段视频（r847 实测：logcat 只有新 `Init`、没有旧 `Release`）。
     */
    viewerOpen: Boolean = false
) {
    // r657：改为具名传参 —— 公开签名为了 ComposeParameterOrder 调过次序（genieController 前移），
    // 位置参数会静默搞错谁是谁。
    SwipeableCardStackContent(
        SwipeableParams(
            items = items,
            currentIndex = currentIndex,
            onIndexChange = onIndexChange,
            onRemove = onRemove,
            onCardClick = onCardClick,
            onUndoPrevious = onUndoPrevious,
            showHdrBadges = showHdrBadges,
            showMotionBadges = showMotionBadges,
            showCardMetadata = showCardMetadata,
            showCardLocation = showCardLocation,
            enableSwipeHaptics = enableSwipeHaptics,
            modifier = modifier,
            cardAspectRatio = cardAspectRatio,
            onNasCardAspectRatio = onNasCardAspectRatio,
            isAdaptiveCardStyle = isAdaptiveCardStyle,
            swipeStyle = swipeStyle,
            enableDownSwipeClassify = enableDownSwipeClassify,
            onDownSwipeTrigger = onDownSwipeTrigger,
            albums = albums,
            onClassifyToAlbum = onClassifyToAlbum,
            onCreateNewAlbum = onCreateNewAlbum,
            onClassifyModeChange = onClassifyModeChange,
            onSelectedIndexChange = onSelectedIndexChange,
            tagPositions = tagPositions,
            tagsPerRow = tagsPerRow,
            tagSwitchSpeed = tagSwitchSpeed,
            trashButtonBounds = trashButtonBounds,
            onSwipeStart = onSwipeStart,
            fixedTagTriggerIndex = fixedTagTriggerIndex,
            onFixedTagAnimationComplete = onFixedTagAnimationComplete,
            genieController = genieController,
            nasUrlFor = nasUrlFor,
            nasAuthHeader = nasAuthHeader,
            nasMetadataFor = nasMetadataFor,
            viewerOpen = viewerOpen,
        )
    )
}
