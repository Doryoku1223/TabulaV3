package com.tabula.v3.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableSet
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.preferences.rememberAppPreferences
import com.tabula.v3.data.repository.AlbumCleanupBatch
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.components.ActionIconButton
import com.tabula.v3.ui.components.AlbumEditDialog
import com.tabula.v3.ui.components.CategorizedAlbumsView
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.TAGS_PER_ROW
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.clampSelectionToVisible
import com.tabula.v3.ui.util.selectAllOrClear
import com.tabula.v3.ui.theme.LqColor
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

/**
 * 图集网格内容
 *
 * 显示用户创建的图集列表，支持毛玻璃导航栏效果。
 * （图集收纳算法 [consolidateAlbums] 已抽到 DeckAlbumOrdering.kt，带单测。）
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
internal fun AlbumsGridContent(
    albums: List<Album>,
    allImages: List<ImageFile>,
    onCreateAlbum: (String, Long?, String?) -> Unit,
    onAlbumClick: (Album) -> Unit,
    // r555：带默认值的参数一律排在无默认之后（Compose 参数顺序规则）。原位置在 allImages
    // 之前，属既存违规、一直被 lint baseline 压着；baseline 因本轮改动失配后暴露出来，真修。
    systemBuckets: List<LocalImageRepository.SystemBucket> = emptyList(),
    onSystemBucketClick: (String) -> Unit = {},
    onReorderAlbums: (List<String>) -> Unit = {},
    onHideAlbum: ((Album) -> Unit)? = null,  // 隐藏图集
    onExcludeAlbum: ((Album, Boolean) -> Unit)? = null,  // 屏蔽/取消屏蔽图集
    isAlbumExcluded: ((Album) -> Boolean)? = null,  // 检查图集是否被屏蔽
    onSyncClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    showHiddenAlbums: Boolean = false,
    onToggleShowHidden: () -> Unit = {},
    onNavigateToOtherAlbums: (List<Album>) -> Unit = {},
    pendingCleanupCount: Int = 0,
    onCleanupSourceImages: () -> Unit = {},
    nasRows: List<com.liangqing.photos.deck.NasGalleryRow>? = null,
    onNasRowClick: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** NAS 侧封面加载：路径 → 完整 URL + Basic 头。传 null 时 NAS 封面退回图标占位。 */
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /** >0 时进图库自动滚到「NAS 清单」段（来自「NAS 同步」页的两个图库入口）。 */
    scrollToNasSignal: Int = 0,
    /** 递增即重读 pinned 集合（偏好层是普通 SharedPreferences，没有变更通知）。 */
    pinnedRefreshKey: Int = 0,
    /** 图库第一段段头（手机图集）。 */
    phoneSectionTitle: String? = null,
    /** NAS 清单段头的说明文字（含上次扫描时间）。 */
    nasSyncNote: String? = null,
    /** NAS 清单段头的手动刷新按钮回调。 */
    onNasRefresh: (() -> Unit)? = null,
    /**
     * 重读相册列表（图库主页下拉刷新用）。**挂起版**：调用方要等这一轮重读真的收尾，
     * 指示器才有意义（r167 拆开：圈只等相册）。
     */
    onReloadAlbums: (suspend () -> Unit)? = null,
    /** r456：真 backdrop 玻璃的采样层（牌堆图集区录制层）；null = 手写 Canvas 版。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    /** r555：顶栏放大镜 → 全库照片搜索（文件名 + 照片文字）。函数参数放末位，别插在中间。 */
    onSearchClick: () -> Unit = {},
    /** r577：收藏瓦片（手机图集最后面）。null = 不渲染。 */
    favoritesAlbum: Album? = null,
    favoritesCover: com.tabula.v3.data.model.ImageFile? = null,
    onFavoritesClick: () -> Unit = {},
    /** r578：往年今天条数（>0 时图库顶出入口卡）。 */
    memoriesCount: Int = 0,
    onMemoriesClick: () -> Unit = {}
) {
    val isDarkTheme = LocalIsDarkTheme.current
    // r492（Q2 用户拍板 A）：顶栏真玻璃——强度滑块归一化 + 总闸。
    val liquidGlassOn = com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current
    val glassIntensity = com.tabula.v3.ui.components.glassIntensityNormalized(
        com.tabula.v3.ui.components.LocalLiquidGlassIntensity.current
    )
    val context = LocalContext.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

    var showCreateDialog by remember { mutableStateOf(false) }
    
    // 计算是否有隐藏的图集
    val hasHiddenAlbums = albums.any { it.isHidden }
    
    // 简化后只显示 App 图集，移除了 Tab 切换功能

    // 内容层的滚动状态
    val listState = rememberLazyListState()
    // task: gallery-scrolltop —— 顶栏回顶用（只 launch，不参与 remember 的 key）。
    val scope = rememberCoroutineScope()
    var topBarHeight by remember { mutableStateOf(0.dp) }
    
    val density = LocalDensity.current

    val topBarVisibleHeight = if (topBarHeight > 0.dp) {
        topBarHeight
    } else {
        // 默认高度，状态栏+标题栏
        100.dp
    }

    // 顶部内容间距
    val contentTopPadding = topBarVisibleHeight + 8.dp

    // 根据 showHiddenAlbums 过滤显示的图集 + 删空相册隐藏（r178，纯函数在 DeckAlbumOrdering.kt 带单测）
    val visibleAlbums = galleryVisibleAlbums(albums, showHiddenAlbums)

    // ========== "其他图集"收纳逻辑 ==========
    val appPreferences = rememberAppPreferences()
    // r591：本页自己也要能触发一次收纳重算 —— pinnedRefreshKey 是父层传进来的 Int（不在这里++），
    // 所以叠一个本地 key，两路任一变化都重建 pinnedNames。
    var localPinnedRefresh by remember { mutableIntStateOf(0) }
    val pinnedNames = remember(pinnedRefreshKey, localPinnedRefresh) { appPreferences.pinnedAlbumNames }
    // r591：把图集放回「其他图集」（与 OtherAlbumsScreen 的「取出」互为反操作）。
    val unpinAlbum: (String) -> Unit = { name -> appPreferences.unpinAlbum(name) }

    // 图库主页下拉刷新（r167 拆开）：**圈只等相册重读**（几十毫秒到几秒），
    // NAS 那一半改成后台扫 —— 以前要等整轮 PROPFIND（实测过 85 秒），圈转到人以为卡死。
    // 扫描期间 NAS 清单段头显示「扫描中…」（nasSyncNote），扫完四行数字自己回填。
    val galleryRefresh = com.tabula.v3.ui.components.rememberRefreshAction {
        onReloadAlbums?.invoke()
        onNasRefresh?.invoke()
    }

    // 计算收纳结果
    val (displayAlbums, otherAlbums) = remember(visibleAlbums, pinnedNames) {
        consolidateAlbums(visibleAlbums, pinnedNames)
    }

    // ========== 多选模式状态 ==========
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedAlbumIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkActionDialog by remember { mutableStateOf(false) }

    // 可选中的图集 ID 集合
    val selectableIds = remember(displayAlbums) {
        displayAlbums.map { it.id }.toSet()
    }

    // 当可见集合变化时，裁剪选中集合
    LaunchedEffect(selectableIds) {
        val clamped = clampSelectionToVisible(selectedAlbumIds, selectableIds)
        if (clamped != selectedAlbumIds) {
            selectedAlbumIds = clamped
        }
        // r293：相册瓦片也用 StringDragSelectState，选区清空不自动退出多选，
        // 否则拖选回退到空会当场退出；退出只走下面的返回键。
    }

    // 多选模式返回键处理
    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedAlbumIds = emptySet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
    ) {
        // 内容区域
        CategorizedAlbumsView(
                // r808：入口改吃不可变集合 —— 转换用 remember 住（别每次重组都复制这几份）。
                appAlbums = remember(displayAlbums) { displayAlbums.toImmutableList() },
                // r299（用户拍板删除入口）：系统相册段内容与手机图集重复，整段不渲染 ⇒ 传 null。
                // 这会推翻 r298 第 1 项的「恢复入口」决定（用户看过恢复后的效果，仍要删）。
                // r302（D 组清理）：该页、路由与 SystemAlbumSelectionPolicy 已删除；
                // 这里 systemBuckets 形参仍保留（永远 null），要恢复入口请 git revert r302，别只把这里改成非 null。
                systemBuckets = null,
                allImages = remember(allImages) { allImages.toImmutableList() },
                onAppAlbumClick = onAlbumClick,
                // r578：往年今天入口卡（图库顶）
                memoriesCount = memoriesCount,
                onMemoriesClick = onMemoriesClick,
                // r577：收藏瓦片（手机图集最后面）
                favoritesAlbum = favoritesAlbum,
                favoritesCover = favoritesCover,
                onFavoritesClick = onFavoritesClick,
                onSystemBucketClick = onSystemBucketClick,
                onReorderAlbums = onReorderAlbums,
                onCreateAlbumClick = { showCreateDialog = true },
                isSelectionMode = isSelectionMode,
                selectedIds = remember(selectedAlbumIds) { selectedAlbumIds.toImmutableSet() },
                onSelectionChange = { selectedAlbumIds = it },
                onEnterSelectionMode = { initialId ->
                    isSelectionMode = true
                    selectedAlbumIds = setOf(initialId)
                },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                isDarkTheme = isDarkTheme,
                hideHeaders = true,  // 只有 App 图集，不需要分类标题
                listState = listState,
                topPadding = contentTopPadding,
                headerContent = null,
                userScrollEnabled = true,
                otherAlbums = remember(otherAlbums) { otherAlbums.toImmutableList() },
                onOtherAlbumsClick = { onNavigateToOtherAlbums(otherAlbums) },
                nasRows = remember(nasRows) { nasRows?.toImmutableList() },
                onNasRowClick = onNasRowClick,
                nasUrlFor = nasUrlFor,
                nasAuthHeader = nasAuthHeader,
                scrollToNasSignal = scrollToNasSignal,
                phoneSectionTitle = phoneSectionTitle,
                nasSyncNote = nasSyncNote,
                onNasRefresh = onNasRefresh,
                // 图库主页下拉：相册列表 + NAS 清单一起刷新，两个都是真实重读。
                onRefresh = galleryRefresh.second,
                refreshing = galleryRefresh.first
            )

        // ========== 顶部导航栏 ==========
        // r492（Q2 用户拍板 A）：液态玻璃主题时顶栏从实色改**真玻璃**——
        // BackdropGlassSurface 采样 deckCardBackdrop（网格内容层），内容滚到顶栏下穿过时
        // 模糊折射（iOS 27 N8）。可读性磨砂底跟强度滑块（glassLegibilityColor）。
        // 玻璃面铺在 Box 底层（matchParentSize），标题/按钮 Column 浮其上。
        // 非玻璃主题 / 无采样层维持实色（原「纯色背景」路径保留）。
        // r579：顶栏抽顶层（寄存器降压，块内不持状态）
        GalleryTopBar(
            liquidGlassOn = liquidGlassOn,
            backdropLayer = backdropLayer,
            glassIntensity = glassIntensity,
            isDarkTheme = isDarkTheme,
            backgroundColor = backgroundColor,
            density = density,
            isSelectionMode = isSelectionMode,
            selectableCount = selectableIds.size,
            selectedCount = selectedAlbumIds.size,
            allSelectedNow = selectableIds.isNotEmpty() && selectedAlbumIds.containsAll(selectableIds),
            onExitSelection = {
                isSelectionMode = false
                selectedAlbumIds = emptySet()
            },
            onToggleSelectAll = {
                selectedAlbumIds = selectAllOrClear(selectableIds.toList(), selectedAlbumIds)
            },
            onOpenBulkActions = { showBulkActionDialog = true },
            hasHiddenAlbums = hasHiddenAlbums,
            showHiddenAlbums = showHiddenAlbums,
            onToggleShowHidden = onToggleShowHidden,
            pendingCleanupCount = pendingCleanupCount,
            onCleanupSourceImages = onCleanupSourceImages,
            onSearchClick = onSearchClick,
            onSettingsClick = onSettingsClick,
            textColor = textColor,
            onTopBarHeightChange = { topBarHeight = it },
            // task: gallery-scrolltop —— r294 口径：点顶部固定区回到最新（无可见控件、无涟漪）。
            onScrollToTop = { scope.launch { listState.animateScrollToItem(0) } },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
    
    // 新建图集对话框
    if (showCreateDialog) {
        // r799：同 AlbumViewScreen，`remember(albums)` 转一次再进弹层。
        val existingAlbumNames = remember(albums) { albums.map { it.name }.toImmutableList() }
        AlbumEditDialog(
            existingAlbumNames = existingAlbumNames,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, color, emoji ->
                onCreateAlbum(name, color, emoji)
                showCreateDialog = false
            }
        )
    }

    // ========== 批量操作（底部面板，与全 App 的选项面板同一套视觉） ==========
    if (showBulkActionDialog) {
        AlbumBulkActionSheet(
            selectedCount = selectedAlbumIds.size,
            onDismiss = { showBulkActionDialog = false },
            onApply = { exclude, hide, unpin ->
                val selectedAlbumsList = displayAlbums.filter { it.id in selectedAlbumIds }
                selectedAlbumsList.forEach { album ->
                    if (exclude) onExcludeAlbum?.invoke(album, true)
                    if (hide) onHideAlbum?.invoke(album)
                    if (unpin) unpinAlbum(album.name)
                }
                // 放回后立刻重算收纳（pinnedNames 靠这个 key 重建），被收走的图集当场从网格消失。
                if (unpin) localPinnedRefresh++
                showBulkActionDialog = false
                isSelectionMode = false
                selectedAlbumIds = emptySet()
            }
        )
    }
}


