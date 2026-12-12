package com.liangqing.photos.ui

// task: classification-collectionpages-i18n —— 本文件剩余中文字面量经核查均不可迁（非遗漏）：
// folderTail「根目录」是非 @Composable 纯函数、无 Context，且兼作分组键
//（`CollectionEntry.folderGroupLabel()` 与 GalleryGrouping 都读它，且有单测钉住中文）。
// task: i18n-batch2 —— 三句熔断长文案已迁 cp_blocked_*（blockedListNoticeRes 只给资源键）。
// task: i18n-18 —— 「撤销」复用 common_undo；「已撤销，文件已放回原位。」复用
// nas_receipt_undone_restore（与 NasDeckScreen 同词，且本页回执不喂 NasReceiptPolicy）；
// 「扫描与预览」「失效条目核对」迁 i18n_collection_*。⚠️ 后者使 GlassContrastGuardrailTest
// 的两条源文本 pin 需要同步成 `Text(stringResource(R.string.i18n_collection_…)`。

import android.app.Activity
import com.tabula.v3.ui.components.UndoSnackbarBottom
import com.tabula.v3.ui.components.asViewerItem
import com.tabula.v3.ui.components.entryOrNull
import com.tabula.v3.ui.components.imageOrNull
import com.tabula.v3.ui.util.LqSizeFormat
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.tabula.v3.R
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
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqRadius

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
    val scope = rememberCoroutineScope()
    val backlog = vm.currentBacklog
    // r304（用户拍板）：查看器里上滑隔离 / 下滑忽略掉的那一项先从本页列表摘除 ——
    // 隔离会触发一次重扫（有延迟），不能让用户看着画面以为没生效。
    // r486：摘除**只由真回执驱动**（见下方 LaunchedEffect），不再乐观摘除 ——
    // 以前上滑立刻摘掉，但文件其实没搬走（缓存态/熔断/失败），用户以为处理完了。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // r738（用户报障「手势删除图片还是会卡顿」）：摘项改乐观——上滑飞出后立刻换页，
    // WebDAV 搬家在后台跑；失败回执把这一项放回列表（回滚），成功回执确认摘除。
    var nasPendingRemoval by remember { mutableStateOf<Set<String>>(emptySet()) }
    val rawItems = backlog?.nasOnly.orEmpty()
    // r776（用户报障「隔离后撤销 / 隔离后到隔离区恢复，NAS 独有里还是没有」）：
    // `viewerRemovedKeys` 是页面级**局部**状态，只增不减 —— 文件被撤销/还原回来后
    // VM 的清单已经重新包含这一项，可它还压在这个集合里，于是「文件回来了、列表看不见」。
    // 对账规则：清单里已经在的键，一律不再隐藏（幂等，失败回滚时天然无副作用）。
    // ⚠️ 只对账「回执驱动的摘除」，不对账 `nasPendingRemoval`（乐观摘除期间清单还没更新，
    // 一对账就把乐观效果抹掉了）。
    val viewerHidden = remember(rawItems, viewerRemovedKeys) {
        val present = rawItems.mapTo(HashSet(rawItems.size)) { it.identity.key }
        viewerRemovedKeys - present
    }
    // r310（跨页一致性）：以前只过滤 viewerItems，宫格 entries 仍用未过滤的 items，
    // 于是「查看器里删了、退回宫格那一项还在」（隔离区页 QuarantineScreen:209 早就是正确范式）。
    // 提到 items 这一层 ⇒ entries / byId / subtitle 计数同时生效；remember 保证引用稳定。
    val items = remember(rawItems, viewerHidden, nasPendingRemoval) {
        rawItems.filter { it.identity.key !in viewerHidden && it.identity.key !in nasPendingRemoval }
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
    // task: feedback-blocked-i18n —— 文案已进资源，这里只负责按当前语言落地。
    val blockedNotice = com.liangqing.photos.sync.NasIsolationFeedback
        .blockedByScan(backlog?.block, backlog)
        ?.format(context.resources)

    // r486：一次隔离的回执 —— 成功才摘项，失败说明原因。
    // r734（用户：各区域回执胶囊统一为手机牌堆撤销胶囊样式）：Toast 换 UndoSnackbar
    //（纯回执模式 undoText=""——隔离不可在浏览器里撤销，去隔离区放回）。
    var nasViewerReceipt by remember { mutableStateOf<String?>(null) }
    // r747：回执要不要带「撤销」。只有**上滑隔离**能在本页就地撤销（下滑忽略要去 NAS 同步页恢复）。
    var receiptUndoable by remember { mutableStateOf(false) }
    var receiptKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 本次动作是不是上滑隔离 —— onDelete 置位，回执到达时据此决定给不给撤销按钮。
    var pendingQuarantineKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(vm.lastActionOutcome) {
        val outcome = vm.lastActionOutcome ?: return@LaunchedEffect
        nasViewerReceipt = outcome.message
        if (outcome.keys.isNotEmpty()) {
            viewerRemovedKeys = viewerRemovedKeys + outcome.keys
            nasPendingRemoval = nasPendingRemoval - outcome.keys
            // r765（用户报障①）：能不能撤销只看**这一轮真的记没记下来回搬的去向**（r760 起有 moves 才能撤）。
            // 以前只看 pendingQuarantineKeys —— 它一旦被其它手势/回执清空，回执照样说"已隔离"却没有撤销，
            // 用户就以为撤销过了。keys 本身也从回执里兑，不靠另一个可能已被清空的状态。
            receiptUndoable = vm.lastNasQuarantineMoves.isNotEmpty()
            receiptKeys = pendingQuarantineKeys.ifEmpty { outcome.keys }
            // r774（用户报障②「上滑后没跳下一张、退回浏览器」）：不再关查看器。隔离的这张已从
            // items 摘除（viewerRemovedKeys），列表收缩后 pager 停在原页号自然显示下一张 ⇒ 等价
            // 「自动跳下一张」。同时下方传 dismissOnTap = !receiptUndoable：撤销胶囊浮层期间
            // 查看器不响应点按关闭，避免「点撤销变成关大图」（r765 踩过的坑），胶囊即可点。
        } else {
            // 失败回滚：乐观摘除的那几项放回列表。
            viewerRemovedKeys = viewerRemovedKeys - nasPendingRemoval
            nasPendingRemoval = emptySet()
            receiptUndoable = false
            receiptKeys = emptySet()
        }
        pendingQuarantineKeys = emptySet()
        vm.consumeActionOutcome()
    }

    // r675（用户拍板）：进页自动补扫（15 分钟 + 仅 Wi-Fi），扫完自动核对失效条目。
    // 仅在本页发起的那一轮扫描收尾后才自动核对 —— 不把别处（冷启动/下拉）的扫描
    // 当成触发条件，避免每次进页都跑一遍逐目录 PROPFIND。
    var autoScanStarted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (backlog != null && vm.showingCachedBacklog) {
            autoScanStarted = vm.autoScanForBacklogIfNeeded()
        }
    }
    LaunchedEffect(vm.state, autoScanStarted) {
        if (autoScanStarted && vm.state !is SyncUiState.Scanning) {
            autoScanStarted = false
            if (backlog?.nasOnly?.isNotEmpty() == true && !vm.pruneProgress.running) {
                vm.pruneMissingNasEntries()
            }
        }
    }

    val byId = remember(items) { items.associateBy { it.identity.key } }
    val viewerItems = remember(viewingOrder, byId, items) {
        if (viewingOrder.isEmpty()) items else viewingOrder.mapNotNull { byId[it] }
    }
    val nasLive = rememberNasLiveResolver()

    CollectionScreen(
        title = stringResource(R.string.cp_nas_only_title),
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
                        .clip(RoundedCornerShape(LqRadius.Chip))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.cp_last_clean_failures, fails),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        // r860（普查 A-4）：全仓最长提示语，右侧还有「重试」按钮挤宽度。
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.retryClean() }) {
                        Text(stringResource(R.string.cp_retry), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            vm.cleanProgress?.let { prog ->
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
                        stringResource(R.string.cp_isolating_progress, prog.done, prog.total),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        // r860（普查 A-5）：同族提示条，位数多时不能硬裁。
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { vm.cancelClean() }) {
                        Text(stringResource(R.string.cp_cancel), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        },
        subtitle = if (items.isEmpty()) {
            stringResource(R.string.cp_nas_only_subtitle_empty)
        } else {
            stringResource(R.string.cp_nas_only_subtitle, items.size)
        },
        entries = remember(items, nasLive, context) {
            items.map { item ->
                val name = item.identity.key.substringBeforeLast('@')
                val path = item.paths.firstOrNull().orEmpty()
                val url = item.paths.firstOrNull()?.let { runCatching { vm.urlFor(it) }.getOrNull() }
                CollectionEntry(
                    id = item.identity.key,
                    title = name,
                    subtitle = collectionSubtitle(
                        folder = folderTail(item.paths.firstOrNull(), isFilePath = true),
                        sizeText = LqSizeFormat.of(item.sizeBytes ?: 0L),
                        pathCountText = if (item.paths.size > 1) {
                            context.getString(R.string.cp_nas_path_count, item.paths.size)
                        } else null,
                        stampText = formatStamp(
                            item.lastModifiedMillis,
                            context.getString(R.string.i18n_collection_time_unknown)
                        )
                    ),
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
            }.toImmutableList()
        },
        emptyText = when {
            backlog != null -> stringResource(R.string.cp_nas_only_empty_none)
            vm.state is SyncUiState.Scanning -> stringResource(R.string.cp_nas_only_empty_scanning)
            vm.state is SyncUiState.BacklogCleaned -> stringResource(R.string.cp_empty_cleaned)
            else -> stringResource(R.string.cp_empty_no_scan)
        },
        onBack = onBack,
        onRefresh = nasRescan.second,
        refreshing = nasRescan.first,
        onOpen = { id, rect, order ->
            viewing = byId[id]; viewingRect = rect; viewingOrder = order
        },
        notice = {
            // r675（用户拍板）：扫描与预览、失效条目核对全部改为后台自动，
            // 详情区只剩一张状态卡；重试只在失败时以文字链露出。
            NasAutoMaintenanceNotice(vm, backlog != null)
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
                    Text(stringResource(R.string.cp_ignored_count, vm.ignoredCount), fontSize = LqFont.Caption, color = LqColor.secondaryText())
                    Box(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.cp_restore),
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.padding(6.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.clearIgnoredIdentities() }
                    )
                }
            }
            // r675：失效条目核对并入自动维护状态卡（NasAutoMaintenanceNotice），这里不再单列入口。
        },
        actions = { selected ->
            // 外壳（渐变底 + SpaceEvenly）由 CollectionScreen 的 BatchActionBar 统一提供，
            // 这里只放动作项，与回收站 / 相册页一致。
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Block,
                label = stringResource(R.string.cp_ignore),
                tint = LqColor.secondaryText(),
                onClick = { if (selected.isNotEmpty()) vm.ignoreIdentities(selected) }
            )
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Inventory2,
                label = stringResource(R.string.cp_quarantine),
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
        },
    )

    // 查看器统一（B1-3）：NAS 独有从单项 MediaViewerOverlay 切到统一查看器远端分支，
    // 整份清单传入获得左右翻页；网格缓存位图随条目当预览。
    viewing?.let { item ->
        val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                initialIndex = viewerItems.indexOfFirst { it.identity.key == item.identity.key }.coerceAtLeast(0),
                sourceRect = viewingRect,
                items = viewerItems.map { entry ->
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
                }.map { it.asViewerItem() }
            ),
            onDismiss = { viewing = null },
            // r304（用户 2026-11-09 拍板）：上滑 = 移入隔离区（可还原），下滑 = 忽略（放行）。
            // 隔离：与批量条「隔离」同一个 vm.cleanBacklog(setOf(key))，会触发重扫；
            // 忽略：与批量条「忽略」同一个 vm.ignoreIdentities，NAS 同步页可一键恢复；
            // 熔断时 onDeleteEntry 传 null ⇒ 上滑不出提示条，与批量条的 canCleanUp 门控一致。
            swipeHints = ViewerSwipeHints.nasQuarantine(LocalContext.current),
            // r486：上滑**永远接**，闸门交给 vm。以前熔断时传 null ⇒ 手势整段不注册，
            // 用户上滑毫无反应也没有任何解释（「手势没法操作」的观感来源之一）。
            // 摘项只由回执驱动（见页面顶部 LaunchedEffect），失败时照片会回原位。
            onDelete = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    // r738：乐观摘除——飞出动画放完 pager 立刻换页；失败回执放回。
                    nasPendingRemoval = nasPendingRemoval + entry.key
                    // r747：标记本次是隔离 —— 成功回执才会给「撤销」。
                    pendingQuarantineKeys = setOf(entry.key)
                    vm.cleanBacklog(setOf(entry.key))
                }
            },
            onClassify = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    // 忽略不可在本页撤销（去 NAS 同步页恢复忽略名单），回执只报结果。
                    pendingQuarantineKeys = emptySet()
                    vm.ignoreIdentities(setOf(entry.key))
                    viewerRemovedKeys = viewerRemovedKeys + entry.key
                }
            },
            // r774：撤销胶囊浮层期间禁用「点按关闭」，让点撤销打到胶囊而不是关大图。
            dismissOnTap = !receiptUndoable
        )
    }

    // r747（用户报障「NAS 独有上滑后没有撤销胶囊」）：回执必须画在**大图之上**。
    // 大图是页面里后发射的覆盖层，CollectionScreen 的 bottomOverlay 槽在它下面 ——
    // 之前回执就藏在大图背后，上滑后什么都看不见。这里单独浮一层，并给隔离回执补上撤销。
    Box(Modifier.fillMaxSize()) {
        UndoSnackbarBottom(
            visible = nasViewerReceipt != null,
            message = nasViewerReceipt.orEmpty(),
            undoText = if (receiptUndoable) context.getString(R.string.common_undo) else "",
            // r780（真机实测）：隔离回执原来只活 3 秒 —— 而隔离本身要走一次网络 MOVE，
            // 回执落下时往往已经过了一两秒，用户根本来不及点「撤销」（我自己连点五次都点空）。
            // 可撤销的一律给 6 秒，与 NAS 牌堆同款；纯回执仍 3 秒。
            onUndo = {
                scope.launch {
                    android.util.Log.i(
                        "LqQuarantine",
                        "ui undo tapped vm=${System.identityHashCode(vm)} keys=${receiptKeys.size}"
                    )
                    val ok = vm.undoNasQuarantine()
                    android.util.Log.i("LqQuarantine", "ui undo result ok=$ok")
                    if (ok) {
                        // 放回列表：把这几项从「已摘除」里拿掉，宫格与查看器都会重新出现。
                        viewerRemovedKeys = viewerRemovedKeys - receiptKeys
                        nasViewerReceipt = context.getString(R.string.nas_receipt_undone_restore)
                    } else {
                        nasViewerReceipt = context.getString(R.string.cp_undo_failed)
                    }
                    receiptUndoable = false
                    receiptKeys = emptySet()
                }
            },
            duration = if (receiptUndoable) 6_000L else 3_000L,
            onDismiss = {
                nasViewerReceipt = null
                receiptUndoable = false
                receiptKeys = emptySet()
            }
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
    /** r744：大图里的 HDR 标注开关（与手机图集同一个偏好）。 */
    showHdrBadges: Boolean = true,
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
     * r743（用户报障）：归类弹窗的封面图池 —— 必须和手机图集传同一份（`visibleImages`）。
     *
     * 以前这里固定传 `emptyList()`，而 `AlbumPickerDialog` 是按 `album.coverImageId` 从池子里
     * 找封面的 ⇒ 手机独有的弹窗每一行都退化成「色块 + emoji」，手机图集那边是真实照片缩略图。
     * 同一个组件、同一份数据源，用户看到的却是两个页面。
     */
    albumCoverPool: List<com.tabula.v3.data.model.ImageFile> = emptyList(),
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
    // r734：回执胶囊的消息状态——必须在 CollectionScreen 调用**之前**声明（前向引用会让推断崩）。
    var phoneViewerReceipt by remember { mutableStateOf<String?>(null) }
    val rawItems = backlog?.phoneOnly.orEmpty()
    // r776：与 NAS 独有一页同一条对账规矩（见 NasOnlyCollectionScreen 的 viewerHidden）——
    // 清单里已经回来的键不再隐藏，撤销/还原后不会「文件回来了列表还空着」。
    val viewerHidden = remember(rawItems, viewerRemovedKeys) {
        val present = rawItems.mapTo(HashSet(rawItems.size)) { it.identity.key }
        viewerRemovedKeys - present
    }
    // 软删的文件还在 MediaStore，下次扫描仍会扫到 —— 与相册页同一条规矩：按回收站过滤。
    // 同一身份可能有多个副本 URI，全部都在回收站里才整项隐藏；**uris 为空的项必须保留**
    // （r137 实测：340 项的 uris 全空时 `all` 恒真会把整页清空——空 uris 保留显示，缩略图退图标占位）。
    // r310：回收站过滤 + 查看器剔除合到同一层，宫格 entries 才会同步更新。
    val items = remember(rawItems, recycledKeys, viewerHidden) {
        rawItems
            .filter { item -> item.uris.isEmpty() || item.uris.none { it in recycledKeys } }
            .filter { item -> item.identity.key !in viewerHidden }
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
    val blockNoticeRes = blockedListNoticeRes(backlog?.block)

    CollectionScreen(
        title = stringResource(R.string.cp_phone_only_title),
        // 熔断时副标题只给短结论，详细说明留给空态 —— 两处写同一句会显得啰嗦。
        subtitle = when {
            blockNoticeRes != null -> stringResource(R.string.cp_blocked_short)
            items.isEmpty() -> stringResource(R.string.cp_phone_only_subtitle_empty)
            // r656（用户拍板文案候选 C）：105 字精到 47 字，代价是丢「只有你自己能分辨」的
            // 人话语气；删除链路说明压缩但两段事实（先进 App 回收站 / 清空才进系统）都保留。
            else -> stringResource(R.string.cp_phone_only_subtitle, items.size)
        },
        entries = remember(items, featureLookup, nasLive, context) {
            items.map { item ->
                val name = item.identity.key.substringBeforeLast('@')
                // 手机上有副本 → 本机深扫结论优先（那份认归属应用，更准）；查不到再按命名判。
                val feature = item.uris.firstOrNull()?.let { featureLookup.lookup(it) }
                val path = item.relativePaths.firstOrNull().orEmpty()
                val size = com.liangqing.photos.sync.Identities.sizeBytesOf(item.identity)
                CollectionEntry(
                    id = item.identity.key,
                    title = name,
                    subtitle = collectionSubtitle(
                        // r900：空 relativePath（手机独有清单里同一目录下混有多级路径时会出现）会让
                        // joinToString 拼出「a ·  · b」连续分隔符，先滤掉空串再拼。
                        folder = item.relativePaths.filter { it.isNotBlank() }
                            .joinToString(" · ") { folderTail(it) },
                        sizeText = LqSizeFormat.of(com.liangqing.photos.sync.Identities.sizeBytesOf(item.identity) ?: 0L),
                        stampText = formatStamp(
                            item.takenAtMillis,
                            context.getString(R.string.i18n_collection_time_unknown)
                        )
                    ),
                    isVideo = item.mediaType == MediaType.VIDEO,
                    sizeBytes = size,
                    timeMillis = item.takenAtMillis,
                    relativePath = item.relativePaths.firstOrNull(),
                    // r541：手机侧 relativePath 是 MediaStore 的 RELATIVE_PATH（目录），不需要去文件名
                    folderLabel = folderTail(item.relativePaths.firstOrNull()),
                    mimeType = mimeFromName(name),
                    isLive = feature?.isLive ?: nasLive.live(null, path, name),
                    isScreenRecording = feature?.isScreenRecording ?: nasLive.screenRecording(path, name),
                    // r764（用户：手机独有宫格没有 HDR 标注）：本机照片能直接读头判 HDR，
                    // 探针复用「回收站/查看器」同一条 URI→ImageFile 转换（那里有单测钉住
                    // 「相册名取最后一段」「URI 解不出数字 id 就跳过」两个易错点）。
                    // 视频不判（HDR 是照片的标注，与相册页同一取舍）。
                    hdrProbe = if (item.mediaType == MediaType.IMAGE) {
                        item.toRecycleImageFile()?.let { HdrProbe(id = it.id, uri = it.uri.toString()) }
                    } else null
                )
            }.toImmutableList()
        },
        emptyText = when {
            blockNoticeRes != null -> stringResource(blockNoticeRes)
            backlog != null -> stringResource(R.string.cp_phone_only_empty_none)
            // 对齐中（粘性结论显示在图库瓦片上，但本页只认已定的扫描结论）
            vm.state is SyncUiState.Scanning -> stringResource(R.string.cp_phone_only_empty_scanning)
            vm.state is SyncUiState.BacklogCleaned -> stringResource(R.string.cp_empty_cleaned)
            else -> stringResource(R.string.cp_empty_no_scan)
        },
        onBack = onBack,
        onRefresh = nasRescan.second,
        refreshing = nasRescan.first,
        onOpen = { id, rect, order ->
            // r744：转不出 ImageFile 的项（uris 为空 / 非 MediaStore 数字 id）本来也渲染不出画面，
            // 以前会进一个全黑的大图。现在直接不打开。
            val target = byId[id]
            if (target != null && target.toRecycleImageFile() != null) {
                viewing = target; viewingRect = rect; viewingOrder = order
            }
        },
        notice = {
            RescanNotice(vm, backlog == null)
            // 待系统确认的移入回收站请求必须**始终**能看见：之前放在"有勾选才显示"的动作区里，
            // 一旦勾选被清空（重进页面/切筛选），用户就再也找不到那个确认入口了。
            if (vm.phoneOnlyAwaitingConsent > 0) {
                Column(Modifier.padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)) {
                    // r654（UI 自查）：r650 立了「全 App 按钮只许 LqButton」的规矩，这枚 OutlinedButton
                    // 漏网 —— 默认描边在浅色玻璃上是 19% 透明白（r641 同坑），且与全 App 按钮不同款。
                    com.tabula.v3.ui.components.LqButton(
                        text = stringResource(R.string.cp_go_confirm_trash, vm.phoneOnlyAwaitingConsent),
                        onClick = {
                            val sender = vm.pendingConsentRequest()
                            if (sender == null) {
                                Toast.makeText(context, context.getString(R.string.cp_no_pending_consent), Toast.LENGTH_SHORT).show()
                                vm.notifyPhoneOnlyConsentHandled()
                            } else {
                                // 关键：结果必须收得到。以前这里自己 startIntentSenderForResult，
                                // 全 App 没人接收那个请求码 —— 系统框确认了也不知道，列表永远不刷新。
                                // 现在交给 Activity 级 launcher，回调里再收尾。
                                val onResult: (Boolean) -> Unit = { granted ->
                                    vm.notifyPhoneOnlyConsentHandled()
                                    if (granted) {
                                        Toast.makeText(context, context.getString(R.string.cp_moved_to_system_trash), Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            // 系统落库有延迟，稍等一下再重扫，列表才会真的少掉这几项。
                                            delay(1200)
                                            vm.scanAndPlan()
                                        }
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.cp_consent_cancelled), Toast.LENGTH_SHORT).show()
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
                            }
                        },
                        tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
                        fillWidth = true
                    )
                    Text(
                        stringResource(R.string.cp_consent_hint),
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
                label = stringResource(R.string.cp_ignore),
                tint = LqColor.secondaryText(),
                onClick = { if (selectedItems.isNotEmpty()) vm.ignoreIdentities(selected) }
            )
            // r231：多选批量分享（删除类动作继续排最后）。
            BatchActionItem(
                icon = Icons.Outlined.Share,
                label = stringResource(R.string.cp_share),
                tint = LqColor.AccentBlue,
                onClick = {
                    share(selectedItems.mapNotNull { it.toRecycleImageFile()?.let(ShareIntents::targetOf) })
                }
            )
            BatchActionItem(
                icon = androidx.compose.material.icons.Icons.Outlined.Delete,
                // 与相册页同名同语义：先进 App 回收站（可恢复），清空时才进系统最近删除。
                label = stringResource(R.string.cp_move_to_recycle),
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
        },
        bottomOverlay = {
            com.tabula.v3.ui.components.UndoSnackbar(
                visible = phoneViewerReceipt != null,
                message = phoneViewerReceipt.orEmpty(),
                undoText = "",
                onUndo = {},
                onDismiss = { phoneViewerReceipt = null }
            )
        }
    )

    // r744（用户拍板）：手机独有**本来就是手机上的照片**，没理由走远端管线。
    // 切到手机图集那条本地管线（`images: List<ImageFile>`）之后，HDR/实况标注、收藏心形、
    // 信息面板全部自动一致 —— 不需要给查看器加 isFavoriteEntry / 详情 facts 之类的平行参数，
    // 那才是造第二套轮子。
    //
    // 转换闸门：`toRecycleImageFile()` 要求 uris 非空且末段是 MediaStore 数字 id；
    // 转不出来的项本来也渲染不出画面（旧实现是进一个全黑大图），这里直接不纳入查看器。
    val viewerPairs = remember(viewerItems, byId) {
        viewerItems.mapNotNull { entry ->
            val phoneItem = byId[entry.identity.key] ?: return@mapNotNull null
            val image = phoneItem.toRecycleImageFile() ?: return@mapNotNull null
            image to phoneItem
        }
    }
    val viewerImages = remember(viewerPairs) { viewerPairs.map { it.first } }
    // 收藏与手机图集同一套（AppPreferences.favoriteImageIds）；SharedPreferences 不是
    // Compose 状态，所以本地留一份 favoriteIds 驱动心形重组。
    val favPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    // 实况播放声音只在进页面时读一次，避免每次重组都打一次 SharedPreferences。
    val (playMotionSound, motionSoundVolume) = remember {
        favPrefs.playMotionSound to favPrefs.motionSoundVolume
    }

    val viewingPairIndex = viewing?.let { item ->
        viewerPairs.indexOfFirst { it.second.identity.key == item.identity.key }
    } ?: -1
    if (viewing != null && viewingPairIndex >= 0) {
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                items = viewerImages.map { it.asViewerItem() },
                initialIndex = viewingPairIndex,
                sourceRect = viewingRect
            ),
            onDismiss = { viewing = null },
            showHdr = showHdrBadges,
            showMotionPhoto = showMotionBadges,
            playMotionSound = playMotionSound,
            motionSoundVolume = motionSoundVolume,
            // r188：上滑 = 与批量「移入回收站」同一条软删链路；本页列表立即摘除该项。
            // r744：删完停在下一张（与手机图集一致），删空了才退出查看器。
            onDelete = { viewerItem ->
                viewerItem.imageOrNull?.let { image ->
                    val index = viewerPairs.indexOfFirst { it.first.key == image.key }
                    val phoneItem = viewerPairs.getOrNull(index)?.second
                    if (phoneItem != null) {
                        onDeleteBatch(listOf(phoneItem))
                        viewerRemovedKeys = viewerRemovedKeys + phoneItem.identity.key
                        val remaining = viewerPairs.filterNot { it.first.key == image.key }
                        viewing = remaining.getOrNull(index)?.second ?: remaining.lastOrNull()?.second
                    }
                }
            },
            // r191：下滑 = 归类到图集（复制链路，带 Toast 反馈）。
            onClassify = { viewerItem ->
                viewerItem.imageOrNull?.let { image ->
                    pendingClassifyImage = image
                    showClassifyPicker = true
                }
            },
            // r231：查看器单张分享。
            onShare = { viewerItem ->
                viewerItem.imageOrNull?.let { image -> share(listOf(ShareIntents.targetOf(image))) }
            },
            // r565/r744：收藏心形 —— 与手机图集同一套偏好与状态。
            isFavorite = { viewerItem -> viewerItem.imageOrNull?.id?.toString() in favoriteIds },
            onToggleFavorite = { viewerItem ->
                viewerItem.imageOrNull?.let { image ->
                    val id = image.id.toString()
                    val next = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
                    favPrefs.favoriteImageIds = next
                    favoriteIds = next
                }
            }
        )
    }

    // r191：下滑归类的选图集弹窗
    if (showClassifyPicker && pendingClassifyImage != null) {
        com.tabula.v3.ui.screens.AlbumPickerDialog(
            // r813：弹窗入口改吃不可变集合；封面池 remember 住，别每次重组复制。
            albums = remember(albums) { albums.toImmutableList() },
            // r743：与手机图集同一份封面池（以前写死 emptyList()，弹窗里全是 emoji 没有缩略图）
            allImages = remember(albumCoverPool) { albumCoverPool.toImmutableList() },
            title = stringResource(R.string.cp_classify_to_album),
            onAlbumSelect = { targetAlbumId ->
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backlog = vm.currentBacklog
    // r304（用户拍板）：与 NAS 独有同款 —— 上滑把 NAS 那份移入隔离区、下滑忽略整组。
    // 本页一组两副本，身份键是「nasKey|phoneKey」，摘除时用同一个复合键。
    var viewerRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    // r741（用户：四清单回执胶囊统一 + 删除卡顿同修）：乐观摘除 + 回执胶囊。
    var smViewerReceipt by remember { mutableStateOf<String?>(null) }
    var smPendingRemoval by remember { mutableStateOf<Set<String>>(emptySet()) }
    // r747：与 NAS 独有同款 —— 隔离回执给「撤销」，忽略不给。
    var smReceiptUndoable by remember { mutableStateOf(false) }
    var smReceiptKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var smPendingQuarantineKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val rawItems = backlog?.sizeMismatch.orEmpty()
    // r776：与另两页同一条对账规矩（复合键版）—— 撤销/还原后清单里已经回来的组不再隐藏。
    val viewerHidden = remember(rawItems, viewerRemovedKeys) {
        val present = rawItems.mapTo(HashSet(rawItems.size)) { it.nasIdentity.key + "|" + it.phoneIdentity.key }
        viewerRemovedKeys - present
    }
    // r310（跨页一致性）：同 NAS 独有页，把剔除提到 items 这一层，宫格 entries 才会同步。
    val items = remember(rawItems, viewerHidden, smPendingRemoval) {
        rawItems.filter {
            val compound = it.nasIdentity.key + "|" + it.phoneIdentity.key
            compound !in viewerHidden && compound !in smPendingRemoval
        }
    }
    var viewing by remember { mutableStateOf<SizeMismatchItem?>(null) }
    var viewingRect by remember { mutableStateOf(com.tabula.v3.ui.components.SourceRect()) }
    // r486：查看器按屏幕显示顺序翻页（与 NAS 独有页同一条规矩）。
    var viewingOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    // r741：Toast 换 UndoSnackbar 后 context2 不再使用（detekt 死码），删除。

    // r486：与 NAS 独有页同一套回执 —— 成功才摘项，失败说明原因。
    // r741：Toast → UndoSnackbar（纯回执模式，与另三清单统一）；乐观摘除失败回滚。
    LaunchedEffect(vm.lastActionOutcome) {
        val outcome = vm.lastActionOutcome ?: return@LaunchedEffect
        smViewerReceipt = outcome.message
        if (outcome.keys.isNotEmpty()) {
            val compound = items
                .filter { it.nasIdentity.key in outcome.keys }
                .map { it.nasIdentity.key + "|" + it.phoneIdentity.key }
            if (compound.isNotEmpty()) {
                viewerRemovedKeys = viewerRemovedKeys + compound
                smPendingRemoval = smPendingRemoval - compound
                smReceiptUndoable = smPendingQuarantineKeys.isNotEmpty()
                smReceiptKeys = compound.toSet()
            }
        } else {
            viewerRemovedKeys = viewerRemovedKeys - smPendingRemoval
            smPendingRemoval = emptySet()
            smReceiptUndoable = false
            smReceiptKeys = emptySet()
        }
        smPendingQuarantineKeys = emptySet()
        vm.consumeActionOutcome()
    }

    val byId = remember(items) { items.associateBy { it.nasIdentity.key + "|" + it.phoneIdentity.key } }
    val viewerItems = remember(viewingOrder, byId, items) {
        if (viewingOrder.isEmpty()) items else viewingOrder.mapNotNull { byId[it] }
    }
    val nasLive = rememberNasLiveResolver()
    val blockNoticeRes = blockedListNoticeRes(backlog?.block)

    CollectionScreen(
        title = stringResource(R.string.cp_size_mismatch_title),
        subtitle = if (blockNoticeRes != null) stringResource(R.string.cp_blocked_short) else
            stringResource(R.string.cp_size_mismatch_subtitle, items.size),
        entries = remember(items, featureLookup, nasLive, context) {
            items.map { item ->
                // 这一组两侧都有副本，本机结论优先；查不到才按命名判。
                val feature = item.phoneUris.firstOrNull()?.let { featureLookup.lookup(it) }
                val path = item.phoneRelativePaths.firstOrNull().orEmpty()
                CollectionEntry(
                    id = item.nasIdentity.key + "|" + item.phoneIdentity.key,
                    title = item.displayName,
                    subtitle = context.getString(
                        R.string.cp_entry_nas_phone_size,
                        LqSizeFormat.of(item.nasSizeBytes ?: 0L),
                        LqSizeFormat.of(item.phoneSizeBytes ?: 0L)
                    ) + " · " + formatStamp(
                        item.timeMillis,
                        context.getString(R.string.i18n_collection_time_unknown)
                    ),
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
            }.toImmutableList()
        },
        emptyText = when {
            blockNoticeRes != null -> stringResource(blockNoticeRes)
            backlog != null -> stringResource(R.string.cp_size_mismatch_empty_none)
            vm.state is SyncUiState.BacklogCleaned -> stringResource(R.string.cp_empty_cleaned)
            else -> stringResource(R.string.cp_empty_no_scan)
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
                label = stringResource(R.string.cp_move_to_quarantine),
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
        },
    )

    // 查看器统一（B1-3）：大小不同页的 NAS 旧版同样切到统一查看器远端分支，获得翻页。
    viewing?.let { item ->
        val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                initialIndex = viewerItems.indexOfFirst {
                    it.nasIdentity.key == item.nasIdentity.key && it.phoneIdentity.key == item.phoneIdentity.key
                }.coerceAtLeast(0),
                sourceRect = viewingRect,
                items = viewerItems.map { entry ->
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
                }.map { it.asViewerItem() }
            ),
            onDismiss = { viewing = null },
            // r304（用户拍板）：上滑把 NAS 上的旧版本移入隔离区（手机那份不动），下滑忽略整组。
            // 键是「nasKey|phoneKey」复合键：摘除和身份比对必须两边一致，否则会留下半组。
            swipeHints = ViewerSwipeHints.nasQuarantine(LocalContext.current),
            // r486：同 NAS 独有页 —— 上滑永远接，闸门交给 vm 并回一句话；摘项只由回执驱动。
            onDelete = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    // r741：乐观摘除——飞出后立刻换页；失败回执放回。
                    smPendingRemoval = smPendingRemoval + entry.key
                    // r747：标记本次是隔离 —— 成功回执才给「撤销」。
                    smPendingQuarantineKeys = setOf(entry.key.substringBefore('|'))
                    vm.cleanBacklog(setOf(entry.key.substringBefore('|')))
                }
            },
            onClassify = { viewerItem ->
                viewerItem.entryOrNull?.let { entry ->
                    smPendingQuarantineKeys = emptySet()
                    vm.ignoreIdentities(setOf(entry.key.substringBefore('|')))
                    viewerRemovedKeys = viewerRemovedKeys + entry.key
                }
            }
        )
    }

    // r747：与 NAS 独有同款 —— 回执必须浮在大图之上（否则藏在大图背后看不见）。
    Box(Modifier.fillMaxSize()) {
        UndoSnackbarBottom(
            visible = smViewerReceipt != null,
            message = smViewerReceipt.orEmpty(),
            undoText = if (smReceiptUndoable) context.getString(R.string.common_undo) else "",
            onUndo = {
                scope.launch {
                    val ok = vm.undoNasQuarantine()
                    if (ok) {
                        viewerRemovedKeys = viewerRemovedKeys - smReceiptKeys
                        smViewerReceipt = context.getString(R.string.nas_receipt_undone_restore)
                    } else {
                        smViewerReceipt = context.getString(R.string.cp_undo_failed)
                    }
                    smReceiptUndoable = false
                    smReceiptKeys = emptySet()
                }
            },
            onDismiss = {
                smViewerReceipt = null
                smReceiptUndoable = false
                smReceiptKeys = emptySet()
            }
        )
    }
}

/** 活动作用域：三个页面都与「NAS 同步」共用同一个 ViewModel，扫描结果不会因为翻页而丢。 */
@Composable
internal fun nasSyncViewModel(): NasSyncViewModel {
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

/**
 * 清单行副标题拼装：`目录 · 大小[ · 处数] · 时间`。
 * task: P1-4 副标题优先级
 *
 * 以前各页直接写
 * `目录 + " · " + 大小 + if (多路径) " · N 处" else "" + " · " + 时间`，
 * Kotlin 里 `else` 只绑到 `""`，后面的 `" · " + 时间` 整串被卷进 else 分支 ⇒
 * 多路径时**时间戳整段消失**，单路径时反而多出一段空段（同屏 3 段/4 段混杂）。
 * 这里改成逐段收集、空段跳过，运算符优先级不再参与拼装。
 *
 * 各段文案由调用方按原有来源格式化好传进来（[LqSizeFormat]、`formatStamp`、
 * `R.string.cp_nas_path_count`），本函数只管连接，不碰 `Context` 也不碰资源。
 *
 * @param folder 目录尾；空串表示没有可显示的目录，该段整段省略（不留前导分隔符）
 * @param sizeText 已格式化的大小文案
 * @param pathCountText 已格式化的「NAS N 处」；null / 空白表示不显示这一段
 * @param stampText 已格式化的时间戳；null / 空白表示不显示这一段
 */
internal fun collectionSubtitle(
    folder: String,
    sizeText: String,
    pathCountText: String? = null,
    stampText: String? = null
): String = listOfNotNull(
    folder.takeIf { it.isNotBlank() },
    sizeText.takeIf { it.isNotBlank() },
    pathCountText?.takeIf { it.isNotBlank() },
    stampText?.takeIf { it.isNotBlank() }
).joinToString(" · ")

/**
 * 时间未知就明说 —— 用空白或今天的日期顶替，会让"按新旧"这件事变得不可信。
 *
 * task: i18n-18 —— [unknownText] 由调用方在 Composable 层取
 * `R.string.i18n_collection_time_unknown` 传进来（本函数是纯函数，不依赖 Context）。
 */
internal fun formatStamp(millis: Long?, unknownText: String): String =
    com.tabula.v3.ui.util.LqDateFormat.isoDayOrUnknown(millis, unknownText)

/**
 * 清单还没有扫描结论时空态里的"重新扫描"直达按钮 —— 以前得回「NAS 同步」页按一次，现在就地可扫。
 * 只在确实没有积压结论时出现；扫描中禁用并写明状态。
 */
@Composable
internal fun RescanNotice(vm: NasSyncViewModel, hasNoBacklog: Boolean) {
    if (!hasNoBacklog) return
    val scanning = vm.state is SyncUiState.Scanning
    // r654（UI 自查）：同上，OutlinedButton → LqButton（默认描边浅色玻璃隐形 + 按钮不同款）。
    com.tabula.v3.ui.components.LqButton(
        text = if (scanning) stringResource(R.string.cp_scanning) else stringResource(R.string.cp_rescan),
        onClick = { vm.scanAndPlan() },
        enabled = !scanning,
        tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
        fillWidth = true,
        modifier = Modifier
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 8.dp)
    )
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
            if (queued > 0) stringResource(R.string.cp_cache_queued, queued)
            else stringResource(R.string.cp_cache_explain),
            fontSize = LqFont.Caption,
            color = LqColor.AccentBlue
        )
        // r654（UI 自查）：同上，OutlinedButton → LqButton。
        com.tabula.v3.ui.components.LqButton(
            text = when {
                scanning || queued > 0 -> stringResource(R.string.cp_scanning)
                else -> stringResource(R.string.cp_rescan_preview)
            },
            onClick = { vm.scanAndPlan() },
            enabled = !scanning && queued == 0,
            tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
            fillWidth = true,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/**
 * r675（用户拍板「两个按键都弄成后台自动运行的项目」）：NAS 独有的自动维护状态卡。
 *
 * 扫描与预览（15 分钟一次、仅 Wi-Fi）、失效条目核对（扫描后自动串行）都不再有按钮；
 * 这里只报告状态。失败保留一行「点此重试」，避免网络恢复后没有出口。
 */
@Composable
internal fun NasAutoMaintenanceNotice(vm: NasSyncViewModel, hasBacklog: Boolean) {
    // r757（用户报障）：浅色模式下「扫描与预览」「失效条目核对」两行完全看不清。
    // 这两行原来用 MaterialTheme.colorScheme.onBackground —— 一旦启用了玻璃主题，
    // LiquidGlassColorScheme 把这一位设成**白色**（背景是蓝灰渐变），而这两页的说到底
    // 画在浅色页面底（WarmWhite）上 ⇒ 白字白底。改用全 App 一致的主题 token：
    // LqColor.primaryText —— 深色纯白、浅色纯黑，与同卡片的 secondaryText 同一套判定。
    val isDarkTheme = LocalIsDarkTheme.current
    val labelColor = LqColor.primaryText(isDarkTheme)
    val scanning = vm.state is SyncUiState.Scanning
    val failed = vm.state is SyncUiState.Failed
    val prune = vm.pruneProgress
    val scanStatus = when {
        scanning -> stringResource(R.string.cp_scan_status_scanning)
        failed -> stringResource(R.string.cp_scan_status_failed)
        vm.lastScanAtMillis > 0 -> stringResource(
            R.string.cp_scan_status_done,
            com.tabula.v3.ui.util.LqDateFormat.shortDateTime(vm.lastScanAtMillis)
        )
        else -> stringResource(R.string.cp_scan_status_none)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 4.dp)
    ) {
        Text(
            stringResource(R.string.cp_auto_maintenance),
            fontSize = LqFont.Caption,
            color = LqColor.secondaryText()
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("•", color = if (scanning) LqColor.AccentBlue else LqColor.secondaryText(), fontSize = LqFont.Caption)
            Text(stringResource(R.string.i18n_collection_scan_preview), fontSize = LqFont.Caption, color = labelColor, modifier = Modifier.padding(start = 6.dp))
            Box(Modifier.weight(1f))
            Text(
                scanStatus,
                fontSize = LqFont.Micro,
                color = when {
                    scanning -> LqColor.AccentBlue
                    failed -> LqIconTint.Amber
                    else -> LqColor.secondaryText()
                }
            )
        }
        if (failed) {
            Text(
                stringResource(R.string.cp_retry_here),
                color = LqColor.AccentBlue,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        vm.scanAndPlan()
                    }
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("•", color = if (prune.running) LqColor.AccentBlue else LqColor.secondaryText(), fontSize = LqFont.Caption)
            Text(stringResource(R.string.i18n_collection_prune_check), fontSize = LqFont.Caption, color = labelColor, modifier = Modifier.padding(start = 6.dp))
            Box(Modifier.weight(1f))
            Text(
                when {
                    prune.running -> stringResource(R.string.cp_prune_running, prune.done, prune.total)
                    hasBacklog -> stringResource(R.string.cp_prune_auto)
                    else -> stringResource(R.string.cp_prune_pending)
                },
                fontSize = LqFont.Micro,
                color = if (prune.running) LqColor.AccentBlue else LqColor.secondaryText()
            )
        }
    }
}

/**
 * 熔断生效时，「手机独有」「大小不同」两份清单是**被扣住的，不是空的**
 * （`Backlog` 在 block 非空时强制给 emptyList，防止残缺扫描把清单撑假）。
 * 页面必须说清这一点：写"没有多余项"会让人以为已经对齐干净了。
 *
 * task: i18n-batch2 —— 三种熔断各一句说明，改返回资源键：本函数是非 Composable 纯函数、
 * 拿不到 Context；解析留给两个调用点（副标题只要短结论，空态显示这句长的）。
 */
internal fun blockedListNoticeRes(block: BacklogBlock?): Int? = when (block) {
    BacklogBlock.SCAN_INCOMPLETE -> R.string.cp_blocked_scan_incomplete
    BacklogBlock.PHONE_SIDE_EMPTY -> R.string.cp_blocked_phone_side_empty
    BacklogBlock.MATCH_RATE_TOO_LOW -> R.string.cp_blocked_match_rate_low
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
/**
 * 「根目录」是**分组键 / 排序键**，不是可翻译文案。
 *
 * `folderTail` 被 6 个文件、含 `GalleryGrouping` 这类无 Context 的纯函数调用，
 * 返回值还会被 `groupBy` / `sortedBy` 消费。r921 试过参数化（`rootLabel` 由调用方传），
 * 编译直接炸出 5 个文件 7 处调用点，且这些地方多数拿不到 Context ⇒ **判定为键，不迁**。
 * 已在 `docs/i18n-locked.txt` D 类登记。
 */
private const val FOLDER_ROOT_KEY = "根目录"

internal fun folderTail(path: String?, isFilePath: Boolean = false): String {
    if (path.isNullOrBlank()) return ""
    var trimmed = path.trim().trimEnd('/')
    if (isFilePath) trimmed = trimmed.substringBeforeLast('/', "")
    val segments = trimmed.split('/').filter { it.isNotEmpty() }
    return if (segments.isEmpty()) FOLDER_ROOT_KEY else segments.takeLast(2).joinToString("/")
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

// r681：goldButtonColors() 死代码已删（零调用；主按钮统一 AccentBlue 后金色 token 一并退役）。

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
