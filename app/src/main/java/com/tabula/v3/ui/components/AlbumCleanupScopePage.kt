package com.tabula.v3.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.CalendarRangePolicy
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.CleanupScopeFilter
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaClassification
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import java.text.SimpleDateFormat
import java.util.Locale
import com.tabula.v3.ui.components.lqScreenBackground
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius

/**
 * 清理模式枚举
 */
enum class CleanupMode {
    GLOBAL, // 全局整理
    ALBUM,  // 图集专清
    MONTH,  // 月份专清
    /** NAS 四个清单：与本机整理同一套牌堆交互，上滑语义按来源分派。 */
    NAS
}

/**
 * 整理范围的两段筛选（时间 / 类型）。
 *
 * 刻意**没有**参考图里的"相册"段 —— 这个面板的主体本来就是相册/月份列表，
 * 再放一排相册 chip 等于把同一个选择摆两处，还会互相打架。相册的选择继续由列表承担。
 *
 * 语言沿用上面的分段控件：圆角 10dp、未选 #F2F2F7 / 暗色 #2C2C2E、选中用 accent 淡底 + accent 字。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable

private fun CleanupScopeSection(
    scope: CleanupScope,
    onScopeChange: (CleanupScope) -> Unit,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    context: android.content.Context,
    scanState: com.tabula.v3.data.media.FeatureScanUiState = com.tabula.v3.data.media.FeatureScanUiState(),
    onScan: () -> Unit = {},
    videosBlocked: Boolean = false,
    /** NAS 段：这颗按钮该扫 NAS，不是本机深扫（用户 2026-11-05 拍板方案 A）。 */
    nasMode: Boolean = false,
    onScanNas: (() -> Unit)? = null,
    nasScanning: Boolean = false,
    /** r204：rangeLabel 是已生效日期范围写在 chip 上的文案（入口已并入月份 Tab 的月历卡）。 */
    rangeLabel: String? = null,
    /**
     * r227：这是「时间」Tab。那里的下钻本身就是选时间，所以点任一时间预设要**清掉已选的段**，
     * 否则「段 + 预设」两套并存，谁赢说不清（r222 决策遗留，本轮随统一折叠条一起收口）。
     */
    monthMode: Boolean = false,
    /** 时间预设的点选语义由调用方给（要动 prefs 的只有时间 Tab，见 parent 的 onPickTimePreset）。 */
    onPickTimePreset: (TimePreset) -> Unit = {},
) {
    // r825（用户报障：浅色 + 关玻璃时，整理范围顶部四段与「筛选」条的**框全看不见**）：
    // 这两个面直接铺在**页面底**上，而 fillOnCard(浅)=#F2F2F7 与 background(浅)=#F2F2F7 **完全同色** ⇒ 隐形。
    // 开玻璃时页面底是渐变（lqScreenBackground），所以只在关玻璃时暴露。
    // 改 fillStrong（浅 #E5E5EA / 深 #2C2C2E）—— 深色与 fillOnCard 同值，**深色观感零变化**。
    val chipBackground = LqColor.fillStrong(isDarkTheme)
    var filtersOpen by remember { mutableStateOf(false) }

    // r792（宽屏收尾）：720dp 上这个内容区原来从屏幕边缘 24dp 一路铺到另一边，
    // 与设置/统计页（限宽 640 居中）不是同一条竖线。加对称补白收进 640。
    Column(modifier = Modifier.padding(horizontal = 24.dp + LqResponsive.wideSideGutter())) {
        // ── 一条统一的折叠条（r227）──
        // 以前三个 Tab 三种形态：图集与 NAS 是「时间行 + 类型行」全展开，时间是「快筛折叠条 + 类型折叠条」
        // 两条。现在同一处只有一种：收起时把生效的筛选回写在条上，收起来也看得见范围是什么。
        val activeTimeLabel = when {
            monthMode && scope.periods.isNotEmpty() ->
                stringResource(R.string.scope_periods_count, scope.periods.size)
            scope.time == TimePreset.RANGE && rangeLabel != null -> rangeLabel
            scope.time == TimePreset.ALL -> null
            else -> CleanupScopeFilter.labelOf(scope.time)
        }
        val activeTypeLabel =
            if (scope.filter == MediaFilter.ALL) null else stringResource(MediaClassification.labelResOf(scope.filter))
        val filterSummary = listOfNotNull(
            activeTimeLabel?.let { stringResource(R.string.scope_summary_time, it) },
            activeTypeLabel?.let { stringResource(R.string.scope_summary_type, it) }
        ).joinToString(" · ")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(chipBackground)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { filtersOpen = !filtersOpen }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    filtersOpen -> stringResource(R.string.scope_filter_collapse)
                    filterSummary.isEmpty() ->
                        stringResource(R.string.scope_filter_empty_summary)
                    else -> stringResource(R.string.scope_filter_with_summary, filterSummary)
                },
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.weight(1f)
            )
        }

        if (filtersOpen && !nasMode) {
            // r709：NAS 段不再渲染时间/类型行——「图集、时间只对手机相册生效」（用户拍板），
            // NAS 是独立域，本段折叠条展开后只留「扫描 NAS」按钮区。
            Text(
                text = stringResource(R.string.scope_section_time),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // r204：「选日期」入口已并入时间 Tab 的下钻，这里不放 RANGE chip。
                // 范围生效时补一枚可点的激活 chip（点一下清回「全部」），三个 Tab 都看得见、都能取消。
                TIME_PRESETS.forEach { preset ->
                    ScopeChip(
                        label = CleanupScopeFilter.labelOf(preset),
                        selected = scope.time == preset && (!monthMode || scope.periods.isEmpty()),
                        chipBackground = chipBackground,
                        accentColor = accentColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = { onPickTimePreset(preset) }
                    )
                }
                if (scope.time == TimePreset.RANGE && rangeLabel != null) {
                    ScopeChip(
                        label = "$rangeLabel ✕",
                        selected = true,
                        chipBackground = chipBackground,
                        accentColor = accentColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onScopeChange(
                                scope.copy(
                                    time = TimePreset.ALL,
                                    rangeStartMillis = 0L,
                                    rangeEndMillis = 0L
                                )
                            )
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.scope_section_type),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TYPE_FILTERS.forEach { filter ->
                    // r201：实况 / 屏幕录制不再置灰。开 App 已自动在后台扫全库，
                    // 没出结论的那 1–2 秒用「扫描中 42%」如实说明，点选先记下范围，
                    // 扫完由 scanVersion 触发重算、自动回填结果（三态仍是"不知道 ≠ 不是"）。
                    val needsScan = !filter.isCheap && !scanState.hasData
                    ScopeChip(
                        label = stringResource(MediaClassification.labelResOf(filter)),
                        selected = scope.filter == filter,
                        hint = if (needsScan) {
                            if (scanState.isScanning) {
                                stringResource(
                                    R.string.scope_scanning_percent,
                                    (scanState.progress * 100).toInt().coerceIn(0, 100)
                                )
                            } else {
                                stringResource(R.string.scope_scan_pending)
                            }
                        } else null,
                        chipBackground = chipBackground,
                        accentColor = accentColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onScopeChange(scope.copy(filter = filter))
                            // 点了就排队：万一自动扫描被跳过（或刚扫完缓存被清空），当场补一次。
                            if (needsScan && !scanState.isScanning && !nasMode) onScan()
                        }
                    )
                }
            }
        }

        if (videosBlocked) {
            // 「视频」筛不出东西有两种原因：库里确实没有，或者压根没给视频权限。
            // 后者从界面上完全看不出来（MediaStore 只是安静地返回 0 行），必须写明。
            Text(
                text = stringResource(R.string.scope_videos_blocked),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        // NAS 段：这一段该扫的是 NAS。以前这里显示的是本机深扫那颗按钮（判实况/屏幕录制用），
        // 点下去动的是手机 MediaStore —— 用户 2026-11-05 报「应该改为扫描 NAS」，拍板方案 A。
        if (nasMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // r830：行本身**不再限制高度**。教训链：死 height 会裁字；heightIn(下限) 又没有上限，
                    // 里面的 fillMaxHeight 会吃到整页高度（实物：按钮竖贯全屏）。行高交给内容，按钮自己固定高。
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 「（只读，不动任何文件）」单独一行：用户报它挤在按钮旁边看不清（2026-11-06）。
                // 两行同字号，只是断行，不做二级字号 —— 一条说明里出现两种字号更像装饰。
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (nasScanning) stringResource(R.string.scope_nas_scanning)
                        else stringResource(R.string.scope_nas_scan_hint),
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption,
                        lineHeight = SCAN_LINE_HEIGHT
                    )
                    if (!nasScanning) {
                        Text(
                            text = stringResource(R.string.scope_nas_readonly_note),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption,
                            lineHeight = SCAN_LINE_HEIGHT
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = onScanNas != null && !nasScanning
                        ) {
                            HapticFeedback.lightTap(context)
                            onScanNas?.invoke()
                        }
                        // r830：与「重新扫描」同款 —— 固定高。
                        .height(SCAN_ROW_HEIGHT)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (nasScanning) stringResource(R.string.scope_scanning_short)
                        else stringResource(R.string.scope_nas_scan_button),
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else if (scanState.isScanning) {
            val percent = (scanState.progress * 100).toInt().coerceIn(0, 100)
            Text(
                text = stringResource(
                    R.string.scope_scan_progress,
                    scanState.done,
                    scanState.total,
                    percent
                ),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 14.dp)
            )
            androidx.compose.material3.LinearProgressIndicator(
                progress = { scanState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                color = accentColor
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // r830：同上，不再限制行高。
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = scanState.note ?: if (scanState.hasData) {
                        // r826（用户：「命中」看不懂）：「命中」是扫描器内部词，界面直译成人话 + 显式两行。
                        // 两行是**写死的结构**（不是靠自动换行）：数字再大也不会挤成一行或抖成三行。
                        stringResource(
                            R.string.scope_scanned_summary,
                            scanState.scannedItems.grouped(),
                            scanState.hits.grouped()
                        )
                    } else {
                        stringResource(R.string.scope_feature_scan_explain)
                    },
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption,
                    lineHeight = SCAN_LINE_HEIGHT,
                    // r836（大字号验收）：**不能**写 maxLines = 2 —— 文案里已经有硬换行，
                    // 系统字号放到 2.0 时每行还会再折行，2 行上限会把「其中实况 / 录屏 9,142 项」后半截直接裁掉。
                    // 行本身不限高（见下方注释），放大字号时让它自然长高即可。
                    modifier = Modifier.weight(1f)
                )
                // 扫描按钮与筛选 chip 同一外观（圆角描边），不再是一行裸文字
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            HapticFeedback.lightTap(context)
                            onScan()
                        }
                        // r830：固定高（SCAN_ROW_HEIGHT = 40dp）—— 与左侧两行文字视觉等高，且绝不会被撑爆。
                        .height(SCAN_ROW_HEIGHT)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (scanState.hasData) stringResource(R.string.scope_rescan)
                        else stringResource(R.string.scope_scan_all_library),
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** r829/r830：扫描概况/扫描 NAS 两行文字的行距（用户：太挤了）+ **按钮**固定高。
 *  行本身不限制高度（限制过两次都出问题：死 height 裁字、heightIn 让 fillMaxHeight 吃满整页）。 */
private val SCAN_LINE_HEIGHT = 18.sp
private val SCAN_ROW_HEIGHT = 40.dp

/** 折叠条里「时间」组的预设：三个 Tab 同一批，RANGE 走下钻/月历，不在这排里。 */
private val TIME_PRESETS = TimePreset.entries.filter { it != TimePreset.RANGE }

/** 只有这两类需要扫；其余一次查询就能定完。 */
private val TYPE_FILTERS = listOf(
    MediaFilter.ALL,
    MediaFilter.PHOTO,
    MediaFilter.VIDEO,
    MediaFilter.GIF,
    MediaFilter.RAW,
    MediaFilter.SCREENSHOT,
    MediaFilter.PANORAMA,
    MediaFilter.LIVE,
    MediaFilter.SCREEN_RECORDING
)

@Composable
private fun ScopeChip(
    label: String,
    selected: Boolean,
    chipBackground: Color,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    hint: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            // r855：死高 34dp 换成下限 —— 字体 2.0 时 12sp 正文已经贴到胶囊上下边缘（320dp 实测字形未裁，
            // 但一点余量都没有），再大一号或换宽字形的字体就会切字。下限保证常规字号下高度一模一样。
            .heightIn(min = 34.dp)
            .clip(LqRadius.shape(LqRadius.Chip))
            .background(
                when {
                    selected -> accentColor.copy(alpha = 0.14f)
                    else -> chipBackground
                }
            )
            .then(
                if (selected) Modifier.border(1.dp, accentColor.copy(alpha = 0.5f), LqRadius.shape(LqRadius.Chip))
                else Modifier
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = LqFont.Caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accentColor else textColor
        )
        if (hint != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = hint, fontSize = LqFont.Micro, color = secondaryTextColor.copy(alpha = 0.7f))
        }
    }
}

/**
 * 「整理范围」页：选择要从哪些图集 / 月份开始整理，以及时间与类型范围。
 *
 * 它曾经是自下而上的 ModalBottomSheet，现在是整屏一页（进出动画由 DeckScreen 统一做成从右往左）。
 * 提供：
 * - 模式切换（全局整理 / 图集 / 月份）
 * - 时间与类型范围
 * - 图集（可多选，合并成一批）或月份列表
 * - 已完成的图集会显示勾选标记，单选时会弹窗确认重新整理
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumCleanupScopePage(
    // r809（性能审计 §五）：清理范围页的 5 个集合参数改不可变 —— 勾选/切范围会整页重组。
    // 图集数量级只有几十，转换成本可忽略，所以调用点直接转（不像图库入口那样必须 remember）。
    albums: ImmutableList<Album>,
    albumCleanupInfos: ImmutableList<AlbumCleanupInfo>,
    /** 已勾选的图集。可以多选 —— 整理一批图集没必要一次一个来回。 */
    selectedAlbumIds: ImmutableSet<String>,
    analyzingAlbumId: String?,
    analysisProgress: Float,
    onToggleAlbum: (Album) -> Unit,
    onSwitchToGlobal: () -> Unit,
    onDismiss: () -> Unit,
    onStartCleanup: () -> Unit,
    onResetAndStartCleanup: ((Album) -> Unit)? = null,  // 重置并重新开始清理（用于已完成的图集）
    // 月份专清相关参数
    allImages: ImmutableList<ImageFile> = persistentListOf(),
    // r222 第 2 轮：月份 Tab 改三级下钻，旧「月份列表多选」参数族退役；
    // 选择落在 scope.periods（多段并集），开始整理走 onStartPeriodsCleanup（虚拟图集通路）。
    onStartPeriodsCleanup: (() -> Unit)? = null,
    // r703（用户拍板批次组）：图集行「共 X 组」按批次大小换算（与顶栏同口径）。
    batchSize: Int = 15,
    // 整理范围（时间 / 类型）。相册段由下面的列表本身承担，不重复放。
    scope: CleanupScope = CleanupScope(),
    onScopeChange: (CleanupScope) -> Unit = {},
    /** r707（用户拍板三向联动）：图集/时间段的交互顶掉 NAS 勾选。NAS 段内部不调它。 */
    onClearNasKinds: () -> Unit = {},
    /** 时钟从外面传进来，"今天/往年今日"才能被单测和预览稳定地复现。 */
    nowMillis: Long = System.currentTimeMillis(),
    /** 深扫缓存：实况/屏幕录制两项只能靠它，没扫过时接口返回 null（= 不知道）。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup = com.tabula.v3.data.model.MediaFeatureLookup.NONE,
    featureScan: com.tabula.v3.data.media.FeatureScanUiState = com.tabula.v3.data.media.FeatureScanUiState(),
    onScanFeatures: () -> Unit = {},
    /** 「视频」筛不出东西是因为没授权，而不是因为库里没有。 */
    videosBlockedByPermission: Boolean = false,
    /** NAS 四个清单的条数摘要；为空表示还没有可用的扫描结论。 */
    nasBacklogCounts: NasBacklogCounts? = null,
    /** r659：统一牌堆里排在 NAS 前面的手机照片张数（只用于底部按钮的张数）。 */
    nasPhoneExtraCount: Int = 0,
    /** NAS 侧封面加载（路径→URL / Basic 头）。null 时 NAS 封面退回图标。 */
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /** 勾选了哪几类 NAS 清单。空 = 还没选，此时不给"开始整理"。 */
    selectedNasKinds: ImmutableSet<com.liangqing.photos.deck.DeckListKind> = persistentSetOf(),
    onToggleNasKind: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** 从 NAS 清单开始整理（进入牌堆，先手机后 NAS 的加载顺序由牌堆自己处理）。 */
    onStartNasCleanup: (() -> Unit)? = null,
    /** NAS 段的「扫描 NAS」：调 scanAndPlan（PROPFIND + 手机快照对账），只读、不执行。 */
    onScanNas: (() -> Unit)? = null,
    nasScanning: Boolean = false
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    
    // r405：本页 r273 起是整屏导航页（AnimatedVisibility 叠在牌堆上、底层持续渲染），
    // 之前误用 r390 的弹层半透明底（lqSheetColor 浅 84%/深 72% 白）⇒ 底层牌堆整个透上来（r404 实锤截图）。
    // 整页底回归 r389 十三页同款：玻璃开=不透明整屏渐变，玻璃关=纯色 background。
    val pageBackground = lqScreenBackground(isDarkTheme, LqColor.background(isDarkTheme))
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    val accentColor = LqColor.AccentBlue

    // r222：月份 Tab 选择的时间段持久化（重开 App 恢复；点「全部/清除」清空）。
    val calendarPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()

    // 清理模式状态
    var cleanupMode by remember { mutableStateOf(CleanupMode.ALBUM) }

    // 开着 NAS 段时用户选了它，随后在设置里关掉总开关：退回图集段，
    // 否则会停在一个没有入口可点的分段上。
    LaunchedEffect(nasBacklogCounts) {
        if (nasBacklogCounts == null && cleanupMode == CleanupMode.NAS) {
            cleanupMode = CleanupMode.ALBUM
        }
    }

    // 确认弹窗状态（用于已完成图集的重新整理提醒；月份弹窗随旧列表在 r222 退役）
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var pendingResetAlbum by remember { mutableStateOf<Album?>(null) }
        
    // 预先构建 cleanupInfo Map，避免每次重组时 O(n) 查找
    val cleanupInfoMap = remember(albumCleanupInfos) {
        albumCleanupInfos.associateBy { it.album.id }
    }
    
    /**
     * 范围生效后的图片集。
     *
     * 列表张数、月份分组、开始按钮上的数字必须出自**同一份**筛选结果 ——
     * 否则会出现面板写着 320 张、点进去还是 29000 张，那比不给筛选更让人误删。
     * 默认范围直接复用原 List，不为了算一遍而复制 29000 个元素。
     */
    val scopedImages by produceState(
        initialValue = allImages,
        key1 = allImages,
        key2 = scope,
        // r201：scanVersion 让"张数没变但缓存换了"的那一轮也重算 —— 用户扫描期间点选的
        // 「实况 / 屏幕录制」要在扫完那一刻自动回填结果，而不是停在空列表上。
        key3 = featureScan.scannedItems to featureScan.scanVersion
    ) {
        value = if (scope.isDefault) {
            allImages
        } else {
            // r809：状态值的类型跟着参数走（ImmutableList），筛完再转一次。
            withContext(Dispatchers.Default) {
                CleanupScopeFilter.apply(allImages, scope, nowMillis, features = featureLookup)
                    .toImmutableList()
            }
        }
    }

    // r226 性能：这两份派生结果只有「图集」Tab 用得上。以前在时间 Tab 每点一个月，
    // 主线程都要把全库分组一次、再带排序算一次 displayAlbums —— 这是"批量选月卡顿"的另一半
    // （前一半是筛选里每条目 new Calendar，已在 CleanupScopeFilter 修掉）。
    val scopedCountByBucket: Map<String?, Int> = remember(scopedImages, scope, cleanupMode) {
        when {
            cleanupMode != CleanupMode.ALBUM -> emptyMap()
            scope.isDefault -> emptyMap()
            else -> scopedImages.groupingBy { it.bucketDisplayName }.eachCount()
        }
    }

    // r561（夜班拍板「存储占用分析」第一刀）：图集行的占用——张数旁边给「约 X MB/GB」，
    // 用户挑「先清哪个图集」不必点进每个图集猜。与 scopedCountByBucket 同源（范围过滤后），
    // O(n) 一次 remember；复用 formatBytes（CollectionPages，回收站占用提醒同一口径）。
    val sizeByBucket: Map<String?, Long> = remember(scopedImages, cleanupMode) {
        if (cleanupMode != CleanupMode.ALBUM) {
            emptyMap()
        } else {
            scopedImages
                .groupingBy { it.bucketDisplayName }
                .aggregate { _, acc, image, _ -> (acc ?: 0L) + image.size }
        }
    }

    /** 范围下某图集还剩多少张；默认范围时沿用传入的总数，避免多算一次。 */
    fun countOf(album: Album): Int =
        if (scope.isDefault) album.imageCount else scopedCountByBucket[album.name] ?: 0

    /** r561：范围下某图集的占用字节数；库没传/图集不在列表时 0（行上退回只显示张数）。 */
    fun sizeOf(album: Album): Long = sizeByBucket[album.name] ?: 0L

    // 显示所有图集（包括已完成的），已完成的会有特殊标记
    // 排序规则：
    // 1. 普通图集（有照片、未完成）按照片数量降序
    // 2. 已完成的图集
    // 3. 空图集（照片数量为0）放到最后
    //
    // 带范围时，**范围下为 0 张的图集直接不出现** —— 列出来只会让人点进去发现是空的。
    val displayAlbums = remember(albums, cleanupInfoMap, scope, scopedCountByBucket, cleanupMode) {
        if (cleanupMode != CleanupMode.ALBUM) emptyList()
        else {
        val visible = if (scope.isDefault) albums else albums.filter { (scopedCountByBucket[it.name] ?: 0) > 0 }
        visible.sortedWith(
            compareBy<Album> { album ->
                val cleanupInfo = cleanupInfoMap[album.id]
                val isCompleted = cleanupInfo?.isCompleted == true
                val isEmpty = countOf(album) == 0
                when {
                    isEmpty -> 2        // 空图集放最后
                    isCompleted -> 1    // 已完成的图集次之
                    else -> 0           // 普通图集在前面
                }
            }.thenByDescending { countOf(it) }  // 同类别内按（范围下的）张数降序排列
        )
        }
    }

    // r222 旧月份列表 / r204 月历卡均已退役；r273 把 MonthInfo、buildMonthInfos、
    // MonthCleanupItem 与 CalendarRangePicker 整文件一并删除（考古确认零调用点）。
    // 逐月记账引擎路径仍由 selectedCleanupMonth 单选状态服务，第 3 轮统一清理）。

    // 获取导航栏高度，用于底部内边距
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    
    // 它曾经是自下而上的 ModalBottomSheet，与全应用的"从右往左进页"不是一回事；
    // 现在就是一页整屏内容，进出动画交给调用方（DeckScreen）统一做。
    BackHandler(enabled = true) { onDismiss() }

    Column(
        modifier = pageBackground
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = maxOf(navigationBarPadding, 16.dp))  // 沉浸式：内容底部留出导航栏安全距离，最小16dp
    ) {
            // r754：观感统一到 LqTopBar（左对齐口径，与相册页一致）
            com.tabula.v3.ui.components.LqTopBar(
                title = stringResource(R.string.scope_page_title),
                textColor = textColor,
                onBack = onDismiss,
                titleAlignment = com.tabula.v3.ui.components.LqTopBarTitleAlignment.START
            )
            
            // 三合一模式切换分段控件（全局整理 / 图集专清 / 月份专清）
            // 没启用 NAS 同步时不显示 NAS 那一段 —— 一个点了只会说"还没有清单"的入口是噪音。
            CleanupModeToggle(
                currentMode = cleanupMode,
                onModeChange = { mode ->
                    HapticFeedback.lightTap(context)
                    if (mode == CleanupMode.GLOBAL) {
                        // 全局整理直接触发切换
                        onSwitchToGlobal()
                    } else {
                        cleanupMode = mode
                    }
                },
                showNas = nasBacklogCounts != null,
                isDarkTheme = isDarkTheme,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            // 整理范围（时间 / 类型）。图集与月份两种专清下有意义；全局整理是点完就跳转的。
            if (cleanupMode != CleanupMode.GLOBAL) {
                CleanupScopeSection(
                    scope = scope,
                    // r709（用户澄清）：互斥=「选择即顶掉」，不禁用——两边始终可交互，
                    // 选了这边那边自动取消（清选逻辑在 DeckScreen 侧各 toggle 回调里）。
                    // r707：图集/时间段的范围调整 = 顶掉 NAS 勾选；NAS 段自己的时间行不清。
                    onScopeChange = { next ->
                        if (cleanupMode != CleanupMode.NAS) onClearNasKinds()
                        onScopeChange(next)
                    },
                    accentColor = accentColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    context = context,
                    scanState = featureScan,
                    onScan = onScanFeatures,
                    videosBlocked = videosBlockedByPermission,
                    nasMode = cleanupMode == CleanupMode.NAS,
                    onScanNas = onScanNas,
                    nasScanning = nasScanning,
                    rangeLabel = if (scope.time == TimePreset.RANGE) {
                        CalendarRangePolicy.formatRangeFromMillis(
                            scope.rangeStartMillis, scope.rangeEndMillis
                        )
                    } else null,
                    monthMode = cleanupMode == CleanupMode.MONTH,
                    // 时间 Tab 的下钻就是选时间：点任一时间预设要清掉已选的段（含 prefs），
                    // 否则「段 + 预设」两套并存。别的 Tab 只改预设本身。
                    onPickTimePreset = { preset ->
                        if (cleanupMode != CleanupMode.NAS) onClearNasKinds()
                        if (cleanupMode != CleanupMode.MONTH) {
                            HapticFeedback.lightTap(context)
                            onScopeChange(scope.copy(time = preset))
                        } else {
                            HapticFeedback.lightTap(context)
                            onScopeChange(
                                if (preset == TimePreset.ALL) scope.copy(
                                    time = TimePreset.ALL, periods = emptyList(),
                                    rangeStartMillis = 0L, rangeEndMillis = 0L
                                ).also { calendarPrefs.cleanupPeriodsRaw = null }
                                else scope.copy(time = preset, periods = emptyList())
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 根据模式显示不同的列表（全局模式会直接跳转，不在这里处理）
            when (cleanupMode) {
                CleanupMode.GLOBAL -> {
                    // 全局模式不需要显示列表，点击后会直接跳转
                }
                CleanupMode.ALBUM -> {
                    // 图集列表
                    if (displayAlbums.isEmpty()) {
                        // 空状态
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                // 带范围时绝不能说"所有图集已整理完毕" —— 那是"这个范围里没有"，
                                // 说成"整理完了"会让人以为已经清过，直接跳过这批。
                                Text(
                                    text = if (scope.isDefault) stringResource(R.string.scope_album_all_done)
                                    else stringResource(R.string.scope_album_none_in_scope),
                                    color = secondaryTextColor,
                                    fontSize = LqFont.Callout
                                )
                                if (!scope.isDefault) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.scope_album_none_hint),
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Caption
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            // r792（宽屏收尾）：图集 tab 的列表原来贴到屏幕两边（item 自带 24dp），
                            // 720dp 上一行图集横跨 700dp。与时间 tab 同口径收进 640。
                            contentPadding = PaddingValues(
                                horizontal = LqResponsive.wideSideGutter()
                            )
                        ) {
                            items(displayAlbums, key = { it.id }) { album ->
                                val info = cleanupInfoMap[album.id]
                                val isSelected = album.id in selectedAlbumIds
                                val isAnalyzing = analyzingAlbumId == album.id
                                
                                AlbumCleanupItem(
                                    album = album,
                                    displayCount = countOf(album),
                                    displaySizeBytes = sizeOf(album),
                                    batchSize = batchSize,
                                    info = info,
                                    isSelected = isSelected,
                                    isAnalyzing = isAnalyzing,
                                    analysisProgress = if (isAnalyzing) analysisProgress else (info?.analysisProgress ?: 0f),
                                    accentColor = accentColor,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    onReset = {
                                        HapticFeedback.lightTap(context)
                                        pendingResetAlbum = album
                                        showResetConfirmDialog = true
                                    },
                                    onClick = {
                                        HapticFeedback.lightTap(context)
                                        onToggleAlbum(album)
                                    }
                                )
                            }
                        }
                    }
                }
                
                CleanupMode.NAS -> {
                    // 图集与月份两个分支各自有 LazyColumn 兜住滚动，只有这一段是裸 Column：
                    // 四张卡 + 两条说明超过剩余屏高时，最后一行被屏幕底边切掉且滚不动（用户报障）。
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        NasBacklogSection(
                            counts = nasBacklogCounts,
                            nasUrlFor = nasUrlFor,
                            nasAuthHeader = nasAuthHeader,
                            selected = selectedNasKinds,
                            onToggle = onToggleNasKind,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            accentColor = accentColor
                        )
                        // 末尾留白：滚到底时最后一行不该贴着屏幕边。
                        Spacer(Modifier.height(24.dp))
                    }
                }
                CleanupMode.MONTH -> {
                    // r222 第 2 轮：三级下钻选择器（年横条+柱状分布 → 月沉浸封面网格 → 日热力日历）。
                    // 选择直接落 scope.periods（多段并集）并持久化；开始按钮张数与 scopedImages 同源。
                    if (allImages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.scope_no_photos),
                                color = secondaryTextColor,
                                fontSize = LqFont.Callout
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            // r226：这里的可滑内容以前贴到屏幕两边（0dp），而上方固定区是 24dp，
                            // 用户逐页对照挑出来的。页边距只在这一处给，item 内部不再各自加。
                            // r790（宽屏收尾）：720dp 上月份网格会被拉到每格 ~170dp，一年 12 格
                            // 横着铺满整屏、完全失去"日历"的比例。加宽屏对称补白把内容收到 640 以内。
                            contentPadding = PaddingValues(
                                horizontal = 24.dp + LqResponsive.wideSideGutter()
                            )
                        ) {
                            item(key = "month-drilldown") {
                                // r708（用户拍板：选相册后时间的年/月/日数据联动）——picker 的
                                // 年横条/月柱状/日热力数量原吃全量池（allImagesForCleanup），勾了
                                // 图集也纹丝不动（r707 实测误判更正：当时的数字差是全库照片真实
                                // 变化，不是过滤）。改按「已勾选图集」过滤；未勾选保持全量。
                                // 口径与图集行 countOf 一致（album.name ↔ bucketDisplayName）。
                                val pickerImages = remember(selectedAlbumIds, albums, allImages) {
                                    if (selectedAlbumIds.isEmpty()) allImages
                                    else {
                                        val names = albums.filter { it.id in selectedAlbumIds }
                                            .map { it.name }.toSet()
                                        allImages.filter { it.bucketDisplayName in names }
                                    }
                                }
                                MonthDrilldownPicker(
                                    // r810：pickerImages 是整库级（上千条）⇒ remember 住；periods 是几段，直接转。
                                    images = remember(pickerImages) { pickerImages.toImmutableList() },
                                    periods = scope.periods.toImmutableList(),
                                    isDarkTheme = isDarkTheme,
                                    accentColor = accentColor,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    onPeriodsChange = { next ->
                                        // r707：选月 = 顶掉 NAS 勾选（MONTH 段专属交互）。
                                        if (cleanupMode != CleanupMode.NAS) onClearNasKinds()
                                        calendarPrefs.cleanupPeriodsRaw =
                                            if (next.isEmpty()) null else TimePeriod.serialize(next)
                                        onScopeChange(
                                            scope.copy(
                                                time = if (next.isEmpty()) TimePreset.ALL else TimePreset.RANGE,
                                                periods = next,
                                                // 单区间退居兼容位：多段模式下清零，避免两套并存
                                                rangeStartMillis = 0L,
                                                rangeEndMillis = 0L
                                            )
                                        )
                                    }
                                )
                            }
                            if (scope.periods.isNotEmpty() && scopedImages.isEmpty()) {
                                item(key = "month-empty-range") {
                                    Text(
                                        text = stringResource(R.string.scope_month_empty_range),
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Callout,
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // 底部开始按钮 - 根据模式显示不同状态（全局模式不显示按钮）
            val showStartButton = when (cleanupMode) {
                CleanupMode.GLOBAL -> false  // 全局模式点击后直接跳转，不需要开始按钮
                CleanupMode.ALBUM -> selectedAlbumIds.isNotEmpty() && displayAlbums.isNotEmpty()
                // r204：月份 Tab 框了日期范围（月历卡）就算做了选择，不必再点整月。
                // r222 第 2 轮：三级下钻选了段（periods）且范围下有照片就能开始。
                CleanupMode.MONTH ->
                    scope.periods.isNotEmpty() && scopedImages.isNotEmpty()
                // NAS 模式：有可处置的条目才给入口。
                CleanupMode.NAS -> selectedNasKinds.isNotEmpty() && nasBacklogCounts?.hasAny == true
            }

            if (showStartButton) {
                Spacer(modifier = Modifier.height(16.dp))

                // 多选时按"全部选中"算张数；只有单选时才谈"这一个图集已完成"。
                val pickedAlbums = albums.filter { it.id in selectedAlbumIds }
                val singleAlbum = pickedAlbums.singleOrNull()
                val selectedAlbumInfo = singleAlbum?.let { cleanupInfoMap[it.id] }
                val isAlbumCompleted = selectedAlbumInfo?.isCompleted == true

                // r222：月份 Tab 的张数就是 periods 过滤后的 scopedImages —— 与下钻回执同源。
                val startCount = when (cleanupMode) {
                    CleanupMode.MONTH -> scopedImages.size
                    // r658（用户报障：整理范围选 NAS 后按钮写「开始整理 · 0 张」）：
                    // 这里原来落到 else 分支按「选中的图集」算，NAS 模式根本没选图集，恒为 0。
                    // 改成按勾中的那几类清单相加，与下面真正的牌堆条目数同源。
                    CleanupMode.NAS -> {
                        // r659：统一牌堆里手机那批也排在前面，按钮要把它们算进去，
                        // 否则会写「46 张」而进去看到 60 张。
                        val c = nasBacklogCounts
                        if (c == null) 0 else nasPhoneExtraCount + selectedNasKinds.sumOf { kind ->
                            when (kind) {
                                com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> c.nasOnly
                                com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> c.phoneOnly
                                com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> c.sizeMismatch
                                com.liangqing.photos.deck.DeckListKind.QUARANTINE -> c.quarantine
                                com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> 0
                            }
                        }
                    }
                    else -> pickedAlbums.sumOf { countOf(it) }
                }
                
                Button(
                    onClick = {
                        HapticFeedback.mediumTap(context)
                        when (cleanupMode) {
                            CleanupMode.GLOBAL -> {
                                // 全局模式不会到达这里，因为 showStartButton 为 false
                            }
                            CleanupMode.ALBUM -> {
                                if (singleAlbum != null && isAlbumCompleted) {
                                    // 已完成的图集，显示确认弹窗
                                    pendingResetAlbum = singleAlbum
                                    showResetConfirmDialog = true
                                } else {
                                    onStartCleanup()
                                }
                            }
                            CleanupMode.NAS -> onStartNasCleanup?.invoke()
                            CleanupMode.MONTH -> onStartPeriodsCleanup?.invoke()
                        }
                    },
                    enabled = analyzingAlbumId == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        disabledContainerColor = accentColor.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(50.dp)
                ) {
                    if (analyzingAlbumId != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.scope_analyzing),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = when {
                                // 多选时把"几个图集、一共多少张"都写在按钮上，免得点下去才发现范围不对。
                                cleanupMode == CleanupMode.ALBUM && selectedAlbumIds.size > 1 ->
                                    stringResource(
                                        R.string.scope_start_multi,
                                        selectedAlbumIds.size,
                                        startCount
                                    )
                                // 按钮上复述真实张数：范围一改，这里必须跟着变，
                                // 否则"选了 GIF 却还写着 29000 张"会让人怀疑筛选没生效。
                                scope.isDefault -> stringResource(R.string.scope_start)
                                else -> stringResource(R.string.scope_start_count, startCount)
                            },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = LqFont.Callout
                        )
                    }
                }
            }
        }
    
    // 重新整理确认弹窗（r222：月份分支随旧列表退役，只剩图集）
    // r400：改用统一的 `LqConfirmDialog` —— 此处原本是 Material `AlertDialog`（左对齐 + 右上文字按钮），
    // 与回收站「清空 / 彻底删除」的居中胶囊按钮是两套观感。
    if (showResetConfirmDialog && pendingResetAlbum != null) {
        val targetName = pendingResetAlbum?.name ?: ""

        LqConfirmDialog(
            title = stringResource(R.string.scope_restart_title),
            text = stringResource(R.string.scope_restart_message, targetName),
            confirmText = stringResource(R.string.scope_restart_confirm),
            cancelText = stringResource(R.string.scope_cancel),
            onConfirm = {
                pendingResetAlbum?.let { album ->
                    onResetAndStartCleanup?.invoke(album)
                }
                showResetConfirmDialog = false
                pendingResetAlbum = null
            },
            onDismiss = {
                showResetConfirmDialog = false
                pendingResetAlbum = null
            }
        )
    }
}

/**
 * 图集清理列表项
 */
@Composable
private fun AlbumCleanupItem(
    album: Album,
    displayCount: Int,
    info: AlbumCleanupInfo?,
    isSelected: Boolean,
    isAnalyzing: Boolean,
    analysisProgress: Float,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    /** r561：范围下该图集占用字节；>0 时张数后追加「约 X MB/GB」，0 退回只显示张数。
     *  排在回调前（trailing lambda 教训：新加参不插在尾随 lambda 之后）。 */
    displaySizeBytes: Long = 0L,
    /** r703（用户拍板批次组）：行上「共 X 组」= ceil(范围下张数/每组张数)。 */
    batchSize: Int = 15,
    /** r591（用户报障「已完成的相册怎么重置」）：已完成行右侧「重置」入口。null = 只显示绿勾。 */
    onReset: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    
    // 背景色动画
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = 0.1f)
        } else {
            Color.Transparent
        },
        label = "ItemBackground"
    )
    
    // 计算进度显示
    val showProgress = info != null && info.totalGroups > 0
    val cleanupProgress = info?.let { 
        if (it.totalGroups > 0) it.processedGroups.toFloat() / it.totalGroups else 0f 
    } ?: 0f
    
    // 状态文本
    val statusText = when {
        isAnalyzing -> stringResource(R.string.scope_status_analyzing)
        info?.isCompleted == true -> stringResource(R.string.scope_status_completed)
        info?.totalGroups ?: -1 < 0 -> stringResource(R.string.scope_status_tap_to_analyze)
        info?.totalGroups == 0 -> null  // 无相似照片时不显示文字
        // r703（用户拍板批次组）：行上「共 X 组」与顶栏同口径 = ceil(范围下张数/每组张数)。
        // 「剩余」不再显示——相似组口径的剩余在大图集下 ≈ 全量，误导（推进看顶栏实时数）。
        else -> stringResource(
            R.string.scope_status_groups,
            (displayCount + batchSize.coerceAtLeast(1) - 1) / batchSize.coerceAtLeast(1)
        )
    }
    

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 封面图
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                // r825：封面占位块也要在浅色页面底上可见（缺封面时它就是唯一底色）。
                .background(LqColor.fillStrong(isDarkTheme))
        ) {
            album.coverImageId?.let { coverId ->
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("content://media/external/images/media/$coverId")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } ?: run {
                // 无封面时显示颜色块
                val albumColor = album.color?.let { Color(it) } ?: Color(0xFF7986CB)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(albumColor.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = album.name.take(1),
                        color = albumColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Title
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 名称和状态
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = album.name,
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(2.dp))
            
            Text(
                text = if (displaySizeBytes > 0) {
                    // r561：占用与张数同源（scope 过滤后），「约」字与回收站占用提醒同一立场。
                    stringResource(
                        R.string.scope_album_size_line,
                        displayCount,
                        com.tabula.v3.ui.util.LqSizeFormat.of(displaySizeBytes)
                    )
                } else {
                    stringResource(R.string.scope_album_count_line, displayCount)
                },
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
            
            // 状态文本（移除进度条，进度显示在右侧圆环上）
            if (statusText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusText,
                    color = if (info?.isCompleted == true) Color(0xFF34C759) else secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))

        // r591（用户报障「整理范围里标记已完成的相册怎么重置」）：原来这一格只有一枚
        // 不可点的绿勾 —— 想再整理一次得「点行选中它 → 底部按钮变成重新整理 → 再确认」，
        // 入口埋了两层，用户根本找不到。现在已完成行右侧直接给「重置」胶囊，
        // 点它进的是同一个确认框（pendingResetAlbum → showResetConfirmDialog）。
        if (info?.isCompleted == true && onReset != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.scope_status_completed),
                    tint = Color(0xFF34C759),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.scope_reset),
                    color = accentColor,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.12f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onReset() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (info?.isCompleted == true) {
                // 已完成的图集显示勾选图标
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.scope_status_completed),
                    tint = Color(0xFF34C759),
                    modifier = Modifier.size(28.dp)
                )
            } else {
                // 带圆环进度的选择按钮
                CircularProgressRadioButton(
                    isSelected = isSelected,
                    isAnalyzing = isAnalyzing,
                    analysisProgress = analysisProgress,
                    cleanupProgress = cleanupProgress,
                    showProgress = showProgress,
                    accentColor = accentColor,
                    trackColor = secondaryTextColor.copy(alpha = 0.3f),
                    onClick = onClick
                )
            }
        }
    }
}

