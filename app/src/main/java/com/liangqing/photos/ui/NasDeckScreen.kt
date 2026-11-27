package com.liangqing.photos.ui

import androidx.activity.compose.BackHandler
import androidx.core.net.toUri
import com.tabula.v3.ui.components.asViewerItem
import com.tabula.v3.ui.components.imageOrNull
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.deck.DeckItem
import com.liangqing.photos.deck.DeckMedia
import com.liangqing.photos.deck.DeckMetaText
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.UndoSnackbarBottom
import com.tabula.v3.ui.components.SwipeableCardStack
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerSwipeHints
import com.tabula.v3.ui.components.rememberGenieAnimationController
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqColor

/**
 * 悬浮「卡片/图库」切换器占掉的高度。
 *
 * 本机卡片页的"N 张待整理"与切换器是上下两段、互不相压（实测：计数在上，切换器在下）。
 * NAS 整理页原来没有让位，于是"剩余 N 张待整理"正好被切换器盖住 —— 两张截图叠在一起。
 * 数值 = 切换器外层 24dp 底部内边距 + 切换器本体约 44dp + 与计数之间的 24dp 间隔。
 */
private val BOTTOM_TOGGLE_CLEARANCE = 92.dp

/**
 * r776：NAS 牌堆的「下滑归类」整套接线（见 [NasDeckScreen] 的 `classifyArgs`）。
 *
 * 为什么不拆成 8 个独立参数：本页函数已经很长，再往里塞参数会顶到 dex 寄存器红线
 * （见 `.workbuddy/memory/MEMORY.md` 的 r649 口径：自研最高 167 / 红线 255）。
 * 收成一个 `@Immutable` 状态对象，与 `DeckAlbumArgs` / `DeckDisplayArgs` 同一手法。
 */
@androidx.compose.runtime.Immutable
data class NasDeckClassifyArgs(
    /** 归类时可选的图集（与手机牌堆同一份，隐藏图集已在外层滤掉）。 */
    val albums: List<com.tabula.v3.data.model.Album> = emptyList(),
    /** 标签条每行几个（与手机牌堆同一个设置）。 */
    val tagsPerRow: Int = 4,
    /** 归类入队（= 手机牌堆 `albumArgs.onAlbumSelect`，延迟提交，撤销只是取消排队）。 */
    val onClassify: ((com.tabula.v3.data.model.ImageFile, com.tabula.v3.data.model.Album) -> Unit)? = null,
    /** 归类成功后把这张从本批摘掉（与手机牌堆 `currentBatch.remove(image)` 同义）。 */
    val onRemoveClassified: ((com.tabula.v3.data.model.ImageFile) -> Unit)? = null,
    /** 撤销归类：把这张按原位置插回本批。 */
    val onRestoreClassified: ((com.tabula.v3.data.model.ImageFile, Int) -> Unit)? = null,
    /** 撤销 = 取消待提交的归档（`albumArgs.onUndoAlbumAction`）。 */
    val onUndoQueue: (() -> Unit)? = null,
    /** 回执超时 = 确认归档、真的复制（`albumArgs.onCommitArchive`）。 */
    val onCommitQueue: (() -> Unit)? = null,
    /** 「新建图集」：交给外层与手机牌堆同一个新建对话框。 */
    val onCreateAlbum: ((com.tabula.v3.data.model.ImageFile) -> Unit)? = null,
)

/**
 * NAS 清单的牌堆整理页。
 *
 * r657（用户：「NAS 牌堆要做到和手机照片牌堆共用一套，合并成一套数据模型，体验、UI、交互完全一致」）：
 * **卡片区不再自己画**。以前这里是三层占位 Box + 自写 `detectDragGestures`（跟手位移、回弹、
 * 阈值、旋转各写一份），和本机 `SwipeableCardStack` 是两套实现，改一边另一边不会跟着变。
 *
 * 现在直接把 NAS 条目包成 `DeckItem.Nas` 交给同一个 `SwipeableCardStack`：
 * - 左右洗牌 / 上滑处置 / 下滑保留 / 点击看大图 / 三层叠放几何 / 回弹弹簧 / 阈值与振动 —— 共用一份；
 * - 卡片外观由 `DeckCardView` 按来源分派（本机 `ImageCard` / NAS `NasDeckCard`），圆角、阴影、
 *   元数据排版逐条对齐；
 * - 上滑语义仍由 `DeckDisposal` 分派：隔离区那条是**放回**，其余是搬进隔离区，绝不永久删除。
 *
 * 仍然只有 NAS 侧独有的两件事：来源角标（写清这一下动的是哪一侧）与按需 Range 拉缩略图/EXIF。
 */
