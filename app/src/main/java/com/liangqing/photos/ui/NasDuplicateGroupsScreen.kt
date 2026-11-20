package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.data.repository.NasContentCheck
import com.tabula.v3.data.repository.NasDuplicatePolicy
import com.tabula.v3.ui.components.BatchActionBar
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerSwipeHints
import com.tabula.v3.ui.components.lqCardColor
import com.tabula.v3.ui.components.lqScreenBackground
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * r644（用户要求「用方便我人工来检查的方式显示重复」）：NAS 重复页改成**按组对照**。
 *
 * 旧页是「一条 = 一个冗余副本」的平铺清单：同组的几份虽然相邻，但看不出是一组的，
 * 也看不到保留的是哪份、每份多大、多少像素。用户要的是「每组几张放到一起，缩略图 /
 * 位置 / 大小 / 分辨率都在，我来选留哪份」。
 *
 * 现在每组一张卡：组头（份数 · 单份大小 · 可释放 · 内容校验结论）+ 组内每份一行
 * （缩略图 / 文件名 / 完整路径 / 大小 / 分辨率 / 保留勾选）+ 组级动作
 * （校验内容 / 保留这份，其余移隔离）。
 *
 * 判定口径（r644 修正文案）：先按**大小**分组，再按点「校验内容」后的**首尾抽样摘要**
 * 判断是否内容一致；没校验过的组只保证大小相同。红线不变：只 MOVE 进隔离区，不删除。
 */

private data class DuplicateGroupView(
    val members: List<NasDuplicatePolicy.Entry>,
    val startIndex: Int,
    val sourceRect: SourceRect,
    val canQuarantine: Boolean
)