/**
 * 按推荐模式给"图集/月份专清"的候选排序。
 *
 * 这里**不碰全局扫库游标**：游标属于"扫完整个库"那个流程，专清只是在某个子集里取一批，
 * 用游标会让外面正在进行的扫库位置被这批子集覆盖掉。
 */
/**
 * 整理批次的断点续传副作用。
 *
 * 从 [DeckScreen] 本体抽出来的：那边单函数已经 278 个寄存器（ART 上限 255，
 * 会直接 VerifyError 拒绝整个类）。这类纯副作用块只依赖几个变量，抽走后本体寄存器明显下降，
 * 行为一字未改。
 */
@Composable
internal fun CleanupCheckpointEffects(
    currentIndex: Int,
    isAlbumCleanupMode: Boolean,
    currentCleanupBatch: AlbumCleanupBatch?,
    albumCleanupEngine: AlbumCleanupEngine?,
    lastSavedIndex: Int,
    onSavedIndex: (Int) -> Unit
) {
    // r546：延迟 500ms 后才回调，期间调用方可能已换了一份 lambda（捕获的 state 变了）。
    val latestOnSavedIndex by androidx.compose.runtime.rememberUpdatedState(onSavedIndex)
    androidx.compose.runtime.LaunchedEffect(currentIndex, isAlbumCleanupMode, currentCleanupBatch) {
        if (!isAlbumCleanupMode || albumCleanupEngine == null || currentCleanupBatch == null) return@LaunchedEffect
        // 只在索引真正变化时保存，且至少变化 2 张才保存（减少写入频率）
        if (currentIndex != lastSavedIndex &&
            (lastSavedIndex == -1 || kotlin.math.abs(currentIndex - lastSavedIndex) >= 2)
        ) {
            kotlinx.coroutines.delay(500)
            albumCleanupEngine.saveCheckpoint(currentCleanupBatch.groupIds, currentIndex)
            latestOnSavedIndex(currentIndex)
        }
    }

    // 退出时强制保存断点（防抖可能吞掉最后一次保存）
    val latestBatch by androidx.compose.runtime.rememberUpdatedState(currentCleanupBatch)
    val latestIndex by androidx.compose.runtime.rememberUpdatedState(currentIndex)
    val latestMode by androidx.compose.runtime.rememberUpdatedState(isAlbumCleanupMode)
    val latestEngine by androidx.compose.runtime.rememberUpdatedState(albumCleanupEngine)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            val batch = latestBatch
            val engine = latestEngine
            if (latestMode && batch != null && engine != null) {
                engine.saveCheckpoint(batch.groupIds, latestIndex)
            }
        }
    }
}