@Composable
// r519（ComposeModifierReused 审查）：modifier 挂在两个**互斥分支**——空态 Column（return
// 提前退出）与主体 Column，同帧只挂一个节点，非 r479「同帧双挂」崩溃模式。
// 静态分析看不出 return 互斥，显式抑制并留证。
@Suppress("ComposeModifierReused")
fun NasDeckScreen(
    /**
     * r659（用户：「全部放进同一个牌堆」）：这里收的是**统一模型** `DeckItem` ——
     * 手机照片（[DeckItem.Local]，排在前面）和 NAS 清单（[DeckItem.Nas]）混在同一张牌堆里，
     * 卡片外观 / 几何 / 手势 / 查看器全走同一套，上滑语义按条目来源分派。
     */
    // r822：与 SwipeableCardStack 同类型（调用点 remember 转一次）。
    items: ImmutableList<DeckItem>,
    index: Int,
    vm: NasSyncViewModel,
    onIndexChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * r660（用户报障：「还是新进去了一个新的牌堆页面，右上角还有关闭按钮」）：
     * 顶栏由外层用**本机那个 `TopBar`** 画（同一组图标按钮、同一个日期字号与偏移）。
     * r662（用户报障：「从牌堆打开大图，顶部露出牌堆背景与控件」）：顶栏改为**槽位画在本页内部** ——
     * 查看器 overlay 在函数根层，只有顶栏在本页里才有机会被它整屏盖住（以前顶栏在外层，
     * overlay 被塞进 weight(1f) 槽，顶栏与状态栏永远露在查看器上面）。
     */
    topBar: @Composable () -> Unit = {},
    /** r651：与手机牌堆共用的「卡片显示地点」开关（设置里那一枚）。 */
    showCardLocation: Boolean = false,
    // r718（用户拍板 A1：完全跟随设置）——HDR/动图徽章与卡片比例跟随「显示设置」，
    // 与手机牌堆同一来源（原 NAS 侧硬编码关徽章+固定 3:4）。
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    isAdaptiveCardStyle: Boolean = false,
    /** r690（用户拍板：NAS 牌堆读震动设置）：跟随「滑动触感反馈」开关（原默认硬开）。 */
    hapticsEnabled: Boolean = true,
    /** r700（用户报障 1/2）：队列耗尽时「再来一组」= 从 backlog 重开一局（不退出整理模式）。 */
    onRestartBatch: () -> Unit = {},
    /** r690（用户拍板：NAS 进度上报通知）：本批剩余数变化时回调（退出 App 时显示进度通知，与手机牌堆同链）。 */
    onBatchRemainingChange: (Int) -> Unit = {},
    /**
     * r658（用户报障：点开图片后，底部的「卡片/图库」胶囊把查看器的详情胶囊盖住）：
     * 切换器画在本页之上一层，这里把「查看器开着」上报给外层，让它把切换器收起。
     */
    onViewerVisibilityChange: ((Boolean) -> Unit)? = null,
    /** r659：手机上那张的上滑 —— 与本机牌堆完全同一条路（移进回收站 + 可撤销）。 */
    onRemoveLocal: (com.tabula.v3.data.model.ImageFile) -> Unit = {},
    /** r724（用户：撤销条对齐）：手机独有上滑的撤销——取消待提交的删除、卡片插回牌堆。
     *  实现落在 DeckScreen（isDeletePending 延迟提交链在那里）。 */
    onLocalUndo: (() -> Unit)? = null,
    /**
     * r663（用户报障「上滑了照片，照片还在」）：NAS 条目上滑 = **乐观移除** —— 调用方立刻把它
     * 从牌堆列表摘掉并翻页；处置被拒/失败时用 [onRestoreNasItem] 按原位置插回。
     */
    onRemoveNasItem: (DeckMedia) -> Unit = {},
    onRestoreNasItem: (DeckMedia, Int) -> Unit = { _, _ -> },
    /** r663：批次机制（与手机牌堆同款）—— 本批处理完进完成页；还有下一批时「继续」切批。 */
    hasMoreBatches: Boolean = false,
    batchReviewed: Int = 0,
    /** r663：本批起始张数（完成页「本次看了 N 张」）。 */
    batchTotal: Int = 0,
    onContinueBatch: () -> Unit = {},
    /** 完成页「查看标记」的去处（NAS 模式 = 隔离区）。 */
    onOpenQuarantine: () -> Unit = {},
    /** r663：整理范围选了 NAS 判不了的档位（实况/截图/录屏/全景）时的提示。 */
    scopeHint: String? = null,
    /** r676（用户：「完成画面顶部日期+四个按钮、底部胶囊都删掉，和手机牌堆一致」）：完成态由外层持有。 */
    batchDone: Boolean = false,
    onBatchCompletionChange: (Boolean) -> Unit = {},
    /** r676（用户：「上滑隔离的照片下次整理还出现」）：处置成功即记 seen，下次进牌堆不再出现。 */
    onNasDispose: (DeckItem.Nas) -> Unit = {},
    /**
     * r776（用户拍板「和手机牌堆的保持一致」）：下滑归类的**整套**接线。
     *
     * r765 只把回调接上了，但归类模式在 `SwipeableCardStack` 内部只是个状态 ——
     * 图集标签条（`DeckTagModeArea`/`AlbumDropTarget`）是**手机牌堆页面**画的，本页没有，
     * 于是下滑进归类模式后屏幕上看不到任何图集，松手还会按 `albums[0]` 静默归错。
     * 现在把「图集列表 + 标签条 + 归类后摘项 + 回执撤销 + 超时提交 + 新建图集」一并收进
     * 这个参数对象，与手机牌堆同一套口径（也免去再往函数签名里塞 8 个参数挤寄存器）。
     */
    classifyArgs: NasDeckClassifyArgs = NasDeckClassifyArgs()
) {
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    // r877：本页原来不持有 context（回执文案是硬编码中文字面量）；迁资源后需要它取字符串。
    val context = androidx.compose.ui.platform.LocalContext.current
    val textColor = LqColor.primaryText(isDarkTheme)
    val backgroundColor = LqColor.background(isDarkTheme)
    val secondary = LqColor.secondaryText()
    val scope = rememberCoroutineScope()

    // r651：系统返回 = 退出整理（与手机牌堆同一个习惯），不再只能点右上角的 ✕。
    BackHandler { onDismiss() }

    // 索引来自外层（DeckLocalState），越界时退回最后一张，绝不让牌堆拿到空当前项。
    // r662：空态不再单开分支 —— 顶栏槽位只允许一个调用点（两分支复用同一槽位会在
    // AnimatedContent 过渡期把同一 LayoutNode 挂到两个父节点，实测崩「already has a parent」）。
    val safeIndex = index.coerceIn(0, items.lastIndex.coerceAtLeast(0))
    val current = items.getOrNull(safeIndex)

    // r776：与手机牌堆同一套归类状态 —— 标签条要跟着「拖动中选中了哪一行哪一格」实时高亮，
    // 所以 isClassifyMode / selectedAlbumIndex / tagPositions 三件必须由**页面**持有
    // （CardStack 通过 onClassifyModeChange / onSelectedIndexChange 回报，标签条回写位置）。
    val classifyAlbums = classifyArgs.albums
    val canClassifyHere = current is DeckItem.Local &&
        classifyArgs.onClassify != null && classifyAlbums.isNotEmpty()
    // r789 诊断（真机实测「下滑没出标签条」）：canClassifyHere 由三项相乘决定，任一项 false 都不出条。
    // 打一次就能定死是"卡片不是本机张"还是"图集列表空"。
    androidx.compose.runtime.LaunchedEffect(canClassifyHere, classifyAlbums.size, safeIndex) {
        android.util.Log.i(
            "LqClassify",
            "nas deck canClassify=$canClassifyHere albums=${classifyAlbums.size} " +
                "current=${items.getOrNull(safeIndex)?.let { it::class.simpleName }} " +
                "onClassify=${classifyArgs.onClassify != null} idx=$safeIndex/${items.size}"
        )
    }
    var isClassifyMode by remember { mutableStateOf(false) }
    // ⚠️ 不要用 albums 当 key：外层每次重组都会 `filter` 出一个新 List 实例，
    // key 一变就把拖动中选到的格子重置成第一个图集（手势会「跳」）。
    // 进入归类模式时 CardStack 自己会把索引置为默认值并回传，这里只镜像。
    var selectedAlbumIndex by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    val tagPositions = remember { androidx.compose.runtime.mutableStateMapOf<Int, com.tabula.v3.ui.components.TagPosition>() }
    // 刚被归类的那一张（撤销时按原位置插回本批）。
    var lastClassified by remember { mutableStateOf<Pair<com.tabula.v3.data.model.ImageFile, Int>?>(null) }
    // 延迟提交窗口里还有一条没落地的归档（回执被顶掉时要先提交，见下方 LaunchedEffect）。
    var pendingClassify by remember { mutableStateOf(false) }
    // 每次新回执自增：连续两张归类都保持 visible=true 时，旧计时不会重启（UndoSnackbar 的 undoToken 语义）。
    var receiptSeq by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    // 回执不跟着 current.key 重置：在查看器里上滑处置后卡片已经翻到下一张，回执还得留着让人看见。
    var message by remember { mutableStateOf<String?>(null) }
    // r877：回执类型改为**显式状态**，不再靠文案前缀推断（多语言一改文案就静默失效）。
    // 策略与时长的单测见 NasReceiptPolicyTest。
    var receiptKind by remember { mutableStateOf(NasReceiptKind.NONE) }
    // r748（用户实锤「上滑删掉再撤销，完成页还算删除」）：记住最近一次成功隔离的 NAS 项与位置。
    // 撤销时用它把卡片插回牌堆；onRestoreNasItem 内部会同时回退 nasBatchReviewed。
    var lastNasDisposed by remember { mutableStateOf<Pair<com.liangqing.photos.deck.DeckMedia, Int>?>(null) }
    // r698 → r877：判据从「文案前缀」升级成枚举（见 NasReceiptPolicy 顶部注释）。
    // r778（用户报障：底部多一行字不好看 ⇒ 那行已删）：顺手把回执的「撤销」也收准 ——
    // 只有真能撤销的三类才给按钮，纯提示（含下面「范围已放大」）一律不带撤销。
    val receiptUndoable = NasReceiptPolicy.undoable(receiptKind)
    // r690（用户拍板：NAS 进度上报通知）：整理中本批剩余数变化即上报（退出 App 时
    // onStop 用它决定是否显示进度通知，与手机牌堆同一条 FluidCloudService 链）。
    // detekt compose-rules：restarting effect 里引用 lambda 参数要走 rememberUpdatedState
    //（与 DeckScreen 的 latestXxx 家族同一口径）。
    val latestBatchRemainingChange by androidx.compose.runtime.rememberUpdatedState(onBatchRemainingChange)
    LaunchedEffect(safeIndex, items.size, batchDone) {
        // r880：与手机牌堆同一口径（包含手里这张）。
        val remaining = if (batchDone) 0 else com.liangqing.photos.deck.DeckProgress.remaining(items.size, safeIndex)
        latestBatchRemainingChange(remaining)
    }
    // r776：key 里必须有 receiptSeq —— 连续两张归到**同一个图集**时文案一模一样，
    // 只按 message 做 key 的话新回执不会重新计时，第二条会被上一条的计时提前清掉。
    LaunchedEffect(message, receiptSeq) {
        if (message != null) {
            // r877：时长口径（6s 隔离 / 4s 归类 / 3s 撤销 / 2.5s 其余）**只留在
            // NasReceiptPolicy.dwellMs 一处**，并由 NasReceiptPolicyTest 钉住。
            // 尤其「归类 4s 必须 > UndoSnackbar 的 3s」——短了就会先清 message、吞掉「确认归档」。
            val dwell = NasReceiptPolicy.dwellMs(receiptKind)
            kotlinx.coroutines.delay(dwell)
            message = null
        }
    }
    // r776：分类归队是**延迟提交**（回执超时才真正复制）。如果归完 3 秒内又做了别的动作，
    // 新回执会把「已添加到「X」」顶掉 ⇒ onDismiss 永远不触发 ⇒ 这条归档只入队、文件永远不复制
    // （要等下一次归类时 MainActivity 的「先提交上一个」才补上）。用户会看到「归了、图集里没有」。
    // 这里盯住回执被顶掉的那一刻，先把归档落地。
    LaunchedEffect(message) {
        if (pendingClassify && receiptKind != NasReceiptKind.CLASSIFIED) {
            classifyArgs.onCommitQueue?.invoke()
            pendingClassify = false
        }
    }
    var busy by remember { mutableStateOf(false) }
    // r748（用户实锤「NAS 里的手机独有牌堆，大图没有分享和收藏」）：
    // 本屏混着本机张与 NAS 项，本机张就该有和手机牌堆一样的底部动作。
    // 分享/收藏只对本机张生效（NAS 项没有本地副本与 MediaStore id，查看器内部已挡）。
    val share = com.tabula.v3.ui.components.rememberShareLauncher()
    val favPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    // r719：当前 NAS 卡的实测宽高比（图加载后更新；自适应样式用，初始竖版 3:4）。
    var nasCardAspectRatio by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(3f / 4f) }

    // 查看器：非 null = 打开，值为点击时的卡片位置（入场动画从缩略图放大）。
    var viewing by remember { mutableStateOf<SourceRect?>(null) }
    // r676：完成态由外层持有 —— 外层据此同时收起底部「卡片/图库」胶囊（与手机牌堆一致）。
    val latestCompletionChange by androidx.compose.runtime.rememberUpdatedState(onBatchCompletionChange)
    LaunchedEffect(batchTotal) { latestCompletionChange(false) }
    // r665（用户拍板：隔离区上滑 = 彻底删除）：先弹确认框，确认后才乐观移除 + 真删。
    var pendingQuarantineDelete by remember { mutableStateOf<DeckItem.Nas?>(null) }

    // 上滑释放后的 Genie 动画目标：NAS 卡片没有本机 Uri，牌堆会走同一条动画的 fallback 分支，
    // 这里仍需要一个控制器实例（与手机牌堆同类型，便于以后接真位图）。
    val genieController = rememberGenieAnimationController()

    // 传两个取数回调而不是 VM 本体：否则就成了「VM 从页面转发到另一个 Composable」，
    // detekt 的 ViewModelForwarding 会拦住（也确实不该让地点解析绑死在这个 ViewModel 上）。
    // 地点只对 NAS 条目有意义（本机那侧的地点由 CardStack 的 CardMetadata 自己解）。
    val currentNas = current as? DeckItem.Nas
    val place = if (currentNas != null) {
        rememberNasPlace(
            item = currentNas.media,
            enabled = showCardLocation,
            urlFor = { path -> vm.urlFor(path) },
            authProvider = { vm.authHeader() }
        )
    } else {
        null
    }
    // 元数据：本机与 NAS 共用 `DeckMetaText` 的时间/大小格式化，地名只在开关打开时补上。
    val metadataForNas: (DeckItem.Nas) -> Pair<String?, String?> = { nas ->
        val base = DeckMetaText.linesFor(nas.media)
        if (nas.key == current?.key && !place.isNullOrBlank()) {
            com.tabula.v3.ui.util.CardMetadata.line1(base.first.orEmpty(), place) to base.second
        } else {
            base
        }
    }

    val deckItems = items

    // 查看器开关上报：只在开/关真的变化时发一次，避免每帧回调外层重组。
    LaunchedEffect(viewing != null) {
        onViewerVisibilityChange?.invoke(viewing != null)
    }

    // r700（用户报障 5）：根容器 Column → Box（UndoSnackbar 要 BottomCenter 覆盖式悬浮，
    // 不占主布局；主布局 Column 原样包在里面）。
    Box(
        modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
    ) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // r662：顶栏画在本页 Column 内（外层以槽位传入）—— 查看器 overlay 在函数根层，
        // 才能整屏盖住顶栏与状态栏。**唯一调用点**，空态共用同一个顶栏。
        // r676（用户拍板）：完成页与手机牌堆一致 —— 不再显示日期与四个图标按钮。
        if (!batchDone) topBar()

        if (items.isEmpty() || batchDone) {
            NasDeckEmptyOrCompleteArea(
                modifier = Modifier.fillMaxWidth().weight(1f),
                batchDone = batchDone,
                batchReviewed = batchReviewed,
                batchTotal = batchTotal,
                hasMoreBatches = hasMoreBatches,
                scopeHint = scopeHint,
                onBatchCompletionChange = onBatchCompletionChange,
                onContinueBatch = onContinueBatch,
                onRestartBatch = onRestartBatch,
                onOpenQuarantine = onOpenQuarantine
            )
        } else {
            // 卡片区：与本机牌堆同一个 SwipeableCardStack（手势/动画/几何/查看器全部共用）。
            // r722（用户实锤「NAS 卡比手机牌堆小一圈」）：这层 horizontal 20dp 是 NAS 屏
            // 多加的——手机牌堆的卡区没有水平 padding（CardStack 内部自带的 24dp 才是
            // 统一版式），NAS 多这层让中心卡窄了 7.5%（830 vs 898px）。删掉对齐。
            Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                SwipeableCardStack(
                    items = deckItems,
                    currentIndex = safeIndex,
                    // 牌堆会在最后一张时报告 size（本机那张是「批次完成页」的信号）；
                    // r664（用户：「要点击底部黄色完成按钮才跳完成页，没有和手机牌堆统一」）：
                    // 与手机同款 —— 横向滑过最后一张即进完成页；下滑（保留）最后一张同样收尾。
                    onIndexChange = { next ->
                        // r719：翻到新卡先回默认竖版比例，等新卡图加载后切实测比例。
                        nasCardAspectRatio = 3f / 4f
                        if (next > items.lastIndex) onBatchCompletionChange(true)
                        else onIndexChange(next.coerceIn(0, items.lastIndex))
                    },
                    // 上滑处置：语义仍由 ViewModel 按 `DeckSource` 分派（隔离区那条是放回）。
                    onRemove = { item ->
                        // r659：同一张牌堆里两种来源各走各的上滑语义，不混：
                        // 手机那张 = 移入回收站（与本机牌堆同一条 remove 路径）；NAS 那张 = 进隔离区 / 放回。
                        when (item) {
                            is DeckItem.Local -> {
                                onRemoveLocal(item.image)
                                // r724：撤销条桥接——DeckScreen 的撤销条状态在手机牌堆里，
                                // NAS 屏看不到；这里用本页 Snackbar 承载「已移入回收站」撤销。
                                message = context.getString(com.tabula.v3.R.string.deck_recycled_message)
                                receiptKind = NasReceiptKind.RECYCLED
                            }
                            is DeckItem.Nas -> {
                                // r665：隔离区条目上滑 = 彻底删除，先确认（不做乐观移除，取消时卡片回位）；
                                // 其余 NAS 条目仍是乐观移除 + 失败插回（r663/r664）。
                                if (item.media.source == com.liangqing.photos.deck.DeckSource.QUARANTINE) {
                                    pendingQuarantineDelete = item
                                } else {
                                    val media = item.media
                                    val restoreIndex = safeIndex
                                    onRemoveNasItem(media)
                                    busy = true
                                    message = null
                                    scope.launch {
                                        val outcome = vm.disposeFromDeck(media)
                                        busy = false
                                        message = outcome.message
                                        // 兜底：DeckDisposeOutcome 只带文本；VM 后续应直接带 kind（否则英文退化成 OTHER）。
                                        receiptKind = NasReceiptPolicy.fromLegacyText(outcome.message)
                                        if (outcome.ok) {
                                            lastNasDisposed = media to restoreIndex
                                            onNasDispose(item)
                                        } else onRestoreNasItem(media, restoreIndex)
                                    }
                                }
                            }
                        }
                    },
                    onCardClick = { _, rect -> viewing = rect },
                    // NAS 卡一直显示时间/名称/大小（与本机开「卡片元数据」时同一排版）。
                    showCardMetadata = true,
                    showCardLocation = showCardLocation,
                    // 手感的量都与本机同源：切牌样式、上滑=处置。
                    // r690：震动跟随用户的「滑动触感反馈」设置（原默认硬开）。
                    // r718：徽章/卡片比例跟随「显示设置」（原硬编码关徽章+固定 3:4）。
                    enableSwipeHaptics = hapticsEnabled,
                    showHdrBadges = showHdrBadges,
                    showMotionBadges = showMotionBadges,
                    // r719：自适应样式下用实测比例（图加载后回调）；固定样式恒 3:4。
                    // r723（用户实锤「几个清单没对齐」）：实测比例要先过**分档**（与手机卡
                    // calculateCardAspectRatio 同一函数）——手机卡 0.806 → 3:4 卡，NAS 卡
                    // 原来直接用 0.806 原始比例，同清单不同图比例不同宽。
                    cardAspectRatio = if (isAdaptiveCardStyle) {
                        com.tabula.v3.ui.components.calculateCardAspectRatio(nasCardAspectRatio, true)
                    } else 3f / 4f,
                    isAdaptiveCardStyle = isAdaptiveCardStyle,
                    onNasCardAspectRatio = {
                        nasCardAspectRatio = it
                    },
                    swipeStyle = SwipeStyle.SHUFFLE,
                    // r765：本机张 = 与本机牌堆同款「下滑归类」；NAS 条目仍「下滑保留」。
                    // 逐张判定：同一个牌堆里手机那几张和 NAS 项混排，开关跟着当前卡走。
                    // r776：判据抽成 canClassifyHere —— 标签条、通关卡、手势三处必须同一口径。
                    enableDownSwipeClassify = canClassifyHere,
                    albums = classifyAlbums,
                    onClassifyToAlbum = { image, album ->
                        // r776（用户拍板「和手机牌堆的保持一致」）：与手机牌堆同一条链 ——
                        // 入队（延迟提交，撤销只是取消排队、文件还没动）→ 从本批摘掉 → 可撤销回执。
                        // 以前只入队不摘项：卡片原地不动、也没回执，用户看到的就是「下滑了没反应」。
                        val at = safeIndex
                        classifyArgs.onClassify?.invoke(image, album)
                        classifyArgs.onRemoveClassified?.invoke(image)
                        lastClassified = image to at
                        pendingClassify = true
                        message = context.getString(com.tabula.v3.R.string.deck_added_to_album, album.name)
                        receiptKind = NasReceiptKind.CLASSIFIED
                        receiptSeq += 1
                    },
                    // 「新建图集」走外层与手机牌堆同一个新建对话框（本页不再有假按钮）。
                    onCreateNewAlbum = classifyArgs.onCreateAlbum?.let { create ->
                        { image: com.tabula.v3.data.model.ImageFile -> create(image) }
                    },
                    onClassifyModeChange = { isClassifyMode = it },
                    onSelectedIndexChange = { selectedAlbumIndex = it },
                    tagPositions = tagPositions,
                    tagsPerRow = classifyArgs.tagsPerRow,
                    onDownSwipeTrigger = {
                        val cur = items.getOrNull(safeIndex)
                        if (cur is DeckItem.Nas &&
                            cur.media.source == com.liangqing.photos.deck.DeckSource.QUARANTINE
                        ) {
                            // r666（用户拍板）：隔离区条目下滑 = 放回原位（上滑才是彻底删除）。
                            val media = cur.media
                            val restoreIndex = safeIndex
                            onRemoveNasItem(media)
                            busy = true
                            message = null
                            scope.launch {
                                val outcome = vm.restoreFromDeckQuarantine(media)
                                busy = false
                                message = outcome.message
                                // 兜底：DeckDisposeOutcome 只带文本；VM 后续应直接带 kind（否则英文退化成 OTHER）。
                                receiptKind = NasReceiptPolicy.fromLegacyText(outcome.message)
                                if (outcome.ok) lastNasDisposed = media to restoreIndex
                                else onRestoreNasItem(media, restoreIndex)
                            }
                        } else if (safeIndex < items.lastIndex) {
                            // 与手机同款：下滑保留并前进；最后一张再下滑 = 本批收尾。
                            onIndexChange(safeIndex + 1)
                        } else {
                            onBatchCompletionChange(true)
                        }
                    },
                    trashButtonBounds = Rect.Zero,
                    genieController = genieController,
                    nasUrlFor = { path -> vm.urlFor(path) },
                    nasAuthHeader = { vm.authHeader() },
                    nasMetadataFor = metadataForNas
                )
            }

            // 底部：处置提示与结果。
            // r641b（用户报障③）：查看器背景是 95% 黑（baseAlpha=progress*0.95，入场动画用）——
            // 底部亮色提示（金色回执/白字）会透过 5% 与查看器自己的详情胶囊视觉重叠（用户实锤）。
            // 查看器打开时整块隐藏；其他页面底部是图片网格没有这个问题，全局查看器背景不动。
            // r777（dex 债）：整块抽成被本函数调用的私有 Composable —— 参数**全是只读值**，
            // 不持有任何状态，行为一字未改；目的是把这一批局部变量从本函数的寄存器帧里挪走。
            if (viewing == null) {
                NasDeckBottomArea(
                    textColor = textColor,
                    secondary = secondary,
                    remaining = com.liangqing.photos.deck.DeckProgress.remaining(items.size, safeIndex),
                    busy = busy,
                    canClassifyHere = canClassifyHere,
                    isClassifyMode = isClassifyMode,
                    selectedAlbumIndex = selectedAlbumIndex,
                    tagPositions = tagPositions,
                    albums = classifyAlbums,
                    tagsPerRow = classifyArgs.tagsPerRow,
                    currentImage = if (current is DeckItem.Local) current.image else null,
                    onAddAlbum = { image -> image?.let { classifyArgs.onCreateAlbum?.invoke(it) } }
                )
            }
        }

    }

    // r700（用户报障 5）：手搓回执胶囊两行排版+夹在计数与胶囊之间跳动——废弃，
    // 改复用手机牌堆同款 UndoSnackbar（反色胶囊+内嵌撤销按钮+弹簧动画），覆盖式浮在
    // 「XX 张待整理」上方（BottomCenter+底部让位），不占布局不跳动。
    UndoSnackbarBottom(
        visible = message != null && !busy,
        message = message.orEmpty(),
        // 纯提示（如「当前范围已整理完，已切到全部 NAS 清单」）不渲染撤销按钮。
        undoText = if (receiptUndoable) context.getString(com.tabula.v3.R.string.common_undo) else "",
        duration = if (receiptKind == NasReceiptKind.QUARANTINED) 6_000L else 3_000L,
        // r776：改用「每来一条新回执就自增」的令牌 —— 连续两张归类时 visible 一直是 true，
        // 旧的三秒计时不会重启（UndoSnackbar 的 undoToken 就是为这个语义留的）。
        undoToken = receiptSeq,
        onUndo = {
            if (receiptKind == NasReceiptKind.RECYCLED) {
                // r724：手机独有上滑的撤销——DeckScreen 侧取消延迟提交、卡片插回。
                onLocalUndo?.invoke()
                message = null
            } else if (receiptKind == NasReceiptKind.CLASSIFIED) {
                // r776：归类撤销 = 取消排队（文件还没被复制，无需删任何东西）+ 卡片插回原位。
                classifyArgs.onUndoQueue?.invoke()
                lastClassified?.let { (image, at) -> classifyArgs.onRestoreClassified?.invoke(image, at) }
                lastClassified = null
                pendingClassify = false
                receiptSeq += 1
                message = context.getString(com.tabula.v3.R.string.nas_receipt_undone_classify)
                receiptKind = NasReceiptKind.UNDONE
            } else if (receiptKind == NasReceiptKind.QUARANTINED) {
                busy = true
                scope.launch {
                    val ok = vm.undoNasQuarantine()
                    busy = false
                    if (ok) {
                        // r748：卡片与完成页计数一起回退（只调 vm 撤销会出现「文件回来了但还显示已删」）
                        lastNasDisposed?.let { (media, restoreIndex) ->
                            onRestoreNasItem(media, restoreIndex)
                        }
                        lastNasDisposed = null
                        message = context.getString(com.tabula.v3.R.string.nas_receipt_undone_restore)
                    } else {
                        message = context.getString(com.tabula.v3.R.string.nas_receipt_undo_failed)
                    }
                }
            }
        },
        onDismiss = {
            // r776：归类回执超时 = 用户确认归档，与手机牌堆同一个语义（Snackbar 消失才真正复制）。
            if (receiptKind == NasReceiptKind.CLASSIFIED) {
                classifyArgs.onCommitQueue?.invoke()
                lastClassified = null
                pendingClassify = false
            }
            message = null
            receiptKind = NasReceiptKind.NONE
        },
        // r742：落点统一由 UndoSnackbarAnchor 定义。本页根 Box 与手机牌堆同构
        // （无 navigationBarsPadding，计数条由主 Column 的 navigationBarsPadding+92dp 抬到更高处），
        // 74dp 在本页同样成立：条体覆盖「X 张待整理」、条底仍高于卡片/图库胶囊顶。
    )

    // r665：隔离区上滑的二次确认（唯一入口 LqConfirmDialog）。
    pendingQuarantineDelete?.let { target ->
        com.tabula.v3.ui.components.LqConfirmDialog(
            title = context.getString(com.tabula.v3.R.string.nas_delete_title),
            text = context.getString(com.tabula.v3.R.string.nas_delete_message, target.displayName),
            confirmText = context.getString(com.tabula.v3.R.string.nas_delete_confirm),
            cancelText = context.getString(com.tabula.v3.R.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                val media = target.media
                val restoreIndex = safeIndex
                pendingQuarantineDelete = null
                onRemoveNasItem(media)
                busy = true
                message = null
                scope.launch {
                    val outcome = vm.disposeFromDeck(media)
                    busy = false
                    message = outcome.message
                    // 兜底：DeckDisposeOutcome 只带文本；VM 后续应直接带 kind（否则英文退化成 OTHER）。
                    receiptKind = NasReceiptPolicy.fromLegacyText(outcome.message)
                    if (outcome.ok) lastNasDisposed = media to restoreIndex
                    else onRestoreNasItem(media, restoreIndex)
                }
            },
            onDismiss = { pendingQuarantineDelete = null }
        )
    }

    // r641b（用户报障③）：查看器从带 padding 的 Column 里移出到函数顶层——
    // 原来困在 Column（horizontal 20dp + navigationBarsPadding）内，fillMaxSize 只占
    // 卡片区的剩余高度，牌堆顶栏与底部胶囊提示不被盖住，与查看器自己的详情胶囊
    // 重叠（用户实锤）。移出后 overlay 撑满整个屏幕，正常全屏遮盖。
    viewing?.let { rect ->
        // r727（用户报障「点开大图先黑一下」）：preview 的 targetPx 原用 THUMB_TARGET_DP
        // (220dp)，与牌堆卡缩略图的 360dp 不同缓存 key——牌堆刚加载过的缩略图在查看器里
        // 必 miss，preview=null 就是黑底等整图。对齐 360dp：缓存命中，先显缩略图不黑屏。
        val targetPx = with(LocalDensity.current) { 360.dp.toPx().toInt() }
        // r735（用户实锤「手机独有查看器卡/动画/界面与手机牌堆不一致」）：PHONE_ONLY 在
        // r725 起已是 DeckItem.Local（手机照片），查看器却还在把它们塞进 remoteItems 走
        // Coil 远端管线（360dp 缩略图→2670px 解码）——打开/退出卡、动画与界面观感都和
        // 手机牌堆不同。对齐：Local 条目走 images 原生路径（SwipeableImagePage 渲染，
        // 与手机牌堆同一套）；remoteItems 只装真 NAS 条目。清单是单选语义不会混两种，
        // initialIndex 在两种拆分下都与牌堆索引一致。
        val localViewerImages = items.filterIsInstance<DeckItem.Local>().map { it.image }
        val nasViewerEntries = items.filterIsInstance<DeckItem.Nas>().map { item ->
            val media = item.media
            val path = media.primaryNasPath
            val url = path?.let { runCatching { vm.urlFor(it) }.getOrNull() }.orEmpty()
            val phoneRel = media.phoneRelativePaths.firstOrNull()?.trimEnd('/')
            val folder = when {
                path != null -> folderTail(path, isFilePath = true)
                phoneRel != null -> folderTail(phoneRel, isFilePath = false)
                else -> null
            }
            val displayPath = when {
                path != null -> path
                phoneRel != null -> "$phoneRel/${media.displayName}"
                else -> null
            }
            RemoteViewerEntry(
                key = item.key,
                displayName = item.displayName,
                url = url,
                authHeader = if (url.isNotEmpty()) vm.authHeader() else null,
                facts = FileFacts(
                    name = item.displayName,
                    sizeBytes = media.sizeBytes,
                    modifiedMillis = media.timeMillis,
                    folder = folder,
                    path = displayPath
                ),
                preview = if (url.isNotEmpty()) cachedThumbnail(url, targetPx) else null,
                localUri = media.phoneUris.firstOrNull()?.toUri()
            )
        }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                // r745：本机张在前、NAS 项在后（与索引映射一致），统一成一条列表。
                items = localViewerImages.map { it.asViewerItem() } +
                    nasViewerEntries.map { it.asViewerItem() },
                initialIndex = safeIndex,
                sourceRect = rect
            ),
            onPageChange = { newIndex ->
                // r735：查看器翻页与牌堆索引同步（保留记 seen 由 onIndexChange →
                // DeckScreen 的记账分支处理，与本页卡片翻张同一条链）。
                if (newIndex in items.indices && newIndex != safeIndex) {
                    onIndexChange(newIndex.coerceIn(0, items.lastIndex))
                }
            },
            onDismiss = { viewing = null },
            // r745：本机 / NAS 一张列表、一个回调 —— r735/r736 那种「换数据源漏接一条管线
            // 导致手势整段失效」的坑从根上消失（下面按 DeckItem 类型分派落地动作）。
            onKeep = {
                // 保留= pager 由组件内滑到下一张；seen 记账由 onPageChange→onIndexChange 链处理。
            },
            // r748：与手机牌堆同款 —— 本机张可分享、可收藏（NAS 项由组件内部挡掉）。
            onShare = { item ->
                item.imageOrNull?.let { image ->
                    share(listOf(com.tabula.v3.ui.components.ShareIntents.targetOf(image)))
                }
            },
            isFavorite = { item -> item.imageOrNull?.id?.toString() in favoriteIds },
            onToggleFavorite = { item ->
                item.imageOrNull?.let { image ->
                    val id = image.id.toString()
                    val next = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
                    favPrefs.favoriteImageIds = next
                    favoriteIds = next
                }
            },
            swipeHints = ViewerSwipeHints.nasQuarantine(LocalContext.current),
            onDelete = { viewerItem ->
                val target = items.firstOrNull { it.key == viewerItem.key }
                if (target != null && !busy) {
                    if (target is DeckItem.Local) {
                        // 手机那张：查看器里上滑 = 与本机牌堆同一个「移入回收站」。
                        onRemoveLocal(target.image)
                        viewing = null
                    } else {
                        // r665：查看器里上滑同样按来源走 —— 隔离区条目先收起查看器再弹确认框。
                        val nas = target as DeckItem.Nas
                        if (nas.media.source == com.liangqing.photos.deck.DeckSource.QUARANTINE) {
                            viewing = null
                            pendingQuarantineDelete = nas
                        } else {
                            val media = nas.media
                            val restoreIndex = safeIndex
                            onRemoveNasItem(media)
                            viewing = null
                            busy = true
                            message = null
                            scope.launch {
                                val outcome = vm.disposeFromDeck(media)
                                busy = false
                                message = outcome.message
                                // 兜底：DeckDisposeOutcome 只带文本；VM 后续应直接带 kind（否则英文退化成 OTHER）。
                                receiptKind = NasReceiptPolicy.fromLegacyText(outcome.message)
                                if (outcome.ok) lastNasDisposed = media to restoreIndex
                                else onRestoreNasItem(media, restoreIndex)
                            }
                        }
                    }
                }
            }
        )
    }
    }
}



