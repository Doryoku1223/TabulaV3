package com.tabula.v3.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.asViewerItem
import com.tabula.v3.ui.components.imageOrNull
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liangqing.photos.ocr.OcrIndexRepository
import com.liangqing.photos.vision.VisionIndexRepository
import com.liangqing.photos.vision.VisionQueryMap
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.FilterDock
import com.tabula.v3.ui.components.FilterSectionSpec
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerState
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * r555：全库照片搜索（图库顶栏放大镜进入）。
 *
 * 为什么要有这一页：r544 的文字搜索只能**在当前相册内**过滤 —— 用户在「相机」里搜
 * 「发票」，在「截图」里搜不到；而索引本身是全库一份。跨相册搜索就是把索引的能力
 * 原样交出来：一处输入，结果按来源相册分组，点开就是全屏查看器。
 *
 * 两条命中来源（与相册内搜索同一口径，别只留一条）：
 * - 文件名包含关键词；
 * - OCR 索引命中（[OcrIndexRepository.keysMatching]，SQL LIKE）。
 *
 * 视频不参与：索引本来就不认视频，文件名命中的视频塞进来只会让人以为「搜到了视频里的字」。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
fun PhotoSearchScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // r819（性能审计 §五）：搜索页入口图池改不可变（调用点复用已有的 mediaForAlbums）。
    images: ImmutableList<ImageFile>,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    // r874（用户拍板）：底部补分享 + 收藏（回收站/隔离区除外，那两个页面刻意不做）。
    val favPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    val shareViewer = com.tabula.v3.ui.components.rememberShareLauncher()
    val repository = remember(context) { OcrIndexRepository.of(context) }
    // r558：场景/物品标签库（另一套缓存，另一套识别器）。
    val visionRepository = remember(context) { VisionIndexRepository.of(context) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ImageFile>>(emptyList()) }
    // r556：OCR 命中的 key 单独留一份状态 —— 结果排序（文字命中优先）与「文字命中 M 张」
    // 计数都要它，放在 LaunchedEffect 里当局部变量就用不上了。
    var hitKeys by remember { mutableStateOf(emptySet<String>()) }
    // r690：key → OCR 全文（命中片段高亮用，只在搜索完成时批量取回）。
    var ocrTextByKey by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    /** 本轮查询的词（查看器片段高亮用，随搜索更新）。 */
    var searchTerms by remember { mutableStateOf<List<String>>(emptyList()) }
    // r558：场景标签命中的 key（「河流」→ river/water 等英文标签查到的）。
    var labelHitKeys by remember { mutableStateOf(emptySet<String>()) }
    var searching by remember { mutableStateOf(false) }
    var indexedCount by remember { mutableIntStateOf(0) }
    var viewer by remember { mutableStateOf<ViewerState?>(null) }
    // r675（用户拍板）：结果分类用底部筛选胶囊（与相册浏览器同位置/样式/交互）。
    var sourceFilter by rememberSaveable { mutableStateOf(SearchSource.ALL) }
    var tooShort by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        indexedCount = withContext(Dispatchers.IO) {
            runCatching { repository.indexedCount() }.getOrDefault(0)
        }
        // 进页即聚焦：跨相册搜索是「有明确目的」的动作，不该再让用户点一次输入框。
        runCatching { focusRequester.requestFocus() }
    }

    // 防抖 260ms：OCR 查的是全库，每敲一键都查会明显卡输入。
    LaunchedEffect(query, images) {
        // r675：全/半角与大小写归一；纯 ASCII 单字符不搜（噪声太大，只提示）。
        val q = normalizeSearchQuery(query)
        if (q.isEmpty()) {
            results = emptyList()
            hitKeys = emptySet()
            labelHitKeys = emptySet()
            tooShort = false
            searching = false
            return@LaunchedEffect
        }
        // r676：多词 AND —— 空格分词，每个词都要命中（文件名 / 原文 / 拼音 / 首字母 / 场景）。
        val terms = q.split(' ', '	').filter { it.isNotBlank() }
        // r690：提升为页面状态——查看器的命中片段条在 LaunchedEffect 之外渲染，要用同一份词。
        searchTerms = terms
        if (terms.isEmpty() || terms.any { !searchQueryLongEnough(it) }) {
            results = emptyList()
            hitKeys = emptySet()
            labelHitKeys = emptySet()
            tooShort = terms.isNotEmpty()
            searching = false
            return@LaunchedEffect
        }
        tooShort = false
        searching = true
        delay(260)
        val ocrHits = withContext(Dispatchers.IO) {
            runCatching { repository.search(terms) }.getOrDefault(emptyMap())
        }
        hitKeys = ocrHits.keys
        // r690（用户拍板：搜索片段高亮）：批量取回命中照片的 OCR 全文，查看器里展示命中片段。
        ocrTextByKey = withContext(Dispatchers.IO) {
            runCatching { repository.textsFor(ocrHits.keys) }.getOrDefault(emptyMap())
        }
        // r558：中文查询先展开成英文标签候选词（「河流」→ river/stream/water）再查标签库；
        // r676：多词按 AND（每个词都要在场景标签里命中）。
        val labelHits = withContext(Dispatchers.IO) {
            runCatching {
                visionRepository.search(terms.map { VisionQueryMap.expand(it) })
            }.getOrDefault(emptyMap())
        }
        labelHitKeys = labelHits.keys
        // r556/r676：排序规则在 PhotoSearchRanking；同档内按置信度，再按时间。
        results = withContext(Dispatchers.Default) {
            PhotoSearchRanking.rankScored(images, terms, ocrHits, labelHits)
        }
        searching = false
    }

    /** r675：按「来源」筛选后的结果（图片文字 / 场景互斥计数，文件名命中只出现在「全部」）。 */
    val filteredResults = remember(results, hitKeys, labelHitKeys, sourceFilter) {
        when (sourceFilter) {
            SearchSource.ALL -> results
            SearchSource.TEXT -> results.filter { it.key in hitKeys }
            SearchSource.SCENE -> results.filter { it.key in labelHitKeys && it.key !in hitKeys }
        }
    }
    /** 这批结果里有多少张是「照片文字命中」（文件名叫 A、内容也是 A 时只算一次）。 */
    val textHitCount = remember(filteredResults, hitKeys) { filteredResults.count { it.key in hitKeys } }
    /** r558：只被场景标签命中、不包含在文字命中里的张数（避免同一张被两个数字各算一次）。 */
    val labelHitCount = remember(filteredResults, hitKeys, labelHitKeys) {
        filteredResults.count { it.key in labelHitKeys && it.key !in hitKeys }
    }

    // 分组：按来源相册。**组序也跟着文字命中走** —— 组内首位是文字命中的组排前面，
    // 同档再按组里最新一张倒序（刚搜的词通常落在最近的照片上）。
    // 不这么做的话：Camera 全是文件名命中却因为张数多、时间新排在第一屏，用户翻半天
    // 才看到真正搜到字的那几张。
    val groups = remember(filteredResults, hitKeys, labelHitKeys) {
        PhotoSearchRanking.groupByAlbum(filteredResults, hitKeys, labelHitKeys)
    }
    // r675：底部筛选胶囊要真玻璃采样（与相册页同一套），否则只能退回手写玻璃。
    val dockLayer = rememberGraphicsLayer()
    var dockCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // task: a11y-dock —— 宽屏档（≥600dp）筛选胶囊会被抬到「状态栏高 + 8dp」，
    // 列表底部预留必须同步 +Δ，否则最后一行会被抬起来的胶囊压住。
    // 手机档 Δ 恒 0dp：contentPadding 与改造前逐像素一致。
    val dockBottomPadding = com.tabula.v3.ui.components.LqResponsive.bottomDockBottomPadding()
    val dockExtra = dockBottomPadding - 24.dp

    Box(modifier = Modifier.fillMaxSize().background(backgroundColor)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            SearchTopBar(
                query = query,
                onQueryChange = { query = it },
                onNavigateBack = onNavigateBack,
                cardColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                accentColor = accentColor,
                focusRequester = focusRequester,
                onSearch = { keyboard?.hide() }
            )

            when {
                query.trim().isEmpty() -> HintBlock(
                    title = if (indexedCount > 0) stringResource(R.string.search_title) else stringResource(R.string.search_index_missing_title),
                    detail = if (indexedCount > 0) {
                        // r559（夜班拍板）：场景识别的召回边界写进空态——只认 400 类粗粒度
                        // （河流/猫/车这类），中文映射表只覆盖高频词；提前说明省得用户
                        // 搜细粒度词（「我家猫」「喷泉」）无结果时以为功能坏了。
                        stringResource(R.string.search_hint_ready_detail, indexedCount)
                    } else {
                        stringResource(R.string.search_hint_no_index_detail)
                    },
                    secondaryTextColor = secondaryTextColor
                )

                tooShort -> HintBlock(
                    title = stringResource(R.string.search_too_short_title),
                    detail = stringResource(R.string.search_too_short_detail),
                    secondaryTextColor = secondaryTextColor
                )

                searching -> Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = accentColor)
                }

                results.isEmpty() -> HintBlock(
                    title = stringResource(R.string.search_no_result_title, query.trim()),
                    detail = if (indexedCount > 0) {
                        // r559（夜班拍板）：无结果时同时交代两条召回边界——视频不索引、
                        // 场景识别只认常见类别；否则用户把「搜不到」全归咎于 App 坏了。
                        stringResource(R.string.search_no_result_detail_indexed)
                    } else {
                        stringResource(R.string.search_no_result_detail_no_index)
                    },
                    secondaryTextColor = secondaryTextColor
                )

                filteredResults.isEmpty() -> HintBlock(
                    title = stringResource(R.string.search_filter_empty_title),
                    // task: plurals
                    detail = pluralStringResource(R.plurals.search_filter_empty_detail, results.size, results.size),
                    secondaryTextColor = secondaryTextColor
                )

                else -> {
                    Text(
                        // r556：把「文字命中」单列出来 —— 不然搜 IMG 看到一万七千张，
                        // 用户根本不知道索引到底认出了几张字。
                        text = when {
                            textHitCount > 0 && labelHitCount > 0 -> stringResource(
                                R.string.search_result_line_all,
                                filteredResults.size, textHitCount, labelHitCount, groups.size
                            )
                            textHitCount > 0 -> stringResource(
                                R.string.search_result_line_text,
                                filteredResults.size, textHitCount, groups.size
                            )
                            labelHitCount > 0 -> stringResource(
                                R.string.search_result_line_scene,
                                filteredResults.size, labelHitCount, groups.size
                            )
                            else -> stringResource(
                                R.string.search_result_line_plain,
                                filteredResults.size, groups.size
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp)
                    )
                    // r675：选了来源就把它亮在明处，可一键清掉（与相册浏览器筛选条一致）。
                    if (sourceFilter != SearchSource.ALL) {
                        Row(
                            Modifier.padding(start = 16.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.search_only_filter, stringResource(sourceFilter.labelRes)),
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cardColor)
                                    .clickable { sourceFilter = SearchSource.ALL }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    LazyVerticalGrid(
                        // r795：与相册宫格同一口径（宽屏 +1 列），原来写死 3 列。
                        columns = GridCells.Fixed(
                            com.tabula.v3.ui.components.LqResponsive.photoGridColumns(3)
                        ),
                        state = rememberLazyGridState(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 96.dp + dockExtra
                        ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .recordBackdrop(dockLayer, onCoordinates = { dockCoords = it })
                    ) {
                        groups.forEach { (albumName, items) ->
                            item(
                                key = "header-$albumName",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                AlbumGroupHeader(
                                    name = albumName,
                                    count = items.size,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor
                                )
                            }
                            items(items, key = { it.key }) { image ->
                                SearchThumb(
                                    image = image,
                                    onClick = {
                                        viewer = ViewerState(
                                            image = image,
                                            sourceRect = SourceRect(),
                                            batch = filteredResults,
                                            index = filteredResults.indexOf(image).coerceAtLeast(0)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // r675（用户拍板「筛选胶囊放到搜索结果底部，参考照片浏览器的位置/样式/交互」）：
        // 与相册/四清单同一个 FilterDock；来源 = 全部 / 图片文字 / 场景。
        if (query.trim().isNotEmpty() && results.isNotEmpty()) {
            val sourceLabels = SearchSource.entries.map { stringResource(it.labelRes) }
            val selectedSourceLabel = stringResource(sourceFilter.labelRes)
            FilterDock(
                activeCount = if (sourceFilter != SearchSource.ALL) 1 else 0,
                sections = listOf(
                    FilterSectionSpec(
                        label = stringResource(R.string.search_filter_section_source),
                        optionLabels = sourceLabels,
                        selectedLabel = selectedSourceLabel
                    ) { index -> sourceFilter = SearchSource.entries[index] }
                ).toImmutableList(),
                resultLine = stringResource(R.string.search_dock_result_line, filteredResults.size, results.size),
                onReset = { sourceFilter = SearchSource.ALL },
                backdropLayer = dockLayer,
                backdropCoordinates = dockCoords,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    // task: a11y-dock —— 手机档仍是 24dp（视觉零变化）；宽屏档由 LqResponsive 抬到
                    // 「状态栏高度 + 8dp」，把胶囊放回 a11y 可见区（根节点少算一条状态栏）。
                    .padding(bottom = dockBottomPadding)
            )
        }

        viewer?.let { state ->
            // r733（用户拍板共用查看器）：ViewerOverlay 退役，换 SwipeableViewerOverlay
            //（与图库/NAS/牌堆同一组件，手势/缩放/页码条全同款）。
            SwipeableViewerOverlay(
                viewerState = com.tabula.v3.ui.components.SwipeableViewerState(
                    items = state.batch.map { it.asViewerItem() },
                    initialIndex = state.index,
                    sourceRect = state.sourceRect
                ),
                onDismiss = { viewer = null },
            onShare = { item ->
                item.imageOrNull?.let { image -> shareViewer(listOf(com.tabula.v3.ui.components.ShareIntents.targetOf(image))) }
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
                onPageChange = { index ->
                    val next = state.batch.getOrNull(index)
                    if (next != null) viewer = state.copy(image = next, index = index)
                }
            )
            // r690（用户拍板：搜索片段高亮）：文字命中的照片在查看器顶部悬浮「命中片段」条，
            // 命中词高亮（AnnotatedString）。条挂在查看器之上、页码/详情胶囊之外。
            val text = ocrTextByKey[state.image.key]
            if (text != null && state.image.key in hitKeys) {
                val frag = PhotoSearchRanking.highlightFragment(text, searchTerms)
                if (frag.matchRanges.isNotEmpty()) {
                    val annotated = androidx.compose.ui.text.buildAnnotatedString {
                        var cursor = 0
                        frag.matchRanges.forEach { range ->
                            if (range.first > cursor) append(frag.fragment.substring(cursor, range.first))
                            pushStyle(
                                androidx.compose.ui.text.SpanStyle(
                                    color = accentColor,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                )
                            )
                            append(frag.fragment.substring(range.first, range.last + 1))
                            pop()
                            cursor = range.last + 1
                        }
                        if (cursor < frag.fragment.length) append(frag.fragment.substring(cursor))
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 56.dp, start = 20.dp, end = 20.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardColor.copy(alpha = 0.92f))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            annotated,
                            fontSize = LqFont.Caption,
                            lineHeight = 18.sp,
                            color = textColor,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onNavigateBack: () -> Unit,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    focusRequester: FocusRequester,
    onSearch: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNavigateBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.search_back),
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(cardColor)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.7f),
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor.copy(alpha = 0.6f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSearch = { onSearch() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.search_clear),
                        tint = secondaryTextColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumGroupHeader(
    name: String,
    count: Int,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = LqFont.Body
            ),
            color = textColor.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = pluralStringResource(R.plurals.search_album_count, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun SearchThumb(
    image: ImageFile,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(image.uri)
            .crossfade(120)
            .build(),
        contentDescription = image.displayName,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
    )
}

@Composable
private fun HintBlock(
    title: String,
    detail: String,
    secondaryTextColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 40.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = secondaryTextColor.copy(alpha = 0.9f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        JustifiedText(detail = detail, color = secondaryTextColor)
    }
}

@Composable
private fun JustifiedText(detail: String, color: Color) {
    com.tabula.v3.ui.components.JustifiedNoteText(
        text = detail,
        color = color,
        style = MaterialTheme.typography.bodySmall
    )
}

/** r675：搜索结果的来源分类（文件名命中只出现在「全部」）。 */
private enum class SearchSource(@StringRes val labelRes: Int) {
    ALL(R.string.search_source_all),
    TEXT(R.string.search_source_text),
    SCENE(R.string.search_source_scene)
}

/** r675：全/半角、大小写归一 —— OCR 存的是原文，用户输入常与识别结果只差全半角。 */
private fun normalizeSearchQuery(raw: String): String =
    java.text.Normalizer.normalize(raw.trim(), java.text.Normalizer.Form.NFKC).lowercase()

/** 纯 ASCII 单字符噪声太大；中文单字可能就有意义（如「猫」）。 */
private fun searchQueryLongEnough(q: String): Boolean =
    q.any { it.code > 0x7F } || q.length >= 2
