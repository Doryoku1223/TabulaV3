package com.liangqing.photos.ui

import android.app.Activity
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import android.content.IntentSender
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.app.SyncUiState
import com.liangqing.photos.sync.BacklogBlock
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.SizeMismatchItem
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.theme.LqFont

import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.ShareIntents
import com.tabula.v3.ui.components.rememberShareLauncher
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.ViewerSwipeHints
import com.tabula.v3.ui.theme.TabulaColors
import java.time.Instant
import java.time.ZoneId
import com.tabula.v3.ui.theme.LqColor

/**
 * 三份「同步差异」清单的全屏页。它们共用 [CollectionScreen] 的外壳，
 * 只有取数、缩略图来源和批量动作不同 —— 这三处本来就不该长得一样，其余都该一样。
 */

/**
 * NAS 侧条目的「实况 / 屏幕录制」结论从哪来（r196 方案 A）。
 *
 * 本机有副本时沿用本机深扫结论（那份认归属应用，更准）；没有副本时按**命名/目录**判 ——
 * 以前这一律回 null，于是「NAS 独有」里 10183 张 `MVIMG_*` 既筛不出也画不出角标，
 * 而 PROPFIND 早就把文件名给我们了，判出来零流量。
 */
@Composable
internal fun rememberNasLiveResolver(): com.liangqing.photos.nas.NasLiveResolver {
    val context = LocalContext.current
    val repo = remember { com.tabula.v3.data.media.MediaFeatureRepository.get(context) }
    return remember(repo.nasVerdicts) { com.liangqing.photos.nas.NasLiveResolver(repo.nasVerdicts) }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun NasOnlyCollectionScreen(
    onBack: () -> Unit,
    /** r542：类型标注（实况/录屏）是否显示，由「设置 → 标识显示」驱动。 */
    showMotionBadges: Boolean = true
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    val nasRescan = rememberNasRescan(vm)
    val context = LocalContext.current
    val backlog = vm.currentBacklog
    // r304（用户拍板）：查看器里上滑隔离 / 下滑忽略掉的那一项先从本页列表摘除 ——
    // 隔离会触发一次重扫（有延迟），不能让用户看着画面以为没生效。
    // r486：摘除**只由真回执驱动**（见下方 LaunchedEffect），不再乐观摘除 ——
    // 以前上滑立刻摘掉，但文件其实没搬走（缓存态/熔断/失败），用户以为处理完了。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val rawItems = backlog?.nasOnly.orEmpty()
    // r310（跨页一致性）：以前只过滤 viewerItems，宫格 entries 仍用未过滤的 items，
    // 于是「查看器里删了、退回宫格那一项还在」（隔离区页 QuarantineScreen:209 早就是正确范式）。
    // 提到 items 这一层 ⇒ entries / byId / subtitle 计数同时生效；remember 保证引用稳定。
    val items = remember(rawItems, viewerRemovedKeys) {
        rawItems.filter { it.identity.key !in viewerRemovedKeys }
    }
    var viewing by remember { mutableStateOf<NasOnlyItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    // r486：查看器必须按「屏幕上的显示顺序」翻页。以前传给查看器的是未排序的原始清单，
    // 真机实测点第一格却打开第 1865 张（1865/1880）—— 用户报的「打开图片后手势不对」就是它。
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    // r520（detekt 死码清理）：canIsolateHere 曾是隔离手势的熔断门控（r486 口径），
    // r486 改为「手势永远接、闸门在 vm + 回执驱动」后这两处计算再无人读；批量条的
    // canCleanUp 门控仍由调用方独立计算（见下方 blockedNotice 同源），删除不改变行为。
    // r486：熔断时页面必须**写出原因**，否则「隔离」按下去像坏了（用户报障的核心观感）。
    val blockedNotice = com.liangqing.photos.sync.NasIsolationFeedback.blockedByScan(backlog?.block)

    // r486：一次隔离的回执 —— 成功才摘项，失败一律 Toast 说明原因。
    LaunchedEffect(vm.lastActionOutcome) {
        val outcome = vm.lastActionOutcome ?: return@LaunchedEffect
        Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
        if (outcome.keys.isNotEmpty()) viewerRemovedKeys = viewerRemovedKeys + outcome.keys
        vm.consumeActionOutcome()
    }

    val byId = remember(items) { items.associateBy { it.identity.key } }
    val viewerItems = remember(viewingOrder, byId, items) {
        if (viewingOrder.isEmpty()) items else viewingOrder.mapNotNull { byId[it] }
    }
    val nasLive = rememberNasLiveResolver()

    CollectionScreen(
        title = "NAS 独有",
        // r524（⑦批量进度+取消）：批量隔离进行中在页顶常驻「隔离中 N / M + 取消」——
        // 上千项 MOVE 耗时以分钟计，此前只有「正在清理历史积压…」一句、既看不到进度
        // 也停不下来。进度条走 pinnedNotice（不随「详情 ▾」折叠），取消走 vm.cancelClean。
        pinnedNotice = {
            // r525（⑧失败重试）：上一轮隔离有失败项时亮出「N 项失败 + 重试」——
            // 以前只有一句带失败数的 Toast，转瞬即逝且没有再来一次的入口。
            vm.lastCleanFailures?.let { fails ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "上次隔离有 $fails 项失败（多为 NAS 上已被移走/改名）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.retryClean() }) {
                        Text("重试", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            vm.cleanProgress?.let { prog ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "隔离中 ${prog.done} / ${prog.total} 项…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.cancelClean() }) {
                        Text("取消", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        },
        subtitle = if (items.isEmpty()) {
            "只存在于 NAS 上的照片和视频。手机侧从未有过，或者你已经在手机上删掉了它们。"
        } else {
            "这 ${items.size} 项 NAS 上有、手机上没有。隔离 = 把 NAS 上的文件搬进隔离区，随时可还原。"
        },
        entries = remember(items, nasLive) {
            items.map { item ->
                val name = item.identity.key.substringBeforeLast('@')
                val path = item.paths.firstOrNull().orEmpty()
                val url = item.paths.firstOrNull()?.let { runCatching { vm.urlFor(it) }.getOrNull() }
                CollectionEntry(
                    id = item.identity.key,
                    title = name,
                    subtitle = folderTail(item.paths.firstOrNull(), isFilePath = true) + " · " + formatBytes(item.sizeBytes ?: 0L) +
                        if (item.paths.size > 1) " · NAS ${item.paths.size} 处" else "" +
                        " · " + formatStamp(item.lastModifiedMillis),
                    isVideo = isVideoName(name),
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis,
                    relativePath = item.paths.firstOrNull(),
                    // r541：NAS 侧给的是**文件全路径**，分组/副标题都要先去掉文件名，
                    // 否则「按文件夹」每个文件自成一组。
                    folderLabel = folderTail(item.paths.firstOrNull(), isFilePath = true),
                    mimeType = mimeFromName(name),
                    isLive = nasLive.live(url, path, name),
                    isScreenRecording = nasLive.screenRecording(path, name)
                )
            }
        },
        emptyText = when {
            backlog != null -> "NAS 上没有多余项。"
            vm.state is SyncUiState.Scanning -> "正在与 NAS 对齐…完成后这里会列出只在 NAS 上的照片。"
            vm.state is SyncUiState.BacklogCleaned -> "刚才那批已处理完。重新扫描一次可以确认现在的状态。"
            else -> "还没有扫描结果。回到「NAS 同步」点一次「扫描并预览」，这里才有清单。"
        },
        onBack = onBack,
        onRefresh = nasRescan.second,
        refreshing = nasRescan.first,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        notice = {
            RescanNotice(vm, backlog == null)
            // r486：缓存态必须说出来 —— 否则隔离按下去只得到一句"没有本轮扫描结论"。
            CacheOnlyNotice(vm, backlog != null)
            // r486：熔断时必须说明「为什么现在不能隔离」—— 以前一个字都不写，按钮按下去像坏了。
            if (blockedNotice != null) {
                Text(
                    blockedNotice,
                    fontSize = LqFont.Caption,
                    color = LqColor.AccentBlue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                )
            }
            if (vm.ignoredCount > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("已忽略 ${vm.ignoredCount} 项（不再列出）", fontSize = LqFont.Caption, color = LqColor.secondaryText())
                    Box(Modifier.weight(1f))
                    Text(
                        "恢复",
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.padding(6.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.clearIgnoredIdentities() }
                    )
                }
            }
            // r487：清单里可能残留「NAS 上已不存在」的幽灵条目（文件已进隔离区，目录快照
            // 因 mtime 剪枝没重列）⇒ 缩略图 404 显示灰格、隔离 MOVE 也 404 失败。
            // 给一个就地核对与清理的出口。只挂本页：手机独有为本地 MediaStore 行、
            // 大小不同要求双端都在、隔离区列的是 NAS 上真实存在的文件，三类都不会有远端 404 幽灵。
            if (backlog?.nasOnly?.isNotEmpty() == true) {
                Text(
                    if (vm.pruneProgress.running)
                        "正在核对失效条目 ${vm.pruneProgress.done}/${vm.pruneProgress.total}…"
                    else "清理失效条目（核对 NAS，只更新本地清单）",
                    color = if (vm.pruneProgress.running) LqColor.secondaryText() else LqColor.AccentBlue,
                    fontSize = LqFont.Caption,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { if (!vm.pruneProgress.running) vm.pruneMissingNasEntries() }
                )
            }
        },
        actions = { selected ->
            // 外壳（渐变底 + SpaceEvenly）由 CollectionScreen 的 BatchActionBar 统一提供，
            // 这里只放动作项，与回收站 / 相册页一致。
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Block,
                label = "忽略",
                tint = LqColor.secondaryText(),
                onClick = { if (selected.isNotEmpty()) vm.ignoreIdentities(selected) }
            )
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Inventory2,
                label = "隔离",
                tint = com.tabula.v3.ui.theme.TabulaColors.EyeGold,
                // r486：闸门由 vm.cleanBacklog 自己把关并回一句话。以前这里再判一次
                // canCleanUp，熔断时 onClick 整个不执行 ⇒ 连提示都弹不出来（用户报「点了没反应」）。
                onClick = { if (selected.isNotEmpty()) vm.cleanBacklog(selected) }
            )
        },
        // r542：标注跟随「显示 Live 照片」开关（与手机图集/牌堆同一语义）
        showMotionBadges = showMotionBadges,
        thumbnail = { entry, thumbModifier ->
            RemoteNasThumbnail(
                path = byId[entry.id]?.paths?.firstOrNull(),
                displayName = entry.title,
                vm = vm,
                modifier = thumbModifier
            )
        }
    )

    // 查看器统一（B1-3）：NAS 独有从单项 MediaViewerOverlay 切到统一查看器远端分支，
    // 整份清单传入获得左右翻页；网格缓存位图随条目当预览。
    viewing?.let { item ->
        val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = viewerItems.indexOfFirst { it.identity.key == item.identity.key }.coerceAtLeast(0),
                sourceRect = viewingRect,
                remoteItems = viewerItems.map { entry ->
                    val path = entry.paths.firstOrNull()
                    val name = entry.identity.key.substringBeforeLast('@')
                    val url = path?.let { vm.urlFor(it) } ?: ""
                    RemoteViewerEntry(
                        key = entry.identity.key,
                        displayName = name,
                        url = url,
                        authHeader = vm.authHeader(),
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = name,
                            sizeBytes = entry.sizeBytes,
                            modifiedMillis = entry.lastModifiedMillis,
                            // r541：NAS 侧是文件全路径，查看器里的「文件夹」也要去掉文件名
                            folder = folderTail(path, isFilePath = true),
                            path = path
                        ),
                        preview = cachedThumbnail(url, targetPx.toInt())
                    )
                }
            ),
            onDismiss = { viewing = null },
            // r304（用户 2026-11-09 拍板）：上滑 = 移入隔离区（可还原），下滑 = 忽略（放行）。
            // 隔离：与批量条「隔离」同一个 vm.cleanBacklog(setOf(key))，会触发重扫；
            // 忽略：与批量条「忽略」同一个 vm.ignoreIdentities，NAS 同步页可一键恢复；
            // 熔断时 onDeleteEntry 传 null ⇒ 上滑不出提示条，与批量条的 canCleanUp 门控一致。
            swipeHints = ViewerSwipeHints.NasQuarantine,
            // r486：上滑**永远接**，闸门交给 vm。以前熔断时传 null ⇒ 手势整段不注册，
            // 用户上滑毫无反应也没有任何解释（「手势没法操作」的观感来源之一）。
            // 摘项只由回执驱动（见页面顶部 LaunchedEffect），失败时照片会回原位。
            onDeleteEntry = { entry: RemoteViewerEntry ->
                vm.cleanBacklog(setOf(entry.key))
            },
            onClassifyEntry = { entry ->
                vm.ignoreIdentities(setOf(entry.key))
                viewerRemovedKeys = viewerRemovedKeys + entry.key
            }
        )
    }
}