@Suppress("ModifierMissing", "ComposeModifierMissing") // 页面级根组件，导航直调不传 modifier
@Composable
fun NasDuplicateCollectionScreen(onBack: () -> Unit) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.loadNasDuplicates() }
    val groups = vm.nasDuplicateGroups
    val verify = vm.dupVerify
    val verdicts = vm.dupGroupVerdicts
    val imageSizes = vm.dupImageSizes

    // r663（用户：「我自己可以选择，保留一份、还是两份或者是多份」）：
    // 每组保留集（键 = 单份字节数，分组本就按 size 唯一）；缺省 = 路径序第一份。
    var keepPaths by remember(groups) { mutableStateOf<Map<Long, Set<String>>>(emptyMap()) }
    fun keepOf(group: com.tabula.v3.data.repository.NasDuplicatePolicy.Group): Set<String> =
        keepPaths[group.sizeBytes]
            ?: com.liangqing.photos.deck.NasDuplicateKeepPlan.defaultKeep(group)
    var refreshing by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<DuplicateGroupView?>(null) }
    // r673：详情入口移到顶栏图标，展开态提升到页面级。
    var showTopDetail by remember { mutableStateOf(false) }

    // r650 / r651（用户：「筛选功能要和其他相册对齐」）：筛选改走**相册页同款底部 Dock 胶囊**
    // （FilterDock + 半屏面板），不再自写一排 chip。类型仍在组内过滤，一组剩不足 2 份整组隐藏；
    // 另加「排序」维度（可释放 / 单份最大 / 份数最多），让最该先处理的那组排在最前。
    var typeFilter by remember { mutableStateOf(com.liangqing.photos.deck.NasDuplicateTypeFilter.ALL) }
    var sortMode by remember { mutableStateOf(com.liangqing.photos.deck.NasDuplicateSort.WASTED) }
    val visibleGroups = remember(groups, typeFilter, sortMode, verdicts) {
        val sorted = sortMode.apply(
            com.liangqing.photos.deck.NasDuplicateTypeFiltering.apply(groups, typeFilter)
        )
        // r663：内容不同的组排最前 —— 这几组最需要人工看一眼，别藏在列表深处。
        val (differs, rest) = sorted.partition {
            verdicts[it.sizeBytes] == NasContentCheck.Verdict.DIFFERS
        }
        differs + rest
    }

    // r651（用户：「要有批量处理重复照片的功能」）：多选若干组，一次处置。
    var selectionMode by remember { mutableStateOf(false) }
    var selectedSizes by remember { mutableStateOf<Set<Long>>(emptySet()) }
    // 批量处置后快照会重盘（组的 sizeBytes 可能消失），选择集要跟着收缩，避免把已消失的组算进去。
    LaunchedEffect(groups) {
        val alive = groups.map { it.sizeBytes }.toSet()
        selectedSizes = selectedSizes.intersect(alive)
        if (groups.isEmpty()) selectionMode = false
    }
    val selectedGroups = remember(groups, selectedSizes) {
        groups.filter { it.sizeBytes in selectedSizes }
    }
    // r673：长按组卡 = 进入多选并勾上这一组（与四清单/相册长按进选择同一习惯）。
    val enterSelectionFor: (Long) -> Unit = { sizeBytes ->
        if (!selectionMode) selectionMode = true
        selectedSizes = selectedSizes + sizeBytes
    }
    // 整组都不要 / 批量整组都不要的确认目标（这些动作一份不留，必须二次确认）。
    var wholeGroupTarget by remember { mutableStateOf<com.tabula.v3.data.repository.NasDuplicatePolicy.Group?>(null) }
    var batchWholeGroupConfirm by remember { mutableStateOf(false) }
    // r663：内容不同的组做「移走其余」时也要二次确认（隔离可还原，但先提醒逐张看过）。
    var differsGroupTarget by remember { mutableStateOf<com.tabula.v3.data.repository.NasDuplicatePolicy.Group?>(null) }
    var batchDiffersConfirm by remember { mutableStateOf(false) }

    // r663（用户拍板：进页自动校验 + 结果持久化）：进入页面即校验还没有结论的组；
    // 结论按签名持久化，文件没变时这里空转。离开页面不打断，回来会续跑剩下的。
    LaunchedEffect(groups) {
        if (groups.isNotEmpty()) vm.autoVerifyUnchecked(groups)
    }

    // r657（用户：「底部筛选胶囊的 UI 和其他页面的没有统一」）：根因是这一页没给 FilterDock
    // 录制背后内容，只能走 AdaptiveGlass 手写兑底 —— 其它浏览器页传的是真 backdrop 玻璃。
    // 这里补上与相册页同一套录制（`rememberGraphicsLayer` + `recordBackdrop`）。
    val dockBackdropLayer = rememberGraphicsLayer()
    var dockBackdropCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val isDark = LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDark)
    val secondaryTextColor = LqColor.secondaryText()
    val cardColor = lqCardColor(isDark)
    val copies = remember(visibleGroups) {
        com.liangqing.photos.deck.NasDuplicateTypeFiltering.redundantCount(visibleGroups)
    }

    val onRefresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                val started = System.currentTimeMillis()
                runCatching { vm.scanAndPlan(); vm.awaitScanSettled() }
                vm.loadNasDuplicates(force = true)
                val elapsed = System.currentTimeMillis() - started
                if (elapsed < 600L) delay(600L - elapsed)
                refreshing = false
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(lqScreenBackground(isDark, LqColor.background(isDark)))
            .statusBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            // r673（用户：「选择/刷新按钮删掉；长按组卡进选择；下拉刷新；详情和重新校验做成图标放右上角」）：
            // 与四清单/隔离区同款 —— 常态：返回 | 标题 | ⓘ 详情 | ✓ 重新校验（都靠右、22dp 同规格）；
            // 选择态：✕ 取消 | 已选 N 组 | 全选。刷新改走下加拉刷新（PullRefreshGrid）。
            if (selectionMode) {
                val allSelected = visibleGroups.isNotEmpty() &&
                    visibleGroups.all { it.sizeBytes in selectedSizes }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = PageInsets.TOP_BAR_HORIZONTAL),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        selectionMode = false
                        selectedSizes = emptySet()
                    }) {
                        Icon(
                            Icons.Rounded.Close,
                            "取消",
                            tint = textColor,
                            modifier = Modifier
                                .size(24.dp)
                                .offset(x = PageInsets.CLOSE_OFFSET)
                        )
                    }
                    Text(
                        "已选 ${selectedSizes.size} 组",
                        color = textColor,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (allSelected) "取消全选" else "全选",
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                selectedSizes = if (allSelected) emptySet()
                                else visibleGroups.mapTo(HashSet()) { it.sizeBytes }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = PageInsets.TOP_BAR_HORIZONTAL),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            "返回",
                            tint = textColor,
                            modifier = Modifier.size(24.dp).offset(x = PageInsets.ARROW_BACK_OFFSET)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "NAS 重复",
                            color = textColor,
                            fontSize = LqFont.Title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // 详情 / 重新校验：图标规格与四清单顶栏搜索图标一致（22dp、textColor、IconButton）。
                    IconButton(onClick = { showTopDetail = !showTopDetail }) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = if (showTopDetail) "收起详情" else "详情",
                            tint = textColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { vm.verifyDuplicateGroups(visibleGroups) },
                        enabled = !verify.running && visibleGroups.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "重新校验",
                            tint = if (verify.running) secondaryTextColor else textColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (groups.isNotEmpty()) {
                // r663（设计稿方案 B）：标题不再截断 —— 组数/副本/可释放收成一条状态条，
                // 自动校验进度紧随其后。两行固定不滚动，滚列表时仍看得见。
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL)
                ) {
                    // r673（用户：「详情弄成图标，放到顶部右上角」）：统计行只留统计，
                    // 展开态紧跟其后（触发器在顶栏 ⓘ）。
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            buildAnnotatedString {
                                withStyle(
                                    SpanStyle(color = textColor, fontWeight = FontWeight.Medium)
                                ) { append("${visibleGroups.size} 组") }
                                withStyle(SpanStyle(color = secondaryTextColor)) {
                                    append(
                                        " · $copies 个副本 · 可释放 " +
                                            formatBytes(
                                                com.liangqing.photos.deck.NasDuplicateTypeFiltering
                                                    .releasableBytes(visibleGroups)
                                            )
                                    )
                                }
                            },
                            fontSize = LqFont.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (showTopDetail) {
                        val loadedText = vm.nasDupLoadedAt?.let { millis ->
                            "盘点于 " + java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(millis)) + "。"
                        }.orEmpty()
                        com.tabula.v3.ui.components.InfoDetailBody(
                            text = "判定口径：先按文件大小分组（≥ 1 MB、≥ 2 份），再对每份取头 256 KB + 尾 256 KB 算 SHA-256。" +
                                "进页自动校验；结论按文件版本记住，文件没变不重复跑。" + loadedText,
                            horizontalPadding = 0.dp
                        )
                    }
                    val checked = verdicts.size
                    val differsCount = verdicts.values.count { it == NasContentCheck.Verdict.DIFFERS }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                verify.running -> "后台校验内容 ${verify.done} / ${verify.total} 组…"
                                checked > 0 && differsCount > 0 -> "已校验 $checked 组 · 内容不同 $differsCount 组"
                                checked > 0 -> "已校验 $checked 组"
                                else -> "将自动校验内容（首尾各 256 KB）"
                            },
                            color = if (differsCount > 0 && !verify.running) Color(0xFFFF9500) else secondaryTextColor,
                            fontSize = LqFont.Caption,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // r673（用户：「下拉就是刷新，操作逻辑和动画、UI 和其他浏览器页面保持一致」）：
            // 与四清单/隔离区共用 PullRefreshGrid；原顶栏刷新按钮删除。
            com.tabula.v3.ui.components.PullRefreshGrid(
                refreshing = refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f)
            ) {
            if (visibleGroups.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        icon = Icons.Outlined.Image,
                        title = when {
                            vm.nasDupLoading -> "正在读上次扫描的快照…"
                            // r650：有数据但被筛选筛空时说清楚原因，别让人以为扫描没扫到。
                            groups.isNotEmpty() -> "当前筛选（${typeFilter.label}）下没有重复文件。切到「全部」能看到 ${groups.size} 组。"
                            else -> "上次扫描的快照里没有发现同大小 ≥1 MB 的重复文件。回「NAS 同步」扫描一次再来看。"
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .recordBackdrop(dockBackdropLayer, onCoordinates = { dockBackdropCoords = it }),
                    contentPadding = PaddingValues(
                        start = PageInsets.CONTENT_HORIZONTAL,
                        end = PageInsets.CONTENT_HORIZONTAL,
                        top = 4.dp,
                        bottom = if (selectionMode) 120.dp else 96.dp
                    ),
                    // 底部留白：筛选胶囊 / 批量操作条都是悬浮的，列表要能滚到它们上方。
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    vm.dupActionMessage?.let { message ->
                        item(key = "receipt") {
                            Text(
                                message,
                                color = secondaryTextColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            )
                        }
                    }
                    vm.dupQuarantineProgress?.let { (done, total) ->
                        item(key = "progress") {
                            Text(
                                "正在移入隔离区 $done / $total …",
                                color = LqColor.AccentBlue,
                                fontSize = LqFont.Caption,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    items(items = visibleGroups, key = { it.sizeBytes }) { group ->
                        val members = remember(group) { group.members.filter { it.path.isNotBlank() } }
                        val keptPaths = keepOf(group)
                        val victims = com.liangqing.photos.deck.NasDuplicateKeepPlan.victimsOf(group, keptPaths)
                        val groupVerdict = verdicts[group.sizeBytes]
                        DuplicateGroupCard(
                            group = group,
                            members = members,
                            index = visibleGroups.indexOf(group),
                            verdict = groupVerdict,
                            dimensions = imageSizes,
                            verifying = verify.running,
                            keptPaths = keptPaths,
                            selectable = selectionMode,
                            selected = group.sizeBytes in selectedSizes,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            cardColor = cardColor,
                            onToggleSelect = {
                                selectedSizes = if (group.sizeBytes in selectedSizes) {
                                    selectedSizes - group.sizeBytes
                                } else {
                                    selectedSizes + group.sizeBytes
                                }
                            },
                            onToggleKeep = { path ->
                                // r663：多选态也允许改「保留哪份」——批量执行按各组所选走。
                                keepPaths = keepPaths + (group.sizeBytes to
                                    com.liangqing.photos.deck.NasDuplicateKeepPlan.toggle(keptPaths, path))
                            },
                            onVerify = { vm.verifyDuplicateGroups(listOf(group)) },
                            onOpen = { entry, rect ->
                                viewing = DuplicateGroupView(
                                    members = members,
                                    startIndex = members.indexOf(entry).coerceAtLeast(0),
                                    sourceRect = rect,
                                    canQuarantine = groupVerdict != NasContentCheck.Verdict.DIFFERS
                                )
                            },
                            onQuarantine = {
                                if (victims.isNotEmpty()) {
                                    // r663：内容不同的组开放同款动作，但先二次确认。
                                    if (groupVerdict == NasContentCheck.Verdict.DIFFERS) {
                                        differsGroupTarget = group
                                    } else {
                                        vm.quarantineDuplicatePaths(victims)
                                    }
                                }
                            },
                            // r651：整组都不要 —— 这一组每份都移隔离，一份不留（二次确认）。
                            onQuarantineAll = { wholeGroupTarget = group },
                            // r668：全部保留 = 记录并移出清单（可撤销）。
                            onKeepAll = { vm.keepDuplicateGroups(listOf(group)) },
                            // r673：长按组卡进多选。
                            onLongPressSelect = { enterSelectionFor(group.sizeBytes) }
                        )
                    }
                    item(key = "footer") {
                        Column(Modifier.fillMaxWidth()) {
                            // r668：已「整组保留」的组可在这里撤销（否则会一直隐藏）。
                            if (vm.dupKeptCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "已保留 ${vm.dupKeptCount} 组（不在清单里）",
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Micro
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "撤销",
                                        color = LqColor.AccentBlue,
                                        fontSize = LqFont.Caption,
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { vm.clearKeptDuplicateGroups() }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            // r668（用户：「底部小字备注两边边距有问题」）：与卡片同一列宽（contentPadding 12/20）
                            // 之外不再叠加内边距，并改两端对齐，视觉上左右齐边。
                            com.tabula.v3.ui.components.JustifiedNoteText(
                                text = "隔离 = 把冗余副本搬进 NAS 隔离区（可在隔离区放回），不删除任何文件。" +
                                    "彻底删除需你自己在 NAS 的 App / 网页里做。",
                                color = secondaryTextColor,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = LqFont.Caption,
                                    lineHeight = 17.sp
                                ),
                                modifier = Modifier.padding(top = 4.dp).navigationBarsPadding()
                            )
                        }
                    }
                }
            }
            }
        }
        // ===== 底部：筛选胶囊（浏览态） / 批量操作条（选择态） =====
        if (visibleGroups.isNotEmpty()) {
            if (selectionMode) {
                // 批量条：两种意图分开写 —— 「保留所选」与「全组都不要」不是同一件事，
                // 后者一份不留，所以走确认框。
                // r663：批量「保留」按每组自己的保留集（可 1~N 份）执行，不再固定各留一份。
                val batchVictims = remember(selectedGroups, keepPaths) {
                    selectedGroups.flatMap {
                        com.liangqing.photos.deck.NasDuplicateKeepPlan.victimsOf(it, keepOf(it))
                    }
                }
                val anyDiffers = remember(selectedGroups, verdicts) {
                    selectedGroups.any { verdicts[it.sizeBytes] == NasContentCheck.Verdict.DIFFERS }
                }
                val allCount = remember(selectedGroups) {
                    com.liangqing.photos.deck.NasDuplicateBatchPlan.memberCount(selectedGroups)
                }
                // r657（用户：「多选后底部的处理按钮外面有个边框，边框在浅色、深色下都看不清」）：
                // 原来是自己写的圆角卡片 + 两枚 LqButton，Secondary 那枚的描边在玻璃底上直接消失。
                // 换相册页/四清单/隔离区/回收站同一个 `BatchActionBar`（渐变底 + 图标纵排，无描边）。
                BatchActionBar(
                    summary = if (selectedGroups.isEmpty()) {
                        "点组卡片选择要处理的组"
                    } else {
                        "已选 ${selectedGroups.size} 组 · 共 $allCount 份 · 将移走 ${batchVictims.size} 份"
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    BatchActionItem(
                        icon = Icons.Rounded.DoneAll,
                        label = if (batchVictims.isEmpty() && selectedGroups.isNotEmpty()) "全部保留" else "保留所选",
                        tint = if (selectedGroups.isEmpty()) secondaryTextColor else LqColor.AccentBlue,
                        onClick = {
                            when {
                                selectedGroups.isEmpty() || vm.nasDupLoading -> Unit
                                // r668：所选组全部已勾保留 = 整组保留（记录并移出清单）。
                                batchVictims.isEmpty() -> {
                                    vm.keepDuplicateGroups(selectedGroups)
                                    selectedSizes = emptySet()
                                }
                                anyDiffers -> batchDiffersConfirm = true
                                else -> vm.quarantineDuplicatePaths(batchVictims)
                            }
                        }
                    )
                    BatchActionItem(
                        icon = Icons.Rounded.DeleteForever,
                        label = "全组都不要",
                        tint = if (allCount == 0) secondaryTextColor else Color(0xFFFF453A),
                        onClick = { if (allCount > 0) batchWholeGroupConfirm = true }
                    )
                }
            } else {
                com.tabula.v3.ui.components.FilterDock(
                    activeCount = (if (typeFilter != com.liangqing.photos.deck.NasDuplicateTypeFilter.ALL) 1 else 0) +
                        (if (sortMode != com.liangqing.photos.deck.NasDuplicateSort.WASTED) 1 else 0),
                    sections = listOf(
                        com.tabula.v3.ui.components.FilterSectionSpec(
                            label = "类型",
                            optionLabels = com.liangqing.photos.deck.NasDuplicateTypeFilter.values().map { it.label },
                            selectedLabel = typeFilter.label
                        ) { index ->
                            typeFilter = com.liangqing.photos.deck.NasDuplicateTypeFilter.values()[index]
                        },
                        com.tabula.v3.ui.components.FilterSectionSpec(
                            label = "排序",
                            optionLabels = com.liangqing.photos.deck.NasDuplicateSort.values().map { it.label },
                            selectedLabel = sortMode.label
                        ) { index ->
                            sortMode = com.liangqing.photos.deck.NasDuplicateSort.values()[index]
                        }
                    ),
                    resultLine = "结果 ${visibleGroups.size} 组 · 原共 ${groups.size} 组",
                    onReset = {
                        typeFilter = com.liangqing.photos.deck.NasDuplicateTypeFilter.ALL
                        sortMode = com.liangqing.photos.deck.NasDuplicateSort.WASTED
                    },
                    // r657：不传 containerColor / textColor —— 相册页与图集页都用 FilterDock
                    // 的默认值（面板 = MaterialTheme.surface，胶囊 = 同一套玻璃 token），
                    // 只有这一页传了卡片色，于是底部胶囊与其它页漂开。
                    backdropLayer = dockBackdropLayer,
                    backdropCoordinates = dockBackdropCoords,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                )
            }
        }

        // ===== 确认框：整组都不要（一次 / 批量） =====
        wholeGroupTarget?.let { target ->
            com.tabula.v3.ui.components.LqConfirmDialog(
                title = "整组都不要？",
                text = "这一组的 ${target.members.size} 份全部移入 NAS 隔离区，一份不留。" +
                    "隔离可放回，不会永久删除。可释放 ${formatBytes(target.sizeBytes * target.members.size)}。",
                confirmText = "全部移隔离",
                cancelText = "取消",
                isDestructive = true,
                onConfirm = {
                    vm.quarantineDuplicateWholeGroup(target)
                    wholeGroupTarget = null
                    selectedSizes = selectedSizes - target.sizeBytes
                },
                onDismiss = { wholeGroupTarget = null }
            )
        }
        if (batchWholeGroupConfirm) {
            val allBytes = com.liangqing.photos.deck.NasDuplicateBatchPlan.allBytes(selectedGroups)
            com.tabula.v3.ui.components.LqConfirmDialog(
                title = "已选 ${selectedGroups.size} 组全部移隔离？",
                text = "所选每组的所有副本都移入 NAS 隔离区，一份不留，共 " +
                    "${com.liangqing.photos.deck.NasDuplicateBatchPlan.memberCount(selectedGroups)} 份 · " +
                    formatBytes(allBytes) + "。隔离可放回，不会永久删除。",
                confirmText = "全部移隔离",
                cancelText = "取消",
                isDestructive = true,
                onConfirm = {
                    vm.quarantineDuplicateWholeGroups(selectedGroups)
                    batchWholeGroupConfirm = false
                    selectedSizes = emptySet()
                },
                onDismiss = { batchWholeGroupConfirm = false }
            )
        }

        // r663（用户：内容不同的组也要能处理 —— 保留 1~N 份、其余移走）：二次确认。
        differsGroupTarget?.let { target ->
            val victims = com.liangqing.photos.deck.NasDuplicateKeepPlan
                .victimsOf(target, keepOf(target))
            com.tabula.v3.ui.components.LqConfirmDialog(
                title = "这组内容不同，仍要移走 ${victims.size} 份？",
                text = "保留 ${com.liangqing.photos.deck.NasDuplicateKeepPlan.memberCount(target) - victims.size} 份，" +
                    "其余 ${victims.size} 份移入 NAS 隔离区（可放回）。首尾抽样判为内容不同 —— " +
                    "它们可能不是同一张照片，删除前请逐张确认。",
                confirmText = "移入隔离区",
                cancelText = "取消",
                isDestructive = true,
                onConfirm = {
                    vm.quarantineDuplicatePaths(victims)
                    differsGroupTarget = null
                },
                onDismiss = { differsGroupTarget = null }
            )
        }
        if (batchDiffersConfirm) {
            val victims = selectedGroups.flatMap {
                com.liangqing.photos.deck.NasDuplicateKeepPlan.victimsOf(it, keepOf(it))
            }
            com.tabula.v3.ui.components.LqConfirmDialog(
                title = "所选里有内容不同的组，仍要移走 ${victims.size} 份？",
                text = "按各组所选保留，其余 ${victims.size} 份移入 NAS 隔离区（可放回）。" +
                    "其中内容不同的组可能不是同一张照片，删除前请逐组确认。",
                confirmText = "移入隔离区",
                cancelText = "取消",
                isDestructive = true,
                onConfirm = {
                    vm.quarantineDuplicatePaths(victims)
                    batchDiffersConfirm = false
                    selectedSizes = emptySet()
                },
                onDismiss = { batchDiffersConfirm = false }
            )
        }
    }

    // 查看器：按组内顺序翻页，信息面板里有完整路径与大小。
    viewing?.let { view ->
        val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = view.startIndex,
                sourceRect = view.sourceRect,
                remoteItems = view.members.map { member ->
                    val url = runCatching { vm.urlFor(member.path) }.getOrNull() ?: ""
                    RemoteViewerEntry(
                        key = member.path,
                        displayName = member.displayName,
                        url = url,
                        authHeader = vm.authHeader(),
                        facts = FileFacts(
                            name = member.displayName,
                            sizeBytes = member.sizeBytes,
                            modifiedMillis = null,
                            folder = folderTail(member.path, isFilePath = true),
                            path = member.path
                        ),
                        preview = cachedThumbnail(url, targetPx.toInt())
                    )
                }
            ),
            onDismiss = { viewing = null },
            swipeHints = ViewerSwipeHints.NasQuarantine,
            // 只有「同一份的确信度足够」的组才允许上滑隔离；内容不同的组不挂动作。
            onDeleteEntry = if (view.canQuarantine) {
                { entry: RemoteViewerEntry -> vm.quarantineDuplicatePaths(listOf(entry.key)) }
            } else null
        )
    }
}