/**
 * r777（dex 债：`NasDeckScreen` 197→232，红线 255）：底部「标签条 / 待整理计数」整块。
 *
 * 抽出来的理由只有一条：把它从 [NasDeckScreen] 的寄存器帧里挪走（r620 `DeckFixedTapArea`
 * 同一手法）。**参数全是只读值**，没有任何状态写回，行为与抽之前逐字一致。
 *
 * 两条观感规矩（都是 r776 用户拍板定的）：
 * - 本机张时画**与手机牌堆同一个** `DeckTagModeArea`（下滑进归类态才有图集可选）；
 * - 标签条自带 96dp 底部留白（给「卡片/图库」胶囊让位），所以这一支**不再叠**
 *   `BOTTOM_TOGGLE_CLEARANCE`，否则标签会比手机牌堆高 92dp。
 */
// detekt = ModifierMissing，lint = ComposeModifierMissing（同一条规则两个工具两个 ID，见 r549 教训）。
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
private fun NasDeckBottomArea(
    textColor: androidx.compose.ui.graphics.Color,
    secondary: androidx.compose.ui.graphics.Color,
    remaining: Int,
    busy: Boolean,
    canClassifyHere: Boolean,
    isClassifyMode: Boolean,
    selectedAlbumIndex: Int,
    // 与 DeckTagModeArea 同一口径：AlbumDropTarget 原地回写位置，调用方的 mutableStateMapOf 靠它重组。
    // ⚠️ 同一条规则两个工具两个 ID：lint(compose-lints) = `ComposeMutableParameters`，
    // detekt(compose-rules) = `MutableParams` —— 只写一个另一个必红（r777 踩过）。
    @Suppress("ComposeMutableParameters", "MutableParams")
    tagPositions: MutableMap<Int, com.tabula.v3.ui.components.TagPosition>,
    albums: List<com.tabula.v3.data.model.Album>,
    tagsPerRow: Int,
    currentImage: com.tabula.v3.data.model.ImageFile?,
    onAddAlbum: (com.tabula.v3.data.model.ImageFile?) -> Unit
) {
    // r877：子组件也需要 context 取资源字符串。
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (canClassifyHere) {
            Box(Modifier.fillMaxWidth().height(180.dp)) {
                com.tabula.v3.ui.screens.DeckTagModeArea(
                    tagSelectionMode = com.tabula.v3.data.preferences.TagSelectionMode.SWIPE_AUTO,
                    isClassifyMode = isClassifyMode,
                    isAlbumCleanupMode = false,
                    remaining = remaining,
                    videosLoading = false,
                    textColor = textColor,
                    albums = albums,
                    selectedAlbumIndex = selectedAlbumIndex,
                    currentImage = currentImage,
                    tagPositions = tagPositions,
                    tagsPerRow = tagsPerRow,
                    // SWIPE_AUTO 下固定标签点击用不到；归类本身由 CardStack 的
                    // onClassifyToAlbum 统一触发（与手机牌堆同一个入口，不重复调用）。
                    onPickFixedTagAlbum = { _, _ -> },
                    onSwipeClassifyToAlbum = { _, _ -> },
                    onAddAlbumClick = onAddAlbum,
                    backdropLayer = null
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BOTTOM_TOGGLE_CLEARANCE),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    context.getString(com.tabula.v3.R.string.nas_remaining, remaining),
                    color = textColor.copy(alpha = 0.5f),
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp
                )
                if (busy) {
                    Text(context.getString(com.tabula.v3.R.string.nas_processing), color = secondary, fontSize = LqFont.Caption)
                }
            }
        }
    }
}

