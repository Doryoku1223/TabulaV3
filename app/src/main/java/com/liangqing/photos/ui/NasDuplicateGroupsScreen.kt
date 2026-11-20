package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.data.repository.NasContentCheck
import com.tabula.v3.data.repository.NasDuplicatePolicy
import com.tabula.v3.ui.components.BatchActionBar
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import com.tabula.v3.ui.components.InfoDetail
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

    // 每组「我选哪份保留」，键 = 单份字节数（分组本就按 size 唯一）；缺省 = 路径序第一份，
    // 与 ViewModel 的隔离规则同源，所以不选也不会把一组的最后一份搬走。
    var keepChoices by remember(groups) { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var refreshing by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<DuplicateGroupView?>(null) }

    // r650 / r651（用户：「筛选功能要和其他相册对齐」）：筛选改走**相册页同款底部 Dock 胶囊**
    // （FilterDock + 半屏面板），不再自写一排 chip。类型仍在组内过滤，一组剩不足 2 份整组隐藏；
    // 另加「排序」维度（可释放 / 单份最大 / 份数最多），让最该先处理的那组排在最前。
    var typeFilter by remember { mutableStateOf(com.liangqing.photos.deck.NasDuplicateTypeFilter.ALL) }
    var sortMode by remember { mutableStateOf(com.liangqing.photos.deck.NasDuplicateSort.WASTED) }
    val visibleGroups = remember(groups, typeFilter, sortMode) {
        sortMode.apply(
            com.liangqing.photos.deck.NasDuplicateTypeFiltering.apply(groups, typeFilter)
        )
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
    // 整组都不要 / 批量整组都不要的确认目标（这些动作一份不留，必须二次确认）。
    var wholeGroupTarget by remember { mutableStateOf<com.tabula.v3.data.repository.NasDuplicatePolicy.Group?>(null) }
    var batchWholeGroupConfirm by remember { mutableStateOf(false) }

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
            // 顶栏与四清单同款：返回箭头 + 标题 + 一行计数 / 右侧刷新。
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
                    if (groups.isNotEmpty()) {
                        // r650：计数跟着筛选走 —— 筛「图片」时不该还报全部视频的组数。
                        Text(
                            "共 ${visibleGroups.size} 组 · $copies 个副本 · 可释放 " +
                                formatBytes(com.liangqing.photos.deck.NasDuplicateTypeFiltering.releasableBytes(visibleGroups)),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // r651：批量入口。与相册页的多选同一习惯：先点「选择」，再点组卡片勾选。
                Text(
                    if (selectionMode) "完成" else "选择",
                    color = if (groups.isEmpty()) secondaryTextColor else LqColor.AccentBlue,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = groups.isNotEmpty()
                        ) {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedSizes = emptySet()
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                IconButton(onClick = onRefresh, enabled = !refreshing) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = "重新扫描 NAS",
                        tint = if (refreshing) secondaryTextColor else textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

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
                    item(key = "header") {
                        // r650：标题里的「共 N 组」与「校验内容…共 N 组」都跟着筛选走 ——
                        // 否则筛到「视频 2 组」时按钮还写着 203 组，点下去会校验全部，看着像没生效。
                        DuplicateHeader(
                            groups = visibleGroups,
                            verify = verify,
                            loadedAt = vm.nasDupLoadedAt,
                            secondaryTextColor = secondaryTextColor,
                            actionColor = if (verify.running) secondaryTextColor else LqColor.AccentBlue,
                            onVerifyAll = { vm.verifyDuplicateGroups(visibleGroups) }
                        )
                    }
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
                        val keptPath = keepChoices[group.sizeBytes]
                            ?: members.firstOrNull()?.path.orEmpty()
                        DuplicateGroupCard(
                            group = group,
                            members = members,
                            index = visibleGroups.indexOf(group),
                            verdict = verdicts[group.sizeBytes],
                            dimensions = imageSizes,
                            verifying = verify.running,
                            keptPath = keptPath,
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
                            onKeep = { path -> keepChoices = keepChoices + (group.sizeBytes to path) },
                            onVerify = { vm.verifyDuplicateGroups(listOf(group)) },
                            onOpen = { entry, rect ->
                                viewing = DuplicateGroupView(
                                    members = members,
                                    startIndex = members.indexOf(entry).coerceAtLeast(0),
                                    sourceRect = rect,
                                    canQuarantine = verdicts[group.sizeBytes] != NasContentCheck.Verdict.DIFFERS
                                )
                            },
                            onQuarantine = {
                                val victims = members.map { it.path }.filter { it != keptPath }
                                if (victims.isNotEmpty()) vm.quarantineDuplicatePaths(victims)
                            },
                            // r651：整组都不要 —— 这一组每份都移隔离，一份不留（二次确认）。
                            onQuarantineAll = { wholeGroupTarget = group }
                        )
                    }
                    item(key = "footer") {
                        Text(
                            "隔离 = 把冗余副本搬进 NAS 隔离区（可在隔离区放回），不删除任何文件。" +
                                "彻底删除需你自己在 NAS 的 App / 网页里做。",
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).navigationBarsPadding()
                        )
                    }
                }
            }
        }
        // ===== 底部：筛选胶囊（浏览态） / 批量操作条（选择态） =====
        if (visibleGroups.isNotEmpty()) {
            if (selectionMode) {
                // 批量条：两种意图分开写 —— 「各留一份」与「全组都不要」不是同一件事，
                // 后者一份不留，所以走确认框。
                val redundant = remember(selectedGroups) {
                    com.liangqing.photos.deck.NasDuplicateBatchPlan.redundantOf(selectedGroups)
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
                        "已选 ${selectedGroups.size} 组 · 共 $allCount 份 · " +
                            "各留一份可释放 ${formatBytes(selectedGroups.sumOf { it.wastedBytes })}"
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    BatchActionItem(
                        icon = Icons.Rounded.DoneAll,
                        label = "各留一份",
                        tint = if (redundant.isEmpty()) secondaryTextColor else LqColor.AccentBlue,
                        onClick = {
                            if (redundant.isNotEmpty() && !vm.nasDupLoading) {
                                vm.quarantineDuplicatePaths(redundant)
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
private fun DuplicateHeader(
    groups: List<NasDuplicatePolicy.Group>,
    verify: NasSyncViewModel.DupVerifyState,
    loadedAt: Long?,
    secondaryTextColor: Color,
    actionColor: Color,
    onVerifyAll: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // r652（用户：「顶部备注文字需要折叠，参考其他浏览器顶部做法，反正要统一」）：
        // 判定口径长说明收进共享 InfoDetail（NAS 同步页同款「ⓘ 详情」），默认一行，点开全文。
        // 列表项自带 contentPadding，这里 horizontalPadding 传 0.dp 避免双重缩进。
        InfoDetail(
            text = "判定口径：先按文件大小分组（≥ 1 MB、≥ 2 份），再对每份取头 256 KB + 尾 256 KB 算 SHA-256。" +
                "没点过「校验内容」的组只保证大小相同，不保证内容一样。",
            horizontalPadding = 0.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (verify.running) {
                "正在校验 ${verify.done} / ${verify.total} 组…（每组 N 份 = 2N 个 Range 请求）"
            } else {
                "校验内容（首尾各 256 KB · 共 ${groups.size} 组）"
            },
            color = actionColor,
            fontSize = LqFont.Caption,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !verify.running
                ) { onVerifyAll() }
                .padding(vertical = 6.dp)
        )
        verify.note?.let { note ->
            Text(note, color = secondaryTextColor, fontSize = LqFont.Caption)
        }
        loadedAt?.let { millis ->
            Text(
                "盘点于 " + java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(millis)),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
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
    keptPath: String,
    textColor: Color,
    secondaryTextColor: Color,
    cardColor: Color,
    onKeep: (String) -> Unit,
    onVerify: () -> Unit,
    onOpen: (NasDuplicatePolicy.Entry, SourceRect) -> Unit,
    onQuarantine: () -> Unit,
    /** r651：批量选择态 —— 组卡头部出现勾选圈，整卡点击改为「选中/取消」。 */
    selectable: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    /** r651：整组都不要 —— 这一组每份都移隔离，一份不留。 */
    onQuarantineAll: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = selectable
                ) { onToggleSelect() }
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
                isKept = member.path == keptPath,
                dimensions = dimensions[member.path],
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                // 批量选择态下，点条目不再改「保留哪份」—— 那时整卡点击的语义是勾选。
                onKeep = { if (!selectable) onKeep(member.path) },
                onOpen = { rect -> onOpen(member, rect) }
            )
        }

        Spacer(Modifier.height(2.dp))
        // r652（用户：「底部三个文字排版不美观、不统一，请做到一排」）：三个动作收回一行，
        // SpaceBetween 摊开。r651 折两行是因为中句「保留这份，其余 N 份移隔离」带份数太长
        // （1200px 放不下）；份数上一行已有（「N 份 · 每份 X」），改短句「保留一份，其余移隔离」
        // 后任何主题都不折行。内容不同的组没有处置动作，校验按钮与警示语靠左。
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (verdict == NasContentCheck.Verdict.DIFFERS) {
                Arrangement.Start
            } else {
                Arrangement.SpaceBetween
            }
        ) {
            TextButton(
                onClick = onVerify,
                enabled = !verifying,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Text(
                    "校验内容",
                    color = if (verifying) secondaryTextColor else LqColor.AccentBlue,
                    fontSize = LqFont.Caption,
                    maxLines = 1
                )
            }
            if (verdict == NasContentCheck.Verdict.DIFFERS) {
                Text(
                    "内容不同，建议先别动",
                    color = Color(0xFFFF9500),
                    fontSize = LqFont.Caption,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp)
                )
            } else {
                TextButton(
                    onClick = onQuarantine,
                    enabled = members.size >= 2,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        "保留一份，其余移隔离",
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Caption,
                        maxLines = 1
                    )
                }
                // r651（用户：「考虑到整组照片都不要的情况」）：整组一份不留。
                // 与「保留这份」并列但用危险色，点了还要二次确认。
                TextButton(
                    onClick = onQuarantineAll,
                    enabled = members.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        "整组都不要",
                        color = Color(0xFFFF453A),
                        fontSize = LqFont.Caption,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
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
    onOpen: (SourceRect) -> Unit
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    var rect by remember(entry.path) { mutableStateOf(SourceRect()) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onKeep() }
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