@Suppress("ModifierMissing", "ComposeModifierMissing") // r529/r642：页面级根组件，导航直调不传 modifier

@Composable
fun NasDuplicateCollectionScreen(
    onBack: () -> Unit,
    /** r642：类型标注（实况/录屏）是否显示，与其他 NAS 清单同一开关。 */
    showMotionBadges: Boolean = true
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    val nasLive = rememberNasLiveResolver()
    val scope = rememberCoroutineScope()
    // 数据源是上次扫描的本地快照（零网络请求）；进程内已盘过就直接用现成结果。
    LaunchedEffect(Unit) { vm.loadNasDuplicates() }
    val groups = vm.nasDuplicateGroups
    val copies = remember(groups) { com.liangqing.photos.deck.NasDuplicateItems.redundantCopies(groups) }

    var refreshing by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<com.liangqing.photos.deck.NasDuplicateCopy?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }

    // 隔离成功后 ViewModel 会重盘，清单自动少掉那几项；这里不需要乐观摘除。
    val byId = remember(copies) { copies.associateBy { it.path } }
    val viewerItems = remember(viewingOrder, byId, copies) {
        if (viewingOrder.isEmpty()) copies else viewingOrder.mapNotNull { byId[it] }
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

    CollectionScreen(
        title = "NAS 重复",
        subtitle = if (copies.isEmpty()) {
            "NAS 上同字节 ≥1MB 且 ≥2 份才算重复。每组保留一份，这里列的是其余副本。"
        } else {
            "这 ${copies.size} 个副本与同组另一份字节完全相同（每组保留一份）。勾选后移入隔离区，随时可放回。"
        },
        entries = remember(copies, nasLive) {
            copies.map { copy ->
                val url = runCatching { vm.urlFor(copy.path) }.getOrNull()
                CollectionEntry(
                    id = copy.path,
                    title = copy.displayName,
                    // 用户报障「看不到重复文件的路径」：这一页的主体就是路径，副标题直接给全路径；
                    // r643：再补一行「同组另一份在哪」—— 取舍时要两边对照，不能只看自己这一份。
                    // 列表模式整段换行显示（listSubtitleMaxLines = Int.MAX_VALUE），不再截断。
                    subtitle = copy.path +
                        "\n另 " + (copy.groupSize - 1) + " 份同组保留在：" + copy.keptPath,
                    // 列表整段折行显示，不截断。
                    subtitleMaxLines = Int.MAX_VALUE,
                    isVideo = isVideoName(copy.displayName),
                    sizeBytes = copy.sizeBytes,
                    // 快照只有路径与字节数，没有时间 —— 排序/分组都按「未知」如实处理，不拿今天顶替。
                    timeMillis = null,
                    relativePath = copy.path,
                    folderLabel = folderTail(copy.path, isFilePath = true),
                    mimeType = mimeFromName(copy.displayName),
                    isLive = nasLive.live(url, copy.path, copy.displayName),
                    isScreenRecording = nasLive.screenRecording(copy.path, copy.displayName)
                )
            }
        },
        emptyText = when {
            vm.nasDupLoading -> "正在读上次扫描的快照…"
            groups.isNotEmpty() -> "上次扫描没有发现可释放的重复副本。"
            else -> "上次扫描的快照里没有发现同大小 ≥1 MB 的重复文件。回「NAS 同步」扫描一次再来看。"
        },
        onBack = onBack,
        onRefresh = onRefresh,
        refreshing = refreshing,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        pinnedNotice = {
            vm.dupQuarantineProgress?.let { (done, total) ->
                Text(
                    "正在移入隔离区 $done / $total …",
                    fontSize = LqFont.Caption,
                    color = LqColor.AccentBlue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                )
            }
            vm.dupActionMessage?.let { message ->
                Text(
                    message,
                    fontSize = LqFont.Caption,
                    color = LqColor.secondaryText(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                )
            }
        },
        notice = {
            Text(
                "数据来自上次扫描的全树快照（时点数据）；每组的保留份是路径序第一份，这里列的是其余副本。" +
                    "移隔离只把副本搬进隔离区（可在那里放回），不删除任何文件。",
                fontSize = LqFont.Caption,
                color = LqColor.secondaryText(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
            )
            vm.nasDupLoadedAt?.let { millis ->
                Text(
                    "盘点于 " + java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date(millis)),
                    fontSize = LqFont.Caption,
                    color = LqColor.secondaryText(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
                )
            }
        },
        actions = { selected ->
            BatchActionItem(
                icon = Icons.Outlined.Inventory2,
                label = "移隔离",
                tint = TabulaColors.EyeGold,
                onClick = { if (selected.isNotEmpty()) vm.quarantineDuplicatePaths(selected) }
            )
        },
        showMotionBadges = showMotionBadges,
        // r643：完整路径 + 同组保留路径，不再单行截断（由 entry.subtitleMaxLines 控制）。
        thumbnail = { entry, thumbModifier ->
            RemoteNasThumbnail(
                path = byId[entry.id]?.path,
                displayName = entry.title,
                vm = vm,
                modifier = thumbModifier
            )
        }
    )

    // 查看器与 NAS 独有同一条远端管线：左右翻页、信息面板里给出完整路径。
    viewing?.let { copy ->
        val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = viewerItems.indexOfFirst { it.path == copy.path }.coerceAtLeast(0),
                sourceRect = viewingRect,
                remoteItems = viewerItems.map { item ->
                    val url = item.path.let { runCatching { vm.urlFor(it) }.getOrNull() } ?: ""
                    RemoteViewerEntry(
                        key = item.path,
                        displayName = item.displayName,
                        url = url,
                        authHeader = vm.authHeader(),
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = item.displayName,
                            sizeBytes = item.sizeBytes,
                            modifiedMillis = null,
                            folder = folderTail(item.path, isFilePath = true),
                            path = item.path
                        ),
                        preview = cachedThumbnail(url, targetPx.toInt())
                    )
                }
            ),
            onDismiss = { viewing = null },
            // 上滑 = 把这一个冗余副本移入隔离区（与批量条同一个入口）；下滑不挂动作。
            swipeHints = ViewerSwipeHints.NasQuarantine,
            onDeleteEntry = { entry -> vm.quarantineDuplicatePaths(listOf(entry.key)) }
        )
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun PhoneOnlyCollectionScreen(
    onBack: () -> Unit,
    /** 深扫缓存（实况/屏幕录制）。手机侧条目有 content URI，查得到就用；没传就当不知道。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup = com.tabula.v3.data.model.MediaFeatureLookup.NONE,
    /** r542：类型标注（实况/录屏）是否显示，由「设置 → 标识显示」驱动。 */
    showMotionBadges: Boolean = true,
    /**
     * 批量删除回调：把选中项交给 Activity 走与相册页**同一条软删链路**（写 App 回收站 +
     * createDeleteRequest，小米上文件进相册可见的 .globalTrash）。此前这页走 createTrashRequest
     * 且不写回收站，小米相册「最近删除」看不到（spec 121 的厂商差异），与相册页行为不一致 ——
     * 用户 2026-11-03 明确要求与相册保持一致。
     */
    onDeleteBatch: (List<PhoneOnlyItem>) -> Unit = {},
    /**
     * r191：查看器下滑归类——把条目**复制**进目标图集（copyImagesToAlbum，键=MediaStore URI，
     * 与相册页「复制到图集」同一条链路）。null = 手势不启用下滑归类。
     */
    onClassifyToAlbum: ((imageKeys: List<String>, targetAlbumId: String) -> Unit)? = null,
    /** r191：归类弹窗的图集列表（onClassifyToAlbum 的目标）。 */
    albums: List<com.tabula.v3.data.model.Album> = emptyList(),
    /**
     * 请求系统"移入最近删除"确认（牌堆「手机侧也删」链路仍在用）。必须由 Activity 级
     * launcher 发起 —— 页面自己 `startIntentSenderForResult` 拿不到回调。
     */
    onRequestTrashConsent: ((IntentSender, (Boolean) -> Unit) -> Unit)? = null,
    /** App 回收站里的 content URI 集合：软删的文件仍在 MediaStore，列表必须把它过滤掉。 */
    recycledKeys: Set<String> = emptySet()
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    val nasRescan = rememberNasRescan(vm)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backlog = vm.currentBacklog
    // r188：查看器里上滑软删的项先从本页列表摘除（回收站过滤要到下次扫描才反映）。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val rawItems = backlog?.phoneOnly.orEmpty()
    // 软删的文件还在 MediaStore，下次扫描仍会扫到 —— 与相册页同一条规矩：按回收站过滤。
    // 同一身份可能有多个副本 URI，全部都在回收站里才整项隐藏；**uris 为空的项必须保留**
    // （r137 实测：340 项的 uris 全空时 `all` 恒真会把整页清空——空 uris 保留显示，缩略图退图标占位）。
    // r310：回收站过滤 + 查看器剔除合到同一层，宫格 entries 才会同步更新。
    val items = remember(rawItems, recycledKeys, viewerRemovedKeys) {
        rawItems
            .filter { item -> item.uris.isEmpty() || item.uris.none { it in recycledKeys } }
            .filter { item -> item.identity.key !in viewerRemovedKeys }
    }
    var viewing by remember { mutableStateOf<PhoneOnlyItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    // r486：查看器按屏幕显示顺序翻页（与 NAS 独有页同一条规矩）。
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    // r191：下滑归类的待归类图与选图集弹窗开关
    var pendingClassifyImage by remember { mutableStateOf<ImageFile?>(null) }
    var showClassifyPicker by remember { mutableStateOf(false) }
    val isDarkTheme = LocalIsDarkTheme.current
    val nasLive = rememberNasLiveResolver()
    // r231：系统分享。本页条目其实是本机 content URI，走的是查看器的远端管线。
    val share = rememberShareLauncher()

    val byId = remember(items) { items.associateBy { it.identity.key } }
    val viewerItems = remember(viewingOrder, byId, items) {
        if (viewingOrder.isEmpty()) items else viewingOrder.mapNotNull { byId[it] }
    }
    val blockNotice = blockedListNotice(backlog?.block)

    CollectionScreen(
        title = "手机独有",
        // 熔断时副标题只给短结论，详细说明留给空态 —— 两处写同一句会显得啰嗦。
        subtitle = when {
            blockNotice != null -> "本轮被熔断，这份清单先不给。"
            items.isEmpty() -> "手机上没有 NAS 缺的项。扫描后这里会列出只在手机上的照片。"
            else -> "这 ${items.size} 项手机上有、NAS 上没有。可能从没备份过，也可能你在 NAS 上删掉了它们 —— 只有你自己能分辨。" +
                "删除会先进 App 回收站，与手机图集一致；清空回收站时才会移入系统最近删除。"
        },
        entries = remember(items, featureLookup, nasLive) {
            items.map { item ->
                val name = item.identity.key.substringBeforeLast('@')
                // 手机上有副本 → 本机深扫结论优先（那份认归属应用，更准）；查不到再按命名判。
                val feature = item.uris.firstOrNull()?.let { featureLookup.lookup(it) }
                val path = item.relativePaths.firstOrNull().orEmpty()
                val size = com.liangqing.photos.sync.Identities.sizeBytesOf(item.identity)
                CollectionEntry(
                    id = item.identity.key,
                    title = name,
                    subtitle = item.relativePaths.joinToString(" · ") { folderTail(it) } +
                        " · " + formatBytes(com.liangqing.photos.sync.Identities.sizeBytesOf(item.identity) ?: 0L) +
                        " · " + formatStamp(item.takenAtMillis),
                    isVideo = item.mediaType == MediaType.VIDEO,
                    sizeBytes = size,
                    timeMillis = item.takenAtMillis,
                    relativePath = item.relativePaths.firstOrNull(),
                    // r541：手机侧 relativePath 是 MediaStore 的 RELATIVE_PATH（目录），不需要去文件名
                    folderLabel = folderTail(item.relativePaths.firstOrNull()),
                    mimeType = mimeFromName(name),
                    isLive = feature?.isLive ?: nasLive.live(null, path, name),
                    isScreenRecording = feature?.isScreenRecording ?: nasLive.screenRecording(path, name)
                )
            }
        },
        emptyText = when {
            blockNotice != null -> blockNotice
            backlog != null -> "手机上没有多余项。"
            // 对齐中（粘性结论显示在图库瓦片上，但本页只认已定的扫描结论）
            vm.state is SyncUiState.Scanning -> "正在与 NAS 对齐…完成后这里会列出只在手机上的照片。"
            vm.state is SyncUiState.BacklogCleaned -> "刚才那批已处理完。重新扫描一次可以确认现在的状态。"
            else -> "还没有扫描结果。回到「NAS 同步」点一次「扫描并预览」，这里才有清单。"
        },
        onBack = onBack,
        onRefresh = nasRescan.second,
        refreshing = nasRescan.first,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        notice = {
            RescanNotice(vm, backlog == null)
            // 待系统确认的移入回收站请求必须**始终**能看见：之前放在"有勾选才显示"的动作区里，
            // 一旦勾选被清空（重进页面/切筛选），用户就再也找不到那个确认入口了。
            if (vm.phoneOnlyAwaitingConsent > 0) {
                Column(Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)) {
                    OutlinedButton(
                        onClick = {
                            val sender = vm.pendingConsentRequest()
                            if (sender == null) {
                                Toast.makeText(context, "没有待确认的回收站请求", Toast.LENGTH_SHORT).show()
                                vm.notifyPhoneOnlyConsentHandled()
                                return@OutlinedButton
                            }
                            // 关键：结果必须收得到。以前这里自己 startIntentSenderForResult，
                            // 全 App 没人接收那个请求码 —— 系统框确认了也不知道，列表永远不刷新。
                            // 现在交给 Activity 级 launcher，回调里再收尾。
                            val onResult: (Boolean) -> Unit = { granted ->
                                vm.notifyPhoneOnlyConsentHandled()
                                if (granted) {
                                    Toast.makeText(context, "已移入系统最近删除", Toast.LENGTH_SHORT).show()
                                    scope.launch {
                                        // 系统落库有延迟，稍等一下再重扫，列表才会真的少掉这几项。
                                        delay(1200)
                                        vm.scanAndPlan()
                                    }
                                } else {
                                    Toast.makeText(context, "已取消，照片没有进系统最近删除", Toast.LENGTH_SHORT).show()
                                }
                            }
                            if (onRequestTrashConsent != null) {
                                onRequestTrashConsent.invoke(sender, onResult)
                            } else {
                                // 没有 launcher 时退回旧路径，但至少不再假装成功。
                                (context as? Activity)?.startIntentSenderForResult(
                                    sender, REQUEST_TRASH_CONSENT, null, 0, 0, 0
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("去系统确认移入回收站（${vm.phoneOnlyAwaitingConsent} 项）", fontWeight = FontWeight.Bold) }
                    Text(
                        "系统弹窗确认后才真正进回收站。",
                        fontSize = LqFont.Caption,
                        color = LqColor.secondaryText(),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        actions = { selected ->
            val selectedItems = items.filter { it.identity.key in selected }
            // 外壳由 CollectionScreen 统一提供，这里只放动作项。
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Block,
                label = "忽略",
                tint = LqColor.secondaryText(),
                onClick = { if (selectedItems.isNotEmpty()) vm.ignoreIdentities(selected) }
            )
            // r231：多选批量分享（删除类动作继续排最后）。
            BatchActionItem(
                icon = Icons.Outlined.Share,
                label = "分享",
                tint = LqColor.AccentBlue,
                onClick = {
                    share(selectedItems.mapNotNull { it.toRecycleImageFile()?.let(ShareIntents::targetOf) })
                }
            )
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Delete,
                // 与相册页同名同语义：先进 App 回收站（可恢复），清空时才进系统最近删除。
                label = "移入回收站",
                tint = com.tabula.v3.ui.theme.TabulaColors.DangerRed,
                onClick = { if (selectedItems.isNotEmpty()) onDeleteBatch(selectedItems) }
            )
        },
        // r542：标注跟随「显示 Live 照片」开关（与手机图集/牌堆同一语义）
        showMotionBadges = showMotionBadges,
        thumbnail = { entry, thumbModifier ->
            val uri = byId[entry.id]?.uris?.firstOrNull()
            Box(
                thumbModifier.background(LqColor.secondaryText().copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.isVideo && uri != null) {
                    // r298（用户报障）：视频瓦片此前只有 AsyncImage，而 Coil 不解码视频 URI
                    // ⇒ 只剩底下的占位图标。改用回收站/相册页同一份首帧构件（自带播放角标）。
                    com.tabula.v3.ui.components.VideoTileFrame(
                        uri = android.net.Uri.parse(uri),
                        displayName = entry.title
                    )
                } else {
                    // 底图先放类型图标：本地 URI 解不出画面时是空白格的观感，比"加载失败"更让人以为丢了。
                    Icon(
                        Icons.Outlined.Image,
                        contentDescription = null,
                        tint = LqColor.secondaryText()
                    )
                    if (uri != null) {
                        coil.compose.AsyncImage(
                            model = uri,
                            contentDescription = entry.title,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    )

    // 查看器统一（B1-4）：手机独有是本地 content URI 条目，走统一查看器的本地管线
    // （Coil 加载图片 / 本地视频控制栏），信息面板读 MediaStore 原数据。至此全部查看入口
    // 归一到 SwipeableViewerOverlay，MediaViewerOverlay 下线。
    viewing?.let { item ->
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = viewerItems.indexOfFirst { it.identity.key == item.identity.key }.coerceAtLeast(0),
                sourceRect = viewingRect,
                remoteItems = viewerItems.map { entry ->
                    RemoteViewerEntry(
                        key = entry.identity.key,
                        displayName = entry.identity.key.substringBeforeLast('@'),
                        url = "",
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = entry.identity.key.substringBeforeLast('@'),
                            sizeBytes = com.liangqing.photos.sync.Identities.sizeBytesOf(entry.identity),
                            takenMillis = entry.takenAtMillis,
                            folder = folderTail(entry.relativePaths.firstOrNull())
                        ),
                        localUri = entry.uris.firstOrNull()?.let { android.net.Uri.parse(it) }
                    )
                }
            ),
            onDismiss = { viewing = null },
            // r188：上滑 = 与批量「移入回收站」同一条软删链路；本页列表立即摘除该项。
            onDeleteEntry = { entry ->
                viewerItems.firstOrNull { it.identity.key == entry.key }?.let { phoneItem ->
                    onDeleteBatch(listOf(phoneItem))
                    viewerRemovedKeys = viewerRemovedKeys + entry.key
                }
            },
            // r191：下滑 = 归类到图集（复制链路，带 Toast 反馈）。
            onClassifyEntry = { entry ->
                viewerItems.firstOrNull { it.identity.key == entry.key }
                    ?.toRecycleImageFile()
                    ?.let { pendingClassifyImage = it; showClassifyPicker = true }
            },
            // r231：查看器单张分享。拿不到本地 ImageFile（uris 为空那条已知情况）就不发。
            onShareEntry = { entry ->
                viewerItems.firstOrNull { it.identity.key == entry.key }
                    ?.toRecycleImageFile()
                    ?.let { share(listOf(ShareIntents.targetOf(it))) }
            }
        )
    }

    // r191：下滑归类的选图集弹窗
    if (showClassifyPicker && pendingClassifyImage != null) {
        com.tabula.v3.ui.screens.AlbumPickerDialog(
            albums = albums,
            allImages = emptyList(),
            title = "归类到图集",
            onAlbumSelected = { targetAlbumId ->
                pendingClassifyImage?.let { image ->
                    onClassifyToAlbum?.invoke(listOf(image.key), targetAlbumId)
                }
                pendingClassifyImage = null
                showClassifyPicker = false
            },
            onDismiss = { pendingClassifyImage = null; showClassifyPicker = false },
            isDarkTheme = isDarkTheme
        )
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun SizeMismatchCollectionScreen(
    onBack: () -> Unit,
    /** 深扫缓存（实况/屏幕录制），按手机侧 URI 查；没传就当不知道。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup = com.tabula.v3.data.model.MediaFeatureLookup.NONE,
    /** r542：类型标注（实况/录屏）是否显示，由「设置 → 标识显示」驱动。 */
    showMotionBadges: Boolean = true
) {
    val vm: NasSyncViewModel = nasSyncViewModel()
    val nasRescan = rememberNasRescan(vm)
    val backlog = vm.currentBacklog
    // r304（用户拍板）：与 NAS 独有同款 —— 上滑把 NAS 那份移入隔离区、下滑忽略整组。
    // 本页一组两副本，身份键是「nasKey|phoneKey」，摘除时用同一个复合键。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val rawItems = backlog?.sizeMismatch.orEmpty()
    // r310（跨页一致性）：同 NAS 独有页，把剔除提到 items 这一层，宫格 entries 才会同步。
    val items = remember(rawItems, viewerRemovedKeys) {
        rawItems.filter { it.nasIdentity.key + "|" + it.phoneIdentity.key !in viewerRemovedKeys }
    }
    var viewing by remember { mutableStateOf<SizeMismatchItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    // r486：查看器按屏幕显示顺序翻页（与 NAS 独有页同一条规矩）。
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    val context2 = LocalContext.current

    // r486：与 NAS 独有页同一套回执 —— 成功才摘项，失败 Toast 说明原因。
    LaunchedEffect(vm.lastActionOutcome) {
        val outcome = vm.lastActionOutcome ?: return@LaunchedEffect
        android.widget.Toast.makeText(context2, outcome.message, android.widget.Toast.LENGTH_LONG).show()
        if (outcome.keys.isNotEmpty()) {
            val compound = items
                .filter { it.nasIdentity.key in outcome.keys }
                .map { it.nasIdentity.key + "|" + it.phoneIdentity.key }
            if (compound.isNotEmpty()) viewerRemovedKeys = viewerRemovedKeys + compound
        }
        vm.consumeActionOutcome()
    }

    val byId = remember(items) { items.associateBy { it.nasIdentity.key + "|" + it.phoneIdentity.key } }
    val viewerItems = remember(viewingOrder, byId, items) {
        if (viewingOrder.isEmpty()) items else viewingOrder.mapNotNull { byId[it] }
    }
    val nasLive = rememberNasLiveResolver()
    val blockNotice = blockedListNotice(backlog?.block)

    CollectionScreen(
        title = "大小不同",
        subtitle = if (blockNotice != null) "本轮被熔断，这份清单先不给。" else
            "这 ${items.size} 组同名但字节数不同，多半是备份时被重编码过，所以被算成了两条身份。" +
                "它们不会被自动处理；需要时把 NAS 上的旧版本移进隔离区，手机那份不动。",
        entries = remember(items, featureLookup, nasLive) {
            items.map { item ->
                // 这一组两侧都有副本，本机结论优先；查不到才按命名判。
                val feature = item.phoneUris.firstOrNull()?.let { featureLookup.lookup(it) }
                val path = item.phoneRelativePaths.firstOrNull().orEmpty()
                CollectionEntry(
                    id = item.nasIdentity.key + "|" + item.phoneIdentity.key,
                    title = item.displayName,
                    subtitle = "NAS ${formatBytes(item.nasSizeBytes ?: 0L)} ↔ 手机 ${formatBytes(item.phoneSizeBytes ?: 0L)}" +
                        " · " + formatStamp(item.timeMillis),
                    isVideo = item.isVideo,
                    sizeBytes = item.nasSizeBytes,
                    timeMillis = item.timeMillis,
                    relativePath = item.phoneRelativePaths.firstOrNull(),
                    // r541：本页取的是手机侧 RELATIVE_PATH（目录）；NAS 侧路径只在查看器里当 folder 用
                    folderLabel = folderTail(item.phoneRelativePaths.firstOrNull()),
                    mimeType = mimeFromName(item.displayName),
                    isLive = feature?.isLive
                        ?: nasLive.live(null, path, item.displayName),
                    isScreenRecording = feature?.isScreenRecording
                        ?: nasLive.screenRecording(path, item.displayName)
                )
            }
        },
        emptyText = when {
            blockNotice != null -> blockNotice
            backlog != null -> "没有同名不同大小的照片。"
            vm.state is SyncUiState.BacklogCleaned -> "刚才那批已处理完。重新扫描一次可以确认现在的状态。"
            else -> "还没有扫描结果。回到「NAS 同步」点一次「扫描并预览」，这里才有清单。"
        },
        onBack = onBack,
        onRefresh = nasRescan.second,
        refreshing = nasRescan.first,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        notice = { RescanNotice(vm, backlog == null) },
        actions = { selected ->
            val picked = items.filter { it.nasIdentity.key + "|" + it.phoneIdentity.key in selected }
            // 外壳由 CollectionScreen 统一提供，这里只放动作项。
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Inventory2,
                label = "移入隔离区",
                tint = com.tabula.v3.ui.theme.TabulaColors.EyeGold,
                onClick = {
                    // r486：同 NAS 独有页 —— 闸门交给 vm，界面不再自己吞掉点击。
                    if (picked.isNotEmpty()) {
                        vm.cleanBacklog(picked.map { it.nasIdentity.key }.toSet())
                    }
                }
            )
        },
        // r542：标注跟随「显示 Live 照片」开关（与手机图集/牌堆同一语义）
        showMotionBadges = showMotionBadges,
        thumbnail = { entry, thumbModifier ->
            RemoteNasThumbnail(
                path = byId[entry.id]?.nasPaths?.firstOrNull(),
                displayName = entry.title,
                vm = vm,
                modifier = thumbModifier
            )
        }
    )

    // 查看器统一（B1-3）：大小不同页的 NAS 旧版同样切到统一查看器远端分支，获得翻页。
    viewing?.let { item ->
        val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = viewerItems.indexOfFirst {
                    it.nasIdentity.key == item.nasIdentity.key && it.phoneIdentity.key == item.phoneIdentity.key
                }.coerceAtLeast(0),
                sourceRect = viewingRect,
                remoteItems = viewerItems.map { entry ->
                    val path = entry.nasPaths.firstOrNull()
                    val url = path?.let { vm.urlFor(it) } ?: ""
                    RemoteViewerEntry(
                        key = entry.nasIdentity.key + "|" + entry.phoneIdentity.key,
                        displayName = entry.displayName,
                        url = url,
                        authHeader = vm.authHeader(),
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = entry.displayName,
                            sizeBytes = entry.nasSizeBytes,
                            modifiedMillis = entry.timeMillis,
                            folder = folderTail(path, isFilePath = true),
                            path = path,
                            takenMillis = entry.timeMillis
                        ),
                        preview = cachedThumbnail(url, targetPx.toInt())
                    )
                }
            ),
            onDismiss = { viewing = null },
            // r304（用户拍板）：上滑把 NAS 上的旧版本移入隔离区（手机那份不动），下滑忽略整组。
            // 键是「nasKey|phoneKey」复合键：摘除和身份比对必须两边一致，否则会留下半组。
            swipeHints = ViewerSwipeHints.NasQuarantine,
            // r486：同 NAS 独有页 —— 上滑永远接，闸门交给 vm 并回一句话；摘项只由回执驱动。
            onDeleteEntry = { entry: RemoteViewerEntry ->
                vm.cleanBacklog(setOf(entry.key.substringBefore('|')))
            },
            onClassifyEntry = { entry ->
                vm.ignoreIdentities(setOf(entry.key.substringBefore('|')))
                viewerRemovedKeys = viewerRemovedKeys + entry.key
            }
        )
    }
}

/** 活动作用域：三个页面都与「NAS 同步」共用同一个 ViewModel，扫描结果不会因为翻页而丢。 */
@Composable
private fun nasSyncViewModel(): NasSyncViewModel {
    val application = LocalContext.current.applicationContext as Application
    return viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))
}

/**
 * 四份清单页共用的下拉刷新：**真的重扫** NAS + 手机（`scanAndPlan`），
 * 不是把旧列表再画一遍。带最短停留时长，避免本地几十毫秒返回后指示器一闪而过。
 */
@Composable
private fun rememberNasRescan(vm: NasSyncViewModel): Pair<Boolean, () -> Unit> {
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val trigger: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                val started = System.currentTimeMillis()
                // 等扫描真的收尾再收圈：scanAndPlan 内部是 launch，不 await 的话
                // 圈只转满最短停留时长（600ms）就消失，而 NAS 扫描要十几秒。
                runCatching { vm.scanAndPlan(); vm.awaitScanSettled() }
                val elapsed = System.currentTimeMillis() - started
                if (elapsed < 600L) delay(600L - elapsed)
                refreshing = false
            }
        }
    }
    return refreshing to trigger
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1e6)
    bytes >= 1_000 -> "${bytes / 1000} KB"
    else -> "$bytes B"
}

/** 时间未知就明说 —— 用空白或今天的日期顶替，会让"按新旧"这件事变得不可信。 */
internal fun formatStamp(millis: Long?): String {
    val value = millis ?: return "时间未知"
    return Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}

/**
 * 清单还没有扫描结论时空态里的"重新扫描"直达按钮 —— 以前得回「NAS 同步」页按一次，现在就地可扫。
 * 只在确实没有积压结论时出现；扫描中禁用并写明状态。
 */
@Composable
internal fun RescanNotice(vm: NasSyncViewModel, hasNoBacklog: Boolean) {
    if (!hasNoBacklog) return
    val scanning = vm.state is SyncUiState.Scanning
    OutlinedButton(
        onClick = { vm.scanAndPlan() },
        enabled = !scanning,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 8.dp)
    ) {
        Text(if (scanning) "扫描中…" else "重新扫描", fontSize = LqFont.Caption)
    }
}