/**
 * 图集多选的批量操作面板：屏蔽 / 隐藏 两个可同时勾选的属性，勾完一起确认。
 *
 * 用底部面板而不是 Material AlertDialog —— 全 App 的"选项/操作"界面统一走底部面板（r154）。
 * 之所以不套照片批量栏（渐变底 + 图标动作）：这两个属性可以同时勾选，且每个都需要说明文字，
 * 点一下立即执行会丢掉"先选两个再确认"的语义。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AlbumBulkActionSheet(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (exclude: Boolean, hide: Boolean, unpin: Boolean) -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    val containerColor = LqColor.elevatedControl(isDarkTheme)
    var checkExclude by remember { mutableStateOf(false) }
    var checkHide by remember { mutableStateOf(false) }
    // r591（用户报障「取出到主列表后放不回去」）：偏好层早有 unpinAlbum，但**零调用点** ——
    // 取出是单向的。这里补上对称操作，批量面板里就能一次放回多个。
    var checkUnpin by remember { mutableStateOf(false) }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = stringResource(R.string.deck_gallery_bulk_title),
                fontSize = LqFont.Title,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.deck_gallery_bulk_selected_count, selectedCount),
                fontSize = LqFont.Caption,
                color = secondaryTextColor
            )
            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { checkExclude = !checkExclude }
                    .padding(vertical = 4.dp)
            ) {
                Checkbox(
                    checked = checkExclude,
                    onCheckedChange = { checkExclude = it }
                )
                Text(
                    text = stringResource(R.string.deck_gallery_bulk_exclude),
                    fontSize = LqFont.Callout,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.deck_gallery_bulk_exclude_desc),
                fontSize = LqFont.Caption,
                color = secondaryTextColor,
                modifier = Modifier.padding(start = 48.dp, bottom = 12.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { checkHide = !checkHide }
                    .padding(vertical = 4.dp)
            ) {
                Checkbox(
                    checked = checkHide,
                    onCheckedChange = { checkHide = it }
                )
                Text(
                    text = stringResource(R.string.deck_gallery_bulk_hide),
                    fontSize = LqFont.Callout,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.deck_gallery_bulk_hide_desc),
                fontSize = LqFont.Caption,
                color = secondaryTextColor,
                modifier = Modifier.padding(start = 48.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { checkUnpin = !checkUnpin }
                    .padding(vertical = 4.dp)
            ) {
                Checkbox(
                    checked = checkUnpin,
                    onCheckedChange = { checkUnpin = it }
                )
                Text(
                    text = stringResource(R.string.deck_gallery_bulk_unpin),
                    fontSize = LqFont.Callout,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.deck_gallery_bulk_unpin_desc),
                fontSize = LqFont.Caption,
                color = secondaryTextColor,
                modifier = Modifier.padding(start = 48.dp)
            )

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // r691（弹层按钮对收编）：取消 = Secondary / 确定 = Primary（enabled 随构件 45%），
                // 与 LqConfirmDialog 同款形态。
                com.tabula.v3.ui.components.LqButton(
                    text = stringResource(R.string.deck_gallery_common_cancel),
                    onClick = onDismiss,
                    tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
                    modifier = Modifier.weight(1f)
                )
                com.tabula.v3.ui.components.LqButton(
                    text = stringResource(R.string.deck_gallery_common_confirm),
                    onClick = { onApply(checkExclude, checkHide, checkUnpin) },
                    enabled = checkExclude || checkHide || checkUnpin,
                    tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// r573：图库顶栏右侧按钮组——从 AlbumsGridContent 抽顶层（寄存器降压）。
@Composable
private fun GalleryTopActions(
    hasHiddenAlbums: Boolean,
    showHiddenAlbums: Boolean,
    onToggleShowHidden: () -> Unit,
    pendingCleanupCount: Int,
    onCleanupSourceImages: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
// 右侧按钮组
val buttonBgColor = LqColor.elevatedControl(LocalIsDarkTheme.current)
val buttonIconColor = LqColor.onElevatedControl(LocalIsDarkTheme.current)

Row(
    modifier = modifier,
    // r783：4 枚 44dp 图标 = 200dp，在 320dp 屏上占掉六成宽（与牌堆顶栏同一个问题）。
    horizontalArrangement = Arrangement.spacedBy(com.tabula.v3.ui.components.LqResponsive.actionGap())
) {
    // 显示/隐藏 隐藏图集按钮（仅当有隐藏图集时显示）
    if (hasHiddenAlbums) {
        ActionIconButton(
            icon = if (showHiddenAlbums) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
            contentDescription = stringResource(
                if (showHiddenAlbums) R.string.deck_gallery_action_hide_hidden_albums
                else R.string.deck_gallery_action_show_hidden_albums
            ),
            onClick = {
                com.tabula.v3.ui.util.HapticFeedback.lightTap(context)
                onToggleShowHidden()
            },
            backgroundColor = if (showHiddenAlbums) {
                LqColor.AccentBlue.copy(alpha = 0.15f)
            } else {
                buttonBgColor
            },
            iconColor = if (showHiddenAlbums) {
                LqColor.AccentBlue
            } else {
                buttonIconColor
            },
            backdropLayer = backdropLayer,
            size = com.tabula.v3.ui.components.LqResponsive.actionSize()
        )
    }
    
    // 清理原图按钮（有待清理的原图时显示）
    if (pendingCleanupCount > 0) {
        ActionIconButton(
            icon = Icons.Outlined.CleaningServices,
            contentDescription = stringResource(R.string.deck_gallery_action_cleanup_source_images),
            onClick = {
                com.tabula.v3.ui.util.HapticFeedback.lightTap(context)
                onCleanupSourceImages()
            },
            // r778（用户报障「这个图标没有和搜索、设置的图标统一」）：原来这里硬编码
            // `0xFFFF9500` 橘色底 + 橘色图标 —— 既不在 LqColor 色票里（违反「颜色一律走 token」），
            // 也让同一排按钮里只有它一个长得不一样。改成与搜索 / 设置 / 隐藏完全同一套：
            // 主题中性底 + 同色描边图标。可见性靠「有待清理时才会出现」保证，不靠颜色喊。
            backgroundColor = buttonBgColor,
            iconColor = buttonIconColor,
            backdropLayer = backdropLayer,
            size = com.tabula.v3.ui.components.LqResponsive.actionSize()
        )
    }
    
    // r555：全库搜索（文件名 + 照片文字）。放在设置左边：
    // 搜索是高频动作，比设置更值得先摸到。
    ActionIconButton(
        icon = Icons.Outlined.Search,
        contentDescription = stringResource(R.string.deck_gallery_action_search_all_photos),
        onClick = {
            com.tabula.v3.ui.util.HapticFeedback.lightTap(context)
            onSearchClick()
        },
        backgroundColor = buttonBgColor,
        iconColor = buttonIconColor,
        backdropLayer = backdropLayer,
        size = com.tabula.v3.ui.components.LqResponsive.actionSize()
    )

    // 设置按钮
    ActionIconButton(
        icon = Icons.Outlined.Settings,
        contentDescription = stringResource(R.string.deck_gallery_action_settings),
        onClick = {
            com.tabula.v3.ui.util.HapticFeedback.lightTap(context)
            onSettingsClick()
        },
        backgroundColor = buttonBgColor,
        iconColor = buttonIconColor,
        backdropLayer = backdropLayer,
        size = com.tabula.v3.ui.components.LqResponsive.actionSize()
    )
}
}

// r579：图库顶栏（玻璃面 + 标题/双态行）——从 AlbumsGridContent 抽顶层（寄存器降压）。
// 块内不持状态：选择/批量/高度回写全走回调；align 由调用点 modifier 传入。
@Composable
private fun GalleryTopBar(
    liquidGlassOn: Boolean,
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer?,
    glassIntensity: Float,
    isDarkTheme: Boolean,
    backgroundColor: Color,
    density: androidx.compose.ui.unit.Density,
    onTopBarHeightChange: (androidx.compose.ui.unit.Dp) -> Unit,
    isSelectionMode: Boolean,
    selectableCount: Int,
    selectedCount: Int,
    allSelectedNow: Boolean,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onOpenBulkActions: () -> Unit,
    hasHiddenAlbums: Boolean,
    showHiddenAlbums: Boolean,
    onToggleShowHidden: () -> Unit,
    pendingCleanupCount: Int,
    onCleanupSourceImages: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    textColor: Color,
    // task: gallery-scrolltop —— 必填（无默认值），漏传调用点直接编译不过。
    onScrollToTop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
Box(
modifier = modifier
.fillMaxWidth()
.background(
if (liquidGlassOn && backdropLayer != null) androidx.compose.ui.graphics.Color.Transparent
else backgroundColor
)
.onSizeChanged { size ->
onTopBarHeightChange(with(density) { size.height.toDp() })
},
contentAlignment = Alignment.TopCenter
) {
    if (liquidGlassOn && backdropLayer != null) {
        val tokens = com.tabula.v3.ui.components.glassDockTokens(glassIntensity, isDarkTheme)
        com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
            layer = backdropLayer,
            modifier = Modifier.matchParentSize(),
            shape = androidx.compose.ui.graphics.RectangleShape,
            blurRadius = tokens.blurRadiusDp.dp,
            tint = androidx.compose.ui.graphics.Color.White.copy(alpha = tokens.tintAlpha),
            legibilityColor = com.tabula.v3.ui.components.glassLegibilityColor(glassIntensity, isDarkTheme),
            highlightBrush = com.tabula.v3.ui.components.glassHighlightBrush(tokens, isDarkTheme),
            borderColor = androidx.compose.ui.graphics.Color.White.copy(alpha = tokens.brightEdgeAlpha),
            borderWidth = 0.8.dp,
            darkEdgeColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = tokens.darkEdgeAlpha),
            darkEdgeWidth = 1.2.dp
        ) {}
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        // 顶部栏内容 - r379：横向 padding 下放到两个分支，因为正常模式与选择模式
        // 末尾构件不同（44dp chip vs TextButton），光学补偿量也不同。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            if (isSelectionMode) {
                // r625：多选模式顶部栏整块抽顶层降寄存器。
                GallerySelectionBar(
                    selectableCount = selectableCount,
                    selectedCount = selectedCount,
                    allSelectedNow = allSelectedNow,
                    onExitSelection = onExitSelection,
                    onToggleSelectAll = onToggleSelectAll,
                    onOpenBulkActions = onOpenBulkActions,
                    textColor = textColor
                )
            } else {
                // ========== 正常模式顶部栏 ==========
                // task: gallery-scrolltop —— r294 口径：点顶部固定区回到最新（无可见控件、无涟漪）。
                // 只包标题行这一层（选择模式不包）；按钮自身 onClick 先消费点击，互不吞噬。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onScrollToTop() }
                ) {
                    // 标题（与底部切换器的「图库」同名：一个页面只有一个名字）
                    Text(
                        text = stringResource(R.string.deck_gallery_title),
                        color = textColor,
                        fontSize = LqFont.Display,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = PageInsets.CONTENT_HORIZONTAL)
                            .offset(x = PageInsets.GALLERY_TITLE_OFFSET)
                    )

                    // r573：按钮组抽顶层（寄存器降压）
                    GalleryTopActions(
                        hasHiddenAlbums = hasHiddenAlbums,
                        showHiddenAlbums = showHiddenAlbums,
                        onToggleShowHidden = onToggleShowHidden,
                        pendingCleanupCount = pendingCleanupCount,
                        onCleanupSourceImages = onCleanupSourceImages,
                        onSearchClick = onSearchClick,
                        onSettingsClick = onSettingsClick,
                        backdropLayer = backdropLayer,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = PageInsets.TOP_BAR_END_ACTION)
                    )
                }
            }
        }
    }
}
}

/**
 * r625：图库页多选模式顶部栏（关闭/标题/全选/操作）从 [GalleryTopBar] 整块抽出降寄存器
 * ——selection 组 6 个值不再全程存活于父作用域。行为一字未改。
 */
