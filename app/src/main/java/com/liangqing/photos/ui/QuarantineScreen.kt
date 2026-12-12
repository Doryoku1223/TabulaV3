package com.liangqing.photos.ui

import android.app.Activity
import com.tabula.v3.ui.components.entryOrNull
import com.tabula.v3.ui.components.asViewerItem
import com.tabula.v3.ui.util.LqSizeFormat
import android.app.Application
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liangqing.photos.app.QuarantineUiState
import com.liangqing.photos.app.QuarantineViewModel
import com.liangqing.photos.app.restoreFailureRes
import com.liangqing.photos.nas.QuarantinedItem
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerSwipeHints
import com.tabula.v3.ui.components.UndoSnackbarBottom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius

/** 手机端恢复请求的 requestCode（系统弹窗自己完成，这里不读结果）。 */
const val PHONE_RESTORE_REQUEST = 4021

/**
 * NAS 隔离区：与「NAS 多 / 手机多 / 大小不同」共用同一套全屏整理页。
 *
 * 「还原后是否也在手机端恢复」单独再问一次 —— 还原只搬 NAS 上的文件；
 * 手机相册里那一份要不要从回收站捞回来是另一件事，不该替用户合并成一个动作。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun QuarantineScreen(
    onBack: () -> Unit,
    /** r542：类型标注（实况/录屏）是否显示，由「设置 → 标识显示」驱动。 */
    showMotionBadges: Boolean = true
) {
    val application = LocalContext.current.applicationContext as Application
    val vm: QuarantineViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))
    val context = LocalContext.current
    // r267：「去手机端恢复」要查 MediaStore 全表，放进协程而不是点击回调的 UI 线程。
    val restoreScope = rememberCoroutineScope()

    // r358 / P1-4：批量删除与查看器上滑都只「标记待删」（零网络请求），
    // 只有点「提交」并确认 / 离开页面才真正逐条 WebDAV DELETE。
    var confirmSubmit by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<QuarantinedItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    // r304：查看器里上滑删除 / 下滑还原掉的条目，先从查看器序列里摘除 ——
    // 远端 MOVE/DELETE 有往返，listing 刷新前不能让画面停在已处置的那张上。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 网格里已经解出来的位图复用给查看器，点开立刻有画面
    val frames = remember { androidx.compose.runtime.mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(Unit) { vm.refresh() }

    // r481（用户报障「四瓦片缩略图不自动更新，之前没改到」）：隔离区页内的还原/删除动作只
    // QuarantineListCache.invalidate（清共享缓存），图库四瓦片读的是 NasSyncViewModel 的
    // quarantineCount/coverPath——没人重拉就一直是旧值，且从本页返回图库时 isAlbumMode 没变、
    // r459 的 LaunchedEffect(isAlbumMode,…) 不重跑 ⇒ 瓦片不更新。这里在动作收尾信号上桥接：
    // lastActionMessage 变化（批量还原/删除完成）或 restoredCount 变化（单项还原）即刷新瓦片
    // 并发起一次节流重扫（autoScanIfNeeded 自带间隔节流），NAS 独有行的计数/封面也跟着对齐。
    val nasVm: com.liangqing.photos.app.NasSyncViewModel = viewModel(
        factory = ViewModelProvider.AndroidViewModelFactory(application)
    )
    // r765：`restoredForSync` 也当 key —— 它是在批量还原收尾（含一次 IO 查手机副本）之后
    // 才落下的，只盯 restoredCount 会在前一帧先跑一次、取到空清单（NAS 独有因此不回来）。
    //
    // r780（真机实测定案的**真病根**：撤销/还原后清单不回来、要等下一轮扫描才出现）：
    // 这个 effect 的 key 里带着「一被取走就会变」的 `restoredForSync` —— `takeRestoredForSync()`
    // 把它清空 ⇒ 立刻触发重组 ⇒ **本协程在下一个挂起点被取消** ⇒ `restoreQuarantinedEntries`
    // 里的网络合并（Depth:0 / 缓存回写）半路死掉，日志里连一行 "quarantine restore by path" 都没有。
    // 同一条规矩也解释了「手机上也要恢复吗」永不弹：`offerPhoneRestore` 里的 MediaStore 查询同样被取消。
    //
    // 修法：取到值之后，真正的活儿交给**页面级 scope**（不会被 key 变化牵连），effect 只负责取值。
    LaunchedEffect(vm.lastActionMessage, vm.restoredCount, vm.restoredForSync) {
        if (vm.lastActionMessage != null || vm.restoredCount > 0 || vm.restoredForSync.isNotEmpty()) {
            // r763（用户报障「隔离区下滑恢复后，NAS 独有里面恢复的比较慢」）：还原搬回 NAS 的
            // 条目立刻并回 NAS 独有清单，不等下一轮自动扫描（15 分钟节流）。
            val pending = vm.takeRestoredForSync()
            if (pending.isNotEmpty()) {
                restoreScope.launch { nasVm.restoreQuarantinedEntries(pending) }
            }
            nasVm.refreshQuarantineCount()
            nasVm.autoScanIfNeeded()
        }
    }

    // r774（用户报障「隔离区下滑还原后『手机上也要恢复吗』弹窗没了」）：牌堆**下拉还原**走
    // NasSyncViewModel.restoreFromDeckQuarantine，弹窗状态在本 VM —— 两 VM 不通信，这条路径
    // 以前永不弹。这里把「刚放回的那条」接过来，交给 offerPhoneRestore 用同一口径询问。
    // r780：与上面同一个「自取消」陷阱 —— `consumeDeckRestored()` 会改这个 key，而
    // `offerPhoneRestore` 里要查 MediaStore（挂起点），必然被取消。改成 scope 里跑。
    val deckRestored = nasVm.pendingDeckRestored
    androidx.compose.runtime.LaunchedEffect(deckRestored) {
        if (deckRestored.isNotEmpty()) {
            val items = nasVm.consumeDeckRestored()
            restoreScope.launch { vm.offerPhoneRestore(items) }
        }
    }

    // r788（真机实测）：查看器打开时，页面级 pinnedNotice（待删条）**被查看器整块盖住** ——
    // 上滑把照片推进待删队列后，「撤销 / 提交」两个按钮都点不到（点下去落在查看器上），
    // 而按返回又会 `leaveWithCommit()` 静默提交删除（r358 用户拍板，不改）。
    // ⇒ 队列一非空就自动退回宫格，让待删条立刻可达。与 r765「隔离成功自动退回宫格」同一范式。
    LaunchedEffect(vm.staged.size) {
        if (!vm.staged.isEmpty && viewing != null) viewing = null
    }

    // r358 / P1-4（用户 21:1x 拍板）：离开页面必须提交待删队列，不能静默取消。
    // VM 是 Activity 级 owner（MainActivity 无 NavHost），提交协程能跑完。
    // 这个 BackHandler 注册在 CollectionScreen 之前 ⇒ 多选态由外壳内层
    // BackHandler(enabled=selectionMode) 优先消费（先退多选），非多选态才轮到这里。
    val leave: () -> Unit = {
        vm.leaveWithCommit()
        onBack()
    }
    BackHandler(enabled = true) { leave() }

    // 下拉刷新：重新 PROPFIND 隔离区。带最短停留，避免本地几十毫秒返回后指示器一闪而过。
    // 圈要转到 PROPFIND 真结束才收：refresh 内部是 launch 不挂起（r150 在 NAS 四清单
    // 修过同款问题，隔离区是第 6 处被漏的）。
    val quarantineRefresh = com.tabula.v3.ui.components.rememberRefreshAction {
        vm.refresh()
        vm.awaitSettled()
    }

    val listing = (vm.state as? QuarantineUiState.Listed)?.listing
    val items = listing?.items.orEmpty()
    val byId = remember(items) { items.associateBy { it.path.value } }
    // r486：查看器按屏幕显示顺序翻页（与 NAS 四清单同一条规矩）。
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }

    // 根容器：查看器覆盖层（SwipeableViewerOverlay）需要显式叠在整理页之上。
    Box(Modifier.fillMaxSize()) {
    CollectionScreen(
        title = context.getString(com.tabula.v3.R.string.quarantine_title),
        subtitle = context.getString(com.tabula.v3.R.string.quarantine_intro),
        entries = remember(items) {
            items.map { item ->
                // r881（真机实测 C）：folderTail 取的是「目录末两段」，通常已经含年月
                //（`Camera/2026-11`），再拼 item.month 就成了「Camera/2026-11 · 2026-11 · 10.05 MB」。
                // 320dp 截断后正好只剩重复的那一段，信息量为零。这里改成"目录里没有年月才补"。
                val folder = folderOf(item)
                CollectionEntry(
                    id = item.path.value,
                    title = item.displayName,
                    // task: i18n-cleanup —— folderTail 在 originalPath 为空/空白时返回空串（不是 null），
                    // listOfNotNull 不过滤空串，会让 joinToString 拼出前导「 · 」。这里显式 takeIf 过滤。
                    subtitle = listOfNotNull(
                        folder.takeIf { it.isNotBlank() },
                        item.month.takeIf { it.isNotBlank() && !folder.contains(it) },
                        LqSizeFormat.of(item.sizeBytes ?: 0L),
                        formatStamp(
                            item.lastModifiedMillis,
                            // task: i18n-18 —— 未知时间文案按当前语言取
                            context.getString(com.tabula.v3.R.string.i18n_collection_time_unknown)
                        )
                    ).joinToString(" · "),
                    isVideo = isVideoName(item.displayName),
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis,
                    relativePath = item.path.value,
                    // r541：分组键走「原目录」——隔离区物理路径是文件全路径，
                    // 直接切组会把每个文件当成一个文件夹（用户报障）。
                    folderLabel = folderOf(item),
                    mimeType = mimeFromName(item.displayName)
                )
            }.toImmutableList()
        },
        emptyText = when {
            vm.state is QuarantineUiState.Loading -> context.getString(com.tabula.v3.R.string.quarantine_loading)
            vm.state is QuarantineUiState.MissingConfiguration -> context.getString(com.tabula.v3.R.string.quarantine_no_nas)
            vm.state is QuarantineUiState.Failed -> context.getString(com.tabula.v3.R.string.quarantine_failed, (vm.state as QuarantineUiState.Failed).message)
            else -> context.getString(com.tabula.v3.R.string.quarantine_empty)
        },
        onBack = leave,
        // 下拉刷新 = 真的重新拉一遍隔离区清单（PROPFIND），不是重画旧列表。
        onRefresh = quarantineRefresh.second,
        refreshing = quarantineRefresh.first,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        // r507：待删除操作条改走 pinnedNotice——r506 说明区收纳曾把它藏进「详情 ▾」
        // 折叠区（真机验收抓到：标记后看不到提交入口）；高优先级动作必须常驻。
        pinnedNotice = {
            if (!vm.staged.isEmpty) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
                        .clip(RoundedCornerShape(LqRadius.Chip))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        context.getString(com.tabula.v3.R.string.quarantine_staged, vm.staged.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        // r860（普查 A-6）：「无法恢复」是最关键的警告词，不能被裁掉。
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.cancelStaged() }) {
                        Text(context.getString(com.tabula.v3.R.string.common_undo), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    TextButton(onClick = { confirmSubmit = true }) {
                        Text(context.getString(com.tabula.v3.R.string.quarantine_commit), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        notice = {
            vm.lastActionMessage?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = LqColor.secondaryText(),
                    modifier = Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
                )
            }
            vm.lastRestoreFailure?.let { message ->
                Column(Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)) {
                    // task: i18n-tail-3：认得出的错误取资源，认不出的原样透出服务器原文。
                    val failureText = restoreFailureRes(message)?.let { context.getString(it) } ?: message
                    Text(
                        context.getString(com.tabula.v3.R.string.quarantine_last_failed) + failureText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    // 412 之类是"改完同名文件就能重试"的确定性失败，不能让用户重新勾一遍清单。
                    if (vm.lastFailedItems.isNotEmpty()) {
                        // r654（UI 自查）：OutlinedButton → LqButton（r650 规矩收尾；默认描边浅色玻璃隐形）。
                        com.tabula.v3.ui.components.LqButton(
                            text = context.getString(com.tabula.v3.R.string.quarantine_retry_failed, vm.lastFailedItems.size),
                            onClick = {
                                val failed = vm.lastFailedItems
                                vm.restoreMany(failed)
                            },
                            enabled = !vm.working,
                            tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            listing?.incompleteBecause?.forEach { reason ->
                Text(
                    context.getString(com.tabula.v3.R.string.quarantine_partial, reason),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
                )
            }
        },
        actions = { selected ->
            val picked = items.filter { it.path.value in selected }
            // 外壳（渐变底 + SpaceEvenly）由 CollectionScreen 的 BatchActionBar 统一提供，
            // 这里只放动作项，与回收站 / 相册页一致，不再自带一层 BatchActionRow。
            BatchActionItem(
                icon = Icons.Outlined.Restore,
                label = context.getString(com.tabula.v3.R.string.common_restore),
                tint = com.tabula.v3.ui.theme.TabulaColors.SuccessGreen,
                onClick = { if (picked.isNotEmpty() && !vm.working) vm.restoreMany(picked) }
            )
            BatchActionItem(
                icon = Icons.Outlined.Delete,
                label = context.getString(com.tabula.v3.R.string.common_delete),
                tint = com.tabula.v3.ui.theme.TabulaColors.DangerRed,
                onClick = {
                    // r358：只标记待删，零网络请求；提交 / 离开页面才真删。
                    if (picked.isNotEmpty() && !vm.working) vm.stageDelete(picked)
                }
            )
        },
        // r542：标注跟随「显示 Live 照片」开关（与手机图集/牌堆同一语义）
        showMotionBadges = showMotionBadges,
        thumbnail = { entry, thumbModifier ->
            byId[entry.id]?.let { item ->
                Box(modifier = thumbModifier) {
                    QuarantineThumbnail(item, vm, Modifier.fillMaxSize()) { bitmap -> frames[item.path.value] = bitmap }
                    // r358：待删项仍留在宫格里，用红角标标出来；提交后才从清单摘除。
                    if (vm.isStaged(entry.id)) {
                        Text(
                            context.getString(com.tabula.v3.R.string.quarantine_staged_badge),
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(LqRadius.Thumbnail))
                                .background(MaterialTheme.colorScheme.error)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    )

    // 查看器统一（B1-2）：隔离区从单项 MediaViewerOverlay 切到 SwipeableViewerOverlay 远端分支，
    // 获得与图库一致的左右翻页/页码指示器；网格位图随条目传入当预览。
    viewing?.let { item ->
        // r486：按屏幕显示顺序（viewingOrder）而不是 listing 原始顺序，点第一格就是第一张。
        val all = listing?.items.orEmpty().filter { it.path.value !in viewerRemovedKeys }
        val ordered = if (viewingOrder.isEmpty()) all
        else viewingOrder.mapNotNull { key -> all.firstOrNull { it.path.value == key } }
        val items = ordered
        val initialIndex = items.indexOfFirst { it.path.value == item.path.value }.coerceAtLeast(0)
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                initialIndex = initialIndex,
                sourceRect = viewingRect,
                items = items.map { entry ->
                    RemoteViewerEntry(
                        key = entry.path.value,
                        displayName = entry.displayName,
                        url = vm.thumbnailUrl(entry),
                        authHeader = vm.authHeader(),
                        facts = com.tabula.v3.ui.components.FileFacts(
                            name = entry.displayName,
                            sizeBytes = entry.sizeBytes,
                            modifiedMillis = entry.lastModifiedMillis,
                            folder = folderOf(entry),
                            path = entry.path.value
                        ),
                        preview = frames[entry.path.value]
                    ).asViewerItem()
                }
            ),
            onDismiss = { viewing = null },
            // r358（用户 21:1x 拍板「纳入延迟提交」，明确推翻 r304 的「松手即删」）：
            // 上滑只标记待删，与批量入口共用同一条提交链；仍从查看器序列摘除，
            // 免得画面停在已标记的那一张上（宫格仍显示 + 红角标）。
            swipeHints = ViewerSwipeHints.quarantine(LocalContext.current),
            onDelete = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    byId[entry.key]?.let { target ->
                        if (!vm.working) {
                            vm.stageDelete(listOf(target))
                            viewerRemovedKeys = viewerRemovedKeys + entry.key
                        }
                    }
                }
            },
            onClassify = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    byId[entry.key]?.let { target ->
                        if (!vm.working) {
                            vm.restoreMany(listOf(target))
                            viewerRemovedKeys = viewerRemovedKeys + entry.key
                        }
                    }
                }
            }
        )
    }

    // r358：确认框移到「提交」这一步。标题复述总数；文案明确「提交后无法恢复」，
    // 不写「已删除 · 撤销」—— DELETE 之后代码里没有任何撤销手段。
    // r507（P1-4 验收轮发现归一漏网）：r400「确认框一律 LqConfirmDialog」没收到本页
    // （护栏测试也只钉了回收站/相册/整理范围三处），两处 AlertDialog 补归一。
    // r776（用户拍板「有就弹，没就给回执」）：还原成功但手机上没得恢复时，必须给一句回执。
    // 挂在查看器之后 ⇒ 画在它上面；只在大图开着时浮（大图关着时页面 notice 槽已经写了同一句）。
    // ⚠️ 大图关掉时要把回执收掉：胶囊只在大图开着时组合，提前关掉大图会让 3.5 秒计时永远不触发，
    // 这条回执就挂在那里，等下次开大图时莫名闪一下。
    LaunchedEffect(viewing) {
        if (viewing == null) vm.dismissRestoreReceipt()
    }
    if (viewing != null) {
        UndoSnackbarBottom(
            visible = vm.restoreReceipt != null,
            message = vm.restoreReceipt.orEmpty(),
            undoText = "",
            duration = 3_500L,
            onUndo = {},
            onDismiss = { vm.dismissRestoreReceipt() }
        )
    }

    if (confirmSubmit) {
        com.tabula.v3.ui.components.LqConfirmDialog(
            title = context.getString(com.tabula.v3.R.string.quarantine_commit_title, vm.staged.size),
            text = context.getString(com.tabula.v3.R.string.quarantine_commit_message),
            confirmText = context.getString(com.tabula.v3.R.string.quarantine_commit_confirm),
            cancelText = context.getString(com.tabula.v3.R.string.common_cancel),
            isDestructive = true,
            onConfirm = {
                confirmSubmit = false
                vm.commitStaged()
            },
            onDismiss = { confirmSubmit = false }
        )
    }

    if (vm.phoneRestorePrompt.isNotEmpty()) {
        val prompt = vm.phoneRestorePrompt
        com.tabula.v3.ui.components.LqConfirmDialog(
            title = context.getString(com.tabula.v3.R.string.quarantine_phone_title),
            text = context.getString(com.tabula.v3.R.string.quarantine_phone_message, prompt.size),
            confirmText = context.getString(com.tabula.v3.R.string.quarantine_phone_go),
            cancelText = context.getString(com.tabula.v3.R.string.quarantine_phone_skip),
            onConfirm = {
                vm.dismissPhoneRestorePrompt()
                restoreScope.launch {
                    // r267：VM 内部切 IO 查 MediaStore，回到这里（Main）再发系统 IntentSender。
                    val sender = vm.buildPhoneRestoreSender(prompt)
                    val activity = context as? Activity
                    if (sender != null && activity != null) {
                        activity.startIntentSenderForResult(sender, PHONE_RESTORE_REQUEST, null, 0, 0, 0)
                    } else {
                        // r763：手机上没行时不发空 Intent（用户点了像没反应），写一句在页面上。
                        vm.noticePhoneRestoreEmpty()
                    }
                }
            },
            onDismiss = { vm.dismissPhoneRestorePrompt() }
        )
    }
    }
}

/**
 * 缩略图：自己取字节再降采样（见 [loadImageThumbnail] 的原因说明），
 * 取不到时退回类型图标 —— 至少一眼能分清"这是一段视频"，而不是让人猜哪格是空的。
 */
@Composable
private fun QuarantineThumbnail(
    item: QuarantinedItem,
    vm: QuarantineViewModel,
    modifier: Modifier = Modifier,
    onLoaded: (Bitmap) -> Unit = {}
) {
    // r878：缩略图组件也需要 context 取无障碍文案。
    val context = androidx.compose.ui.platform.LocalContext.current
    val isVideo = isVideoName(item.displayName)
    val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    var frame by remember(item.path.value) { mutableStateOf<Bitmap?>(null) }
    // r546：缩略图要等网络回来才回调，onLoaded 必须取最新一份。
    val latestOnLoaded by androidx.compose.runtime.rememberUpdatedState(onLoaded)

    LaunchedEffect(item.path.value) {
        val url = vm.thumbnailUrl(item)
        val auth = vm.authHeader()
        if (isVideo) {
            frame = withContext(Dispatchers.IO) { loadVideoFrame(url, auth, targetPx) }
        } else {
            // r457（用户报障）：去掉「先出上半张」的两级加载——快速滑动时每格都经历
            // 「上半张→完整」的闪变，体验差。直接取完整图：NAS 局域网一张缩略图
            // 通常 <300ms，fetchGate(4) 限流防挤兑；ThumbCache 缓存使回滚命中零闪变。
            // 与 NasDeckCard r44x 的先例一致（截断 JPEG 解出来就是"上半张+下半黑"）。
            frame = withContext(Dispatchers.IO) { loadImageThumbnail(url, auth, targetPx, prefixOnly = false) }
        }
        frame?.let(latestOnLoaded)
    }

    Box(
        modifier.background(LqColor.secondaryText().copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = if (isVideo) context.getString(com.tabula.v3.R.string.quarantine_thumb_video) else context.getString(com.tabula.v3.R.string.quarantine_thumb_photo),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            isVideo -> Icon(
                Icons.Outlined.PlayCircleOutline,
                contentDescription = context.getString(com.tabula.v3.R.string.common_video),
                tint = LqColor.secondaryText(),
                modifier = Modifier.size(26.dp)
            )

            else -> Icon(
                Icons.Outlined.Image,
                contentDescription = context.getString(com.tabula.v3.R.string.common_photo),
                tint = LqColor.secondaryText(),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * 隔离条目的「原目录」——副标题与「按文件夹」分组共用。
 *
 * 用 [QuarantinedItem.originalPath]（还原目标）而不是隔离区里的物理路径：
 * 物理路径是 `_liangqing_quarantine/<月份>/<原相对路径>`，按它分组只会切出「批次月份」；
 * 用户要找的是「这张照片原本在哪个文件夹」。r541 起统一走 [folderTail]（会去掉文件名）。
 */
private fun folderOf(item: QuarantinedItem): String =
    folderTail(item.originalPath.value, isFilePath = true)