/**
 * 缓存态提示 + 就地重扫。
 *
 * r486（真机实测）：冷启动后进「NAS 独有」，清单是上次的缓存（`proposed == null`），
 * 隔离/移入隔离区一律被拒且**当时完全没提示** —— 用户报的「选中图片没法操作」就是这个。
 * 现在页面顶部把这件事写出来，并直接给一键重扫，不必再回「NAS 同步」页。
 */
@Composable
internal fun CacheOnlyNotice(vm: NasSyncViewModel, hasBacklog: Boolean) {
    if (!hasBacklog || !vm.showingCachedBacklog) return
    val scanning = vm.state is SyncUiState.Scanning
    // r594：缓存态点过隔离的话，这里要改口 —— 否则用户刚点完「隔离」，页面还写着
    // 「先重新对齐一次再操作」，看着像没理他。补扫由那次点击直接发起，不需要他再找按钮。
    val queued = vm.autoIsolateQueued
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 6.dp)
    ) {
        Text(
            if (queued > 0) "已记下你选的 $queued 项，正在重新对齐，扫完会自动隔离。"
            else "这份清单来自上次扫描（缓存）。隔离需要本轮扫描结论，先重新对齐一次再操作。",
            fontSize = LqFont.Caption,
            color = LqColor.AccentBlue
        )
        OutlinedButton(
            onClick = { vm.scanAndPlan() },
            enabled = !scanning && queued == 0,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        ) {
            Text(
                when {
                    scanning || queued > 0 -> "扫描中…"
                    else -> "重新扫描并预览"
                },
                fontSize = LqFont.Caption
            )
        }
    }
}