/**
 * 带圆环进度的选择按钮
 */
@Composable
private fun CircularProgressRadioButton(
    isSelected: Boolean,
    isAnalyzing: Boolean,
    analysisProgress: Float,
    cleanupProgress: Float,
    showProgress: Boolean,
    accentColor: Color,
    trackColor: Color,
    onClick: () -> Unit
) {
    val size = 28.dp
    val strokeWidth = 3.dp
    
    // 动画化的进度值
    val animatedProgress by animateFloatAsState(
        targetValue = when {
            isAnalyzing -> analysisProgress
            showProgress -> cleanupProgress
            else -> 0f
        },
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "CircularProgress"
    )
    
    // 选中状态的内圆动画
    val innerCircleScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "InnerCircle"
    )
    
    Box(
        modifier = Modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val canvasSize = size.toPx()
            val strokePx = strokeWidth.toPx()
            val radius = (canvasSize - strokePx) / 2
            
            // 绘制背景圆环（track）
            drawCircle(
                color = trackColor,
                radius = radius,
                style = Stroke(width = strokePx)
            )
            
            // 绘制进度圆环
            if (animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    size = androidx.compose.ui.geometry.Size(canvasSize - strokePx, canvasSize - strokePx),
                    topLeft = androidx.compose.ui.geometry.Offset(strokePx / 2, strokePx / 2)
                )
            }
            
            // 绘制选中状态的内圆
            if (innerCircleScale > 0f) {
                val innerRadius = radius * 0.5f * innerCircleScale
                drawCircle(
                    color = accentColor,
                    radius = innerRadius
                )
            }
        }
    }
}