@Composable
private fun DuplicateGroupCard(
    group: NasDuplicatePolicy.Group,
    members: List<NasDuplicatePolicy.Entry>,
    index: Int,
    verdict: NasContentCheck.Verdict?,
    dimensions: Map<String, Pair<Int, Int>>,
    verifying: Boolean,
    keptPaths: Set<String>,
    textColor: Color,
    secondaryTextColor: Color,
    cardColor: Color,
    onToggleKeep: (String) -> Unit,
    onVerify: () -> Unit,
    onOpen: (NasDuplicatePolicy.Entry, SourceRect) -> Unit,
    onQuarantine: () -> Unit,
    /** r651：批量选择态 —— 组卡头部出现勾选圈，整卡点击改为「选中/取消」。 */
    selectable: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    /** r651：整组都不要 —— 这一组每份都移隔离，一份不留。 */
    onQuarantineAll: () -> Unit = {},
    /** r668：全部保留 —— 组从清单移出并持久化（可撤销）。 */
    onKeepAll: () -> Unit = {},
    /** r673（用户：「长按组卡片进入选择界面」）：长按任一位置 = 进入多选并选中本组。 */
    onLongPressSelect: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            // r673：长按整卡进选择；选择态下点卡面切换选中（子行仍各自响应查看/保留）。
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (selectable) onToggleSelect() },
                onLongClick = { onLongPressSelect() }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (selectable) {
                // r652（用户：「多选组的小圆点在左上角，很小，不统一」）：换相册/图库多选同款
                // 24dp 实心圆（MediaBrowser r542 口径：选中蓝底白勾、未选白圆带阴影）。
                // 原写法 20dp size 里还吃 6dp padding，实绘只有 14dp —— 这是「很小」的根因。
                // 浅色玻璃卡上白 90% 圆会融底（r640/r641 三连踩同族）：未选态补一道灰蓝细边。
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(24.dp)
                        .shadow(2.dp, CircleShape)
                        .background(
                            color = if (selected) LqColor.AccentBlue else Color.White.copy(alpha = 0.9f),
                            shape = CircleShape
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) Color.Transparent
                            else Color(0xFF7C8698).copy(alpha = 0.55f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // 透明图标只为保留无障碍描述节点；未选态视觉是空白圈，与相册多选一致。
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = if (selected) "已选中这一组" else "选中这一组",
                        tint = if (selected) Color.White else Color.Transparent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                "第 ${index + 1} 组",
                color = textColor,
                fontSize = LqFont.Body,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            VerdictBadge(verdict = verdict, verifying = verifying)
            Spacer(Modifier.weight(1f))
            Text(
                "可释放 ${formatBytes(group.wastedBytes)}",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
        Text(
            "${members.size} 份 · 每份 ${formatBytes(group.sizeBytes)}",
            color = secondaryTextColor,
            fontSize = LqFont.Caption
        )
        Spacer(Modifier.height(4.dp))

        members.forEach { member ->
            DuplicateMemberRow(
                entry = member,
                isKept = member.path in keptPaths,
                dimensions = dimensions[member.path],
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                // r663：多选态也允许改「保留哪份」——批量执行按各组所选走。
                onKeep = { onToggleKeep(member.path) },
                onOpen = { rect -> onOpen(member, rect) },
                // r673：长按成员行同样进多选（触摸面积主要在行上）。
                onLongPress = onLongPressSelect
            )
        }

        Spacer(Modifier.height(2.dp))
        // r668（用户：「选中同组所有照片，整组保留不起作用」）：全部勾保留 = 一个决定 ——
        // 组从清单消失并持久化（VM 里记签名），不再只是把按钮置灰。
        val victims = com.liangqing.photos.deck.NasDuplicateKeepPlan.victimsOf(group, keptPaths)
        val movingColor = if (verdict == NasContentCheck.Verdict.DIFFERS) Color(0xFFFF9500) else LqColor.AccentBlue
        Text(
            com.liangqing.photos.deck.NasDuplicateKeepPlan.actionLabel(group, keptPaths) +
                "（点每行右侧圆圈调整保留）",
            color = secondaryTextColor,
            fontSize = LqFont.Micro,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
        )
        // r668（用户：「三个按钮没有框子，不好看」）：三枚带描边的等宽按钮（12dp 小胶囊语言）。
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GroupActionChip(
                text = "校验内容",
                color = if (verifying) secondaryTextColor else LqColor.AccentBlue,
                enabled = !verifying,
                onClick = onVerify,
                modifier = Modifier.weight(1f)
            )
            GroupActionChip(
                text = if (victims.isEmpty()) "全部保留" else "执行保留",
                color = if (victims.isEmpty()) LqColor.AccentBlue else movingColor,
                enabled = true,
                onClick = { if (victims.isEmpty()) onKeepAll() else onQuarantine() },
                modifier = Modifier.weight(1f)
            )
            GroupActionChip(
                text = "整组都不要",
                color = Color(0xFFFF453A),
                enabled = members.isNotEmpty(),
                onClick = onQuarantineAll,
                modifier = Modifier.weight(1f)
            )
        }
        if (verdict == NasContentCheck.Verdict.DIFFERS) {
            // r669（用户：「三个按钮下面的备注小字页边距还没处理」）：与卡片正文同宽、两端对齐，
            // 首行右缘也齐卡边，不再参差。
            com.tabula.v3.ui.components.JustifiedNoteText(
                text = "这几份内容不同（首尾 256KB 摘要不一致）。移入隔离区可放回，但删除前请逐张看一遍。",
                color = Color(0xFFFF9500),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = LqFont.Micro,
                    lineHeight = 15.sp
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

/** r668：组卡底部的等宽描边按钮（走 LqButton，遵守按钮统一护栏）。 */
@Composable
private fun GroupActionChip(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    com.tabula.v3.ui.components.LqButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
        enabled = enabled,
        textColorOverride = color,
        // r669：三枚并排在 400dp 真机上「整组都不要」曾折成两行 —— 单行硬约束 + 8dp 内边距。
        singleLine = true,
        horizontalPadding = 8.dp
    )
}

@Composable
private fun VerdictBadge(verdict: NasContentCheck.Verdict?, verifying: Boolean) {
    val (label, color) = when {
        verifying && verdict == null -> "校验中…" to LqColor.secondaryText()
        verdict == NasContentCheck.Verdict.SAME -> "首尾抽样一致" to com.tabula.v3.ui.theme.TabulaColors.SuccessGreen
        verdict == NasContentCheck.Verdict.DIFFERS -> "内容不同" to Color(0xFFFF9500)
        verdict == NasContentCheck.Verdict.UNKNOWN -> "校验失败 · 未知" to LqColor.secondaryText()
        else -> "仅大小相同" to LqColor.secondaryText()
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(label, color = color, fontSize = LqFont.Micro, maxLines = 1)
    }
}

@Composable
private fun DuplicateMemberRow(
    entry: NasDuplicatePolicy.Entry,
    isKept: Boolean,
    dimensions: Pair<Int, Int>?,
    textColor: Color,
    secondaryTextColor: Color,
    onKeep: () -> Unit,
    onOpen: (SourceRect) -> Unit,
    /** r673：长按这一行也进选择（触摸区域主要在成员行上）。 */
    onLongPress: (() -> Unit)? = null
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    var rect by remember(entry.path) { mutableStateOf(SourceRect()) }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onKeep() },
                onLongClick = { onLongPress?.invoke() }
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInRoot()
                    rect = SourceRect(
                        x = bounds.left,
                        y = bounds.top,
                        width = bounds.width,
                        height = bounds.height
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onOpen(rect) }
        ) {
            // r646（用户报障「缩略图出来得慢」）：这一页一行只有 60dp，用 EXIF 内嵌缩略图就够；
            // 以前每格都下载整份原图（一组 60 份 × 2.7 MB = 162 MB），8 个取图槽位全被吃掉。
            RemoteNasThumbnail(
                path = entry.path,
                displayName = entry.displayName,
                vm = vm,
                modifier = Modifier.fillMaxSize(),
                preferEmbedded = true,
                targetDp = 60
            )
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 6.dp)) {
            Text(
                entry.displayName,
                color = textColor,
                fontSize = LqFont.Body,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                entry.path,
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                formatBytes(entry.sizeBytes) + " · " + when {
                    dimensions != null -> "${dimensions.first}×${dimensions.second}"
                    isVideoName(entry.displayName) -> "视频（分辨率未取）"
                    else -> "分辨率未校验"
                },
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                maxLines = 1
            )
        }
        Icon(
            if (isKept) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (isKept) "将保留这一份" else "点这一行改为保留这一份",
            tint = if (isKept) LqColor.AccentBlue else secondaryTextColor,
            modifier = Modifier.size(22.dp).padding(top = 2.dp)
        )
    }
}
