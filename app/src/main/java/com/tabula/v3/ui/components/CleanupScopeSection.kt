// task: split-cleanup-scope
package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.CleanupScopeFilter
import com.tabula.v3.data.model.MediaClassification
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.util.HapticFeedback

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

internal fun CleanupScopeSection(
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
            else -> stringResource(CleanupScopeFilter.labelRes(scope.time))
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
                .clip(RoundedCornerShape(LqRadius.Chip))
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
                        label = stringResource(CleanupScopeFilter.labelRes(preset)),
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
                // task: brand-unify 品牌名走 app_name，避免改名后提示里写的应用名与系统里对不上
                text = stringResource(R.string.scope_videos_blocked, stringResource(R.string.app_name)),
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
                        .clip(RoundedCornerShape(LqRadius.MicroChip))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(LqRadius.MicroChip))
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
            // r957：进度条统一 6dp（原为 Material 默认 4dp）。
            LqLinearProgress(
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
                        .clip(RoundedCornerShape(LqRadius.MicroChip))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(LqRadius.MicroChip))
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

/** r826：计数带千分位（21,351 这种），读一眼就知道量级。 */
private fun Int.grouped(): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(this)

@Composable
internal fun ScopeChip(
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