/**
 * 清理模式切换分段控件 - iOS风格三段式设计
 * 
 * 三个选项：全局整理 / 图集专清 / 月份专清
 * - 全局整理：点击后切换到全局整理页面
 * - 图集专清：按图集分组进行整理
 * - 月份专清：按月份分组进行整理
 */
@Composable
private fun CleanupModeToggle(
    currentMode: CleanupMode,
    onModeChange: (CleanupMode) -> Unit,
    isDarkTheme: Boolean,
    accentColor: Color,
    /** 没启用 NAS 同步时不给这一段：关掉的功能不该留一个点进去就空的入口。 */
    showNas: Boolean = true,
    modifier: Modifier = Modifier
) {
    // 容器背景色：同样是「坐在页面底上」的内嵌控件，必须比页面底深一档才看得见（见上）。
    val containerColor = LqColor.fillStrong(isDarkTheme)
    
    // 滑块背景色
    val selectedBgColor = if (isDarkTheme) Color(0xFF48484A) else Color.White
    
    // 文字颜色
    val selectedTextColor = LqColor.primaryText(isDarkTheme)
    val unselectedTextColor = LqColor.secondaryText()
    
    // r837（大字号验收 2.0 倍暴露）：四段标签会各自折成两行（「NAS」→ NA/S），挤得难看。
    // 字大时只显示图标（图标本来就有），读屏文案仍报 name —— 无障碍场景常见做法。
    val iconOnly = LocalDensity.current.fontScale > 1.5f

    // 三个按钮的配置
    data class ToggleItem(
        val mode: CleanupMode,
        @StringRes val labelRes: Int,
        val icon: androidx.compose.ui.graphics.vector.ImageVector? = null
    )
    
    val toggleItems = listOf(
        // r227：四段全部带图标（用户报「图集、时间两个按钮前面没有图标」）。
        // 沿用 App 已有词汇，不新造：图集=Image（「在图库中查看」「图集标签管理」都是它），
        // 时间=DateRange（History 已被「同步历史报告」占了，同一枚图标不该表示两件事）。
        ToggleItem(CleanupMode.GLOBAL, R.string.scope_mode_global, Icons.Rounded.Public),
        ToggleItem(CleanupMode.ALBUM, R.string.scope_mode_album, Icons.Outlined.Image),
        ToggleItem(CleanupMode.MONTH, R.string.scope_mode_time, Icons.Outlined.DateRange),
        ToggleItem(CleanupMode.NAS, R.string.scope_mode_nas, Icons.Outlined.Cloud)
    ).filter { showNas || it.mode != CleanupMode.NAS }
    
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(containerColor)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            toggleItems.forEach { item ->
                val isSelected = currentMode == item.mode
                // 全局模式永远不显示为选中状态（因为点击后会跳转）
                val showAsSelected = isSelected && item.mode != CleanupMode.GLOBAL
                val itemLabel = stringResource(item.labelRes)
                
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (showAsSelected) selectedBgColor else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onModeChange(item.mode)
                        }
                        // r837：只显示图标时，读屏必须仍能报出这一段是什么、是否选中。
                        .semantics {
                            contentDescription = itemLabel
                            selected = showAsSelected
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // 全局模式显示图标
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        // r837：字大时只留图标（四段中文标签会各自折成两行，挤成一团）。
                        if (!iconOnly) {
                            Text(
                                text = itemLabel,
                                fontSize = LqFont.Body,
                                fontWeight = if (showAsSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = when {
                                    item.mode == CleanupMode.GLOBAL -> accentColor  // 全局模式始终用强调色
                                    showAsSelected -> selectedTextColor
                                    else -> unselectedTextColor
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** NAS 四个清单的条数摘要。界面只需要"有没有"和"各多少"，不在这里做任何判断。 */
data class NasBacklogCounts(
    val nasOnly: Int,
    val phoneOnly: Int,
    val sizeMismatch: Int,
    val quarantine: Int,
    /** 各清单第一条的封面：手机侧 content:// 或 NAS 侧路径，给整理范围列表项当缩略图。 */
    val phoneOnlyCoverUri: String? = null,
    val sizeMismatchCoverUri: String? = null,
    val nasOnlyCoverPath: String? = null,
    val quarantineCoverPath: String? = null,
    /** r485：NAS 侧封面候选链（按时间从新到旧），缓存清单指向已删文件时逐条退让。 */
    val nasOnlyCoverPaths: List<String> = emptyList(),
    val quarantineCoverPaths: List<String> = emptyList(),
    /** r642：「NAS 重复」瓦片的冗余副本数（每组留一份，其余才计数）。 */
    val duplicateRedundant: Int = 0,
    /** r642：重复瓦片的封面（第一条冗余副本的路径）。 */
    val duplicateCoverPath: String? = null,
    /** 结论来自缓存、还没对齐：界面要说明"正在后台刷新"。 */
    val fromCache: Boolean = false,
    /**
     * 前三类有没有扫描结论。隔离区是实时读的、不依赖扫描，所以**不能**用它来判断
     * "扫过没有" —— 有 2000 项隔离区但一次都没扫过是很正常的状态。
     */
    val fromScan: Boolean = false
) {
    val total: Int get() = nasOnly + phoneOnly + sizeMismatch + quarantine
    val hasAny: Boolean get() = total > 0
}

/**
 * 「整理范围 → NAS」这一段的说明区。
 *
 * 不在这里给逐项列表：整理是在牌堆里逐张过的，给一份长清单反而把用户挡在外面。
 * 这里只回答两个问题：有多少项、上滑分别会动哪一侧。
 */
@Composable
private fun NasBacklogSection(
    counts: NasBacklogCounts?,
    // r809：与入口同类型，调用点不用改（实参已是 ImmutableSet）。
    selected: ImmutableSet<com.liangqing.photos.deck.DeckListKind>,
    onToggle: (com.liangqing.photos.deck.DeckListKind) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    accentColor: Color,
    // r809：顺带真修既有违规 —— 带默认值的两个参数原来排在无默认值参数之前
    // （一直被 baseline 压着，本轮改动让行号失配后暴露）。调用点用命名参数，挪到末尾不影响任何调用。
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        if (counts == null) {
            Text(
                stringResource(R.string.scope_nas_not_enabled),
                color = secondaryTextColor,
                fontSize = LqFont.Body,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            return@Column
        }
        // 一次都没扫过：前三类必然是 0，直接摆出来会让人以为"真的没有差异"。
        // 隔离区是实时读的，所以仍然把四张卡摆出来，只在上面说明前三类还没有结论。
        if (!counts.fromScan) {
            Text(
                stringResource(R.string.scope_nas_no_scan_yet),
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp)
            )
        }
        // 四类各选各的：不默认全选，避免把"只想清 NAS 独有"的人顺手带进隔离区。
        // 呈现方式与图集/月份专清的列表项统一：左缩略图、中间名称/备注、右选择圆点。
        val nasKinds = listOf(
            com.liangqing.photos.deck.DeckListKind.NAS_ONLY to counts.nasOnly,
            com.liangqing.photos.deck.DeckListKind.PHONE_ONLY to counts.phoneOnly,
            com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH to counts.sizeMismatch,
            com.liangqing.photos.deck.DeckListKind.QUARANTINE to counts.quarantine
        )
        Column(Modifier.fillMaxWidth()) {
            nasKinds.forEach { (kind, count) ->
                val coverUri = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> null
                    com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> counts.phoneOnlyCoverUri
                    com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> counts.sizeMismatchCoverUri
                    com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> counts.duplicateCoverPath
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> null
                }
                val coverNasPath = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> counts.nasOnlyCoverPath
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> counts.quarantineCoverPath
                    else -> null
                }
                // r485：与图库四瓦片同一套候选链（缓存清单指向已删文件时逐条退让）。
                val coverNasPaths = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> counts.nasOnlyCoverPaths
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> counts.quarantineCoverPaths
                    else -> emptyList()
                }
                NasKindListItem(
                    kind = kind,
                    count = count,
                    selected = kind in selected,
                    coverLocalUri = coverUri,
                    coverNasPath = coverNasPath,
                    coverNasPaths = coverNasPaths,
                    nasUrlFor = nasUrlFor,
                    nasAuthHeader = nasAuthHeader,
                    onToggle = onToggle,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    accentColor = accentColor
                )
            }
        }
        if (counts.fromCache) {
            Text(
                stringResource(R.string.scope_nas_from_cache_note),
                color = accentColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
            )
        }
        com.tabula.v3.ui.components.JustifiedNoteText(
            text = stringResource(R.string.scope_nas_gesture_note),
            color = secondaryTextColor,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = LqFont.Caption,
                lineHeight = 17.sp
            ),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp)
        )
    }
}