/**
 * r858（P1-01 dex）：NAS 牌堆的**空态与完成页** —— 从 [NasDeckScreen] 的寄存器帧里挪出来
 * （r777 `NasDeckBottomArea` 同一手法）。参数全是只读值 + 回调，行为与抽之前逐字一致。
 *
 * 注意：列权重由调用方作为 `modifier` 传进来 —— 本函数不是 ColumnScope 扩展，
 * 别在这里写 `Modifier.weight()`（会编译不过）。
 */
@Composable
private fun NasDeckEmptyOrCompleteArea(
    batchDone: Boolean,
    batchReviewed: Int,
    batchTotal: Int,
    hasMoreBatches: Boolean,
    scopeHint: String?,
    onBatchCompletionChange: (Boolean) -> Unit,
    onContinueBatch: () -> Unit,
    onRestartBatch: () -> Unit,
    onOpenQuarantine: () -> Unit,
    modifier: Modifier = Modifier
) {
    // r877：子组件也需要 context 取资源字符串。
    val context = androidx.compose.ui.platform.LocalContext.current
    if (batchDone || batchReviewed > 0) {
        // r663：本批收尾 → 与手机牌堆同一个完成页（有下一批点「继续」，没有则回整理范围）。
        Box(modifier) {
            com.tabula.v3.ui.components.BatchCompletionScreen(
                // r721（用户拍板口径）：「保留数 + 删除数 = 组总数」——totalReviewed
                // 从整批数改为**保留数**（整批 − 上滑处置），与「Y 张删除」相加正好
                // 是本批的照片视频总数（手机牌堆语义对齐）。
                totalReviewed = (batchTotal - batchReviewed).coerceAtLeast(0),
                totalMarked = batchReviewed,
                onContinue = {
                    onBatchCompletionChange(false)
                    if (hasMoreBatches) {
                        onContinueBatch()
                    } else {
                        onRestartBatch()
                    }
                },
                onViewMarked = onOpenQuarantine,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        // task: empty-state-unify —— NAS 牌堆空态统一到共享 EmptyStateView：
        // 主文案当标题、范围提示当描述，字号/间距与手机牌堆、清单页同一口径。
        Box(modifier, contentAlignment = Alignment.Center) {
            EmptyStateView(
                icon = Icons.Outlined.PhotoLibrary,
                title = context.getString(com.tabula.v3.R.string.nas_empty_hint),
                description = scopeHint,
                descriptionCentered = true,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}