/**
 * 熔断生效时，「手机独有」「大小不同」两份清单是**被扣住的，不是空的**
 * （`Backlog` 在 block 非空时强制给 emptyList，防止残缺扫描把清单撑假）。
 * 页面必须说清这一点：写"没有多余项"会让人以为已经对齐干净了。
 */
internal fun blockedListNotice(block: BacklogBlock?): String? = when (block) {
    BacklogBlock.SCAN_INCOMPLETE ->
        "本轮扫描不完整，已熔断 —— 这份清单先不给，免得把「NAS 上没读到」当成「手机独有」。"
    BacklogBlock.PHONE_SIDE_EMPTY ->
        "手机侧一项都没读到，已熔断 —— 这份清单先不给。"
    BacklogBlock.MATCH_RATE_TOO_LOW ->
        "手机与 NAS 的匹配率过低，已熔断 —— 身份键对不上时这份清单会是假的，所以先不给。"
    null -> null
}

/**
 * 「这条来自哪个目录」——副标题与「按文件夹」分组都用它。
 *
 * ⚠️ 四份清单的路径形态**不统一**：
 * - 手机侧（手机独有 / 大小不同）取的是 MediaStore 的 `RELATIVE_PATH`，本身**就是目录**（末尾带 `/`）；
 * - NAS 扫描与隔离区给的是**文件全路径**（`NasScanner` 存的是 WebDAV href，
 *   `_liangqing_quarantine/<月份>/<原相对路径>` 也一样）。
 *
 * r541（用户报障）：以前不区分，直接取最后两段 ⇒ NAS 侧拿到的是「父目录/文件名」，
 * 每个文件都唯一 ⇒「按文件夹」筛选时**每个文件自成一组**。
 * 所以文件路径必须传 [isFilePath] = true，先去掉文件名那一段。
 *
 * @return 目录的最后两段；文件直接躺在根目录时返回「根目录」（否则会显示成空串）；
 *   路径为空返回空串，由调用方决定「（无路径）」文案。
 */