/** 一类清单的选择列表项：左缩略图、中间名称/备注、右选择圆点。与图集/月份专清的列表项统一。 */
@Composable
private fun NasKindListItem(
    kind: com.liangqing.photos.deck.DeckListKind,
    count: Int,
    selected: Boolean,
    coverLocalUri: String?,
    coverNasPath: String?,
    /** r485：NAS 侧封面候选链，与图库四瓦片同源。 */
    coverNasPaths: List<String> = emptyList(),
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    onToggle: (com.liangqing.photos.deck.DeckListKind) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    accentColor: Color
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val icon = when (kind) {
        com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> Icons.Outlined.CloudDone
        com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> Icons.Outlined.Smartphone
        com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> Icons.AutoMirrored.Outlined.Rule
                            com.liangqing.photos.deck.DeckListKind.NAS_DUPLICATE -> Icons.Outlined.ContentCopy
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> Icons.Outlined.Lock
                }
    val bg = when {
        selected -> accentColor.copy(alpha = 0.10f)
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle(kind) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧：56dp 缩略图块。有真实封面（手机侧 URI 或 NAS 远端）就显示图，否则退回图标。
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        selected -> accentColor.copy(alpha = 0.15f)
                        isDarkTheme -> Color(0xFF2C2C2E)
                        else -> Color(0xFFE5E5EA)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // r485：远端封面取不到（缓存清单里的文件已删/移走 ⇒ 404）时退图标，
            // 与图库四瓦片同一口径 —— 不能留一个空白方格。
            var remoteFailed by remember(coverNasPath) { mutableStateOf(false) }
            when {
                coverLocalUri != null -> coil.compose.AsyncImage(
                    model = coverLocalUri,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth()
                )
                coverNasPath != null && nasUrlFor != null && nasAuthHeader != null && !remoteFailed ->
                    // r485：复用图库四瓦片那支组件（同候选链 + 失败退让），别各写一份。
                    NasRowRemoteThumb(
                        nasPaths = coverNasPaths.ifEmpty { listOfNotNull(coverNasPath) },
                        urlFor = nasUrlFor,
                        authHeader = nasAuthHeader,
                        onFailed = { remoteFailed = true }
                    )
                else -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else secondaryTextColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // 中间：名称 + 数量
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(kind.labelRes),
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.scope_nas_kind_count, count),
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
        Spacer(Modifier.width(12.dp))
        // 右侧：选择圆点——与图集/月份专清同一构件（28dp 圆环按钮，48dp 触控区）
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressRadioButton(
                isSelected = selected,
                isAnalyzing = false,
                analysisProgress = 0f,
                cleanupProgress = 0f,
                showProgress = false,
                accentColor = accentColor,
                trackColor = secondaryTextColor.copy(alpha = 0.3f),
                onClick = { onToggle(kind) }
            )
        }
    }
}

/**
 * NAS 远端封面缩略图：图片取缩略图、视频取首帧，复用既有 WebDAV 管线（限流+缓存）。
 * 失败静默——封面是装饰，不报错。
 */

/** r826：计数带千分位（21,351 这种），读一眼就知道量级。 */
private fun Int.grouped(): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(this)