@Composable
private fun GallerySelectionBar(
    selectableCount: Int,
    selectedCount: Int,
    allSelectedNow: Boolean,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onOpenBulkActions: () -> Unit,
    textColor: Color
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = PageInsets.TOP_BAR_HORIZONTAL,
                end = PageInsets.TOP_BAR_END_SELECTION
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 左侧关闭按钮
        IconButton(
            onClick = {
                HapticFeedback.lightTap(context)
                onExitSelection()
            }
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.deck_gallery_selection_exit),
                tint = textColor,
                modifier = Modifier
                    .size(24.dp)
                    .offset(x = PageInsets.CLOSE_OFFSET)
            )
        }

        // 中间标题 - 使用 weight 避免重叠
        Text(
            text = stringResource(
                R.string.deck_gallery_selection_summary,
                selectableCount,
                selectedCount
            ),
            color = textColor,
            fontSize = LqFont.Callout,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            textAlign = TextAlign.Center
        )

        // 右侧按钮组
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 全选/取消全选
            val allSelected = allSelectedNow
            TextButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onToggleSelectAll()
                }
            ) {
                Text(
                    text = stringResource(
                        if (allSelected) R.string.deck_gallery_common_cancel
                        else R.string.deck_gallery_selection_select_all
                    ),
                    color = LqColor.AccentBlue,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium
                )
            }
            // 操作按钮
            TextButton(
                onClick = {
                    HapticFeedback.lightTap(context)
                    onOpenBulkActions()
                },
                enabled = selectedCount > 0
            ) {
                Text(
                    text = stringResource(R.string.deck_gallery_selection_actions),
                    color = if (selectedCount > 0) LqColor.AccentBlue else LqColor.secondaryText(),
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
