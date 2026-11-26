package com.tabula.v3.ui.screens

import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.components.imageOrNull
import com.tabula.v3.ui.components.asViewerItem
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Smartphone
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import coil.request.ImageRequest
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableSet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.components.TagPosition
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.CalendarRangePolicy
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AlbumCleanupDisplayMode
import com.tabula.v3.data.preferences.rememberAppPreferences
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.components.TAGS_PER_ROW
import com.tabula.v3.ui.components.AlbumEditDialog
import com.tabula.v3.ui.components.BatchCompletionScreen
import com.tabula.v3.ui.components.ModeToggle
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableCardStack
import com.tabula.v3.ui.components.GenieEffectOverlay
import com.tabula.v3.ui.components.rememberGenieAnimationController
import com.tabula.v3.ui.components.TopBar
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.UndoSnackbarBottom
import com.tabula.v3.ui.components.ViewerState
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.CleanupScopeFilter
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.ui.util.resolveAlbumCleanupImages
import com.tabula.v3.ui.components.quickaction.QuickActionButton
import com.tabula.v3.ui.components.quickaction.rememberSafeArea
import com.tabula.v3.ui.components.AlbumCleanupScopePage
import com.tabula.v3.ui.components.AlbumSelectionSheet
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.data.repository.AlbumCleanupBatch
import com.liangqing.photos.app.progressText
import kotlinx.collections.immutable.toImmutableList
import com.tabula.v3.di.CoilSetup
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Deck 屏幕状态
 */
internal enum class DeckState {
    BROWSING,     // 浏览中
    COMPLETED,    // 一组完成
    EMPTY         // 无图片
}

/**
 * r609：DeckScreen 的 38 个参数收容器。
 *
 * 38 个参数在每一帧各占一个寄存器，加上函数体里 1700 多行的局部状态就顶到 194/255。
 * 公开签名保持不动（MainActivity 那 500 行调用点不碰），只把重的函数体换成收容器的版本。
 * 用普通 class、不标 @Immutable：参数里有 List，标成稳定会改变 Compose 的重组跳过语义。
 */
private class DeckScreenParams(
    val allImages: List<ImageFile>,
    val allImagesForCleanup: List<ImageFile> = allImages,
    val batchSize: Int,
    val isLoading: Boolean,
    val topBarDisplayMode: TopBarDisplayMode = TopBarDisplayMode.INDEX,
    val onRemove: (ImageFile) -> Unit,
    // r454：回调带「刚翻过去那张」的 key —— 所有「下一张」路径都会触发，
    // MainActivity 收到后写入已浏览集合，这张照片重置前不再进整理池。
    val onKeep: (String) -> Unit = {},
    val onUndoKeep: (String) -> Unit = {},
    val onNavigateToTrash: () -> Unit,
    val onNavigateToSettings: () -> Unit,
    val onNavigateToAlbumDetail: (Album) -> Unit = {},
    val onNavigateToAlbums: () -> Unit = {},
    // 卡片显示 / 手势 / 标签（打包成对象，理由见 DeckDisplayArgs）
    val displayArgs: DeckDisplayArgs = DeckDisplayArgs(),
    // 推荐算法回调
    val getRecommendedBatch: suspend (List<ImageFile>, Int) -> List<ImageFile> = { images, size -> 
        images.shuffled().take(size) 
    },
    // 推荐算法 / 深扫特征（打包成对象，理由见 DeckFeatureArgs）
    val featureArgs: DeckFeatureArgs = DeckFeatureArgs(),
    // >0 时图库列表自动滚到「NAS 清单」段头（「NAS 同步」页的两个图库入口）
    val scrollToNasSignal: Int = 0,
    /** 视频正在照片之后后台装载：牌堆底部给一句轻提示。 */
    val videosLoading: Boolean = false,
    // 相册归类相关（打包成对象，见 DeckAlbumArgs 的注释：单函数参数过多会撞 ART 寄存器上限）
    val albumArgs: DeckAlbumArgs = DeckAlbumArgs(),
    val albumOps: DeckAlbumOpsArgs = DeckAlbumOpsArgs(),
    // 模式切换
    val isAlbumMode: Boolean = false,
    val onModeChange: (Boolean) -> Unit = {},
    // 显示/隐藏 隐藏的图集
    val showHiddenAlbums: Boolean = false,
    val onToggleShowHidden: () -> Unit = {},
    // 整理进度提醒：批次剩余数量回调
    val onBatchRemainingChange: (Int) -> Unit = {},
    // 快捷操作按钮
    val quickActionArgs: DeckQuickActionArgs = DeckQuickActionArgs(),
    // 图集清理模式
    val albumCleanupEngine: AlbumCleanupEngine? = null,
    val albumCleanupInfos: List<AlbumCleanupInfo> = emptyList(),
    val onRefreshAlbumCleanupInfos: () -> Unit = {},
    /**
     * 重新从 MediaStore 读一遍相册列表。整理范围页每次打开都会调 —— 在系统里新建相册后不必重启 App。
     * **挂起版**：调用方（图库主页下拉刷新）要等这一轮重读真的收尾，指示器才不会提前收圈（r167）。
     */
    val onReloadAlbums: suspend () -> Unit = {},
    /** 递增即重读 pinned 集合。偏好层是普通 SharedPreferences（没有变更通知），只能靠调用方踢一脚。 */
    val pinnedRefreshKey: Int = 0,
    // 图集清理模式状态（从 TabulaApp 传入，避免导航时丢失）
    val isAlbumCleanupMode: Boolean = false,
    val onAlbumCleanupModeChange: (Boolean) -> Unit = {},
    val selectedCleanupAlbum: Album? = null,
    val onSelectedCleanupAlbumChange: (Album?) -> Unit = {},
    val pendingCleanupCount: Int = 0,
    // "其他图集"导航与清理来源（打包见 DeckGalleryNavArgs，r143）
    val navArgs: DeckGalleryNavArgs = DeckGalleryNavArgs(),
    // 「图库 → NAS 清单」四行点进去去哪一页。清单内容由这里自己按共享 ViewModel 算。
    val onNasGalleryRowClick: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** NAS 整理页右上角的「隔离区」：上滑的目的地，用户常问"刚搬走的那几张在哪"。 */
    val onNavigateToQuarantine: () -> Unit = {},
    /** r233：顶栏「重复照片清理」入口。 */
    val onNavigateToDuplicateList: () -> Unit = {}
)

/**
 * 主界面 (Deck Screen) - 卡片堆叠照片清理
 *
 * 核心逻辑：
 * - 从相册随机抽取 batchSize 张作为一组
 * - 滑完一组后显示总结页面
 * - 可选择"再来一组"继续
 *
 * @param allImages 所有图片列表
 * @param batchSize 每组数量
 * @param isLoading 是否正在加载
 * @param topBarDisplayMode 顶部栏显示模式
 * @param onRemove 删除（移到回收站）回调
 * @param onNavigateToTrash 导航到回收站
 * @param onNavigateToSettings 导航到设置
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun DeckScreen(
    // r817（性能审计 §五）：牌堆入口的三个图池参数改不可变 —— 每张牌翻动都会重组这一页。
    allImages: ImmutableList<ImageFile>,
    batchSize: Int,
    isLoading: Boolean,
    onRemove: (ImageFile) -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToSettings: () -> Unit,
    // r817：按 `ComposeParameterOrder` 真修 —— 带默认值的一行原来排在 batchSize 等无默认值参数之前
    // （既有违规，被 baseline 压着；本轮改集合类型后行号失位暴露）。调用点全命名参数，挪位置零影响。
    allImagesForCleanup: ImmutableList<ImageFile> = allImages,
    // r817：这两项也原本排在无默认值参数之前，同上真修一起挪到默认值区。
    topBarDisplayMode: TopBarDisplayMode = TopBarDisplayMode.INDEX,
    // r454：回调带「刚翻过去那张」的 key —— 所有「下一张」路径都会触发，
    // MainActivity 收到后写入已浏览集合，这张照片重置前不再进整理池。
    onKeep: (String) -> Unit = {},
    /** r831（无障碍）：撤销「已看过」标记 —— 牌堆「撤销上一张」动作调用。 */
    onUndoKeep: (String) -> Unit = {},
    onNavigateToAlbumDetail: (Album) -> Unit = {},
    onNavigateToAlbums: () -> Unit = {},
    // 卡片显示 / 手势 / 标签（打包成对象，理由见 DeckDisplayArgs）
    displayArgs: DeckDisplayArgs = DeckDisplayArgs(),
    // 推荐算法回调
    getRecommendedBatch: suspend (List<ImageFile>, Int) -> List<ImageFile> = { images, size -> 
        images.shuffled().take(size) 
    },
    // 推荐算法 / 深扫特征（打包成对象，理由见 DeckFeatureArgs）
    featureArgs: DeckFeatureArgs = DeckFeatureArgs(),
    // >0 时图库列表自动滚到「NAS 清单」段头（「NAS 同步」页的两个图库入口）
    scrollToNasSignal: Int = 0,
    /** 视频正在照片之后后台装载：牌堆底部给一句轻提示。 */
    videosLoading: Boolean = false,
    // 相册归类相关（打包成对象，见 DeckAlbumArgs 的注释：单函数参数过多会撞 ART 寄存器上限）
    albumArgs: DeckAlbumArgs = DeckAlbumArgs(),
    albumOps: DeckAlbumOpsArgs = DeckAlbumOpsArgs(),
    // 模式切换
    isAlbumMode: Boolean = false,
    onModeChange: (Boolean) -> Unit = {},
    // 显示/隐藏 隐藏的图集
    showHiddenAlbums: Boolean = false,
    onToggleShowHidden: () -> Unit = {},
    // 流体云：批次剩余数量回调
    onBatchRemainingChange: (Int) -> Unit = {},
    // 快捷操作按钮
    quickActionArgs: DeckQuickActionArgs = DeckQuickActionArgs(),
    // 图集清理模式
    albumCleanupEngine: AlbumCleanupEngine? = null,
    albumCleanupInfos: ImmutableList<AlbumCleanupInfo> = persistentListOf(),
    onRefreshAlbumCleanupInfos: () -> Unit = {},
    /**
     * 重新从 MediaStore 读一遍相册列表。整理范围页每次打开都会调 —— 在系统里新建相册后不必重启 App。
     * **挂起版**：调用方（图库主页下拉刷新）要等这一轮重读真的收尾，指示器才不会提前收圈（r167）。
     */
    onReloadAlbums: suspend () -> Unit = {},
    /** 递增即重读 pinned 集合。偏好层是普通 SharedPreferences（没有变更通知），只能靠调用方踢一脚。 */
    pinnedRefreshKey: Int = 0,
    // 图集清理模式状态（从 TabulaApp 传入，避免导航时丢失）
    isAlbumCleanupMode: Boolean = false,
    onAlbumCleanupModeChange: (Boolean) -> Unit = {},
    selectedCleanupAlbum: Album? = null,
    onSelectedCleanupAlbumChange: (Album?) -> Unit = {},
    pendingCleanupCount: Int = 0,
    // "其他图集"导航与清理来源（打包见 DeckGalleryNavArgs，r143）
    navArgs: DeckGalleryNavArgs = DeckGalleryNavArgs(),
    // 「图库 → NAS 清单」四行点进去去哪一页。清单内容由这里自己按共享 ViewModel 算。
    onNasGalleryRowClick: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** NAS 整理页右上角的「隔离区」：上滑的目的地，用户常问"刚搬走的那几张在哪"。 */
    onNavigateToQuarantine: () -> Unit = {},
    /** r233：顶栏「重复照片清理」入口。 */
    onNavigateToDuplicateList: () -> Unit = {}
) {
    DeckScreenContent(
        DeckScreenParams(
            allImages,
            allImagesForCleanup,
            batchSize,
            isLoading,
            topBarDisplayMode,
            onRemove,
            onKeep,
            onUndoKeep,
            onNavigateToTrash,
            onNavigateToSettings,
            onNavigateToAlbumDetail,
            onNavigateToAlbums,
            displayArgs,
            getRecommendedBatch,
            featureArgs,
            scrollToNasSignal,
            videosLoading,
            albumArgs,
            albumOps,
            isAlbumMode,
            onModeChange,
            showHiddenAlbums,
            onToggleShowHidden,
            onBatchRemainingChange,
            quickActionArgs,
            albumCleanupEngine,
            albumCleanupInfos,
            onRefreshAlbumCleanupInfos,
            onReloadAlbums,
            pinnedRefreshKey,
            isAlbumCleanupMode,
            onAlbumCleanupModeChange,
            selectedCleanupAlbum,
            onSelectedCleanupAlbumChange,
            pendingCleanupCount,
            navArgs,
            onNasGalleryRowClick,
            onNavigateToQuarantine,
            onNavigateToDuplicateList,
        )
    )
}