internal fun folderTail(path: String?, isFilePath: Boolean = false): String {
    if (path.isNullOrBlank()) return ""
    var trimmed = path.trim().trimEnd('/')
    if (isFilePath) trimmed = trimmed.substringBeforeLast('/', "")
    val segments = trimmed.split('/').filter { it.isNotEmpty() }
    return if (segments.isEmpty()) "根目录" else segments.takeLast(2).joinToString("/")
}

/**
 * 从文件名后缀推 MIME。只推分类器真正用得到的两类 —— 动图（gif）与 RAW；
 * 推不出就 null，让对应分类匹配不上，绝不靠猜（与「整理范围」同一立场）。
 */
internal fun mimeFromName(name: String): String? {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "gif" -> "image/gif"
        "dng", "arw", "cr2", "nef", "raf", "orf", "pef" -> "image/$ext"
        else -> null
    }
}

@Composable
internal fun goldButtonColors(): androidx.compose.material3.ButtonColors = ButtonDefaults.buttonColors(
    // r266：金黄与黑字收进 LqColor token，页面里不再出现金色字面量。值与 EyeGold/CatBlack 相同，视觉零变化。
    containerColor = LqColor.PrimaryAction,
    contentColor = LqColor.OnPrimaryAction,
    disabledContainerColor = LqColor.PrimaryAction.copy(alpha = 0.38f),
    disabledContentColor = LqColor.OnPrimaryAction.copy(alpha = 0.5f)
)

