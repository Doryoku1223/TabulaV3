package com.tabula.v3.ui.screens

import android.Manifest
import com.tabula.v3.ui.components.imageOrNull
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqWidthClass
import com.tabula.v3.ui.components.asViewerItem
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import coil.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liangqing.photos.hash.HashBackfillScheduler
import com.liangqing.photos.nas.NasNotifier
import com.tabula.v3.R
import com.tabula.v3.data.cache.HashBackfillPolicy
import com.tabula.v3.data.cache.HashBackfillProgress
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.PairZoomPolicy
import com.tabula.v3.data.repository.DupGroup
import com.tabula.v3.data.repository.DupMember
import com.tabula.v3.data.repository.DuplicateHandledStore
import com.tabula.v3.data.repository.DuplicateInventory
import com.tabula.v3.data.repository.SimilarGroup
import com.tabula.v3.data.repository.SimilarGroupDetector
import com.tabula.v3.data.repository.SimilarPairPolicy
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqSurfaceTone
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqLoading

/**
 * r244：重复/相似清单改「上下双窗 + 共享缩放」。
 *
 * 用户 2026-11-06 报「界面太丑、顶部都是黑的」，拍板四项：
 * ① 配色跟随系统主题（浅色 = 浅灰卡片窗 + 白信息条，深色 = 深灰卡片窗）；
 * ② 两窗共用同一份 scale / pan / 缩放中心：双指缩放、单指平移、点任一窗以该点为中心放大一档，
 *    另一窗同步，方便对齐比对细节；双击回 1×；
 * ③ **1× 时上滑仍删**（绿条 + 全局撤销条），放大后单指只平移，绝不误删；
 * ④ 移除 r242 的固定框同步卷动与满宽等比，双窗固定各半高；
 *    信息条、r243 进度细条、底部三按钮、全屏大图全部保留。
 *
 * 判定仍只有引擎那一份；删除只走调用方注入的软删链路（回收站可还原、当场可撤销）。
 * 视频依旧不参与。
 */

/** 两窗共享的变换状态。放在父层，任一窗写入都会让两窗一起重绘。 */
// r615：private → internal——收进 DuplicateListLocalState（独立文件）需要跨文件可见。
internal data class ZoomViewState(
    val scale: Float = PairZoomPolicy.MIN_SCALE,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f
)

/** r244 配色跟随系统主题，四块纯黑全部换掉。 */
private data class PairColors(
    val pageBg: Color,
    val windowBg: Color,
    val infoBg: Color,
    val infoText: Color,
    val infoSecondary: Color,
    val divider: Color,
    val topBar: Color,
    val textColor: Color,
    val secondaryText: Color,
    /** r245：底部文字胶囊的底色，与整理范围页 ScopeChip 同一套视觉。 */
    val chipBg: Color
)