@Composable
private fun DeckScreenContent(p: DeckScreenParams) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    // r548：DeckScreen 是个 1800 行的巨型 Composable，批次/清理状态机里的 LaunchedEffect
    // 会捕获**首次组合**那份回调。调用方每次重组都会新建 lambda（捕获新的 batch/album 状态），
    // 不取最新就会出现「清理模式已退出，effect 还在按旧状态调回调」这类错位。
    // 六个回调统一走 rememberUpdatedState，下面所有调用点都用 latestXxx。
    val latestGetRecommendedBatch by androidx.compose.runtime.rememberUpdatedState(p.getRecommendedBatch)
    val latestBatchRemainingChange by androidx.compose.runtime.rememberUpdatedState(p.onBatchRemainingChange)
    val latestAlbumCleanupModeChange by androidx.compose.runtime.rememberUpdatedState(p.onAlbumCleanupModeChange)
    val latestSelectedCleanupAlbumChange by androidx.compose.runtime.rememberUpdatedState(p.onSelectedCleanupAlbumChange)
    val latestRefreshAlbumCleanupInfos by androidx.compose.runtime.rememberUpdatedState(p.onRefreshAlbumCleanupInfos)
    val latestReloadAlbums by androidx.compose.runtime.rememberUpdatedState(p.onReloadAlbums)

    val appPreferences = rememberAppPreferences()
    // r605：42 个本地 UI 状态收进一个 @Stable 容器——
    // `var x by remember` 每个都要占「值 + setter」两个寄存器，48 个就是近百个。
    val local = remember { DeckLocalState() }
    val imageLoader = remember(context) { CoilSetup.getImageLoader(context) }
    
    // 背景颜色 - 纯白/纯黑，液态玻璃效果只在卡片上
    val backgroundColor = LqColor.background(isDarkTheme)

    // ========== 批次状态 ==========





    // ========== 查看器状态 ==========


    // r591（用户报障「牌堆的照片、视频打开没有分享/收藏」）：牌堆查看器此前只有信息胶囊。
    // 收藏键与图集查看器同一口径（MediaStore _ID 的字符串），分享走同一个 ShareIntents。
    var favoriteIds by remember { mutableStateOf(appPreferences.favoriteImageIds) }
    val shareViewer = com.tabula.v3.ui.components.rememberShareLauncher()

    // ========== 相册归类状态 ==========



    // 每次显示撤销条都递增，交给 UndoSnackbar 当计时 key：连续两次操作各自重新计 3 秒。

    
    // 撤销所需的状态：记住最后一次归档操作的图片和位置



    
    // ========== 删除撤销状态 ==========
    // 记住最后一次删除（上滑移入回收站）操作的图片和位置



    
    // 下滑归类模式状态（用于隐藏底部切换按钮）

    
    // 等待归档的图片（用于新建图集时自动归档）

    
    // ========== LIST_POPUP 模式：图集选择弹层状态 ==========


    // 用于异步初始化批次
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    
    // ========== 快捷操作按钮状态 ==========
    val safeArea = rememberSafeArea()
    
    // 加载下一组的状态（用于显示加载指示器）

    
    // ========== 图集清理模式状态 ==========


    /**
     * 「整理范围」里勾选的图集，可多选。整理一批图集不该一次一个来回：
     * 勾几个就按勾中的合并成一个批次。
     */


    /**
     * 整理范围（时间 / 类型）。
     *
     * 池子在**这一处**统一套筛选，而不是在 7 个 `resolveAlbumCleanupImages` 调用点各筛一遍 ——
     * 面板上写的张数和真正进牌堆的必须是同一份结果，散在多处早晚会对不上。
     * 面板拿的是未筛的原始列表、自己再筛一次用于显示；两边用的是同一个 `CleanupScopeFilter`，
     * 所以结果天然一致。
     */
    // r222：月份 Tab 选中的时间段持久化——冷启动从 prefs 恢复（重开 App 还在，决策④）。
    var cleanupScope by remember {
        val restored = TimePeriod.deserialize(appPreferences.cleanupPeriodsRaw)
        mutableStateOf(
            if (restored.isEmpty()) CleanupScope()
            else CleanupScope(time = TimePreset.RANGE, periods = restored)
        )
    }
    val cleanupPool = remember(p.allImagesForCleanup, cleanupScope, p.featureArgs.featureVersion) {
        if (cleanupScope.isDefault) {
            p.allImagesForCleanup
        } else {
            CleanupScopeFilter.apply(p.allImagesForCleanup, cleanupScope, features = p.featureArgs.mediaFeatures)
        }
    }
    // p.isAlbumCleanupMode 和 p.selectedCleanupAlbum 现在从外部传入（TabulaApp 级别管理）
    /**
     * 卡片流的池子：同样吃「整理范围」。范围是全局的 —— 在面板里选了「类型 = 视频」，
     * 退出面板后普通滑动也只出视频，否则同一个范围对图集专清生效、对卡片流无效，
     * 用户会以为筛选没保存。
     */
    val deckPool = remember(p.allImages, cleanupScope, p.featureArgs.featureVersion) {
        if (cleanupScope.isDefault) {
            p.allImages
        } else {
            CleanupScopeFilter.apply(p.allImages, cleanupScope, features = p.featureArgs.mediaFeatures)
        }
    }
    // 图集界面只认照片：Album 里存的是照片表的 MediaStore id，而视频表同号会有另一个 id，
    // 用混池建 `id -> ImageFile` 映射时同号视频会把同号照片顶掉，封面与数量都会算错。
    val albumPool = remember(p.allImages) { p.allImages.filterNot { it.isVideo } }







    var albumCleanupDisplayMode by remember { mutableStateOf(appPreferences.albumCleanupDisplayMode) }

    // r222 收尾：月份专清的单选通路（selectedCleanupMonth/isMonthCleanupMode/startMonthCleanup）
    // 随旧月份列表退役 —— 月份整理统一走 periods 虚拟图集（p.selectedCleanupAlbum）。

    // ========== NAS 清单整理模式 ==========
    // 与本机整理共用同一个牌堆：先手机（本机批次照常），再 NAS（四个清单按来源分派处置）。




    // 与 NAS 同步页共用同一个 ViewModel（同一个 Application 作用域），扫描结论不会因为翻页而丢。
    val nasViewModel: com.liangqing.photos.app.NasSyncViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application
        )
    )
    // r700（用户报障 1/2）：NAS 批次开新局——「再来一组」在队列耗尽时也能重开：
    // 从 backlog 重新取批（seenKeys 已排除刚整理过的），不退出整理模式。
    // onStartNasCleanup 入口与完成页「再来一组」共用这一份（r690④ 的 bucket 过滤同走此链）。
    // r778（用户报障「牌堆选的张数少时，完成页『再来一组』点不了」）：
    // ① 完成页那个回调以前**根本没接线**（NasDeckScreen 的 `onRestartBatch` 默认 `{}`）——
    //    按钮能点，什么都不发生；② `widenIfEmpty=true` 时补齐「自动退回全局整理」：
    //    清 seen 仍没货 ⇒ 范围放大到四类全选再取一次（用户拍板）。
    val startNasCleanup: (Boolean) -> Unit = { widenIfEmpty ->
        // 复用整理范围页「开始整理」的同一逻辑体（原内联在 AlbumCleanupScopePage 参数块）。
        p.albumArgs.albums  // 引用以保 scope（albums 由外层 remember 提供）
        scope.launch {
            val seenNow = p.featureArgs.seenKeysProvider()
            // r700（用户反转 r690 拍板）：图集/时间只对手机相册生效，NAS 清单不受影响——
            // r698 曾把图集勾选注入 scope.bucketName 过滤 NAS 牌堆，实测后用户否决，撤回。
            // （NasDeckScope.filterByBucket 保留为未接线能力，未来若要 NAS 侧过滤再启用。）
            val scopedNas = com.liangqing.photos.deck.NasDeckScope.apply(
                nasViewModel.deckItemsFromBacklog(
                    includeQuarantine = com.liangqing.photos.deck.DeckListKind.QUARANTINE in local.selectedNasKinds
                ),
                cleanupScope,
                System.currentTimeMillis()
            )
            val afterBlackCard = scopedNas.filterNot { media ->
                (media.source != com.liangqing.photos.deck.DeckSource.PHONE_ONLY &&
                    (media.sizeBytes ?: 0L) <= 0L)
            }
            val afterSeen = afterBlackCard.filterNot { media ->
                media.source != com.liangqing.photos.deck.DeckSource.QUARANTINE &&
                    media.key in seenNow
            }
            var nasItems = com.liangqing.photos.deck.DeckMediaSource.filterByKinds(
                afterSeen,
                local.selectedNasKinds
            )
            // r702（用户报障 2 重访）：seen 名单把清单抽干时——「再来一组」= 自动开新的一局：
            // 清 seen 让全部条目回到整理池，重算一遍。（与设置页「重置已看过的照片」同机制。）
            if (nasItems.isEmpty() && afterBlackCard.isNotEmpty()) {
                appPreferences.clearSeenKeys()
                nasItems = com.liangqing.photos.deck.DeckMediaSource.filterByKinds(
                    afterBlackCard,
                    local.selectedNasKinds
                )
            }
            // r778（用户拍板「自动退回全局整理」）：清 seen 之后仍然没货，说明是**整理范围**太窄
            // （比如只勾了「手机独有」而它已经清空）。这时把范围放大到四类全选再来一次，
            // 而不是把用户丢在一个点不动的完成页上。只在「再来一组」这条路径生效
            // （整理范围页点「开始整理」时不动用户的选择）。
            val allNasKinds = com.liangqing.photos.deck.DeckListKind.entries
                .filter { it != com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE }
                .toSet()
            if (nasItems.isEmpty() && widenIfEmpty && local.selectedNasKinds != allNasKinds) {
                local.selectedNasKinds = allNasKinds
                // 隔离区条目只有在「隔离区」被选中时才会取出来，放大范围要重新取一遍。
                val widened = com.liangqing.photos.deck.NasDeckScope.apply(
                    nasViewModel.deckItemsFromBacklog(includeQuarantine = true),
                    cleanupScope,
                    System.currentTimeMillis()
                ).filterNot { media ->
                    media.source != com.liangqing.photos.deck.DeckSource.PHONE_ONLY &&
                        (media.sizeBytes ?: 0L) <= 0L
                }
                nasItems = com.liangqing.photos.deck.DeckMediaSource.filterByKinds(widened, allNasKinds)
                if (nasItems.isNotEmpty()) {
                    android.widget.Toast.makeText(
                        context,
                        context.getString(com.tabula.v3.R.string.deck_scope_done_switch_all_nas),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            // r725（用户拍板「手机独有就是手机里的照片，直接用手机牌堆那一套」）：
            // PHONE_ONLY 条目不再包成 NAS 条目绕远端缩略图管线（图要重新发明、宽高要
            // 实测回调、撤销要桥接）——直接映射 DeckItem.Local：ImageCard 渲染、宽高列
            // 自适应、HDR/动图徽章、延迟提交撤销全走手机链。映射失败（图库已变）回退。
            // r774（用户报障「手机独有牌堆下滑没法归类」）：PHONE_ONLY 必须匹配成 DeckItem.Local
            // 才能开下滑归类（NasDeckScreen 的 enableDownSwipeClassify 只看 DeckItem.Local）。
            // 以前只比 `img.key == media.key`（name@size，恒不等）或 `phoneUris == img.key`
            // （content-uri，authority 一带不同就失配）⇒ 匹配失败退化 DeckItem.Nas ⇒ 下滑归类被关。
            // 这里补一条「按 MediaStore 数字 id 兜底」：从 URI 末段取 id 比 img.id，跨 authority 也稳。
            fun mediaStoreIdOf(raw: String): String? =
                raw.substringAfterLast('/').substringBefore('?')
                    .takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            val allItems = nasItems.map { media ->
                if (media.source == com.liangqing.photos.deck.DeckSource.PHONE_ONLY) {
                    val matched = p.allImages.firstOrNull { img ->
                        img.key == media.key ||
                            media.phoneUris.any { it == img.key } ||
                            media.phoneUris.any { mediaStoreIdOf(it) == img.id.toString() }
                    }
                    if (matched != null) com.liangqing.photos.deck.DeckItem.Local(matched)
                    else com.liangqing.photos.deck.DeckItem.Nas(media)
                } else {
                    com.liangqing.photos.deck.DeckItem.Nas(media)
                }
            }
            val batch = p.batchSize.coerceAtLeast(1)
            local.nasDeckItems = allItems.take(batch)
            local.nasDeckQueue = allItems.drop(batch)
            local.nasDeckIndex = 0
            local.nasBatchReviewed = 0
            local.nasBatchTotal = local.nasDeckItems.size
            local.nasBatchDone = false
            local.nasViewerOpen = false
            local.isNasCleanupMode = true
            latestAlbumCleanupModeChange(false)
            latestSelectedCleanupAlbumChange(null)
            local.showAlbumCleanupSheet = false
            local.deckState = DeckState.BROWSING
        }
    }
    // 四格计数与图库行合并成一次 remember（r140：主函数寄存器降压实验——减少存活变量与 key 数组）。
    // 计数/封面的筛选计算已抽成纯函数（NasBacklogCountsCalc.kt，r135，timeOk/typeOk 有单测）。
    val (nasBacklogCounts, nasGalleryRows) = remember(
        nasViewModel.stickyBacklog, nasViewModel.state, nasViewModel.quarantineCount, nasViewModel.nasEnabled,
        nasViewModel.quarantineItems, cleanupScope, nasViewModel.quarantineCoverPath
    ) {
        val counts = computeNasBacklogCounts(
            nasEnabled = nasViewModel.nasEnabled,
            report = nasViewModel.stickyBacklog,
            quarantineItems = nasViewModel.quarantineItems,
            quarantineCount = nasViewModel.quarantineCount,
            showingCachedBacklog = nasViewModel.showingCachedBacklog,
            quarantineCoverPath = nasViewModel.quarantineCoverPath,
            // r642：图库里新增的「NAS 重复」瓦片要条数与封面，数据源同上一次扫描的快照。
            duplicateGroups = nasViewModel.nasDuplicateGroups
        )
        val rows = counts?.let { c ->
            com.liangqing.photos.deck.NasGalleryRows.build(
                enabled = nasViewModel.nasEnabled,
                nasOnly = c.nasOnly,
                phoneOnly = c.phoneOnly,
                sizeMismatch = c.sizeMismatch,
                quarantine = c.quarantine,
                fromCache = c.fromCache,
                blocked = nasViewModel.stickyBacklog?.block != null,
                // r485：封面统一由 computeNasBacklogCounts 选（取清单里最新的一条），
                // 这里只搬值。以前在这里另算一遍 firstOrNull ⇒ 与清单页排序不同源，
                // 且落在「按身份排序的头部」上永远不变（用户报「缩略图不自动刷新」）。
                nasOnlyCoverPath = c.nasOnlyCoverPath,
                phoneOnlyCoverUri = c.phoneOnlyCoverUri,
                sizeMismatchCoverUri = c.sizeMismatchCoverUri,
                quarantineCoverPath = c.quarantineCoverPath,
                nasOnlyCoverPaths = c.nasOnlyCoverPaths,
                quarantineCoverPaths = c.quarantineCoverPaths,
                duplicateRedundant = c.duplicateRedundant,
                duplicateCoverPath = c.duplicateCoverPath
            )
        }
        counts to rows
    }

    // 冷启动就把上次的清单摆出来（本地 Room 读，不打网络）：否则「整理范围 → NAS」与
    // 图库里那四行在用户第一次扫描前全是空的，看起来像功能没开。
    // 摆完立刻在后台真扫一轮：两边的变动（手机删了 / NAS 删了）开 App 就对齐，不用等用户手动扫。
    androidx.compose.runtime.LaunchedEffect(nasViewModel.nasEnabled) {
        if (!nasViewModel.nasEnabled) return@LaunchedEffect
        nasViewModel.restoreCachedBacklog()
        // r642：图库「NAS 重复」瓦片要条数——只读本地快照（不联网），进程内只做一次。
        nasViewModel.loadNasDuplicates()
        // 冷启动自动扫描走节流入口：距上次成功扫描不足间隔就只摆缓存，不联网。
        nasViewModel.autoScanIfNeeded()
    }

    // 隔离区条数要现读 NAS 才准，只在**真的打开图库或整理范围**时才读 —— 不能让每次冷启动都打一串请求。
    androidx.compose.runtime.LaunchedEffect(p.isAlbumMode, local.showAlbumCleanupSheet, nasViewModel.nasEnabled) {
        if (p.isAlbumMode || local.showAlbumCleanupSheet) nasViewModel.refreshQuarantineCount()
    }

    // r481（真缺口）：隔离区任何变更（还原/删除/搬入的收尾都会 QuarantineListCache.invalidate）
    // 都递增 invalidateTick。**这里用 snapshotFlow 进程级观察**——隔离区页「标记待删、离开时
    // 提交」（r358）的 DELETE 是异步的，完成时回图库的 ON_RESUME 已经放过、QuarantineScreen
    // 的动作桥也随页面销毁，之前没有任何活着的观察者能接到通知 ⇒ 瓦片封面永远是删掉前那张
    //（用户复验「刷新都不行」的根因）。tick 一动必然补一次刷新；autoScanIfNeeded 节流管三行。
    androidx.compose.runtime.LaunchedEffect(nasViewModel) {
        androidx.compose.runtime.snapshotFlow {
            com.liangqing.photos.app.QuarantineListCache.invalidateTick
        }.drop(1).collect {
            nasViewModel.refreshQuarantineCount()
            nasViewModel.autoScanIfNeeded()
        }
    }

    // r481（用户报障「四瓦片缩略图不自动更新，之前没改到」）：上面那个 LaunchedEffect 只在
    // **进入**图库 tab 时跑——从隔离区页/四清单页/查看器返回时 p.isAlbumMode 一直是 true，
    // 它不重跑，瓦片读到的 quarantineCount/coverPath 就是动作前的旧值。改为挂在 lifecycle
    // ON_RESUME 上：任何子页面返回、切回前台，只要图库 tab 可见就刷新一次。成本可控：
    // refreshQuarantineCount 自带 job 防重入 + QuarantineListCache 30s 缓存，频繁 RESUME
    // 也不会连打网络；隔离区页动作后缓存已被 invalidate，回到图库必然真扫。
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, p.isAlbumMode, local.showAlbumCleanupSheet) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                (p.isAlbumMode || local.showAlbumCleanupSheet)
            ) {
                nasViewModel.refreshQuarantineCount()
                // r481：四瓦片里另外三行（NAS 独有/手机独有/大小不同）的计数与封面来自
                // stickyBacklog，只有重扫才更新——清单页里的动作（隔离/软删/对齐）完成后
                // 返回图库，这里补一次节流重扫：autoScanIfNeeded 自带间隔节流，刚扫过就
                // 只摆缓存不联网；动作后的缓存若已被作废则会真扫。
                nasViewModel.autoScanIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // NAS 清单段头的说明文字：上次扫描/对齐时间。今天只写时刻，更早带日期。
    // （格式化规则已抽成纯函数 nasSyncNote，r134，带单测。）
    // r167 拆开下拉刷新后，NAS 是后台扫的 —— 扫描期间明确写「扫描中…」，
    // 免得用户以为刷新圈收了就没在做事；四行数字仍走粘性结论，扫完自己回填。
    val nasSyncNoteText = when {
        nasViewModel.state is com.liangqing.photos.app.SyncUiState.Scanning ->
            nasViewModel.state.progressText()
        else -> nasViewModel.cacheSavedAtMillis?.let { nasSyncNote(it) }
    }
    
    // 当前分析任务（用于取消快速切换时的旧任务）

    
    // 预加载的下一批（用于组切换时无缝衔接）


    
    // 断点续传：保存当前位置（防抖处理，避免频繁写入）

    CleanupCheckpointEffects(
        currentIndex = local.currentIndex,
        isAlbumCleanupMode = p.isAlbumCleanupMode,
        currentCleanupBatch = local.currentCleanupBatch,
        albumCleanupEngine = p.albumCleanupEngine,
        lastSavedIndex = local.lastSavedIndex,
        onSavedIndex = { local.lastSavedIndex = it }
    )
    
    // 监听批次剩余数量变化，通知整理进度提醒
    androidx.compose.runtime.LaunchedEffect(local.currentBatch, local.currentIndex, local.deckState) {
        // r880：口径统一到 DeckProgress（包含手里这张），见该文件顶部注释。
        val remaining = if (local.deckState == DeckState.BROWSING) {
            com.liangqing.photos.deck.DeckProgress.remaining(local.currentBatch.size, local.currentIndex)
        } else {
            0
        }
        latestBatchRemainingChange(remaining)
    }
    
    // 图集清理模式：预加载下一批（当剩余 ≤3 张时开始预加载）
    // 只预加载下一批的前 3 张图片，避免内存压力
    androidx.compose.runtime.LaunchedEffect(local.currentBatch, local.currentIndex, p.isAlbumCleanupMode, local.preloadedNextBatch, local.currentCleanupBatch) {
        if (!p.isAlbumCleanupMode || p.albumCleanupEngine == null) return@LaunchedEffect
        if (local.isPreloadingNextBatch || local.preloadedNextBatch != null) return@LaunchedEffect
        if (local.currentCleanupBatch == null) return@LaunchedEffect

        // 获取当前清理的 ID 和图片列表
        // （r222 之后的月份整理走范围虚拟图集，同样从 p.selectedCleanupAlbum 进来）
        val cleanupId: String
        val cleanupImages: List<ImageFile>

        if (p.selectedCleanupAlbum != null) {
            val album = p.selectedCleanupAlbum
            cleanupId = album.id
            cleanupImages = resolveAlbumCleanupImages(album, cleanupPool)
        } else {
            return@LaunchedEffect
        }
        
        if (cleanupImages.isEmpty()) return@LaunchedEffect
        
        val remaining = (local.currentBatch.size - local.currentIndex - 1).coerceAtLeast(0)
        // 【性能优化】更积极的预加载：从 ≤3 改成 ≤5，给预加载更多时间完成
        if (remaining <= 5) {
            // 开始预加载下一批
            local.isPreloadingNextBatch = true
            
            // 预取下一批数据，排除当前正在处理的组（避免重复）
            val currentGroupIds = local.currentCleanupBatch?.groupIds ?: emptyList()
            val nextBatch = p.albumCleanupEngine.getNextBatch(cleanupId, cleanupImages, currentGroupIds)
            if (nextBatch != null) {
                local.preloadedNextBatch = nextBatch
                
                // 只预加载前 3 张图片，使用低优先级
                nextBatch.images.take(3).forEach { image ->
                    val request = coil.request.ImageRequest.Builder(context)
                        .data(image.uri)
                        .size(512, 512)  // 使用较小尺寸预加载
                        .memoryCacheKey(image.uri.toString())
                        .build()
                    imageLoader.enqueue(request)
                }
            }
            
            local.isPreloadingNextBatch = false
        }
    }

    // 图集清理模式恢复：当从设置返回时，状态已保持但批次数据需要重新加载
    androidx.compose.runtime.LaunchedEffect(p.isAlbumCleanupMode, p.selectedCleanupAlbum, p.allImages, p.allImagesForCleanup, cleanupScope, p.isLoading) {
        // 如果处于清理模式，但批次数据为空（组件重建后丢失），需要恢复
        if (p.isAlbumCleanupMode && local.currentCleanupBatch == null &&
            !p.isLoading && p.albumCleanupEngine != null) {

            val cleanupId: String
            val cleanupImages: List<ImageFile>
            val cleanupName: String?

            if (p.selectedCleanupAlbum != null) {
                // 图集清理模式（r222 后月份整理也走范围虚拟图集 = p.selectedCleanupAlbum）
                val album = p.selectedCleanupAlbum
                cleanupId = album.id
                cleanupImages = resolveAlbumCleanupImages(album, cleanupPool)
                cleanupName = album.name
            } else {
                // 没有有效的清理目标，退出
                return@LaunchedEffect
            }

            if (cleanupImages.isEmpty()) {
                // 没有图片，退出清理模式
                latestAlbumCleanupModeChange(false)
                latestSelectedCleanupAlbumChange(null)
                return@LaunchedEffect
            }
            
            android.util.Log.d("DeckScreen", "Restoring cleanup mode for: $cleanupName")
            
            // 尝试从断点恢复
            val checkpointResult = p.albumCleanupEngine.getCheckpointBatch(cleanupId, cleanupImages)
            if (checkpointResult != null) {
                val (batch, savedIndex) = checkpointResult
                local.currentCleanupBatch = batch
                local.currentBatch = batch.images
                local.currentIndex = savedIndex
                local.lastSavedIndex = savedIndex
                local.markedCount = 0; local.markedBytes = 0L
                local.deckState = DeckState.BROWSING
                local.needsInitialBatch = false
                
                local.albumCleanupTotalGroups = p.albumCleanupEngine.getTotalGroups(cleanupId)
                local.albumCleanupRemainingGroups = p.albumCleanupEngine.getRemainingGroups(cleanupId)
                local.albumCleanupTotalImages = p.albumCleanupEngine.getTotalImages(cleanupId)
                local.albumCleanupRemainingImages = p.albumCleanupEngine.getRemainingImages(cleanupId)
                
                android.util.Log.d("DeckScreen", "Restored from checkpoint: index=$savedIndex")
            } else {
                // 没有断点，获取下一批
                val batch = p.albumCleanupEngine.getNextBatch(cleanupId, cleanupImages)
                if (batch != null) {
                    local.currentCleanupBatch = batch
                    local.currentBatch = batch.images
                    local.currentIndex = 0
                    local.lastSavedIndex = -1
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                    local.needsInitialBatch = false
                    
                    local.albumCleanupTotalGroups = p.albumCleanupEngine.getTotalGroups(cleanupId)
                    local.albumCleanupRemainingGroups = p.albumCleanupEngine.getRemainingGroups(cleanupId)
                    local.albumCleanupTotalImages = p.albumCleanupEngine.getTotalImages(cleanupId)
                    local.albumCleanupRemainingImages = p.albumCleanupEngine.getRemainingImages(cleanupId)
                } else {
                    // 清理完成
                    local.deckState = DeckState.COMPLETED
                    latestRefreshAlbumCleanupInfos()
                }
            }
        }
    }

    // 异步初始化批次
    androidx.compose.runtime.LaunchedEffect(deckPool, p.isLoading, local.needsInitialBatch) {
        android.util.Log.d("DeckScreen", "LaunchedEffect: deckPool.size=${deckPool.size}, isLoading=${p.isLoading}, needsInitialBatch=${local.needsInitialBatch}, currentBatch.isEmpty=${local.currentBatch.isEmpty()}")
        // 图集清理模式下跳过全局批次初始化
        if (p.isAlbumCleanupMode) return@LaunchedEffect
        if (local.currentBatch.isEmpty() && deckPool.isNotEmpty() && !p.isLoading && local.needsInitialBatch) {
            android.util.Log.d("DeckScreen", "Starting batch fetch...")
            try {
                val newBatch = latestGetRecommendedBatch(deckPool, p.batchSize)
                android.util.Log.d("DeckScreen", "Got batch: size=${newBatch.size}")
                
                // 只有成功获取后才设置 needsInitialBatch = false
                local.needsInitialBatch = false
                
                if (newBatch.isNotEmpty()) {
                    local.currentBatch = newBatch
                    local.currentIndex = 0
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                } else {
                    // 如果推荐结果为空（例如都在冷却中），直接显示完成状态
                    local.deckState = DeckState.COMPLETED
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // 协程被取消（例如组件重新创建），不做处理，让下次LaunchedEffect重试
                android.util.Log.d("DeckScreen", "Batch fetch cancelled, will retry")
            } catch (e: Exception) {
                android.util.Log.e("DeckScreen", "Error fetching batch", e)
                local.needsInitialBatch = false  // 出错时也设置，避免无限重试
            }
        }
    }
    
    // 监听推荐模式切换，实时刷新批次
    // 用于在设置中切换算法后，卡片界面立即显示新算法的推荐结果
    // 用于在设置中切换算法、或在整理范围里换时间/相册/类型后，卡片界面立即换成新的结果
    var lastRecommendModeRefreshKey by remember { mutableIntStateOf(p.featureArgs.recommendModeRefreshKey) }
    var lastScope by remember { mutableStateOf(cleanupScope) }
    androidx.compose.runtime.LaunchedEffect(p.featureArgs.recommendModeRefreshKey, cleanupScope) {
        // 首次加载时跳过（防止重复刷新）
        if (lastRecommendModeRefreshKey == p.featureArgs.recommendModeRefreshKey && lastScope == cleanupScope) {
            return@LaunchedEffect
        }
        val scopeChanged = lastScope != cleanupScope
        lastRecommendModeRefreshKey = p.featureArgs.recommendModeRefreshKey
        lastScope = cleanupScope

        // 范围一变，旧池子上的扫库位置就没有意义了（换算法与重取池子不算，那两种情况游标仍然有效）
        if (scopeChanged) p.featureArgs.onCleanupScopeChange()
        
        // 图集清理模式下不响应推荐模式切换
        if (p.isAlbumCleanupMode) return@LaunchedEffect
        
        // 如果没有加载完成或图片列表为空，跳过
        if (p.isLoading || deckPool.isEmpty()) return@LaunchedEffect
        
        android.util.Log.d("DeckScreen", "Recommend mode changed, refreshing batch...")
        
        // 显示加载状态，避免切换时的视觉闪烁
        local.isLoadingNextBatch = true
        
        try {
            // 将当前批次中未浏览的照片从冷却池中移除
            // 只针对随机漫步模式的单张照片冷却池有效
            // 相似推荐模式使用的是组冷却池，这里的移除对其无影响
            // 
            // currentIndex 是当前正在看的照片索引：
            // - 索引 0 到 currentIndex 的照片用户已经看过，保留在冷却池
            // - 索引 currentIndex+1 及之后的照片用户还没看，从冷却池移除
            if (local.currentBatch.isNotEmpty() && local.currentIndex < local.currentBatch.size) {
                val unviewedImages = local.currentBatch.drop(local.currentIndex + 1)
                if (unviewedImages.isNotEmpty()) {
                    val unviewedIds = unviewedImages.map { it.key }
                    android.util.Log.d("DeckScreen", "Removing ${unviewedIds.size} unviewed images from cooldown")
                    // 在 IO 线程执行移除操作，commit() 会同步完成
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        p.featureArgs.onRemoveFromCooldown(unviewedIds)
                    }
                }
            }
            
            // 获取新的批次
            val newBatch = latestGetRecommendedBatch(deckPool, p.batchSize)
            if (newBatch.isNotEmpty()) {
                local.currentBatch = newBatch
                local.currentIndex = 0
                local.markedCount = 0; local.markedBytes = 0L
                local.deckState = DeckState.BROWSING
                android.util.Log.d("DeckScreen", "Got new batch after mode change: size=${newBatch.size}")
            } else {
                // 如果推荐结果为空（例如都在冷却中），显示完成状态
                local.deckState = DeckState.COMPLETED
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 协程被取消（例如用户快速切换页面），不做处理
            android.util.Log.d("DeckScreen", "Batch refresh cancelled")
            throw e  // 必须重新抛出 CancellationException
        } catch (e: Exception) {
            android.util.Log.e("DeckScreen", "Error fetching batch after mode change", e)
            // 出错时保持当前批次，不影响用户体验
        } finally {
            local.isLoadingNextBatch = false
        }
    }

    // 开始新一组
    fun startNewBatch() {
        if (local.isLoadingNextBatch) return  // 防止重复点击

        // r703：同 startAlbumCleanup —— NAS 模式残留会让手机「再来一组」的新批次上不了屏。
        if (local.isNasCleanupMode) {
            local.isNasCleanupMode = false
            local.nasDeckItems = emptyList()
            local.nasDeckQueue = emptyList()
            local.nasBatchDone = false
            local.nasViewerOpen = false
        }

        scope.launch {
            local.isLoadingNextBatch = true
            try {
                var newBatch = latestGetRecommendedBatch(deckPool, p.batchSize)
                // r702（用户报障 2 重访）：池子少于每组数量时，整理完一组池子就被 seen 名单
                // 抽干——「再来一组」点了没反应（推荐返回空批 → 停在完成页）。
                // 修：池子非空但推荐为空 ⇒ 自动开新的一局——清 seen 名单让全池回归，再取一批。
                // （与设置页「重置已看过的照片」同一机制，只是由按钮自动触发。）
                if (newBatch.isEmpty() && deckPool.isNotEmpty()) {
                    // 设置页「重置已看过的照片」同款动作（MainActivity onResetSeenPhotos
                    // = clearSeenKeys + refresh），只是由按钮自动触发；sweep cursor 不动
                    //（它只在换整理范围/换池子时清零）。
                    appPreferences.clearSeenKeys()
                    newBatch = latestGetRecommendedBatch(deckPool, p.batchSize)
                }
                // r778（用户拍板「自动调整到全局整理」）：清 seen 之后仍然没货，说明是**整理范围**
                // 太窄（比如只勾了某个小图集/某个时间档）。这时把范围重置成全局再来一次 ——
                // 否则用户面对的是一个点不动的完成页。
                if (newBatch.isEmpty() && !cleanupScope.isDefault) {
                    cleanupScope = CleanupScope()
                    appPreferences.clearSeenKeys()
                    newBatch = latestGetRecommendedBatch(p.allImages, p.batchSize)
                    if (newBatch.isNotEmpty()) {
                        android.widget.Toast.makeText(
                            context,
                            context.getString(com.tabula.v3.R.string.deck_scope_done_switch_all_photos),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                if (newBatch.isNotEmpty()) {
                    local.currentBatch = newBatch
                    local.currentIndex = 0
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                } else {
                    local.deckState = DeckState.COMPLETED
                }
            } finally {
                local.isLoadingNextBatch = false
            }
        }
    }
    
    /**
     * 处理图集/月份清理模式下的批次完成
     * 
     * 统一逻辑：标记组完成 → 清除断点 → 获取下一批 → 更新状态
     * 
     * 注意：此函数必须在协程中调用
     */
    suspend fun handleCleanupBatchCompletion() {
        if (p.albumCleanupEngine == null || local.currentCleanupBatch == null) {
            local.deckState = DeckState.COMPLETED
            return
        }
        
        // 标记当前批次的所有组为已处理
        p.albumCleanupEngine.markGroupsProcessed(local.currentCleanupBatch!!.groupIds)
        
        // 获取当前清理的 ID 和图片列表
        val cleanupId = p.selectedCleanupAlbum?.id
        val cleanupImages = p.selectedCleanupAlbum?.let { album ->
            resolveAlbumCleanupImages(album, cleanupPool)
        } ?: emptyList()
        
        // 清除断点（组已完成，不需要恢复了）
        cleanupId?.let { id ->
            p.albumCleanupEngine.clearCheckpoint(id)
        }
        local.lastSavedIndex = -1
        
        // 更新剩余组数和照片数
        if (cleanupId != null) {
            local.albumCleanupRemainingGroups = p.albumCleanupEngine.getRemainingGroups(cleanupId)
            local.albumCleanupRemainingImages = p.albumCleanupEngine.getRemainingImages(cleanupId)
        }

        // r704（用户：「每组翻完后没有完成的页面」「每组的数量不对，不是 15 张」）：
        // 图集/时间专清原来在这一步静默取下一批自动接续——组边界对用户完全不可见
        // （15 张一组翻完无缝续下一组，感知上「一组无穷大」），完成页也被跳过。
        // 统一牌堆行为：本批账本记完就停在完成页（与全局推荐整理一致），
        // 续组/换图集轮转交给完成页「再来一组」（onContinue → startNextCleanupBatch）。
        local.deckState = DeckState.COMPLETED
        latestRefreshAlbumCleanupInfos()
    }
    
    // 图集/月份清理模式：开始下一组（图集模式可能切换到其他图集，月份模式只继续当前月份）
    fun startNextCleanupBatch() {
        if (local.isLoadingNextBatch || p.albumCleanupEngine == null) return
        
        scope.launch {
            local.isLoadingNextBatch = true
            try {
                // r778（用户报障「选的张数少时完成页『再来一组』点不了」的同类情形排查）：
                // 图集/月份专清清完之后，以前一律回一个**点不动的完成页**（`deckState = COMPLETED`
                // 之后没有任何分支能再出货）。现在统一走这里：先尝试退出专清、按全局整理开新一局，
                // 拿不到货才真的停在完成页（用户拍板「自动调整到全局整理」）。
                suspend fun fallbackToGlobal(): Boolean {
                    if (p.selectedCleanupAlbum == null) return false
                    p.onAlbumCleanupModeChange(false)
                    p.onSelectedCleanupAlbumChange(null)
                    var globalBatch = latestGetRecommendedBatch(p.allImages, p.batchSize)
                    if (globalBatch.isEmpty() && p.allImages.isNotEmpty()) {
                        appPreferences.clearSeenKeys()
                        globalBatch = latestGetRecommendedBatch(p.allImages, p.batchSize)
                    }
                    if (globalBatch.isEmpty()) return false
                    local.currentCleanupBatch = null
                    local.currentBatch = globalBatch
                    local.currentIndex = 0
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                    latestRefreshAlbumCleanupInfos()
                    android.widget.Toast.makeText(
                        context,
                        context.getString(com.tabula.v3.R.string.deck_scope_already_done),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    return true
                }

                // 获取当前清理的 ID 和图片列表
                val cleanupId: String
                val cleanupImages: List<ImageFile>

                if (p.selectedCleanupAlbum != null) {
                    // 图集/范围虚拟图集清理模式
                    val album = p.selectedCleanupAlbum
                    cleanupId = album.id
                    cleanupImages = resolveAlbumCleanupImages(album, cleanupPool)
                } else {
                    local.deckState = DeckState.COMPLETED
                    return@launch
                }
                
                if (cleanupImages.isEmpty()) {
                    if (!fallbackToGlobal()) local.deckState = DeckState.COMPLETED
                    return@launch
                }
                
                // 非「相似推荐」时，专清也按推荐模式排序 —— 用户在外面选了「由大到小」，
                // 进到图集/月份专清里却按组顺序走，等于那个选择没生效。
                if ((p.featureArgs.recommendMode ?: RecommendMode.RANDOM_WALK) != RecommendMode.SIMILAR) {
                    val ordered = orderForCleanupMode(cleanupImages, (p.featureArgs.recommendMode ?: RecommendMode.RANDOM_WALK), p.batchSize)
                    if (ordered.isEmpty()) {
                        if (!fallbackToGlobal()) local.deckState = DeckState.COMPLETED
                        return@launch
                    }
                    local.currentCleanupBatch = AlbumCleanupBatch(
                        images = ordered,
                        groupIds = listOf("mode_${(p.featureArgs.recommendMode ?: RecommendMode.RANDOM_WALK).name}_$cleanupId"),
                        groupBoundaries = listOf(ordered.size)
                    )
                    local.currentBatch = ordered
                    local.currentIndex = 0
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                    return@launch
                }

                // 检查当前清理目标是否还有剩余组
                val remaining = p.albumCleanupEngine.getRemainingGroups(cleanupId)
                
                if (remaining > 0) {
                    // 还有剩余组，继续当前清理目标
                    val nextBatch = p.albumCleanupEngine.getNextBatch(cleanupId, cleanupImages)
                    if (nextBatch != null) {
                        local.currentCleanupBatch = nextBatch
                        local.currentBatch = nextBatch.images
                        local.currentIndex = 0
                        local.markedCount = 0; local.markedBytes = 0L
                        local.deckState = DeckState.BROWSING
                        
                        // 更新统计信息
                        local.albumCleanupRemainingGroups = p.albumCleanupEngine.getRemainingGroups(cleanupId)
                        local.albumCleanupRemainingImages = p.albumCleanupEngine.getRemainingImages(cleanupId)
                        return@launch
                    }
                }
                
                // 当前清理目标已完成：查找其他有剩余组的图集
                latestRefreshAlbumCleanupInfos()
                
                // 从 p.albumCleanupInfos 中筛选有剩余组的图集
                val availableAlbums = p.navArgs.albumCleanupInfos.filter { info ->
                    !info.isCompleted && info.remainingGroups > 0
                }
                
                if (availableAlbums.isEmpty()) {
                    // 所有图集都已完成 —— r778：别再回一个点不动的完成页，先试全局整理。
                    if (!fallbackToGlobal()) local.deckState = DeckState.COMPLETED
                    return@launch
                }
                
                // 随机选择一个图集
                val randomInfo = availableAlbums.random()
                val nextAlbum = randomInfo.album
                
                // 切换到新图集
                latestSelectedCleanupAlbumChange(nextAlbum)
                p.albumCleanupEngine.exitCleanupMode()  // 先退出当前模式
                local.preloadedNextBatch = null  // 清空旧图集的预加载数据
                
                // 获取新图集的图片
                val albumImages = resolveAlbumCleanupImages(nextAlbum, cleanupPool)
                
                // 分析新图集（如果需要）
                if (randomInfo.totalGroups < 0) {
                    // 需要分析
                    local.analyzingAlbumId = nextAlbum.id
                    local.analysisProgress = 0f
                    p.albumCleanupEngine.analyzeAlbum(nextAlbum, albumImages).collect { progress ->
                        local.analysisProgress = progress
                    }
                    local.analyzingAlbumId = null
                }
                
                // 获取新批次
                val nextBatch = p.albumCleanupEngine.getNextBatch(nextAlbum.id, albumImages)
                if (nextBatch != null) {
                    local.currentCleanupBatch = nextBatch
                    local.currentBatch = nextBatch.images
                    local.currentIndex = 0
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                    
                    // 更新统计信息
                    local.albumCleanupTotalGroups = p.albumCleanupEngine.getTotalGroups(nextAlbum.id)
                    local.albumCleanupRemainingGroups = p.albumCleanupEngine.getRemainingGroups(nextAlbum.id)
                    local.albumCleanupTotalImages = p.albumCleanupEngine.getTotalImages(nextAlbum.id)
                    local.albumCleanupRemainingImages = p.albumCleanupEngine.getRemainingImages(nextAlbum.id)
                    
                    // 刷新图集清理信息
                    latestRefreshAlbumCleanupInfos()
                } else {
                    // 获取失败，显示完成状态（r778：先试全局整理，真没货才停）
                    if (!fallbackToGlobal()) local.deckState = DeckState.COMPLETED
                }
            } finally {
                local.isLoadingNextBatch = false
            }
        }
    }

    // 处理返回键（关闭查看器）
    BackHandler(enabled = local.viewerState != null) {
        local.viewerState = null
    }

    // ========== 预渲染优化：图集界面滑动过渡动画 ==========
    // 使用水平偏移实现"推入推出"效果
    // 卡片模式: slideProgress = 0f (卡片在中间，图集在右侧屏幕外)
    // 图集模式: slideProgress = 1f (图集在中间，卡片在左侧屏幕外)
    val slideProgress by animateFloatAsState(
        targetValue = if (p.isAlbumMode) 1f else 0f,
        animationSpec = tween(
            durationMillis = 280,  // 从 350ms 降到 280ms，减少双视图同时渲染的时间
            easing = FastOutSlowInEasing
        ),
        label = "slide_progress"
    )
    
    // 性能优化：记录是否曾进入过图集模式，一旦进入过就保持 AlbumsGridContent 在组合树中
    // 避免反复切换时的重组开销
    var hasEverEnteredAlbumMode by remember { mutableStateOf(p.isAlbumMode) }
    if (p.isAlbumMode) hasEverEnteredAlbumMode = true
    
    // 液态玻璃开启时让出整屏渐变给玻璃组件折射；其余主题维持原底色。
    val liquidGlassOn = com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current
    // r449：底部胶囊的真 backdrop —— 卡片区 / 图集区各录一张，胶囊按当前模式取。
    // 直接挂在**已有的**容器上（不新增包裹层）：DeckScreen 的寄存器一直贴着 ART 的 255 上限，
    // 多包一层就会 VerifyError（详见 docs/GLASS-VERIFY-2026-11-12.md §7）。
    val deckCardBackdrop = rememberGraphicsLayer()
    val deckAlbumBackdrop = rememberGraphicsLayer()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (liquidGlassOn) Color.Transparent else backgroundColor)
    ) {
        // 卡片上滑与查看器里上滑都走这里：提交待确认的删除、记撤销、移除、判断批次完成。
        fun removeFromViewer(image: ImageFile) {
            if (local.isDeletePending) {
                local.lastDeletedImage?.let { pendingImage -> p.onRemove(pendingImage) }
                local.lastDeletedImage = null
                local.lastDeletedIndex = -1
                local.isDeletePending = false
            }

            val imageIndex = local.currentBatch.indexOf(image)
            local.lastDeletedImage = image
            local.lastDeletedIndex = imageIndex
            local.isDeletePending = true

            local.undoMessage = context.getString(com.tabula.v3.R.string.deck_recycled_message)
            local.showUndoSnackbar = true
            local.undoSequence++

            local.markedCount++
            local.markedBytes += image.size
            val newBatch = local.currentBatch.toMutableList().apply { remove(image) }
            local.currentBatch = newBatch
            if (local.currentIndex >= newBatch.size && newBatch.isNotEmpty()) {
                local.currentIndex = newBatch.lastIndex
            } else if (newBatch.isEmpty()) {
                if (p.displayArgs.enableSwipeHaptics) {
                    HapticFeedback.doubleTap(context)
                }
                if (p.isAlbumCleanupMode) {
                    scope.launch { handleCleanupBatchCompletion() }
                } else {
                    local.deckState = DeckState.COMPLETED
                }
            }
        }

        // ========== 卡片模式内容（AnimatedContent 处理 loading/empty/completed/browsing）==========
        AnimatedContent(
            targetState = when {
                // NAS 整理模式独占一屏：它与本机批次是两套数据，混在一个状态机里会让"完成"判断错乱。
                local.isNasCleanupMode -> "nas"
                p.isLoading -> "loading"
                p.allImages.isEmpty() -> "empty"
                deckPool.isEmpty() -> "scope_empty"
                local.deckState == DeckState.COMPLETED -> "completed"
                local.currentBatch.isEmpty() -> "loading" // 等待批次加载
                else -> "browsing"
            },
            transitionSpec = {
                // 从 completed 切换到 browsing 时使用更快的动画，减少闪烁感
                when {
                    initialState == "completed" && targetState == "browsing" -> {
                        fadeIn(animationSpec = tween(150)) togetherWith 
                            fadeOut(animationSpec = tween(100))
                    }
                    else -> {
                        fadeIn(animationSpec = tween(300)) togetherWith 
                            fadeOut(animationSpec = tween(300))
                    }
                }
            },
            label = "deck_state",
            modifier = Modifier
                .fillMaxSize()
                .recordBackdrop(deckCardBackdrop)
                // 卡片界面：从中间滑向左侧（slideProgress: 0→1 时，offsetX: 0→-30%）
                // 使用较小的偏移比例，让卡片"被推开"的感觉更自然
                .graphicsLayer { 
                    translationX = -size.width * 0.3f * slideProgress
                    // 轻微缩放，增加层次感
                    val scale = 1f - 0.05f * slideProgress
                    scaleX = scale
                    scaleY = scale
                    // 渐隐效果：完全移出时设为0跳过绘制
                    alpha = if (slideProgress >= 0.99f) 0f else 1f - 0.3f * slideProgress
                }
        ) { state ->
            when (state) {
                "loading" -> {
                    // 首屏准备期（<1s）：顶栏/切换器在外层已可见，卡片区只给一行轻提示，不放全屏遮。
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(context.getString(com.tabula.v3.R.string.deck_preparing), color = Color.White.copy(alpha = 0.4f), fontSize = LqFont.Body)
                    }
                }
                "empty" -> EmptyState(onAction = p.onNavigateToSettings)
                "scope_empty" -> EmptyState(
                    title = context.getString(com.tabula.v3.R.string.deck_empty_scope_title),
                    hint = context.getString(com.tabula.v3.R.string.deck_empty_scope_hint),
                    actionLabel = context.getString(com.tabula.v3.R.string.deck_adjust_scope),
                    onAction = { local.showAlbumCleanupSheet = true }
                )
                "completed" -> {
                    BatchCompletionScreen(
                        totalReviewed = local.currentBatch.size,
                        totalMarked = local.markedCount,
                        markedBytes = local.markedBytes,
                        onContinue = { 
                            // 图集/月份清理模式使用专门的函数处理
                            if (p.isAlbumCleanupMode) {
                                startNextCleanupBatch()
                            } else {
                                startNewBatch()
                            }
                        },
                        onViewMarked = p.onNavigateToTrash,
                        onOpenLibrary = p.onNavigateToAlbums,
                        isLoading = local.isLoadingNextBatch
                    )
                }
                "nas" -> {
                    // r660（用户报障：「还是新进去了一个新的牌堆页面，右上角还有关闭按钮」）：
                    // NAS 整理原来是**另一个页面**——自带一套顶栏（三枚按钮 + ✕），与手机牌堆不是同一张壳。
                    // 现在顶栏直接用本机那个 `TopBar`：同组 44dp 图标按钮、同一个日期字号与左右偏移，
                    // 退出靠系统返回 / 「选择图集」回整理范围 / 最后一张的「完成」，和手机页一致，没有 ✕。
                    // r662（用户报障：「从牌堆打开大图，顶部露出牌堆背景与控件」）：顶栏改为以槽位
                    // 交给 NAS 页画**在其内部**，整屏交给 NAS 页 —— 查看器 overlay 在 NAS 页根层，
                    // 只有这样才能把顶栏与状态栏一起盖住（原来顶栏在外层 Column，overlay 只剩 weight 槽）。
                    val nasCurrentMillis = local.nasDeckItems.getOrNull(local.nasDeckIndex)?.timeMillis
                    // r665（用户拍板）：右上角图标按当前卡片来源切换 —— 手机照片去回收站（带手机徽标），
                    // NAS 条目去隔离区（带 NAS 徽标）。
                    val nasCurrentItem = local.nasDeckItems.getOrNull(
                        local.nasDeckIndex.coerceIn(0, local.nasDeckItems.lastIndex.coerceAtLeast(0))
                    )
                    val nasCurrentIsPhone = nasCurrentItem is com.liangqing.photos.deck.DeckItem.Local ||
                        (nasCurrentItem is com.liangqing.photos.deck.DeckItem.Nas &&
                            nasCurrentItem.media.source == com.liangqing.photos.deck.DeckSource.PHONE_ONLY)
                    // r663：NAS 侧判不了实况/截图/录屏/全景（需本地特征），选中这些档位时如实提示换档。
                    val nasScopeHint = if (
                        com.liangqing.photos.deck.NasDeckScope.unsupportedByNas(cleanupScope.filter)
                    ) {
                        context.getString(com.tabula.v3.R.string.deck_nas_unsupported_filter)
                    } else null
                    com.liangqing.photos.ui.NasDeckScreen(
                        // r822：NAS 牌堆条目（可能上百条）—— remember 住再传，别每次重组复制。
                        items = remember(local.nasDeckItems) { local.nasDeckItems.toImmutableList() },
                        index = local.nasDeckIndex,
                        vm = nasViewModel,
                        onIndexChange = { next ->
                            // r666（用户：「左滑过的内容下次还会重复出现」）：与手机牌堆同一口径 ——
                            // 前进（下滑保留/横滑）即记 seen，下次进牌堆不再出现；隔离区不记
                            // （它必须留到被放回或删除）。
                            val prev = local.nasDeckItems.getOrNull(local.nasDeckIndex)
                            if (next > local.nasDeckIndex && prev != null) {
                                // r725：保留记 seen——PHONE_ONLY 改走 DeckItem.Local 后
                                // 也要记账（原来只认 DeckItem.Nas，映射后会漏记）。
                                when (prev) {
                                    is com.liangqing.photos.deck.DeckItem.Nas ->
                                        if (prev.media.source != com.liangqing.photos.deck.DeckSource.QUARANTINE) {
                                            p.onKeep(prev.key)
                                        }
                                    is com.liangqing.photos.deck.DeckItem.Local -> p.onKeep(prev.image.key)
                                }
                            }
                            local.nasDeckIndex = next
                        },
                        onDismiss = {
                            local.isNasCleanupMode = false
                            local.nasDeckItems = emptyList()
                            local.nasDeckQueue = emptyList()
                            local.nasDeckIndex = 0
                            local.nasBatchReviewed = 0
                            local.nasBatchDone = false
                            local.nasViewerOpen = false
                            // 回到「整理范围」，让用户能看到刷新后的清单数量。
                            local.showAlbumCleanupSheet = true
                        },
                        topBar = {
                            TopBar(
                                currentIndex = local.nasDeckIndex.coerceIn(0, local.nasDeckItems.lastIndex.coerceAtLeast(0)),
                                totalCount = local.nasDeckItems.size,
                                // NAS 卡片没有 ImageFile：日期取自统一模型的 timeMillis，
                                // 与本机那张的 dateModified 走同一个格式化函数。
                                currentTimeMillis = nasCurrentMillis,
                                displayMode = p.topBarDisplayMode,
                                // r665：按当前卡片来源 —— 手机照片去回收站、NAS 条目去隔离区；图标带来源徽标。
                                onTrashClick = if (nasCurrentIsPhone) p.onNavigateToTrash else p.onNavigateToQuarantine,
                                trashBadge = if (nasCurrentIsPhone) {
                                    androidx.compose.material.icons.Icons.Outlined.Smartphone
                                } else {
                                    androidx.compose.material.icons.Icons.Outlined.CloudQueue
                                },
                                onSettingsClick = p.onNavigateToSettings,
                                // 「选择图集」= 回整理范围（换范围 / 退出 NAS 模式的入口，与手机流程同一个）。
                                onAlbumCleanupClick = {
                                    latestRefreshAlbumCleanupInfos()
                                    local.showAlbumCleanupSheet = true
                                },
                                onDuplicateCleanupClick = p.onNavigateToDuplicateList
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                        // r658：NAS 查看器开着时把底部「卡片/图库」切换器收起来（否则它盖住详情胶囊）。
                        onViewerVisibilityChange = { open -> local.nasViewerOpen = open },
                        // r659：牌堆里手机那张的上滑走本机同一条路（移进回收站 + 可撤销）。
                        // 同时把它从这张统一牌堆的会话列表里拿掉 —— 否则卡片会原地留着（列表是快照）。
                        onRemoveLocal = { image ->
                            removeFromViewer(image)
                            local.nasDeckItems = local.nasDeckItems.filterNot { it.key == image.key }
                            if (local.nasDeckIndex > local.nasDeckItems.lastIndex) {
                                local.nasDeckIndex = local.nasDeckItems.lastIndex.coerceAtLeast(0)
                            }
                            local.nasBatchReviewed += 1
                        },
                        // r724（用户：撤销条对齐）：手机独有上滑的撤销——手机牌堆同款延迟提交：
                        // 取消待提交的删除（不调 p.onRemove），卡片插回牌堆、计数回退。
                        onLocalUndo = {
                            if (local.isDeletePending) {
                                local.lastDeletedImage?.let { image ->
                                    val insertAt = local.nasDeckIndex.coerceIn(0, local.nasDeckItems.size)
                                    local.nasDeckItems = local.nasDeckItems.toMutableList().apply {
                                        add(insertAt, com.liangqing.photos.deck.DeckItem.Local(image))
                                    }
                                    local.nasDeckIndex = insertAt
                                    local.nasBatchReviewed = (local.nasBatchReviewed - 1).coerceAtLeast(0)
                                }
                                local.isDeletePending = false
                                local.lastDeletedImage = null
                                local.lastDeletedIndex = -1
                            }
                        },
                        // r663（用户报障「上滑了照片，照片还在」）：NAS 条目改为**乐观移除** ——
                        // 上滑立刻从牌堆移除并翻页；处置被拒/失败时由 `onRestoreNasItem` 插回原位。
                        onRemoveNasItem = { media ->
                            local.nasDeckItems = local.nasDeckItems.filterNot { it.key == media.key }
                            local.nasDeckIndex = local.nasDeckIndex
                                .coerceIn(0, local.nasDeckItems.lastIndex.coerceAtLeast(0))
                            local.nasBatchReviewed += 1
                        },
                        onRestoreNasItem = { media, restoreIndex ->
                            // r664：幂等 —— 只在列表里确实没有这一项时插回，避免并发/重复回滚把牌堆变多
                            // （用户报障「越整理越多」的次要来源）。
                            if (local.nasDeckItems.none { it.key == media.key }) {
                                val restored = local.nasDeckItems.toMutableList().apply {
                                    add(restoreIndex.coerceIn(0, size), com.liangqing.photos.deck.DeckItem.Nas(media))
                                }
                                local.nasDeckItems = restored
                                local.nasDeckIndex = restoreIndex.coerceIn(0, restored.lastIndex)
                                local.nasBatchReviewed = (local.nasBatchReviewed - 1).coerceAtLeast(0)
                            }
                        },
                        // r663：按手机牌堆同款「每批 N 张」切批 —— 批完进完成页，「继续」进下一批。
                        hasMoreBatches = local.nasDeckQueue.isNotEmpty(),
                        batchReviewed = local.nasBatchReviewed,
                        onContinueBatch = {
                            val batch = p.batchSize.coerceAtLeast(1)
                            local.nasDeckItems = local.nasDeckQueue.take(batch)
                            local.nasDeckQueue = local.nasDeckQueue.drop(batch)
                            local.nasDeckIndex = 0
                            local.nasBatchReviewed = 0
                            local.nasBatchDone = false
                            local.nasBatchTotal = local.nasDeckItems.size
                        },
                        // r778（用户报障「牌堆选的张数少时，完成页『再来一组』点不了」）：
                        // 这个回调以前**从来没传**，NasDeckScreen 里是默认 `{}` ⇒ 按钮可点但什么都不发生。
                        // 现在接到 `startNasCleanup`，并在没货时自动把整理范围放大到四类全选。
                        onRestartBatch = { startNasCleanup(true) },
                        batchTotal = local.nasBatchTotal,
                        // r651：卡片地点与手机牌堆共用同一个开关 —— 关掉两页一起不显示、也不发 Geocoder。
                        showCardLocation = p.displayArgs.showCardLocation,
                        // r718（用户拍板 A1）：徽章/卡片比例跟随「显示设置」，与手机牌堆同源。
                        showHdrBadges = p.displayArgs.showHdrBadges,
                        showMotionBadges = p.displayArgs.showMotionBadges,
                        isAdaptiveCardStyle = p.displayArgs.isAdaptiveCardStyle,
                        // r690（用户拍板）：NAS 牌堆震动跟随「滑动触感反馈」设置。
                        hapticsEnabled = p.displayArgs.enableSwipeHaptics,
                        // r690（用户拍板）：NAS 整理进度上报——与手机牌堆同一条 FluidCloud 链。
                        onBatchRemainingChange = { remaining ->
                            // DeckScreen 不感知 Activity 类型：Context 直接转型 MainActivity
                            //（com.tabula.v3 包内），与 MainActivity 里手机牌堆的接法同款。
                            (context as? com.tabula.v3.MainActivity)?.updateBatchRemaining(remaining)
                        },
                        scopeHint = nasScopeHint,
                        onOpenQuarantine = p.onNavigateToQuarantine,
                        batchDone = local.nasBatchDone,
                        onBatchCompletionChange = { local.nasBatchDone = it },
                        // r676：上滑成功后补记 seen（隔离区条目除外：它必须留到被放回或删除）。
                        onNasDispose = { item ->
                            if (item.media.source != com.liangqing.photos.deck.DeckSource.QUARANTINE) {
                                p.onKeep(item.key)
                            }
                        },
                        // r765 → r776（用户拍板「和手机牌堆的保持一致」）：手机独有在本牌堆里
                        // 就是本机张（r725 起的 DeckItem.Local），下滑归类从此走**整套**同源链：
                        // 标签条（本页渲染）+ 入队（outAlbumSelect）+ 摘项 + 可撤销回执 + 超时提交。
                        // r765 只接了入队，于是「下滑了没反应、卡片还在」，用户判定为"不行"。
                        classifyArgs = com.liangqing.photos.ui.NasDeckClassifyArgs(
                            albums = p.albumArgs.albums.filter { !it.isHidden },
                            tagsPerRow = p.displayArgs.tagsPerRow,
                            onClassify = { image, album ->
                                p.albumArgs.onAlbumSelect(image.id, image.uri.toString(), album.id)
                            },
                            onRemoveClassified = { image ->
                                // 与手机牌堆同款：卡片已飞出，从本批摘掉；索引越界退回最后一张。
                                local.nasDeckItems = local.nasDeckItems.filterNot { it.key == image.key }
                                if (local.nasDeckItems.isEmpty()) {
                                    // r776：归完最后一张要进**完成页**（与手机牌堆 `deckState = COMPLETED` 同义）。
                                    // 不置这一位就落到「当前整理范围/类型下没有要整理的 NAS 条目」空态 ——
                                    // 用户明明刚整理完 20 张，却被告知"没有要整理的"，观感是功能坏了。
                                    local.nasBatchDone = true
                                } else if (local.nasDeckIndex > local.nasDeckItems.lastIndex) {
                                    local.nasDeckIndex = local.nasDeckItems.lastIndex.coerceAtLeast(0)
                                }
                            },
                            onRestoreClassified = { image, at ->
                                // 幂等插回（与 onRestoreNasItem 同一条防重复规矩）。
                                if (local.nasDeckItems.none { it.key == image.key }) {
                                    val insertAt = at.coerceIn(0, local.nasDeckItems.size)
                                    local.nasDeckItems = local.nasDeckItems.toMutableList().apply {
                                        add(insertAt, com.liangqing.photos.deck.DeckItem.Local(image))
                                    }
                                    local.nasDeckIndex = insertAt
                                }
                            },
                            onUndoQueue = { p.albumArgs.onUndoAlbumAction() },
                            onCommitQueue = { p.albumArgs.onCommitArchive() },
                            onCreateAlbum = { image ->
                                // 与手机牌堆同一个新建对话框：轮盘拖到「新建」，建完直接归类。
                                local.pendingClassifyImage = image
                                local.showCreateAlbumDialog = true
                            }
                        )
                    )
                }
                else -> {
                    // 浏览模式
                    val currentImage = local.currentBatch.getOrNull(local.currentIndex)

                    
                    // 过滤掉隐藏的图集，用于下滑归类功能
                    DeckContent(
                        images = local.currentBatch,
                        backdropLayer = deckCardBackdrop,
                        currentIndex = local.currentIndex,
                        onUndoKeep = p.onUndoKeep,
                        topBarDisplayMode = p.topBarDisplayMode,
                        videosLoading = p.videosLoading,
                        // r848：查看器是浮层，牌堆不会离屏 —— 由它把卡片播放器停掉。
                        viewerOpen = local.viewerState != null,
                        displayArgs = p.displayArgs,
                        albums = p.albumArgs.albums.filter { !it.isHidden },
                        onIndexChange = { newIndex ->
                            // 统一批次完成判断：索引超出范围或批次为空
                            if (newIndex >= local.currentBatch.size || local.currentBatch.isEmpty()) {
                                // 图集清理模式：使用共用函数处理批次完成
                                if (p.isAlbumCleanupMode) {
                                    scope.launch { handleCleanupBatchCompletion() }
                                } else {
                                    // 普通模式：进入完成页面
                                    // 不额外触发振动，CardStack 滑动时已触发过
                                    local.deckState = DeckState.COMPLETED
                                }
                            } else {
                                if (newIndex > local.currentIndex) {
                                    local.currentBatch.getOrNull(local.currentIndex)?.key?.let(p.onKeep)
                                }
                                // 防止空列表时索引越界
                                local.currentIndex = if (local.currentBatch.isEmpty()) {
                                    0
                                } else {
                                    newIndex.coerceIn(0, local.currentBatch.lastIndex)
                                }
                            }
                        },
                        onRemove = { image -> removeFromViewer(image) },
                        onCardClick = { image, sourceRect ->
                            // 带上整批：查看器里要能左右翻页、上下处置。
                            local.viewerState = ViewerState(
                                image = image,
                                sourceRect = sourceRect,
                                batch = local.currentBatch,
                                index = local.currentBatch.indexOf(image).coerceAtLeast(0)
                            )
                        },
                        onTrashClick = p.onNavigateToTrash,
                        onSettingsClick = p.onNavigateToSettings,
                        onAlbumClick = { album ->
                            currentImage?.let { image ->
                                // 如果有待确认的删除操作，先提交它
                                if (local.isDeletePending) {
                                    local.lastDeletedImage?.let { pendingImage ->
                                        p.onRemove(pendingImage)
                                    }
                                    local.lastDeletedImage = null
                                    local.lastDeletedIndex = -1
                                    local.isDeletePending = false
                                }
                                
                                // 记录撤销信息
                                local.lastClassifiedImage = image
                                local.lastClassifiedIndex = local.currentIndex
                                local.lastClassifyWasSwipe = false
                                
                                p.albumArgs.onAlbumSelect(image.id, image.uri.toString(), album.id)
                                local.undoMessage = context.getString(com.tabula.v3.R.string.deck_added_to_album, album.name)
                                local.showUndoSnackbar = true
                                local.undoSequence++
                                // 自动进入下一张：先 ++，所以要标记的是刚归档的这张 image。
                                if (local.currentIndex < local.currentBatch.lastIndex) {
                                    local.currentIndex++
                                    p.onKeep(image.key)
                                }
                            }
                        },
                        onAddAlbumClick = { image ->
                            local.pendingClassifyImage = image  // 保存待归档的图片
                            local.showCreateAlbumDialog = true
                        },
                        onAlbumsClick = p.onNavigateToAlbums,
                        isAlbumMode = p.isAlbumMode,
                        onModeChange = p.onModeChange,
                        // 下滑归类专用回调：使用回调传入的 image 而不是 currentImage
                        // 因为 Genie 动画的 onComplete 是异步的，currentImage 可能已经变化
                        onSwipeClassifyToAlbum = { image, album ->
                            // 如果有待确认的删除操作，先提交它
                            if (local.isDeletePending) {
                                local.lastDeletedImage?.let { pendingImage ->
                                    p.onRemove(pendingImage)
                                }
                                local.lastDeletedImage = null
                                local.lastDeletedIndex = -1
                                local.isDeletePending = false
                            }
                            
                            // 记录撤销信息（在移除前记录索引位置）
                            val imageIndex = local.currentBatch.indexOf(image)
                            local.lastClassifiedImage = image
                            local.lastClassifiedIndex = imageIndex
                            local.lastClassifyWasSwipe = true
                            
                            p.albumArgs.onAlbumSelect(image.id, image.uri.toString(), album.id)
                            local.undoMessage = context.getString(com.tabula.v3.R.string.deck_added_to_album, album.name)
                            local.showUndoSnackbar = true
                            local.undoSequence++
                            
                            // 从当前批次中移除已归类的图片
                            // 因为 Genie 动画已经播放了图片"飞走"的效果，用户预期图片已被处理
                            val newBatch = local.currentBatch.toMutableList().apply { remove(image) }
                            local.currentBatch = newBatch
                            
                            if (newBatch.isEmpty()) {
                                // 如果没有剩余图片
                                if (p.displayArgs.enableSwipeHaptics) {
                                    HapticFeedback.doubleTap(context)
                                }
                                // 图集/月份清理模式：使用共用函数处理批次完成
                                if (p.isAlbumCleanupMode) {
                                    scope.launch { handleCleanupBatchCompletion() }
                                } else {
                                    // 普通模式：进入完成页面
                                    local.deckState = DeckState.COMPLETED
                                }
                            } else if (local.currentIndex >= newBatch.size) {
                                // 如果当前索引超出范围，调整到最后一张
                                local.currentIndex = newBatch.lastIndex
                            }
                            // 不需要增加 currentIndex，因为图片已被移除，原来的下一张会自动变成当前位置的图片
                        },
                        // 下滑归类模式状态回调
                        onClassifyModeChange = { mode ->
                            local.isClassifyMode = mode
                        },
                        // 图集清理模式参数（打包见 DeckCleanupArgs，r141）
                        cleanupArgs = DeckCleanupArgs(
                            isAlbumCleanupMode = p.isAlbumCleanupMode,
                            albumCleanupName = p.selectedCleanupAlbum?.name,
                            albumCleanupTotalGroups = local.albumCleanupTotalGroups,
                            albumCleanupRemainingGroups = local.albumCleanupRemainingGroups,
                            albumCleanupTotalImages = local.albumCleanupTotalImages,
                            albumCleanupRemainingImages = local.albumCleanupRemainingImages,
                            batchSize = p.batchSize,
                            albumCleanupDisplayMode = albumCleanupDisplayMode,
                            onAlbumCleanupDisplayModeToggle = {
                                // 切换显示模式并持久化保存
                                val newMode = when (albumCleanupDisplayMode) {
                                    AlbumCleanupDisplayMode.GROUPS -> AlbumCleanupDisplayMode.PHOTOS
                                    AlbumCleanupDisplayMode.PHOTOS -> AlbumCleanupDisplayMode.GROUPS
                                }
                                albumCleanupDisplayMode = newMode
                                appPreferences.albumCleanupDisplayMode = newMode
                            },
                            onDuplicateCleanupClick = p.onNavigateToDuplicateList,
                            onAlbumCleanupClick = if (p.albumCleanupEngine != null) {
                                {
                                    // 打开选择弹窗前先刷新数据，确保显示的剩余组数与当前界面一致
                                    latestRefreshAlbumCleanupInfos()
                                    local.showAlbumCleanupSheet = true
                                }
                            } else null
                        ),
                        // LIST_POPUP 模式：下滑触发图集选择弹层
                        onShowAlbumSelectionSheet = {
                            local.showAlbumSelectionSheet = true
                        }
                    )
                }
            }
        }

        // ========== 预渲染的图集界面 ==========
        // 性能优化：一旦进入过图集模式，保持 AlbumsGridContent 在组合树中
        // 后续切换时只需移动 graphicsLayer 位置，无需重新组合，消除切换卡顿
        if (hasEverEnteredAlbumMode || slideProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .recordBackdrop(deckAlbumBackdrop)
                    // 图集界面：从右侧滑向中间（slideProgress: 0→1 时，offsetX: 100%→0）
                    .graphicsLayer { 
                        translationX = size.width * (1f - slideProgress)
                        // 渐显效果，让出现更柔和
                        alpha = slideProgress
                    }
            ) {
                AlbumsGridContent(
                    albums = p.albumArgs.albums,
                    systemBuckets = p.albumArgs.systemBuckets,
                    allImages = albumPool,
                    onCreateAlbum = p.albumArgs.onCreateAlbum,
                    onAlbumClick = p.onNavigateToAlbumDetail,
                    onSystemBucketClick = p.albumArgs.onSystemBucketClick,
                    onReorderAlbums = p.albumArgs.onReorderAlbums,
                    onHideAlbum = p.albumOps.onHideAlbum,
                    onExcludeAlbum = p.albumOps.onExcludeAlbum,
                    isAlbumExcluded = p.albumOps.isAlbumExcluded,
                    onSyncClick = p.albumOps.onSyncClick,
                    onSettingsClick = p.onNavigateToSettings,
                    onSearchClick = p.navArgs.onNavigateToSearch,
                    // r577：收藏瓦片（手机图集最后面）
                    favoritesAlbum = p.navArgs.favoritesAlbum,
                    favoritesCover = p.navArgs.favoritesCover,
                    onFavoritesClick = p.navArgs.onFavoritesClick,
                    // r578：往年今天入口卡（图库顶）
                    memoriesCount = p.navArgs.memoriesCount,
                    onMemoriesClick = p.navArgs.onMemoriesClick,
                    showHiddenAlbums = p.showHiddenAlbums,
                    onToggleShowHidden = p.onToggleShowHidden,
                    onNavigateToOtherAlbums = p.navArgs.onNavigateToOtherAlbums,
                    pendingCleanupCount = p.pendingCleanupCount,
                    onCleanupSourceImages = p.navArgs.onCleanupSourceImages,
                    // 用直参（MainActivity:1176 传入的真值）。此前误用 p.navArgs.pinnedRefreshKey，
                    // 而调用方构造 p.navArgs 时从不填这个字段（恒 0）——「取出」后 p.pinnedRefreshKey++
                    // 踢不进去，AlbumsGridContent 的 remember 不重读，界面要重启 App 才刷新。
                    pinnedRefreshKey = p.pinnedRefreshKey,
                    // 同上：p.navArgs.onReloadAlbums 从不被调用方填充（恒空转），用直参
                    // （loadAllData 由 resumeReloadTick 触发的那份）。
                    onReloadAlbums = p.onReloadAlbums,
                    // 下拉刷新的 NAS 那一半：只发起、不等（r167 拆开）。扫描期间段头显示「扫描中…」。
                    onNasRefresh = { nasViewModel.scanAndPlan() },
                    nasRows = nasGalleryRows,
                    onNasRowClick = p.onNasGalleryRowClick,
                    nasUrlFor = nasViewModel::urlFor,
                    nasAuthHeader = nasViewModel::authHeader,
                    scrollToNasSignal = p.scrollToNasSignal,
                    phoneSectionTitle = context.getString(com.tabula.v3.R.string.deck_phone_albums),
                    nasSyncNote = nasSyncNoteText
                )
            }
        }

        // 底部模式切换器 (悬浮) - 在所有模式下都显示，但下滑归类时隐藏
        // 移到顶层，确保在图片模式和图集模式下都可见
        androidx.compose.animation.AnimatedVisibility(
            // 与「图集专清」等模式一致：切换器始终在。NAS 整理页的底部信息自己让出这一块
            // （见 NasDeckScreen 的 bottom = BOTTOM_TOGGLE_CLEARANCE），而不是把入口藏掉。
            // r676：NAS 牌堆完成页与手机一致 —— 底部「卡片/图库」胶囊同样收起。
            visible = !p.isLoading && p.allImages.isNotEmpty() && !local.isClassifyMode &&
                local.deckState != DeckState.COMPLETED && !local.nasViewerOpen &&
                !(local.isNasCleanupMode && local.nasBatchDone),
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .background(Color.Transparent)
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                ModeToggle(
                    isAlbumMode = p.isAlbumMode,
                    // r449：真 backdrop（卡片页 / 图集页各取自己那张录制图）
                    backdropLayer = if (p.isAlbumMode) deckAlbumBackdrop else deckCardBackdrop,
                    onModeChange = { album ->
                        // NAS 整理页优先占着内容区：这里不先退出，点「图库」就毫无反应
                        // （切换器状态变了，屏幕还是那张 NAS 卡片）。
                        if (local.isNasCleanupMode && album) {
                            local.isNasCleanupMode = false
                            local.nasDeckItems = emptyList()
                            local.nasDeckIndex = 0
                            local.nasViewerOpen = false
                        }
                        p.onModeChange(album)
                    }
                )
            }
        }

        // ========== 快捷操作按钮 ==========
        QuickActionButton(
            visible = p.quickActionArgs.quickActionEnabled &&
                !p.isLoading &&
                local.currentBatch.isNotEmpty() &&
                !local.isClassifyMode &&
                !p.isAlbumMode &&
                // r690（用户拍板）：NAS 整理模式不显示——翻张靠滑动，这对上一张/下一张
                // 圆钮在 NAS 牌堆是多余的（r676 排查的牌堆差异之一）。
                !local.isNasCleanupMode &&
                local.deckState == DeckState.BROWSING &&
                local.viewerState == null,
            hasPrevious = local.currentIndex > 0,
            hasNext = local.currentIndex < local.currentBatch.lastIndex,
            positionX = p.quickActionArgs.leftHandButtonX,  // 使用统一的位置设置
            positionY = p.quickActionArgs.leftHandButtonY,
            safeArea = safeArea,
            onPrevious = {
                if (local.currentIndex > 0) {
                    local.currentIndex--
                }
            },
            onNext = {
                if (local.currentIndex < local.currentBatch.lastIndex) {
                    local.currentBatch.getOrNull(local.currentIndex)?.key?.let(p.onKeep)
                    local.currentIndex++
                }
            },
            onPositionChanged = { x, y ->
                p.quickActionArgs.onQuickActionPositionChanged(true, x, y)
            }
        )

        // 查看器覆盖层

        local.viewerState?.let { state ->
            // r733（用户拍板「手机牌堆也用共用查看器」）：ViewerOverlay 退役，换
            // SwipeableViewerOverlay（与图库/NAS 查看器同一组件）——手势/缩放/页码条全同款。
            // 牌堆延迟提交删除链保持：onDeleteImage = 上滑删除 → removeFromViewer。
            SwipeableViewerOverlay(
                viewerState = SwipeableViewerState(
                    items = state.batch.map { it.asViewerItem() },
                    initialIndex = state.index,
                    sourceRect = state.sourceRect
                ),
                onDismiss = { local.viewerState = null },
                showHdr = p.displayArgs.showHdrBadges,
                showMotionPhoto = p.displayArgs.showMotionBadges,
                playMotionSound = p.displayArgs.playMotionSound,
                motionSoundVolume = p.displayArgs.motionSoundVolume,
                onPageChange = { newIndex ->
                    if (newIndex in local.currentBatch.indices) {
                        if (newIndex > local.currentIndex) local.currentBatch.getOrNull(local.currentIndex)?.key?.let(p.onKeep)
                        local.currentIndex = newIndex
                    }
                },
                // 上滑删除：走牌堆同一套逻辑（含撤销 Snackbar 与批次完成判断）。
                // r734（用户报「照片不会消失、最后一张删完不进完成页」）：旧组件上滑删除=
                // 删除+立即退出查看器；r733 换组件后丢了退出——viewerState.batch 是静态
                // 快照，留在查看器里被删的照片永远不消失、批空后的完成页也被查看器盖住。
                // 删除后立即退出回牌堆（ViewerOverlay 语义对齐）。
                onDelete = { item ->
                    item.imageOrNull?.let { image ->
                        removeFromViewer(image)
                        local.viewerState = null
                    }
                },
                // 下滑 = **归类到图集**（r746 用户实锤）：卡片下滑本来就是归类，
                // 大图这边之前被做成「保留（markSeen）」，提示条却还写着「松手选择图集归类」
                // —— 动作和提示对不上。现在复用卡片 LIST_POPUP 那条链路：同一个
                // AlbumSelectionSheet、同一段归类+撤销回执+批次摘项，不另写一套。
                // 先关大图再弹层：批次摘项后 viewerState 是静态快照，留着会继续显示已归类的照片。
                onClassify = { item ->
                    item.imageOrNull?.let { image ->
                        val index = local.currentBatch.indexOfFirst { it.key == image.key }
                        if (index >= 0) local.currentIndex = index
                        local.viewerState = null
                        local.showAlbumSelectionSheet = true
                    }
                },
                onShare = { item ->
                    item.imageOrNull?.let { image ->
                        shareViewer(listOf(com.tabula.v3.ui.components.ShareIntents.targetOf(image)))
                    }
                },
                isFavorite = { item -> item.imageOrNull?.id?.toString() in favoriteIds },
                onToggleFavorite = { item ->
                    item.imageOrNull?.let { image ->
                        val id = image.id.toString()
                        val next = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
                        appPreferences.favoriteImageIds = next
                        favoriteIds = next
                    }
                }
            )
        }

        // 撤销 Snackbar（支持归档撤销和删除撤销）
        UndoSnackbarBottom(
            visible = local.showUndoSnackbar,
            message = local.undoMessage,
            undoToken = local.undoSequence,
            onUndo = {
                if (local.isDeletePending) {
                    // ========== 删除撤销 ==========
                    local.lastDeletedImage?.let { image ->
                        // 检查图片是否已在批次中（防止重复插入）
                        val isDuplicate = local.currentBatch.any { it.key == image.key }
                        
                        if (!isDuplicate) {
                            // 将图片重新插入 batch
                            val newBatch = local.currentBatch.toMutableList()
                            // 使用安全的插入索引：如果原索引仍有效则使用，否则插入到当前位置
                            val insertIndex = if (local.lastDeletedIndex >= 0 && local.lastDeletedIndex <= newBatch.size) {
                                local.lastDeletedIndex
                            } else {
                                // 原索引无效，插入到当前位置或末尾
                                local.currentIndex.coerceIn(0, newBatch.size)
                            }
                            newBatch.add(insertIndex, image)
                            local.currentBatch = newBatch
                            local.currentIndex = insertIndex
                            // 减少删除计数（因为撤销了）
                            local.markedCount = (local.markedCount - 1).coerceAtLeast(0)
                            // 如果之前进入了完成状态，恢复浏览状态
                            if (local.deckState == DeckState.COMPLETED) {
                                local.deckState = DeckState.BROWSING
                            }
                        }
                    }
                    
                    // 清理删除撤销状态
                    local.lastDeletedImage = null
                    local.lastDeletedIndex = -1
                    local.isDeletePending = false
                } else {
                    // ========== 归档撤销 ==========
                    // 执行数据层撤销（取消待执行的归档操作）
                    p.albumArgs.onUndoAlbumAction()
                    
                    // 恢复 UI 状态
                    local.lastClassifiedImage?.let { image ->
                        // 检查图片是否已在批次中（防止重复插入）
                        val isDuplicate = local.currentBatch.any { it.key == image.key }
                        
                        if (local.lastClassifyWasSwipe && !isDuplicate) {
                            // 下滑归类：将图片重新插入 batch
                            val newBatch = local.currentBatch.toMutableList()
                            // 使用安全的插入索引：如果原索引仍有效则使用，否则插入到当前位置
                            val insertIndex = if (local.lastClassifiedIndex >= 0 && local.lastClassifiedIndex <= newBatch.size) {
                                local.lastClassifiedIndex
                            } else {
                                // 原索引无效，插入到当前位置或末尾
                                local.currentIndex.coerceIn(0, newBatch.size)
                            }
                            newBatch.add(insertIndex, image)
                            local.currentBatch = newBatch
                            local.currentIndex = insertIndex
                            // 如果之前进入了完成状态，恢复浏览状态
                            if (local.deckState == DeckState.COMPLETED) {
                                local.deckState = DeckState.BROWSING
                            }
                        } else if (!local.lastClassifyWasSwipe) {
                            // 点击 Chip 归类：回退索引
                            if (local.currentIndex > 0 && local.currentIndex > local.lastClassifiedIndex) {
                                local.currentIndex = local.lastClassifiedIndex
                            }
                        }
                    }
                    
                    // 清理归档撤销状态
                    local.lastClassifiedImage = null
                    local.lastClassifiedIndex = -1
                }
                local.showUndoSnackbar = false
            },
            onDismiss = { 
                if (local.isDeletePending) {
                    // ========== 确认删除 ==========
                    // Snackbar 超时消失 = 用户确认删除
                    // 执行真正的删除操作
                    local.lastDeletedImage?.let { image ->
                        p.onRemove(image)
                    }
                    
                    // 清理删除撤销状态
                    local.lastDeletedImage = null
                    local.lastDeletedIndex = -1
                    local.isDeletePending = false
                } else {
                    // ========== 确认归档 ==========
                    // Snackbar 超时消失 = 用户确认归档
                    // 执行真正的复制操作
                    p.albumArgs.onCommitArchive()
                    
                    // 清理归档撤销状态
                    local.lastClassifiedImage = null
                    local.lastClassifiedIndex = -1
                }
                local.showUndoSnackbar = false
            },
            // r742：落点统一由 UndoSnackbarAnchor 定义（74dp，r511 真机定稿的判据
            // ——量「条体可见外框」而非撤销按钮、要完整盖住「X 张待整理」不露半截——
            // 已移到 UndoSnackbar.kt 的 KDoc，六处挂载点共用同一个数）。
        )
    }

    // LIST_POPUP 模式：图集选择弹层（过滤掉隐藏的图集）
    if (local.showAlbumSelectionSheet) {
        val currentImage = local.currentBatch.getOrNull(local.currentIndex)
        // U6：当前照片已属图集（目录名 ↔ 图集路径末段），列表行上打勾防重复归类
        val sheetAlreadyInAlbumIds = remember(currentImage?.bucketDisplayName, p.albumArgs.albums) {
            val bucket = currentImage?.bucketDisplayName
            if (bucket.isNullOrEmpty()) {
                emptySet()
            } else {
                p.albumArgs.albums.filter { it.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') == bucket }
                    .map { it.id }
                    .toSet()
            }
        }
        AlbumSelectionSheet(
            albums = p.albumArgs.albums.filter { !it.isHidden }.toImmutableList(),
            alreadyInAlbumIds = sheetAlreadyInAlbumIds.toImmutableSet(),
            allImages = albumPool.toImmutableList(),
            onAlbumSelected = { album ->
                local.showAlbumSelectionSheet = false
                currentImage?.let { image ->
                    // 如果有待确认的删除操作，先提交它
                    if (local.isDeletePending) {
                        local.lastDeletedImage?.let { pendingImage ->
                            p.onRemove(pendingImage)
                        }
                        local.lastDeletedImage = null
                        local.lastDeletedIndex = -1
                        local.isDeletePending = false
                    }
                    
                    // 记录撤销信息
                    local.lastClassifiedImage = image
                    local.lastClassifiedIndex = local.currentIndex
                    local.lastClassifyWasSwipe = true
                    
                    p.albumArgs.onAlbumSelect(image.id, image.uri.toString(), album.id)
                    local.undoMessage = context.getString(com.tabula.v3.R.string.deck_added_to_album, album.name)
                    local.showUndoSnackbar = true
                    local.undoSequence++
                    
                    // 从当前批次中移除已归类的图片
                    val newBatch = local.currentBatch.toMutableList().apply { remove(image) }
                    local.currentBatch = newBatch
                    
                    if (newBatch.isEmpty()) {
                        if (p.displayArgs.enableSwipeHaptics) {
                            HapticFeedback.doubleTap(context)
                        }
                        local.deckState = DeckState.COMPLETED
                    } else if (local.currentIndex >= newBatch.size) {
                        local.currentIndex = newBatch.lastIndex
                    }
                }
            },
            onCreateNewAlbum = {
                local.showAlbumSelectionSheet = false
                local.pendingClassifyImage = currentImage
                local.showCreateAlbumDialog = true
            },
            onDismiss = {
                local.showAlbumSelectionSheet = false
            }
        )
    }

    // 新建相册对话框
    if (local.showCreateAlbumDialog) {
        // r799：`AlbumEditDialog` 的 existingAlbumNames 改吃 ImmutableList，这里只做类型转换。
        // 本文件改动必须装机实测（r449 VerifyError），设备本轮锁屏 ⇒ 暂不加 `remember(albums)`
        // （纯分配优化，不影响布局），留到有设备那一轮连同其它调用点一起补。
        val existingAlbumNames = p.albumArgs.albums.map { it.name }.toImmutableList()
        AlbumEditDialog(
            isEdit = false,
            existingAlbumNames = existingAlbumNames,
            onConfirm = { name, color, emoji ->
                val pending = local.pendingClassifyImage
                if (pending != null) {
                    // 如果有待确认的删除操作，先提交它
                    if (local.isDeletePending) {
                        local.lastDeletedImage?.let { pendingImage ->
                            p.onRemove(pendingImage)
                        }
                        local.lastDeletedImage = null
                        local.lastDeletedIndex = -1
                        local.isDeletePending = false
                    }
                    
                    // 有待归档的图片，创建图集后自动归档
                    p.albumArgs.onCreateAlbumAndClassify(name, color, emoji, pending)
                    local.pendingClassifyImage = null
                    
                    // 显示成功提示
                    local.undoMessage = context.getString(com.tabula.v3.R.string.deck_added_to_album, name)
                    local.showUndoSnackbar = true
                    local.undoSequence++
                    
                    // 移除当前图片并切换到下一张
                    val imageIndex = local.currentBatch.indexOf(pending)
                    local.lastClassifiedImage = pending
                    local.lastClassifiedIndex = imageIndex
                    local.lastClassifyWasSwipe = true
                    
                    if (imageIndex >= 0) {
                        local.currentBatch = local.currentBatch.toMutableList().also { it.removeAt(imageIndex) }
                        if (local.currentIndex >= local.currentBatch.size && local.currentIndex > 0) {
                            local.currentIndex = local.currentBatch.size - 1
                        }
                    }
                } else {
                    // 普通新建图集
                    p.albumArgs.onCreateAlbum(name, color, emoji)
                }
                local.showCreateAlbumDialog = false
            },
            onDismiss = { 
                local.showCreateAlbumDialog = false
                local.pendingClassifyImage = null  // 取消时清除待归档图片
            }
        )
    }
    
    // 图集清理选择弹窗
    // 抽取图集清理启动逻辑为共用函数
    fun startAlbumCleanup(album: Album, forceReset: Boolean = false, imagesOverride: List<ImageFile>? = null) {
        val engine = p.albumCleanupEngine ?: return  // 确保 engine 非空

        // r703（用户报障「选图集/时间整理，出来的还是 NAS 相册内容」）：NAS 牌堆顶栏的
        // 「选择图集」打开整理范围页时并不退出 NAS 模式；从这里开始手机整理后，
        // AnimatedContent 第一判 isNasCleanupMode 优先级最高，屏幕仍显示 NAS 牌堆 ——
        // 手机批次写进了状态却永远上不了屏。开始手机整理前必须先退 NAS 模式。
        if (local.isNasCleanupMode) {
            local.isNasCleanupMode = false
            local.nasDeckItems = emptyList()
            local.nasDeckQueue = emptyList()
            local.nasBatchDone = false
            local.nasViewerOpen = false
        }

        // 取消之前的分析任务（避免快速切换时状态混乱）
        local.currentAnalysisJob?.cancel()

        // r520：targetAlbumId 从未读取（校验直接用 album.id），删除。
        local.currentAnalysisJob = scope.launch {
            local.analyzingAlbumId = album.id
            local.analysisProgress = 0f
            
            // 如果是重新整理，先重置状态
            if (forceReset) {
                engine.resetAlbumState(album.id)
            }
            
            // 获取图集内的图片
            val albumImages = imagesOverride ?: resolveAlbumCleanupImages(album, cleanupPool)
            
            if (albumImages.isEmpty()) {
                local.analyzingAlbumId = null
                Toast.makeText(context, context.getString(com.tabula.v3.R.string.deck_album_empty), Toast.LENGTH_SHORT).show()
                return@launch
            }
            
            // 分析图集
            engine.analyzeAlbum(album, albumImages).collect { progress ->
                local.analysisProgress = progress
            }
            
            local.analyzingAlbumId = null
            
            // 如果是强制重置，跳过断点恢复
            val checkpointResult = if (forceReset) {
                null
            } else {
                engine.getCheckpointBatch(album.id, albumImages)
            }
            
            if (checkpointResult != null) {
                // 有断点，从断点恢复
                val (batch, savedIndex) = checkpointResult
                latestAlbumCleanupModeChange(true)
                local.currentCleanupBatch = batch
                local.currentBatch = batch.images
                local.currentIndex = savedIndex
                local.lastSavedIndex = savedIndex
                local.markedCount = 0; local.markedBytes = 0L
                local.deckState = DeckState.BROWSING
                
                local.albumCleanupTotalGroups = engine.getTotalGroups(album.id)
                local.albumCleanupRemainingGroups = engine.getRemainingGroups(album.id)
                local.albumCleanupTotalImages = engine.getTotalImages(album.id)
                local.albumCleanupRemainingImages = engine.getRemainingImages(album.id)
                
                android.util.Log.d("DeckScreen", "Restored from checkpoint: index=$savedIndex")
            } else {
                // 没有断点，正常获取第一批。r711（用户报障「第一组只有 12 张，第二组才是
                // 设定数量」）：第一批原来不分推荐模式一律走引擎 getNextBatch 的相似组
                // 接续——「>10 张的组单独成批」（SMALL_GROUP_THRESHOLD），图集里第一个
                // 相似组 12 张时第一批就是 12 张，与「每组显示数量」无关；而第二组起
                // startNextCleanupBatch 非 SIMILAR 分支是恰好 batchSize 张。两侧口径统一：
                // 非 SIMILAR 用 orderForCleanupMode（恰好每组数量），SIMILAR 保留组接续。
                val recommendModeNow = (p.featureArgs.recommendMode ?: RecommendMode.RANDOM_WALK)
                val batch = if (recommendModeNow != RecommendMode.SIMILAR) {
                    val ordered = orderForCleanupMode(albumImages, recommendModeNow, p.batchSize)
                    if (ordered.isEmpty()) null else AlbumCleanupBatch(
                        images = ordered,
                        groupIds = listOf("mode_${recommendModeNow.name}_${album.id}"),
                        groupBoundaries = listOf(ordered.size)
                    )
                } else {
                    engine.getNextBatch(album.id, albumImages)
                }
                if (batch != null) {
                    latestAlbumCleanupModeChange(true)
                    local.currentCleanupBatch = batch
                    local.currentBatch = batch.images
                    local.currentIndex = 0
                    local.lastSavedIndex = -1
                    local.markedCount = 0; local.markedBytes = 0L
                    local.deckState = DeckState.BROWSING
                    
                    local.albumCleanupTotalGroups = engine.getTotalGroups(album.id)
                    local.albumCleanupRemainingGroups = engine.getRemainingGroups(album.id)
                    local.albumCleanupTotalImages = engine.getTotalImages(album.id)
                    local.albumCleanupRemainingImages = engine.getRemainingImages(album.id)
                } else {
                    // 没有照片需要整理
                    local.albumCleanupTotalGroups = 0
                    local.albumCleanupRemainingGroups = 0
                    local.albumCleanupTotalImages = 0
                    local.albumCleanupRemainingImages = 0
                    
                    latestAlbumCleanupModeChange(true)
                    latestSelectedCleanupAlbumChange(album)
                    local.currentCleanupBatch = null
                    local.currentBatch = emptyList()
                    local.deckState = DeckState.COMPLETED
                }
            }
            
            // 刷新图集清理信息
            latestRefreshAlbumCleanupInfos()
            local.showAlbumCleanupSheet = false
        }
    }
    
    /**
     * 多个图集合成一批整理。
     *
     * 引擎按图集 id 记账，所以这里造一个虚拟图集：id 由选中的 id 排序拼成，
     * 同一组选择永远得到同一个 id，断点能对上；图片取各图集在当前范围下的并集。
     * 做法与月份专清一致（月份也是虚拟图集）。
     */
    fun startMultiAlbumCleanup(picked: List<Album>) {
        if (picked.isEmpty()) return
        if (picked.size == 1) {
            latestSelectedCleanupAlbumChange(picked.first())
            startAlbumCleanup(picked.first(), forceReset = false)
            return
        }
        val images = picked.flatMap { resolveAlbumCleanupImages(it, cleanupPool) }.distinctBy { it.key }
        if (images.isEmpty()) {
            Toast.makeText(context, context.getString(com.tabula.v3.R.string.deck_selected_albums_empty), Toast.LENGTH_SHORT).show()
            return
        }
        val merged = Album(
            id = "multi:" + picked.map { it.id }.sorted().joinToString(","),
            name = context.getString(com.tabula.v3.R.string.deck_multi_albums_selected, picked.size),
            imageCount = images.size
        )
        latestSelectedCleanupAlbumChange(merged)
        startAlbumCleanup(merged, forceReset = false, imagesOverride = images)
    }

    
    // 进「整理范围」时重读一次相册列表：在系统相册里新建/删除了相册之后，
    // 以前必须重启 App 才能看到（loadAllData 只在启动和权限变化时跑）。
    LaunchedEffect(local.showAlbumCleanupSheet) {
        // 直参（见 AlbumsGridContent 调用处的注释）：p.navArgs.onReloadAlbums 从不被调用方填充。
        if (local.showAlbumCleanupSheet) latestReloadAlbums()
    }

    if (p.albumCleanupEngine != null) {
        // 「整理范围」是一整页，进出走和其它设置页一样的从右往左动画，而不是自下而上的弹层。
        AnimatedVisibility(
            visible = local.showAlbumCleanupSheet,
            enter = slideInHorizontally(
                animationSpec = tween(280, easing = FastOutSlowInEasing),
                initialOffsetX = { it }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                targetOffsetX = { it }
            )
        ) {
        AlbumCleanupScopePage(
            // r809：入口吃不可变集合；图集级数量（几十）直接转，不必 remember。
            albums = p.albumArgs.albums.toImmutableList(),
            albumCleanupInfos = p.navArgs.albumCleanupInfos.toImmutableList(),
            // r705（用户报障：设置改 30 张一组后图集行组数不联动）：r703 给图集行加了
            // batchSize 参数但漏了这个调用点——Page 一直吃默认 15。补上动态值。
            batchSize = p.batchSize,
            selectedAlbumIds = local.selectedCleanupAlbumIds.toImmutableSet(),
            analyzingAlbumId = local.analyzingAlbumId,
            analysisProgress = local.analysisProgress,
            featureLookup = p.featureArgs.mediaFeatures,
            featureScan = p.featureArgs.featureScan,
            onScanFeatures = p.featureArgs.onScanFeatures,
            // NAS 段那颗按钮该扫 NAS（只读扫描 + 对账出计划，不执行任何东西）。
            // 以前这里挂的是本机深扫，点下去动的是手机 MediaStore，语义错配。
            onScanNas = { nasViewModel.scanAndPlan() },
            nasScanning = nasViewModel.state is com.liangqing.photos.app.SyncUiState.Scanning,
            videosBlockedByPermission = p.featureArgs.videosBlockedByPermission,
            onToggleAlbum = { album ->
                local.selectedCleanupAlbumIds = if (album.id in local.selectedCleanupAlbumIds) {
                    local.selectedCleanupAlbumIds - album.id
                } else {
                    local.selectedCleanupAlbumIds + album.id
                }
                // r707（用户拍板三向联动）：勾图集 = 顶掉 NAS 勾选（双向互斥的另一向）。
                if (local.selectedCleanupAlbumIds.isNotEmpty()) {
                    local.selectedNasKinds = emptySet()
                }
            },
            onSwitchToGlobal = {
                // 保存断点（如果当前正在清理图集或月份）
                if (p.isAlbumCleanupMode && local.currentCleanupBatch != null) {
                    p.albumCleanupEngine.saveCheckpoint(local.currentCleanupBatch!!.groupIds, local.currentIndex)
                }
                
                // r712（用户报障「全局还是出 NAS 相册」）：全局段的入口漏了退 NAS——
                // r703 只补了 startNewBatch/startAlbumCleanup 两处，这条「点全局直接开始」
                // 的链路不经过它们：NAS 段勾选残留时 isNasCleanupMode 仍为 true，
                // AnimatedContent 第一判 "nas" ⇒ 屏幕还是 NAS 牌堆。补齐同款退出+清勾选。
                if (local.isNasCleanupMode) {
                    local.isNasCleanupMode = false
                    local.nasDeckItems = emptyList()
                    local.nasDeckQueue = emptyList()
                    local.nasBatchDone = false
                    local.nasViewerOpen = false
                }
                local.selectedNasKinds = emptySet()
                
                // 切换回全局整理模式
                latestAlbumCleanupModeChange(false)
                latestSelectedCleanupAlbumChange(null)
                local.selectedCleanupAlbumIds = emptySet()
                local.currentCleanupBatch = null
                local.lastSavedIndex = -1
                p.albumCleanupEngine.exitCleanupMode()
                local.showAlbumCleanupSheet = false
                // 清空当前批次并重置索引，触发 LaunchedEffect 重新加载全局批次
                local.currentBatch = emptyList()
                local.currentIndex = 0
                local.markedCount = 0; local.markedBytes = 0L
                local.deckState = DeckState.BROWSING  // 重置为浏览状态，避免显示"完成"页面
                local.needsInitialBatch = true
            },
            onDismiss = {
                local.showAlbumCleanupSheet = false
            },
            nasBacklogCounts = nasBacklogCounts,
            // r659：统一牌堆里手机那批也会进去，按钮张数要把它们算上。
            nasPhoneExtraCount = local.currentBatch.size,
            nasUrlFor = nasViewModel::urlFor,
            nasAuthHeader = nasViewModel::authHeader,
            selectedNasKinds = local.selectedNasKinds.toImmutableSet(),
            onToggleNasKind = { kind ->
                // r666（用户：「多选一起整理有风险」）：NAS 清单改**单选** —— 一次只整理一类，
                    // 再点同一条 = 取消选择。四类处置语义不同，混在一起容易动错。
                    local.selectedNasKinds = if (kind in local.selectedNasKinds) emptySet() else setOf(kind)
                    // r709（用户拍板：图集、时间只对手机相册生效）——勾 NAS 清单 =
                    // 图集勾选与时间/类型值一起失效：NAS 是独立域，「开始整理」语义只剩
                    // 「该类 NAS 清单」。⚠️ r707 同款补丁当时实际未落盘（考古确认），
                    // 用户实测「都能选上」即此断链；本轮重落并验。
                    if (local.selectedNasKinds.isNotEmpty()) {
                        local.selectedCleanupAlbumIds = emptySet()
                        cleanupScope = CleanupScope()
                    }
                },
            onStartNasCleanup = {
                // r700：逻辑体抽到 startNasCleanup（本页入口与 NAS 完成页「再来一组」共用）。
                // r778：这里传 false —— 用户在整理范围里明确选了什么，就别替他放大。
                startNasCleanup(false)
            },
            onStartCleanup = {
                val picked = p.albumArgs.albums.filter { it.id in local.selectedCleanupAlbumIds }
                when {
                    picked.isEmpty() -> Unit
                    picked.size == 1 -> {
                        latestSelectedCleanupAlbumChange(picked.first())
                        startAlbumCleanup(picked.first(), forceReset = false)
                    }
                    else -> startMultiAlbumCleanup(picked)
                }
            },
            onResetAndStartCleanup = { album ->
                // 重置并重新开始清理（用于已完成的图集）
                latestSelectedCleanupAlbumChange(album)
                startAlbumCleanup(album, forceReset = true)
            },
            // 月份专清（r222 第 2 轮：三级下钻，选择落 scope.periods；开始=整个范围的虚拟图集，
            // 与多月合批同路，引擎按 album id 记账。cleanupPool 已按 scope 筛过，与按钮张数同源）
            // r809：整库级列表（上千条），必须 remember 住；DeckScreen 每张牌都会重组。
            allImages = remember(p.allImagesForCleanup) { p.allImagesForCleanup.toImmutableList() },
            onStartPeriodsCleanup = {
                when {
                    cleanupScope.periods.isEmpty() -> Unit
                    cleanupPool.isEmpty() ->
                        Toast.makeText(context, context.getString(com.tabula.v3.R.string.deck_scope_no_screenable), Toast.LENGTH_SHORT).show()
                    else -> {
                        val labels = cleanupScope.periods.joinToString("、") { it.label() }
                        val merged = Album(
                            id = "range:periods:" + cleanupScope.periods
                                .joinToString(";") { "${it.year}|${it.month}|${it.dayLo}|${it.dayHi}" },
                            name = if (cleanupScope.periods.size == 1) context.getString(com.tabula.v3.R.string.deck_scope_label, labels)
                            else context.getString(com.tabula.v3.R.string.deck_scope_label_multi, labels, cleanupScope.periods.size),
                            imageCount = cleanupPool.size
                        )
                        // r703（真机实证：时间整理开始后顶栏还挂着上一个图集的名称与组数）：
                        // 多图集路径（startCleanupForPicked）会同步 selectedCleanupAlbum，
                        // 这里漏了 —— 顶栏名称取 selectedCleanupAlbum、组数取引擎的 merged，
                        // 两个目标各显示一半。补齐同款同步。
                        latestSelectedCleanupAlbumChange(merged)
                        startAlbumCleanup(merged, forceReset = false, imagesOverride = cleanupPool)
                    }
                }
            },
            // 面板拿未筛的原始列表自己算显示用的张数；实际进牌堆的池子在 cleanupPool 那一处筛。
            // 两边共用 CleanupScopeFilter，所以"面板说多少"与"进去多少张"必然一致。
            scope = cleanupScope,
            onScopeChange = { cleanupScope = it },
            // r707（用户拍板三向联动）：图集/时间段的交互顶掉 NAS 勾选（NAS 段自己的时间行
            // 不在此列——Page 侧按当前段 gate，见 AlbumCleanupScopePage 调用点）。
            onClearNasKinds = { local.selectedNasKinds = emptySet() },
        )
        }
    }
}

/**
 * Deck 内容布局
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun DeckContent(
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
    val hasNext = currentIndex < images.lastIndex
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

// 「加载状态 / 空状态」两个独立小屏已抽到 DeckScreenStates.kt（r130，行为不变）。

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