internal const val REQUEST_TRASH_CONSENT = 4021

/**
 * 把手机独有清单项转成回收站记账用的 [ImageFile]。
 *
 * 抽成纯函数是为了单测钉住两个容易写错的点：
 * 1. **相册名取最后一段** —— `DCIM/Camera` 的 bucket 是 `Camera` 不是 `DCIM`；
 *    取错会让回收站「按相册分组」把这些项归错组（r124 首版就写反过）。
 * 2. **URI 解不出数字 id 时返回 null** —— 调用方整批跳过，而不是塞进一条坏记录。
 */
internal fun PhoneOnlyItem.toRecycleImageFile(): ImageFile? {
    val uriStr = uris.firstOrNull() ?: return null
    val uri = android.net.Uri.parse(uriStr)
    val id = uri.lastPathSegment?.toLongOrNull() ?: return null
    val relativePath = relativePaths.firstOrNull()
    return ImageFile(
        id = id,
        uri = uri,
        displayName = identity.key.substringBeforeLast('@'),
        dateModified = takenAtMillis ?: 0L,
        size = com.liangqing.photos.sync.Identities.sizeBytesOf(identity) ?: 0L,
        width = 0,
        height = 0,
        bucketDisplayName = relativePath?.trim('/')?.substringAfterLast('/'),
        isVideo = mediaType == MediaType.VIDEO
    )
}