@Composable
private fun rememberPairColors(): PairColors {
    val dark = LocalIsDarkTheme.current
    return remember(dark) {
        if (dark) {
            PairColors(
                pageBg = LqColor.background(dark),
                windowBg = LqColor.background(dark),
                infoBg = LqColor.cardElevated(dark),
                // r976：下面两档是这一页**刻意设计过的暖灰**（不是 ink / ink2 的取值），
                // 现已收进 LqSurfaceTone.warmInk / warmInkSecondary，取值逐位不变。
                infoText = LqSurfaceTone.warmInk(dark),
                infoSecondary = LqSurfaceTone.warmInkSecondary(dark),
                divider = LqColor.divider(dark),
                topBar = LqColor.background(dark),
                textColor = LqColor.primaryText(dark),
                secondaryText = LqColor.secondaryText(dark),
                chipBg = LqColor.controlTrack(dark)
            )
        } else {
            PairColors(
                pageBg = LqColor.background(dark),
                windowBg = LqColor.background(dark),
                infoBg = LqColor.cardElevated(dark),
                infoText = LqSurfaceTone.warmInk(dark),
                infoSecondary = LqSurfaceTone.warmInkSecondary(dark),
                divider = LqColor.divider(dark),
                topBar = LqColor.background(dark),
                textColor = LqColor.primaryText(dark),
                secondaryText = LqColor.secondaryText(dark),
                chipBg = LqColor.controlTrack(dark)
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun DuplicateListScreen(
    // r823：图池入口改不可变（调用点是 filter 出来的新列表，末尾转）。
    images: ImmutableList<ImageFile>,
    onBack: () -> Unit,
    onDeleteBatch: (List<ImageFile>) -> Unit,
    /** r249：回收站实时快照（张数 + 字节），空态「待释放」用。 */
    recycleCount: Int = 0,
    recycleBytes: Long = 0L
) {
    val context = LocalContext.current

    // r874（用户拍板）：底部补分享 + 收藏（回收站/隔离区除外，那两个页面刻意不做）。
    val favPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    val shareViewer = com.tabula.v3.ui.components.rememberShareLauncher()
    val colors = rememberPairColors()
    val accentColor = LqColor.AccentBlue
    // r249：清理战果累计（全 App 软删链路尾端累加，持久化）。
    val statsStore = remember { com.tabula.v3.data.repository.CleanupStatsStore(context) }
    // r248（方案 A）：跳过/保留的已处理记录持久化——重开 App 不再回到队列；
    // 反悔走「已处理记录」页（单个恢复 / 全部重置）。删除不进这里（回收站过滤天然管）。
    val handledStore = remember { DuplicateHandledStore(context) }
    // r615：页面本地状态 14 个 `by remember` 收进 DuplicateListLocalState（每个
    // `by remember` 都是一个寄存器，理由见类注释；口径同 r610 CollectionLocalState）。
    val local = remember {
        DuplicateListLocalState(
            initialCumStats = statsStore.load(),
            initialHandledRecords = handledStore.load(),
            initialNotifyGranted = NasNotifier.canNotify(context)
        )
    }
    val skipIds = remember(local.handledRecords) {
        local.handledRecords.filter { it.decision == DuplicateHandledStore.DECISION_SKIP }.map { it.id }.toSet()
    }
    val keepPairIds = remember(local.handledRecords) {
        local.handledRecords.filter { it.decision == DuplicateHandledStore.DECISION_KEEP }.map { it.id }.toSet()
    }

    fun resetZoom() {
        local.zoom = ZoomViewState()
        local.hintName = null
    }

    // r243：后台补算进度（Worker 写、页面每秒读一次），顶部细条据此显示，算完自动消失。
    val backfillStore = remember { HashBackfillProgress(context) }
    val backfill by produceState(initialValue = backfillStore.snapshot(), key1 = Unit) {
        while (isActive) {
            value = backfillStore.snapshot()
            delay(1000L)
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { local.notifyGranted = NasNotifier.canNotify(context) }

    LaunchedEffect(Unit) { HashBackfillScheduler.enqueueIfNeeded(context) }

    // r264：同版本内的失败条目会被永久跳过（那是 G18 挂 200 多轮的真正形状），
    // 所以「重新补算」要先把这些条目从缓存里删掉，Worker 才会把它们当成待算项。
    val retryScope = rememberCoroutineScope()
    fun retryHashBackfill() {
        retryScope.launch {
            withContext(Dispatchers.IO) { ImageHashCache.getInstance(context).clearFailures() }
            HashBackfillScheduler.enqueueIfNeeded(context)
        }
    }

    LaunchedEffect(images.isNotEmpty(), local.scanTick) {
        if (images.isEmpty()) return@LaunchedEffect
        local.groups = SimilarGroupDetector(ImageHashCache.getInstance(context))
            .detectSimilarGroups(images)
        local.removedKeys = emptySet()
        local.handledKeys = emptySet()
        local.feedback = ""
        local.deletedThisSession = 0
        local.cursorIndex = 0
        resetZoom()
    }

    val byKey = remember(images) { images.associateBy { it.key } }
    val pairs = remember(local.groups, local.removedKeys, local.handledKeys, skipIds, keepPairIds, byKey) {
        local.groups.orEmpty()
            .filterNot { it.id in skipIds }
            .flatMap { group ->
                val alive = group.images.filterNot { it.key in local.removedKeys }
                SimilarPairPolicy.pairKeys(alive.map { it.toDupMember() })
                    .filterNot { (keepKey, candidateKey) ->
                        candidateKey in local.handledKeys ||
                            DuplicateHandledStore.pairId(keepKey, candidateKey) in keepPairIds
                    }
                    .mapNotNull { (keepKey, candidateKey) ->
                        val keep = byKey[keepKey]
                        val candidate = byKey[candidateKey]
                        if (keep != null && candidate != null) {
                            // r585n4：带上检测器保留的相似度百分比（规范化 pair key 查表）
                            val pairKey = if (keepKey < candidateKey) keepKey + "|" + candidateKey
                            else candidateKey + "|" + keepKey
                            Quadruple(group.id, keep, candidate, group.pairSimilarity[pairKey])
                        } else {
                            null
                        }
                    }
            }
    }
    // r247：翻看游标——处理掉一组后游标停在原位（下一组滑进来），越界由 clamp 兜住。
    val current = if (pairs.isEmpty()) null else pairs[local.cursorIndex.coerceIn(0, pairs.lastIndex)]

    // 换一对就把共享变换复位，别把上一对的放大倍数/视口带过去。
    LaunchedEffect(current?.second?.key, current?.third?.key) { resetZoom() }
    // 列表缩短（处理掉一组/重新分组）时把游标夹回界内。
    LaunchedEffect(pairs.size) {
        if (local.cursorIndex > pairs.lastIndex) local.cursorIndex = pairs.lastIndex.coerceAtLeast(0)
    }

    fun deleteOne(victim: ImageFile, candidateKey: String) {
        onDeleteBatch(listOf(victim))
        local.removedKeys = local.removedKeys + victim.key
        local.handledKeys = local.handledKeys + candidateKey
        resetZoom()
        local.deletedThisSession += 1
        local.cumStats = statsStore.addCleaned(1, victim.size)
        local.feedback = context.getString(R.string.dup_list_feedback_deleted, local.deletedThisSession)
    }

    fun keepBoth() {
        val keep = current?.second ?: return
        // r373：r372 警告复查——上一行 `?: return` 已保证 current 非空（否则早返回），
        // 编译器实锤此处的 safe call 冗余；改为直取。
        val candidateKey = current.third.key
        local.handledKeys = local.handledKeys + candidateKey
        // r248：持久化「两张都保留」——重开 App 这对不再回来；恢复走已处理记录页。
        handledStore.add(DuplicateHandledStore.pairId(keep.key, candidateKey), DuplicateHandledStore.DECISION_KEEP)
        local.handledRecords = handledStore.load()
        resetZoom()
        local.feedback = context.getString(R.string.dup_list_feedback_keep_both)
    }

    fun skipGroup() {
        val groupId = current?.first ?: return
        // r248：持久化「跳过这组」——重开 App 整组不再回来；恢复走已处理记录页。
        handledStore.add(groupId, DuplicateHandledStore.DECISION_SKIP)
        local.handledRecords = handledStore.load()
        resetZoom()
        local.feedback = context.getString(R.string.dup_list_feedback_skipped)
    }

    Box(Modifier.fillMaxSize().background(colors.pageBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // r601：统一 LqTopBar（56dp / 左右 12dp / 标题居中；右侧「N 对」走 trailing 槽）
            LqTopBar(
                title = stringResource(R.string.dup_list_title),
                textColor = colors.textColor,
                onBack = onBack,
                containerColor = colors.topBar,
                secondaryTextColor = colors.secondaryText,
                trailing = if (local.groups != null) {
                    {
                        Text(
                            // task: plurals
                            text = pluralStringResource(R.plurals.dup_list_pair_count, pairs.size, pairs.size),
                            color = colors.secondaryText,
                            fontSize = LqFont.Caption,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                } else {
                    null
                }
            )

            // r573c：补算横幅+结果行抽顶层（寄存器降压，块内不持状态）
            HashBackfillBanners(
                backfill = backfill,
                notifyGranted = local.notifyGranted,
                onRequestNotify = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                onRetry = { retryHashBackfill() },
                colors = colors,
                accentColor = accentColor
            )

            when {
                local.groups == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // r957：页内转圈统一 24dp（原 28dp）。
                        LqLoading(color = accentColor)
                        Text(
                            text = stringResource(R.string.dup_list_detecting),
                            color = colors.secondaryText,
                            fontSize = LqFont.Caption,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

                current == null -> EmptyState(
                    secondaryTextColor = colors.secondaryText,
                    accentColor = accentColor,
                    onRescan = { local.scanTick++ },
                    handledCount = local.handledRecords.size,
                    onOpenHandled = { local.showHandled = true },
                    cumCount = local.cumStats.count,
                    cumBytes = local.cumStats.bytes,
                    recycleCount = recycleCount,
                    recycleBytes = recycleBytes
                )

                else -> {
                    val keep = current.second
                    val candidate = current.third

                    // ===== 上下双窗：固定各半高，共享同一份变换 =====
                    // r247：1× 水平滑切上/下一组（翻看，不处理当前组）。
                    @Suppress("SpreadOperator") // stringResource(id, vararg) 只能展开数组
                    fun switchGroup(dir: Int) {
                        local.cursorIndex = (local.cursorIndex + dir).coerceIn(0, pairs.lastIndex)
                        resetZoom()
                    }
                    ZoomWindow(
                        image = keep,
                        label = stringResource(R.string.dup_list_window_top),
                        modifier = Modifier.weight(1f),
                        state = local.zoom,
                        colors = colors,
                        accentColor = accentColor,
                        onStateChange = { local.zoom = it },
                        onHint = { local.hintName = it },
                        onDelete = { deleteOne(keep, candidate.key) },
                        onFullScreen = { local.fullStartIndex = 0; local.fullOpen = true },
                        onSwipeHorizontal = { dir -> switchGroup(dir) }
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(1.dp)
                            .background(colors.divider)
                    )
                    ZoomWindow(
                        image = candidate,
                        label = stringResource(R.string.dup_list_window_bottom),
                        modifier = Modifier.weight(1f),
                        state = local.zoom,
                        colors = colors,
                        accentColor = accentColor,
                        onStateChange = { local.zoom = it },
                        onHint = { local.hintName = it },
                        onDelete = { deleteOne(candidate, candidate.key) },
                        onFullScreen = { local.fullStartIndex = 1; local.fullOpen = true },
                        onSwipeHorizontal = { dir -> switchGroup(dir) }
                    )

                    // r245：反馈区固定高度 —— 绿字出现/消失不再挤压两个窗口，页面不会往上跳。
                    // r248：右侧常驻「已处理 N」入口（M>0 才显示），点开已处理记录页。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.topBar)
                            .requiredHeight(30.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (local.feedback.isNotEmpty()) {
                            Text(
                                text = local.feedback,
                                color = TabulaColors.SuccessGreen,
                                fontSize = LqFont.Caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .weight(1f)
                            )
                        } else {
                            // r576：当前对的拍摄间隔——连拍级别随便删，隔天的多看一眼。
                            Text(
                                text = current?.let { q ->
                                    // task: i18n-tail-3：纯函数给资源键 + 参数，这里解析。
                                    val gap = SimilarPairPolicy.timeGapLabel(
                                        q.second.dateModified,
                                        q.third.dateModified
                                    )
                                    val kind = SimilarPairPolicy.pairKindLabel(q.second.size, q.third.size)
                                    @Suppress("SpreadOperator") // vararg API 只能展开
                                    val gapText = stringResource(gap.resId, *gap.args.toTypedArray())
                                    gapText +
                                        " · " + stringResource(kind.resId) +
                                        (q.fourth?.let { stringResource(R.string.dup_list_similarity, it) } ?: "")
                                } ?: "",
                                color = colors.secondaryText,
                                fontSize = LqFont.Caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .weight(1f)
                            )
                        }
                        if (local.handledRecords.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.dup_list_handled_count, local.handledRecords.size),
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { local.showHandled = true }
                                    .padding(horizontal = 12.dp)
                            )
                        }
                    }

                    // r246：三颗胶囊均匀分布居中（SpaceEvenly，去掉左聚+撑开位），
                    // navigationBarsPadding 让按钮离开手势条；胶囊加大（Body 字号 + 更厚内边距）。
                    // task: dup-list 方案 C1：宽屏底栏实心带按 Dock 口径抬升；手机档原样 10dp。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.topBar)
                            .navigationBarsPadding()
                            .padding(
                                start = 8.dp,
                                end = 8.dp,
                                top = 10.dp,
                                bottom = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
                                    LqResponsive.bottomDockBottomPadding()
                                } else {
                                    10.dp
                                }
                            ),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CapsuleAction(stringResource(R.string.dup_list_action_keep_both), accentColor, colors.chipBg) { keepBoth() }
                        CapsuleAction(stringResource(R.string.dup_list_action_skip_group), colors.secondaryText, colors.chipBg) { skipGroup() }
                        CapsuleAction(stringResource(R.string.dup_list_action_rescan), accentColor, colors.chipBg) { local.scanTick++ }
                    }
                }
            }
        }

        // 只在上滑删除临界时浮出，常态零手势说明（图库查看器同款）。
        val hintName = local.hintName
        if (hintName != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 96.dp)
                    .clip(LqRadius.shape(LqRadius.Card))
                    .background(TabulaColors.SuccessGreen)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = stringResource(R.string.dup_list_hint_release, hintName),
                    color = Color.White,
                    fontSize = LqFont.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // r247：全屏改用全 App 统一查看器（r94 起唯一的 SwipeableViewerOverlay）——
    // 缩放/左右翻页/信息面板/上滑删除的提示与动画，和图库、相册完全同一套。
    // 删除沿用软删链路并标记该组已处理（与原 FullScreenCompare 的「删完即关」一致）。
    if (local.fullOpen && current != null) {
        val keep = current.second
        val candidate = current.third
        val pages = listOf(keep, candidate)
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                items = pages.map { it.asViewerItem() },
                initialIndex = local.fullStartIndex.coerceIn(0, pages.lastIndex)
            ),
            onDismiss = { local.fullOpen = false },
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
            onDelete = { item ->
                item.imageOrNull?.let { victim ->
                    local.fullOpen = false
                    deleteOne(victim, candidate.key)
                }
            }
        )
    }

    // r248（方案 A）：已处理记录页——单个「重新处理」+「全部重置」，跳过/保留的反悔通道。
    if (local.showHandled) {
        HandledRecordsDialog(
            records = local.handledRecords.toImmutableList(),
            groups = local.groups.orEmpty().toImmutableList(),
            byKey = byKey.toImmutableMap(),
            colors = colors,
            accentColor = accentColor,
            onDismiss = { local.showHandled = false },
            onRestore = { id ->
                handledStore.remove(id)
                local.handledRecords = handledStore.load()
            },
            onResetAll = {
                handledStore.clear()
                local.handledRecords = emptyList()
                local.feedback = context.getString(R.string.dup_list_feedback_reset)
            }
        )
    }
}

/**
 * 一个可缩放窗口。两窗传入同一个 [state] 与同一个 [onStateChange]，
 * 所以任一窗里的 pinch / pan / 点击定位都会让另一窗同步。
 *
 * 手写 Initial pass（r181 经验）：垂直主导且过阈值才消费，避免与子层点击抢事件。
 */
@Composable
private fun ZoomWindow(
    image: ImageFile,
    label: String,
    modifier: Modifier = Modifier,
    state: ZoomViewState,
    colors: PairColors,
    accentColor: Color,
    onStateChange: (ZoomViewState) -> Unit,
    onHint: (String?) -> Unit,
    onDelete: () -> Unit,
    onFullScreen: () -> Unit,
    /** r247：1× 水平主导滑 → -1 上一组 / +1 下一组（不处理当前组，只是翻看）。 */
    onSwipeHorizontal: (Int) -> Unit = {}
) {
    // pointerInput 的 key 只有 image.key；用 rememberUpdatedState 保证长生命周期的
    // 手势协程每次都读到最新的共享状态与回调，不会拿着首帧的旧 lambda。
    val stateRef = rememberUpdatedState(state)
    val changeRef = rememberUpdatedState(onStateChange)
    val hintRef = rememberUpdatedState(onHint)
    val deleteRef = rememberUpdatedState(onDelete)
    val swipeRef = rememberUpdatedState(onSwipeHorizontal)

    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(colors.windowBg)
            .pointerInput(image.key) {
                var lastTapAt = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    var live = stateRef.value
                    var lastDist = 0f
                    var lastCentroid: Offset? = null
                    var totalDrag = Offset.Zero
                    var moved = false
                    var pinched = false
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            val p1 = pressed[0].position
                            val p2 = pressed[1].position
                            val dist = (p1 - p2).getDistance()
                            val centroid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                            if (lastDist > 0f && dist > 0f) {
                                val nextScale = PairZoomPolicy.pinchScale(live.scale, dist / lastDist)
                                val d = lastCentroid?.let { centroid - it } ?: Offset.Zero
                                live = live.copy(
                                    scale = nextScale,
                                    panX = PairZoomPolicy.clampPan(live.panX + d.x, nextScale, w),
                                    panY = PairZoomPolicy.clampPan(live.panY + d.y, nextScale, h)
                                )
                                changeRef.value(live)
                            }
                            lastDist = dist
                            lastCentroid = centroid
                            pinched = true
                            moved = true
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            totalDrag += delta
                            if (totalDrag.getDistance() > PairZoomPolicy.TAP_SLOP_PX) moved = true
                            if (PairZoomPolicy.isZoomed(live.scale)) {
                                live = live.copy(
                                    panX = PairZoomPolicy.clampPan(live.panX + delta.x, live.scale, w),
                                    panY = PairZoomPolicy.clampPan(live.panY + delta.y, live.scale, h)
                                )
                                changeRef.value(live)
                                change.consume()
                            } else {
                                val armed = PairZoomPolicy.shouldDeleteOnSwipe(
                                    false, totalDrag.y, totalDrag.x
                                )
                                hintRef.value(if (armed) image.displayName else null)
                                // r247：1× 下水平主导过切换阈值也消费（切组手势，别让子层抢）。
                                if (abs(totalDrag.y) > 90f && abs(totalDrag.y) > abs(totalDrag.x) ||
                                    abs(totalDrag.x) > PairZoomPolicy.SWITCH_THRESHOLD_PX &&
                                    abs(totalDrag.x) > abs(totalDrag.y)
                                ) {
                                    change.consume()
                                }
                            }
                        }
                    }

                    when {
                        !pinched && !moved -> {
                            // 点一下：以该点为中心放大一档；300ms 内第二下＝复位。
                            val now = System.currentTimeMillis()
                            if (now - lastTapAt < PairZoomPolicy.DOUBLE_TAP_MS) {
                                live = ZoomViewState()
                                lastTapAt = 0L
                            } else {
                                val (cx, cy) = PairZoomPolicy.centerFromTap(
                                    down.position.x, down.position.y, w, h
                                )
                                live = live.copy(
                                    centerX = cx,
                                    centerY = cy,
                                    scale = PairZoomPolicy.tapStep(live.scale)
                                )
                                lastTapAt = now
                            }
                            changeRef.value(live)
                        }
                        !pinched && !PairZoomPolicy.isZoomed(live.scale) &&
                            PairZoomPolicy.shouldDeleteOnSwipe(false, totalDrag.y, totalDrag.x) -> {
                            deleteRef.value()
                        }
                        !pinched && !PairZoomPolicy.isZoomed(live.scale) -> {
                            // r247：非删除手势收尾时判定水平切组（删除分支先命中，互不抢）。
                            val dir = PairZoomPolicy.horizontalSwitch(
                                false, totalDrag.x, totalDrag.y
                            )
                            if (dir != 0) swipeRef.value(dir)
                        }
                    }
                    hintRef.value(null)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        coil.compose.AsyncImage(
            model = image.uri,
            contentDescription = image.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = state.scale
                    scaleY = state.scale
                    translationX = state.panX
                    translationY = state.panY
                    transformOrigin = TransformOrigin(state.centerX, state.centerY)
                }
        )

        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(LqRadius.shape(LqRadius.Badge))
                .background(colors.infoBg.copy(alpha = 0.9f))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(text = label, color = colors.infoText, fontSize = LqFont.Micro)
        }

        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (PairZoomPolicy.isZoomed(state.scale)) {
                Text(
                    text = stringResource(R.string.dup_list_zoom_reset, state.scale.toInt()),
                    color = accentColor,
                    fontSize = LqFont.Micro,
                    modifier = Modifier
                        .clip(LqRadius.shape(LqRadius.Badge))
                        .background(colors.infoBg.copy(alpha = 0.92f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onStateChange(ZoomViewState()) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Text(
                text = stringResource(R.string.dup_list_fullscreen),
                color = accentColor,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .clip(LqRadius.shape(LqRadius.Badge))
                    .background(colors.infoBg.copy(alpha = 0.92f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onFullScreen() }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        // r246：信息条叠在照片底部（文件名一行 + 一行标签），上方渐变阴影保证可读；
        // 文件名只显示一行（用户拍板），渐变底随之收窄。
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp)
        ) {
            Text(
                text = image.displayName,
                color = Color.White,
                fontSize = LqFont.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${image.folderLabel(stringResource(R.string.nas_deck_source_local))}  |  " +
                    "${image.actualWidth} × ${image.actualHeight}  |  " +
                    DuplicateInventory.formatBytes(image.size),
                // r976：与搜索框描边同值（浅色档 #D1D1D6）；照片上的说明字固定用浅色档。
                color = LqColor.fieldBorder(dark = false),
                fontSize = LqFont.Micro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 照片所在文件夹：优先相对路径，退回相册名，都没有就用调用点给的兜底名（「本机」）。
 *  task: i18n-tail-2：兜底名由调用点（Composable）传资源字符串，纯函数不碰 Context。 */
private fun ImageFile.folderLabel(localFallback: String): String = relativePath.trimEnd('/').ifBlank {
    bucketDisplayName?.ifBlank { localFallback } ?: localFallback
}


/** r246：底部文字胶囊，与整理范围页 ScopeChip 同一套视觉；r260 起圆角真的取同一个 token（此前注释说同一套、实际 20dp vs 10dp）。 */
@Composable
private fun CapsuleAction(label: String, tint: Color, bg: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = tint,
        fontSize = LqFont.Body,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(LqRadius.shape(LqRadius.Chip))
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}



/**
 * r248（方案 A）：已处理记录页——跳过/保留的组在这里反悔。
 * 每行：两张缩略图 + 决定徽标 + 时间 + 「重新处理」；页顶「全部重置」带确认；
 * 组已随照片变化消失的记录置灰（可单独清掉）。
 */
@Composable
private fun HandledRecordsDialog(
    // r807：弹窗内三份集合都参与每行渲染，吃不可变类型后父层重组可跳过。
    records: ImmutableList<DuplicateHandledStore.Entry>,
    groups: ImmutableList<SimilarGroup>,
    byKey: ImmutableMap<String, ImageFile>,
    colors: PairColors,
    accentColor: Color,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onResetAll: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    val timeFmt = remember { { millis: Long -> com.tabula.v3.ui.util.LqDateFormat.shortDateTime(millis) } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.pageBg)
                .statusBarsPadding()
        ) {
            // r601：统一 LqTopBar（右侧「全部重置」走 trailing 槽，标题仍居中）
            LqTopBar(
                title = stringResource(R.string.dup_list_handled_title),
                textColor = colors.textColor,
                onBack = onDismiss,
                containerColor = colors.topBar,
                secondaryTextColor = colors.secondaryText,
                trailing = if (records.isNotEmpty()) {
                    {
                        Text(
                            text = stringResource(R.string.dup_list_reset_all),
                            color = accentColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { confirmReset = true }
                                .padding(horizontal = 10.dp)
                        )
                    }
                } else {
                    null
                }
            )

            if (records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.dup_list_handled_empty),
                        color = colors.secondaryText,
                        fontSize = LqFont.Caption
                    )
                }
            } else {
                // r796：「已处理记录」是卡片列表页，720dp 上原来贴边（行宽约 696dp）。
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = LqResponsive.wideSideGutter())
                ) {
                    items(records.asReversed(), key = { it.id }) { entry ->
                        val skipGroup = groups.firstOrNull { it.id == entry.id }
                        val pairKeys = if (entry.decision == DuplicateHandledStore.DECISION_KEEP) {
                            entry.id.removePrefix("pair:").split(">")
                        } else null
                        val thumbs = when {
                            skipGroup != null -> skipGroup.images.take(2).map { it.uri }
                            pairKeys != null && pairKeys.size == 2 ->
                                pairKeys.mapNotNull { byKey[it] }.take(2).map { it.uri }
                            else -> emptyList()
                        }
                        val resolvable = thumbs.size == 2
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(LqRadius.Tile))
                                .background(colors.infoBg)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                thumbs.forEach { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(LqRadius.shape(LqRadius.Badge))
                                            .background(colors.windowBg)
                                    )
                                }
                                if (thumbs.isEmpty()) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(LqRadius.shape(LqRadius.Badge))
                                            .background(colors.windowBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "?",
                                            color = colors.secondaryText,
                                            fontSize = LqFont.Caption
                                        )
                                    }
                                }
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp)
                            ) {
                                Text(
                                    text = if (entry.decision == DuplicateHandledStore.DECISION_SKIP)
                                        stringResource(R.string.dup_list_decision_skipped)
                                    else stringResource(R.string.dup_list_decision_kept_two),
                                    color = if (resolvable) colors.infoText else colors.secondaryText,
                                    fontSize = LqFont.Caption,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (resolvable)
                                        timeFmt(entry.atMillis) +
                                            if (skipGroup != null) pluralStringResource(R.plurals.dup_list_handled_time_group, skipGroup.size, skipGroup.size) else ""
                                    else stringResource(R.string.dup_list_handled_gone),
                                    color = colors.secondaryText,
                                    fontSize = LqFont.Micro
                                )
                            }
                            Text(
                                text = if (resolvable) stringResource(R.string.dup_list_action_reprocess)
                                else stringResource(R.string.dup_list_action_clear_record),
                                color = accentColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier
                                    .clip(LqRadius.shape(LqRadius.InnerBox))
                                    .background(colors.chipBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onRestore(entry.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) {
        // r758：最后一处「自己 new AlertDialog」的确认框收进全 App 唯一的 LqConfirmDialog。
        // 原来用的是本页私有配色 infoBg/infoText，与回收站、相册那几处「确认框」两套观感；
        // 用户本轮明确要求处理审计里的欠账，因此接受这里向全局弹窗观感看齐。
        com.tabula.v3.ui.components.LqConfirmDialog(
            title = stringResource(R.string.dup_list_reset_all),
            text = stringResource(R.string.dup_list_reset_confirm_text),
            confirmText = stringResource(R.string.dup_list_reset_confirm),
            cancelText = stringResource(R.string.dup_list_cancel),
            isDestructive = true,
            onConfirm = {
                confirmReset = false
                onResetAll()
            },
            onDismiss = { confirmReset = false }
        )
    }
}

private fun ImageFile.toDupMember() = DupMember(
    key = key,
    sizeBytes = size,
    width = actualWidth,
    height = actualHeight,
    timeMillis = dateModified
)

@Composable
private fun EmptyState(
    secondaryTextColor: Color,
    accentColor: Color,
    onRescan: () -> Unit,
    handledCount: Int = 0,
    onOpenHandled: () -> Unit = {},
    cumCount: Long = 0L,
    cumBytes: Long = 0L,
    recycleCount: Int = 0,
    recycleBytes: Long = 0L
) {
    // r755：观感统一到共享 EmptyStateView；「已处理 / 战果统计」走 extra 槽，信息一条不少。
    com.tabula.v3.ui.components.EmptyStateView(
        icon = androidx.compose.material.icons.Icons.Outlined.Delete,
        title = stringResource(R.string.dup_list_empty_title),
        description = stringResource(R.string.dup_list_empty_desc),
        actionText = stringResource(R.string.dup_list_action_rescan),
        onAction = onRescan,
        fullScreen = true,
        horizontalPadding = 32.dp,
        extra = {
            if (handledCount > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.dup_list_empty_handled, handledCount),
                    color = accentColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenHandled
                    )
                )
            }
            // r249：清理战果——累计（全 App 软删链路）与回收站现存待释放，两行如实。
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(
                    R.string.dup_list_cum_cleaned,
                    cumCount,
                    DuplicateInventory.formatBytes(cumBytes)
                ),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
            Text(
                text = stringResource(
                    R.string.dup_list_recycle_current,
                    recycleCount,
                    DuplicateInventory.formatBytes(recycleBytes)
                ),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
    )
}

// r573c：指纹补算横幅（r243）+ 结果行（r264/r497）——从 DuplicateListScreen 抽顶层（寄存器降压）。
@Composable
@Suppress("SpreadOperator") // stringResource(id, vararg) 只能展开数组
private fun HashBackfillBanners(
    backfill: HashBackfillProgress.Snapshot,
    notifyGranted: Boolean,
    onRequestNotify: () -> Unit,
    onRetry: () -> Unit,
    colors: PairColors,
    accentColor: Color
) {
    // r573c：单发射源约束（compose-rules MultipleEmitters）——包一层 Column，
    // 两条横幅不使用父级 weight/Scope 特性，bounds 与抽前一致。
    Column {
// r243 顶部细条：不占图片高度、显示真实进度、算完自动隐藏。
if (backfill.running && !HashBackfillPolicy.isComplete(backfill.done, backfill.total)) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.topBar)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // task: i18n-tail-3：纯函数只给资源键 + 参数，这里解析。
            val progressLabel = HashBackfillPolicy.progressText(backfill.done, backfill.total)
            Text(
                text = stringResource(progressLabel.resId, *progressLabel.args.toTypedArray()),
                color = colors.secondaryText,
                fontSize = LqFont.Caption,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (!notifyGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text(
                    text = stringResource(R.string.dup_list_enable_notify),
                    color = accentColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onRequestNotify() }
                        .padding(start = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(LqRadius.shape(LqRadius.Bar))
                .background(colors.divider)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(
                        HashBackfillPolicy.progress(backfill.done, backfill.total)
                            .coerceAtLeast(0.001f)
                    )
                    .height(3.dp)
                    .clip(LqRadius.shape(LqRadius.Bar))
                    .background(accentColor)
            )
        }
    }
}


// r264：补算没在跑、但上一轮有指纹算不出来时，把结果和原因摊在这一行。
// 之前这种状态完全安静：整库指纹失败与「确实没有相似照片」看起来一模一样。
// r497：failed > 0 时补一句固定注解——算不出的文件（真机实锤 3 张是 MP4 伪装 jpg 的
// 微信「实况图」）**已经自动排除在重复比对之外**，点「重新补算」也不会让这行消失，
// 消除「重算了还是 3 张」的困惑（真机 logcat：dHash failed Cannot open input stream）。
val outcome = HashBackfillPolicy.outcomeText(
    backfill.computed,
    backfill.failed
)
if (!backfill.running && outcome != null) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.topBar)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(outcome.resId, *outcome.args.toTypedArray()),
                color = colors.secondaryText,
                fontSize = LqFont.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // r497：算不出的文件**已经自动排除在重复比对之外**（重复比对比对的
            // 是有指纹的照片），且这类文件（真机实锤=MP4 伪装 jpg 的微信实况图）
            // 重算永远失败——固定注解说清这两件事，消除「点了重算还是 3 张」的困惑。
            Text(
                text = stringResource(R.string.dup_list_hash_unreadable),
                color = colors.secondaryText.copy(alpha = 0.7f),
                fontSize = LqFont.Micro,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = stringResource(R.string.dup_list_action_recompute),
            color = accentColor,
            fontSize = LqFont.Caption,
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onRetry() }
                .padding(start = 8.dp)
        )
    }
}
    }
}

/** r585n4：查重页 pair 四元组（组 id + 保留张 + 候选张 + 相似度百分比，null=检测器未记）。 */
data class Quadruple(
    val first: String,
    val second: ImageFile,
    val third: ImageFile,
    val fourth: Int?
)
