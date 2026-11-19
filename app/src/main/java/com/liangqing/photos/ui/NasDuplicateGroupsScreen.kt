package com.liangqing.photos.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.data.repository.NasContentCheck
import com.tabula.v3.data.repository.NasDuplicatePolicy
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.FileFacts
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

    // r650（用户报障「这个相册的浏览器也要有筛选功能」）：类型筛选在**组内**做，
    // 一份组剩余不足 2 份就整组隐藏（见 NasDuplicateTypeFiltering）。
    var typeFilter by remember { mutableStateOf(com.liangqing.photos.deck.NasDuplicateTypeFilter.ALL) }
    val visibleGroups = remember(groups, typeFilter) {
        com.liangqing.photos.deck.NasDuplicateTypeFiltering.apply(groups, typeFilter)
    }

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
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = PageInsets.CONTENT_HORIZONTAL,
                        end = PageInsets.CONTENT_HORIZONTAL,
                        top = 4.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "type_filter") {
                        DuplicateTypeFilterRow(
                            selected = typeFilter,
                            onSelect = { typeFilter = it },
                            secondaryTextColor = secondaryTextColor,
                            isDark = isDark
                        )
                    }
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
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            cardColor = cardColor,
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
                            }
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

/**
 * r650：类型筛选（全部 / 图片 / 视频）。
 *
 * 用户报障「nas 重复这个相册的浏览器也要有筛选功能」—— 这一页按同字节分组，
 * 同一份大小的图片与视频会混在一张卡里，想只看视频得一张张翻。
 * 胶囊样式沿用设置页控件口径（选中＝强调色 16% 底 + 强调色字），浅色下用实色轨道底，
 * 不用白底白字（浅色玻璃陷阱，见 HANDOFF）。
 */
@Composable
private fun DuplicateTypeFilterRow(
    selected: com.liangqing.photos.deck.NasDuplicateTypeFilter,
    onSelect: (com.liangqing.photos.deck.NasDuplicateTypeFilter) -> Unit,
    secondaryTextColor: Color,
    isDark: Boolean
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.liangqing.photos.deck.NasDuplicateTypeFilter.values().forEach { filter ->
            val isSelected = filter == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isSelected) LqColor.AccentBlue.copy(alpha = 0.16f)
                        else LqColor.controlTrack(isDark)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(filter) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = filter.label,
                    color = if (isSelected) LqColor.AccentBlue else secondaryTextColor,
                    fontSize = LqFont.Caption,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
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
        Text(
            "判定口径：先按文件大小分组（≥ 1 MB、≥ 2 份），再对每份取头 256 KB + 尾 256 KB 算 SHA-256。" +
                "没点过「校验内容」的组只保证大小相同，不保证内容一样。",
            color = secondaryTextColor,
            fontSize = LqFont.Caption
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
    onQuarantine: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                onKeep = { onKeep(member.path) },
                onOpen = { rect -> onOpen(member, rect) }
            )
        }

        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVerify, enabled = !verifying) {
                Text("校验内容", color = if (verifying) secondaryTextColor else LqColor.AccentBlue, fontSize = LqFont.Caption)
            }
            when (verdict) {
                NasContentCheck.Verdict.DIFFERS -> Text(
                    "内容不同，建议先别动",
                    color = Color(0xFFFF9500),
                    fontSize = LqFont.Caption,
                    modifier = Modifier.padding(start = 4.dp)
                )
                else -> TextButton(onClick = onQuarantine, enabled = members.size >= 2) {
                    Text(
                        "保留这份，其余 ${(members.size - 1).coerceAtLeast(0)} 份移隔离",
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Caption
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
