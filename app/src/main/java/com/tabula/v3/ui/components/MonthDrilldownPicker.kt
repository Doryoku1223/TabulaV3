package com.tabula.v3.ui.components

import com.tabula.v3.ui.theme.LqColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableList
import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.tabula.v3.ui.util.VideoPoster
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqSurfaceTone

/**
 * r222 第 2 轮：月份 Tab 三级下钻选择器（用户确认的原型形态）。
 *
 * 三级三种形态、零横滑：
 * - **年＝横条列表**：年份大字 + 12 根月度柱（柱高=该月张数分布）+ 「N 张 / 含视频 n」；点行展开/收起该年。
 * - **月＝4×3 沉浸封面网格**：封面铺满整格、月份数字叠加、底部「N 张/含视频」；空月沉底半透明；
 *   点选＝多选整月（实心✓），月内有日段显示淡点；展开中的月蓝底描边。
 * - **日＝热力小格日历**：格底蓝色深浅=当天张数；点一天=选/取消单日，长按拖选=该月重设一段
 *   （r204 手势三态：普通滑动不消费，交给外层滚动）。
 *
 * 选择结果全部落进 [TimePeriod] 并集，经 normalize 规整后回调；持久化由调用方负责
 * （AppPreferences.cleanupPeriodsRaw，重开 App 恢复）。
 *
 * G3 封面策略：年/月/日封面在**一次全库聚合**里算好（每桶取第一张非视频图）并整表 remember，
 * 切年/切月不重算聚合；Coil 用 `.size()` 降采样解码（等效 mini thumbnail 的成本），
 * 同 URI 命中 Coil 内存缓存 —— 不闪、不重复解码。
 */
internal class DayAgg(val count: Int, val cover: String?, val videoCover: String? = null)

internal class MonthAgg(
    val total: Int,
    val videos: Int,
    val cover: String?,
    val days: Map<Int, DayAgg>,
    val bytes: Long = 0L,
    /** r948：该月第一条视频的 URI。只看静态图封面时，「类型=视频」会让整片格子空白。 */
    val videoCover: String? = null
)

internal class YearAgg(val total: Int, val videos: Int, val months: Map<Int, MonthAgg>, val bytes: Long = 0L)

/** 全库一次性聚合：年 → 月 → 日 的张数/视频数/封面。纯函数，可单测。 */
internal object MonthDrillAgg {
    fun build(images: List<ImageFile>): Map<Int, YearAgg> {
        val cal = Calendar.getInstance()
        class Acc {
            var total = 0
            var videos = 0
            var cover: String? = null
            var videoCover: String? = null
            var bytes = 0L
        }
        val years = HashMap<Int, Acc>()
        val months = HashMap<Long, Acc>()
        val days = HashMap<Long, HashMap<Int, DayAgg>>()
        for (img in images) {
            cal.timeInMillis = img.dateModified
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            val yAcc = years.getOrPut(y) { Acc() }
            val mKey = y * 100L + m
            val mAcc = months.getOrPut(mKey) { Acc() }
            yAcc.total++; mAcc.total++
            // r562：容量跟着张数一起聚合（存储分析刀二——年/月两层的「约 X」都从这来）
            yAcc.bytes += img.size; mAcc.bytes += img.size
            val uri = img.uri.toString()
            if (img.isVideo) {
                yAcc.videos++; mAcc.videos++
                // r948：视频也留一个"封面 URI"，渲染侧走 VideoPoster 取首帧。
                // 以前只认静态图（r204：视频 URI 过不了 BitmapFactory），于是「类型=视频」时
                // 所有月格/日格都是空白（用户报障）。
                if (yAcc.videoCover == null) yAcc.videoCover = uri
                if (mAcc.videoCover == null) mAcc.videoCover = uri
            } else {
                // 静态图优先当封面（解码便宜）；各桶取第一张
                if (yAcc.cover == null) yAcc.cover = uri
                if (mAcc.cover == null) mAcc.cover = uri
            }
            val dMap = days.getOrPut(y * 10000L + m * 100L) { HashMap() }
            val old = dMap[d]
            dMap[d] = if (old == null) {
                DayAgg(1, cover = if (img.isVideo) null else uri, videoCover = if (img.isVideo) uri else null)
            } else {
                DayAgg(
                    old.count + 1,
                    cover = old.cover ?: if (img.isVideo) null else uri,
                    videoCover = old.videoCover ?: if (img.isVideo) uri else null
                )
            }
        }
        val out = LinkedHashMap<Int, YearAgg>()
        years.keys.sortedDescending().forEach { y ->
            val yAcc = years.getValue(y)
            val yMonths = LinkedHashMap<Int, MonthAgg>()
            for (m in 1..12) {
                val mAcc = months[y * 100L + m] ?: continue
                val dMap = days[y * 10000L + m * 100L] ?: continue
                yMonths[m] = MonthAgg(
                    mAcc.total, mAcc.videos, mAcc.cover, dMap, mAcc.bytes, mAcc.videoCover
                )
            }
            out[y] = YearAgg(yAcc.total, yAcc.videos, yMonths, yAcc.bytes)
        }
        return out
    }
}

/**
 * r948：月格 / 日格的封面。
 *
 * 静态图仍走 Coil（与原来逐参数一致）；**视频改走 [VideoPoster]**（MediaMetadataRetriever 首帧 +
 * LRU 缓存，与牌堆卡/图集卡同一个取帧工具）。以前视频桶的封面恒为 null（r204：视频 URI 过不了
 * BitmapFactory），于是「整理范围-时间 → 类型=视频」时所有月格/日格都是空白（用户报障）。
 */
@Composable
private fun DrillCover(
    cover: String?,
    videoCover: String?,
    decodeSize: Int,
    modifier: Modifier = Modifier
) {
    when {
        // 有静态图就优先用静态图：解码便宜，且这张桶里确实有照片
        cover != null -> AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(cover)
                .size(decodeSize)
                .crossfade(false)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        videoCover != null -> {
            val context = LocalContext.current
            val uri = remember(videoCover) { videoCover.toUri() }
            val poster by produceState(VideoPoster.peek(uri), uri) {
                value = VideoPoster.load(context, uri) ?: value
            }
            poster?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            }
        }
    }
}

/**
 * r947：年份条要画哪些年 = 「有照片的年份」∪「已选段所在年份」。
 *
 * 后半截是关键：用户先选了 2023-07，再把类型切成「视频」，2023 可能一个视频都没有 ⇒
 * 聚合里没有这一年。若只画 `agg.keys`，这一行会消失，已选段就再也没有选中标记
 * （与 `FilterDockSheet` 的「选中项必须保留」同一条规矩）。保留下来的空年显示「0 张」，
 * 仍可从顶部 chips 的 ✕ 删掉。
 */
internal object MonthDrillYears {
    fun of(aggYears: Collection<Int>, selectedYears: Collection<Int>): List<Int> =
        (aggYears + selectedYears).distinct().sortedDescending()
}

// r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报。
// r549：两个根节点（已选摘要 Row + 日历 Column）。调用点都在 Column 里、实测垂直堆叠正确
// （设置页标签区标题 1539–1592 / 描述 1603–1694 不重叠），为它重构 200 行日历收益低于风险，故抑制。
@Suppress("ComposeModifierMissing", "MultipleEmitters")
@Composable
fun MonthDrilldownPicker(
    // r810（性能审计 §五）：三级下钻每选一次月/日都会重组整棵日历 —— 集合参数吃不可变类型。
    images: ImmutableList<ImageFile>,
    periods: ImmutableList<TimePeriod>,
    isDarkTheme: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    /** r709（用户拍板：图集/时间只对手机相册生效）：NAS 勾选期间月历禁用。 */
    onPeriodsChange: (List<TimePeriod>) -> Unit
) {
    val context = LocalContext.current
    // r412：月历下钻弹层玻璃化（用户勾选）——实色 cardColor 改 lqSheetColor 弹层语言（r400 定稿）
    val cardColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme)
    val cellColor = LqColor.cardElevated(isDarkTheme)
    // r974：选中日段底色的明暗对收进 `LqSurfaceTone.rangeFill`（取值逐位不变）。
    val rangeFill = LqSurfaceTone.rangeFill(isDarkTheme)

    val agg by produceState(initialValue = emptyMap<Int, YearAgg>(), key1 = images) {
        value = withContext(Dispatchers.Default) { MonthDrillAgg.build(images) }
    }

    // r710（用户拍板「不用自动展开」）：进入时间页默认**全部收起**——以前最新有照片的
    // 年份（或已选段所在年）自动展开月份网格，用户要点很多下才能收掉。现在点哪年开哪年，
    // 已选段在年条/月条上有选中标记，收起不影响识别。
    var expandedYear by remember { mutableStateOf<Int?>(null) }
    var expandedMonth by remember { mutableStateOf<Int?>(null) }

    fun toggleWholeMonth(y: Int, m: Int) {
        val hasAny = periods.any { it.year == y && it.month == m }
        onPeriodsChange(
            if (hasAny) TimePeriod.normalize(periods.filterNot { it.year == y && it.month == m })
            else TimePeriod.normalize(periods + TimePeriod.wholeMonth(y, m))
        )
    }

    fun tapDay(y: Int, m: Int, day: Int) {
        val hit = periods.firstOrNull { it.year == y && it.month == m && day in it.dayLo..it.dayHi }
        onPeriodsChange(
            if (hit != null) {
                // 已覆盖：拆段移除该日（3-7 点 5 → 3-4 + 6-7；单日段整段消失）
                val replacement = buildList {
                    if (hit.dayLo < day) add(TimePeriod.days(y, m, hit.dayLo, day - 1))
                    if (day < hit.dayHi) add(TimePeriod.days(y, m, day + 1, hit.dayHi))
                }
                TimePeriod.normalize(periods.filterNot { it == hit } + replacement)
            } else {
                TimePeriod.normalize(periods + TimePeriod.days(y, m, day, day))
            }
        )
    }

    fun dragDays(y: Int, m: Int, days: Set<Int>) {
        // r495b（B2 用户报障）：拖选改成**手势路径命中**——选中集合是非连续的日期集，
        // 按排序拆成连续段（相邻日合并）后与既有段 normalize 合并。
        // 原「起点-终点整段」会把折线手势没划到的中间日期全选上。
        if (days.isEmpty()) return
        val sorted = days.sorted()
        val segs = mutableListOf<Pair<Int, Int>>()
        var lo = sorted.first(); var hi = lo
        for (d in sorted.drop(1)) {
            if (d == hi + 1) hi = d else { segs += lo to hi; lo = d; hi = d }
        }
        segs += lo to hi
        onPeriodsChange(
            TimePeriod.normalize(
                periods.filterNot { it.year == y && it.month == m } +
                    segs.map { TimePeriod.days(y, m, it.first, it.second) }
            )
        )
    }

    // ── 标签回显（G1）：每段一枚可单独删除的 chip ──
    // r226：改成**一行横滑**。以前每段占一整行，多选几个月后固定区全被 chips 吃掉
    // （用户 2026-11-06 报「太占空间了，排成一行即可」）。
    if (periods.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimePeriod.normalize(periods).forEach { p ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(LqRadius.InnerBox))
                        .background(accentColor.copy(alpha = 0.14f))
                        .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = p.label(), color = textColor, fontSize = LqFont.Micro)
                    Text(
                        text = "✕",
                        color = Color.White,
                        fontSize = LqFont.Micro,
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .clip(RoundedCornerShape(LqRadius.MicroChip))
                            .background(accentColor)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onPeriodsChange(TimePeriod.normalize(periods.filterNot { it == p })) }
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }

    // r709（用户报「选的图集没有 2026 年的图片，2026 年份条还是出现」）：年份条原来
    // 强制追加 currentYear（agg.keys + currentYear）——全量模式下「今年还没拍也露出今年」
    // 的设计；一旦按图集过滤（r708），选中的图集某年没照片时就会渲染 0 张空条。
    // 统一改为只渲染有照片的年份（空年点进去是空月历，没有引导价值）。
    // 展开态同步兜底：默认展开改为最新有照片的年份（原 currentYear 可能是空年）。
    PickerYearLayer(
        // r947：并上「已选段所在年份」—— 类型筛选把那一年筛空时，选中标记不能跟着消失。
        years = MonthDrillYears.of(agg.keys, periods.map { it.year }),
        agg = agg,
        periods = periods,
        expandedYear = expandedYear,
        expandedMonth = expandedMonth,
        cardColor = cardColor,
        cellColor = cellColor,
        rangeFill = rangeFill,
        accentColor = accentColor,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        onToggleYear = { y ->
            expandedYear = if (y == expandedYear) null else y
            expandedMonth = null
        },
        onToggleMonth = { y, m -> toggleWholeMonth(y, m) },
        onTapMonth = { m, close -> expandedMonth = if (close) null else m },
        onTapDay = { y, m, day -> tapDay(y, m, day) },
        onDragDays = { y, m, days -> dragDays(y, m, days) }
    )
}

/**
 * r605：从 [MonthDrilldownPicker] 整块拆出的「年层」——年份行（张数 / 占用 / 12 根柱）＋
 * 展开后的 4×3 月网格＋日层热力日历。父函数原本一个函数里塞了年/月/日三层，
 * 寄存器顶到 226（红线 255），拆开后父层只留状态与回调。
 */
/** r615：16 个参数收容器（private，签名由 wrapper 保留，调用点不动；口径同 r612 YearMonthPanelParams）。 */
private class PickerYearLayerParams(
    val years: List<Int>,
    val agg: Map<Int, YearAgg>,
    val periods: List<TimePeriod>,
    val expandedYear: Int?,
    val expandedMonth: Int?,
    val cardColor: Color,
    val cellColor: Color,
    val rangeFill: Color,
    val accentColor: Color,
    val textColor: Color,
    val secondaryTextColor: Color,
    val onToggleYear: (Int) -> Unit,
    val onToggleMonth: (Int, Int) -> Unit,
    val onTapMonth: (Int, Boolean) -> Unit,
    val onTapDay: (Int, Int, Int) -> Unit,
    val onDragDays: (Int, Int, Set<Int>) -> Unit
)

@Composable
private fun PickerYearLayer(
    years: List<Int>,
    agg: Map<Int, YearAgg>,
    periods: List<TimePeriod>,
    expandedYear: Int?,
    expandedMonth: Int?,
    cardColor: Color,
    cellColor: Color,
    rangeFill: Color,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onToggleYear: (Int) -> Unit,
    onToggleMonth: (Int, Int) -> Unit,
    onTapMonth: (Int, Boolean) -> Unit,
    onTapDay: (Int, Int, Int) -> Unit,
    onDragDays: (Int, Int, Set<Int>) -> Unit
) {
    PickerYearLayerContent(
        PickerYearLayerParams(
            years = years,
            agg = agg,
            periods = periods,
            expandedYear = expandedYear,
            expandedMonth = expandedMonth,
            cardColor = cardColor,
            cellColor = cellColor,
            rangeFill = rangeFill,
            accentColor = accentColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onToggleYear = onToggleYear,
            onToggleMonth = onToggleMonth,
            onTapMonth = onTapMonth,
            onTapDay = onTapDay,
            onDragDays = onDragDays
        )
    )
}

/** r615：重函数体（原 180 寄存器收窄）。 */
@Composable
private fun PickerYearLayerContent(p: PickerYearLayerParams) {
    val context = LocalContext.current
    // ── 年层 ──
    Column(Modifier.fillMaxWidth()) {

        // r592（用户报障「年份和 XX 张没底部对齐；两块中间空了很多区域；柱形图底要贴第二行底、
        // 最高柱顶要贴第一行顶」）：
        // ① 原来文字块写死 158dp，而实际最宽一行（「约 X · 含视频 N」）通常只要 120dp 上下，
        //    中间几十 dp 全是空档 —— 现在用 TextMeasurer 量出**当年所有行里最宽的一条**，
        //    宽度就取它（各年之间仍统一，柱子左缘不会一年一个位置）；
        // ② 原来柱子块固定 30dp 且垂直居中，而文字块两行约 39dp，柱子上下各空一截 ——
        //    现在柱子块高度 = 文字块实测高度（首帧用 39dp 兜底），底对齐、最高柱正好顶到第一行顶；
        // ③ 年份与「N 张」两个不同字号原来按底部行高对齐，看着不齐 —— 改用基线对齐。
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val yearHeadStyle = remember { TextStyle(fontSize = LqFont.Callout, fontWeight = FontWeight.Bold) }
        val yearCountStyle = remember { TextStyle(fontSize = LqFont.Caption, fontWeight = FontWeight.Medium) }
        val yearNoteStyle = remember { TextStyle(fontSize = LqFont.Micro) }
        val textBlockWidth = remember(p.agg, p.years, density, context) {
            val gapPx = with(density) { 6.dp.toPx() }
            val widest: Int = p.years.maxOfOrNull { y ->
                val yAgg = p.agg[y]
                val head: Int = measurer.measure(y.toString(), yearHeadStyle).size.width +
                    gapPx.toInt() +
                    // 与下方渲染同一条资源：量测与显示必须同一份文案（含英文），否则宽度对不上。
                    measurer.measure(
                        // task: plurals
                        context.resources.getQuantityString(R.plurals.month_picker_count, yAgg?.total ?: 0, yAgg?.total ?: 0),
                        yearCountStyle
                    ).size.width
                val note: Int = measurer.measure(
                    yAgg?.let {
                        context.getString(
                            R.string.month_picker_year_note,
                            com.tabula.v3.ui.util.LqSizeFormat.of(it.bytes),
                            it.videos
                        )
                    } ?: context.getString(R.string.month_picker_year_note_empty),
                    yearNoteStyle
                ).size.width
                if (head > note) head else note
            } ?: 0
            with(density) { widest.toDp() } + 2.dp
        }
        // r592：TextMeasurer 量出的宽度比实际渲染略窄（真机实测：按 127dp 给宽，
        // 实际渲染要 ~140dp，尾巴仍被 Ellipsis 截成「含视频 13…」）。
        // 两道保险：① 量测值再加 8% + 6dp 余量；② 上限 220dp（柱形图 12 根窄柱仍能分到 ~9dp/根）。
        val yearTextWidth = (textBlockWidth * 1.08f + 6.dp).coerceIn(120.dp, 220.dp)
        var textBlockPx by remember { mutableIntStateOf(0) }
        val barHeight = with(density) { textBlockPx.toDp() }
            .takeIf { it > 12.dp } ?: 39.dp

        p.years.forEach { y ->
            val yAgg = p.agg[y]
            val expanded = y == p.expandedYear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(LqRadius.Tile))
                    .background(if (expanded) p.accentColor.copy(alpha = 0.12f) else p.cardColor)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        p.onToggleYear(y)
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左 = 文字块（第一行 年份 + 张数，第二行 占用 · 含视频），右 = 柱子均分剩余宽度。
                Column(
                    modifier = Modifier
                        .width(yearTextWidth)
                        // 只在第一行量一次：所有年份行结构相同、高度必然一样。
                        .then(
                            if (y == p.years.first()) {
                                Modifier.onGloballyPositioned { textBlockPx = it.size.height }
                            } else Modifier
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = y.toString(),
                            color = if (expanded) p.accentColor else p.textColor,
                            fontSize = LqFont.Callout,
                            fontWeight = FontWeight.Bold,
                            // 基线对齐：不同字号的两个 Text 按底部行高对不齐，按基线才齐。
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = pluralStringResource(R.plurals.month_picker_count, yAgg?.total ?: 0, yAgg?.total ?: 0),
                            color = if (expanded) p.accentColor else p.textColor,
                            fontSize = LqFont.Caption,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        // r562：年行加占用——挑「哪年吃存储」一眼可见（约 X 与回收站同一口径）。
                        text = yAgg?.let {
                            stringResource(
                                R.string.month_picker_year_note,
                                com.tabula.v3.ui.util.LqSizeFormat.of(it.bytes),
                                it.videos
                            )
                        } ?: stringResource(R.string.month_picker_year_note_empty),
                        color = p.secondaryTextColor,
                        fontSize = LqFont.Micro,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // 12 根柱：柱高 = 该月张数（当年分布一眼可见），整块高度与文字块等高
                Row(
                    modifier = Modifier.weight(1f).height(barHeight).padding(start = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val maxCount = (yAgg?.months?.values?.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
                    // 柱区可用高度（留 4dp 给「最矮柱也有个可见的高度」）
                    val usable = (barHeight - 4.dp).coerceAtLeast(0.dp)
                    for (m in 1..12) {
                        val c = yAgg?.months?.get(m)?.total ?: 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(
                                    if (c == 0) 2.dp
                                    else 4.dp + usable * (c.toFloat() / maxCount)
                                )
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(
                                    if (c == 0) p.secondaryTextColor.copy(alpha = 0.25f)
                                    else p.accentColor.copy(alpha = 0.75f)
                                )
                        )
                    }
                }
            }

            // ── 月层：展开年的 4×3 沉浸封面网格（空月沉底）──
            if (expanded) {
                YearMonthPanel(
                    year = y,
                    months = yAgg?.months ?: emptyMap(),
                    periods = p.periods,
                    expandedMonth = p.expandedMonth,
                    cardColor = p.cardColor,
                    cellColor = p.cellColor,
                    rangeFill = p.rangeFill,
                    accentColor = p.accentColor,
                    textColor = p.textColor,
                    secondaryTextColor = p.secondaryTextColor,
                    onToggleMonth = p.onToggleMonth,
                    onTapMonth = p.onTapMonth,
                    onTapDay = p.onTapDay,
                    onDragDays = p.onDragDays
                )
            }
        }
    }
}

/** 日层单字星期标签的资源 id（日/一/二/三/四/五/六，7 列等宽）。 */
private val DOW_LABEL_IDS = listOf(
    R.string.month_picker_dow_0,
    R.string.month_picker_dow_1,
    R.string.month_picker_dow_2,
    R.string.month_picker_dow_3,
    R.string.month_picker_dow_4,
    R.string.month_picker_dow_5,
    R.string.month_picker_dow_6
)

/** r222：日层日历格。手势三态复用 r204 先例：点一下单日、长按拖选一段、普通滑动不消费。 */
/** r615：11 个参数收容器（private，签名由 wrapper 保留，调用点不动；口径同 r612 YearMonthPanelParams）。 */
private class CalendarDayGridParams(
    val year: Int,
    val month: Int,
    val days: Map<Int, DayAgg>,
    val cellColor: Color,
    val rangeFill: Color,
    val accentColor: Color,
    val textColor: Color,
    val secondaryTextColor: Color,
    val periods: List<TimePeriod>,
    val onTapDay: (Int) -> Unit,
    val onDragDays: (Int, Int, Set<Int>) -> Unit
)

@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
@Composable
private fun CalendarDayGrid(
    year: Int,
    month: Int,
    // r810：月内日聚合表 + 已选时段，同上。
    days: ImmutableMap<Int, DayAgg>,
    cellColor: Color,
    rangeFill: Color,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    periods: ImmutableList<TimePeriod>,
    onTapDay: (Int) -> Unit,
    onDragDays: (Int, Int, Set<Int>) -> Unit
) {
    CalendarDayGridContent(
        CalendarDayGridParams(
            year = year,
            month = month,
            days = days,
            cellColor = cellColor,
            rangeFill = rangeFill,
            accentColor = accentColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            periods = periods,
            onTapDay = onTapDay,
            onDragDays = onDragDays
        )
    )
}

/** r615：重函数体（原 179 寄存器收窄）。 */
@Composable
private fun CalendarDayGridContent(p: CalendarDayGridParams) {
    val context = LocalContext.current
    val total = TimePeriod.daysInMonth(p.year, p.month)
    val firstWeekday = remember(p.year, p.month) {
        Calendar.getInstance().apply { clear(); set(p.year, p.month - 1, 1) }.get(Calendar.DAY_OF_WEEK) - 1
    }
    var gridPx by remember { mutableStateOf(IntSize.Zero) }
    // r495b（B2 用户报障）：拖选从「起点-终点整段」改成**手势路径命中**——
    // 手指划过哪些格选哪些格（划回=撤销，r293 同款路径语义，复用 DragSelectPathState），
    // 拖动中实时变色预览，松手按选中集合拆成连续段提交。原实现只取首尾 lo..hi，
    // 折线/U 形手势会把没划到的中间日期全选上。
    var dragStart by remember { mutableStateOf<Int?>(null) }
    var dragSelected by remember { mutableStateOf(emptySet<Int>()) }
    val dragPath = remember { com.tabula.v3.ui.util.DragSelectPathState() }

    fun dayAt(position: androidx.compose.ui.geometry.Offset, size: IntSize): Int? {
        if (size.width <= 0 || size.height <= 0) return null
        val rows = ((total + firstWeekday) + 6) / 7
        val col = (position.x / (size.width / 7f)).toInt().coerceIn(0, 6)
        val row = (position.y / (size.height.toFloat() / rows)).toInt().coerceIn(0, rows - 1)
        val idx = row * 7 + col - firstWeekday
        return if (idx in 0 until total) idx + 1 else null
    }

    fun periodAt(day: Int): TimePeriod? =
        p.periods.firstOrNull { it.year == p.year && it.month == p.month && day in it.dayLo..it.dayHi }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DOW_LABEL_IDS.forEach { w ->
                Text(
                    text = stringResource(w), color = p.secondaryTextColor, fontSize = LqFont.Micro,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp)
                .onGloballyPositioned { gridPx = it.size }
                .pointerInput(p.days, p.periods) {
                    detectTapGestures { pos ->
                        dayAt(pos, gridPx)?.let { p.onTapDay(it) }
                    }
                }
                .pointerInput(p.days, p.periods) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { pos ->
                            val d = dayAt(pos, gridPx)
                            dragStart = d
                            dragSelected = emptySet()
                            dragPath.begin(emptySet())
                            if (d != null) {
                                dragPath.apply(d.toString())
                                dragSelected = setOf(d)
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dayAt(change.position, gridPx)?.let { d ->
                                val delta = dragPath.apply(d.toString())
                                if (delta.changed) {
                                    dragSelected = dragSelected + delta.added.mapNotNull { it.toIntOrNull() } -
                                        delta.removed.mapNotNull { it.toIntOrNull() }
                                }
                            }
                        },
                        onDragEnd = {
                            if (dragSelected.isNotEmpty()) p.onDragDays(p.year, p.month, dragSelected)
                            dragStart = null; dragSelected = emptySet()
                            dragPath.begin(emptySet())
                        },
                        onDragCancel = {
                            dragStart = null; dragSelected = emptySet()
                            dragPath.begin(emptySet())
                        }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val cells: List<Int?> = List(firstWeekday) { null } + (1..total).toList()
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    week.forEach { d ->
                        if (d == null) {
                            Box(Modifier.weight(1f).height(58.dp))
                        } else {
                            val dAgg = p.days[d]
                            val inRange = periodAt(d) != null || d in dragSelected
                                val heat = dAgg?.let { a ->
                                    val t = (a.count / 22f).coerceIn(0f, 1f)
                                    p.accentColor.copy(alpha = 0.10f + t * 0.30f)
                                }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(LqRadius.Badge))
                                    .background(
                                        when {
                                            // r591（用户报障「某一天没照片也要有个框，写上 0 张」）：
                                            // 原来空格是透明底，整片日历看着缺一块块。
                                            // 现在空格与有照片的格子同底色，只靠下面的张数文字区分。
                                            dAgg == null -> p.cellColor
                                            inRange -> p.rangeFill
                                            heat != null -> heat
                                            else -> p.cellColor
                                        }
                                    )
                                    // S1：选中多一层与色深无关的形态差异 —— 浅色下选中底色 #E6F1FB
                                    // 比任何有照片的未选中格（≥#E5F2FF）都浅，只换底色是反的。
                                    .then(
                                        if (inRange) Modifier.border(2.dp, p.accentColor, RoundedCornerShape(LqRadius.Badge))
                                        else Modifier
                                    )
                            ) {
                                DrillCover(
                                    cover = dAgg?.cover,
                                    videoCover = dAgg?.videoCover,
                                    decodeSize = 96, // G3
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(LqRadius.Badge))
                                )
                                // r230 方案 A：格子上下分区 —— 封面只占顶部 30dp，张数落在格子底部一行，
                                // 不再是浮层。原来浮层贴底 3dp：11sp 的 CJK 行高实测 14.9dp ＋ 上下各 1dp，
                                // 顶边 = 56−3−16.9 = 36.1dp，而封面底边就是 36dp ⇒ 默认字号间隙只有 0.1dp，
                                // 系统字号 1.15×/1.3× 分别压进封面 2.1/4.3dp。调像素治不住，只能改结构。
                                // 现在最坏情况（1.3× 字号，文字高 19.3dp）顶边 58−3−19.3 = 35.7dp > 封面 30dp。
                                Text(
                                    text = d.toString(),
                                    color = if (dAgg == null) p.secondaryTextColor else Color.White,
                                    fontSize = LqFont.Caption,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .then(
                                            if (dAgg == null) Modifier
                                            else Modifier
                                                // r974：7dp **保留字面量**（用户拍板）—— 比 [LqRadius.Badge] 的 6dp 大一档，
                                                // 并档就会把日期气泡的四角画圆一点，属于「并档会改像素」，等真有一族 7dp 再说。
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(
                                                    if (inRange) p.accentColor else Color.Black.copy(alpha = 0.45f)
                                                )
                                        )
                                        .padding(horizontal = 4.dp)
                                )
                                val c = dAgg?.count ?: 0
                                // r235：系统字号放大时先省掉「张」这个单位字，数字与位置都不动 ——
                                // 这一格是固定高度，撑坏了就是压回封面（r230 刚治好的病）。
                                // r591（用户报障）：0 张也要占这一行 —— 原来整行不渲染，
                                // 一格里只有日期数字，七格并排就是「有的有两行、有的只有一行」。
                                val fontScale = LocalDensity.current.fontScale
                                Text(
                                    text = if (c == 0) stringResource(R.string.month_picker_day_count, 0)
                                    else if (com.tabula.v3.ui.theme.FontScalePolicy.dropCountUnit(fontScale)) {
                                        c.toString()
                                    } else {
                                        stringResource(R.string.month_picker_day_count, c)
                                    },
                                    color = if (c == 0) p.secondaryTextColor.copy(alpha = 0.7f) else p.accentColor,
                                    fontSize = LqFont.Micro,
                                    fontWeight = if (c == 0) FontWeight.Normal else FontWeight.Medium,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 3.dp, bottom = 3.dp)
                                )
                            }
                        }
                    }
                    // 补齐尾行空格
                    repeat(7 - week.size) { Box(Modifier.weight(1f).height(58.dp)) }
                }
            }
        }
        Text(
            text = stringResource(R.string.month_picker_day_hint),
            color = p.secondaryTextColor,
            fontSize = LqFont.Micro,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}

/**
 * r605：年行展开后的「月层 + 日层」面板（4x3 沉浸封面网格 + 热力日历）。
 * 从 [PickerYearLayer] 再拆一层：寄存器上限看的是**同时存活的值**，
 * 把这一整块连同 monthsOfYear / order / 每格 mAgg 等十几个局部值搬出去，父层才降得下来。
 */
/** r612：14 个参数收容器（private，签名由 wrapper 保留，调用点不动）。 */
private class YearMonthPanelParams(
    val year: Int,
    val months: Map<Int, MonthAgg>,
    val periods: List<TimePeriod>,
    val expandedMonth: Int?,
    val cardColor: Color,
    val cellColor: Color,
    val rangeFill: Color,
    val accentColor: Color,
    val textColor: Color,
    val secondaryTextColor: Color,
    val onToggleMonth: (Int, Int) -> Unit,
    val onTapMonth: (Int, Boolean) -> Unit,
    val onTapDay: (Int, Int, Int) -> Unit,
    val onDragDays: (Int, Int, Set<Int>) -> Unit
)

@Composable
private fun YearMonthPanel(
    year: Int,
    months: Map<Int, MonthAgg>,
    periods: List<TimePeriod>,
    expandedMonth: Int?,
    cardColor: Color,
    cellColor: Color,
    rangeFill: Color,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onToggleMonth: (Int, Int) -> Unit,
    onTapMonth: (Int, Boolean) -> Unit,
    onTapDay: (Int, Int, Int) -> Unit,
    onDragDays: (Int, Int, Set<Int>) -> Unit
) {
    YearMonthPanelContent(
        YearMonthPanelParams(
            year = year,
            months = months,
            periods = periods,
            expandedMonth = expandedMonth,
            cardColor = cardColor,
            cellColor = cellColor,
            rangeFill = rangeFill,
            accentColor = accentColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onToggleMonth = onToggleMonth,
            onTapMonth = onTapMonth,
            onTapDay = onTapDay,
            onDragDays = onDragDays
        )
    )
}

/** r612：重函数体（原 181 寄存器收窄）。 */
@Composable
private fun YearMonthPanelContent(p: YearMonthPanelParams) {
    val context = LocalContext.current
    val y = p.year
            val monthsOfYear = p.months
            val order = (1..12).filter { monthsOfYear.containsKey(it) } +
                (1..12).filter { !monthsOfYear.containsKey(it) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(LqRadius.Tile))
                    .background(p.cardColor)
                    .padding(6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    order.chunked(4).forEach { rowMonths ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            rowMonths.forEach { m ->
                                val mAgg = monthsOfYear[m]
                                val selected = p.periods.any { it.year == y && it.month == m && it.isWholeMonth }
                                val hasAny = p.periods.any { it.year == y && it.month == m }
                                val isOpen = p.expandedMonth == m
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f / 1.12f)
                                        .clip(RoundedCornerShape(LqRadius.Chip))
                                        .background(
                                            when {
                                                selected -> p.accentColor
                                                mAgg == null -> p.secondaryTextColor.copy(alpha = 0.15f)
                                                else -> p.cellColor
                                            }
                                        )
                                        .padding(if (selected) 2.dp else 0.dp)
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() }
                                        ) {
                                            if (mAgg != null) {
                                                p.onToggleMonth(y, m)
                                                p.onTapMonth(m, isOpen && !hasAny)
                                            }
                                        }
                                ) {
                                    val monthAgg = mAgg
                                    if (monthAgg?.cover != null || monthAgg?.videoCover != null) {
                                        DrillCover(
                                            cover = monthAgg.cover,
                                            videoCover = monthAgg.videoCover,
                                            decodeSize = 160, // G3：降采样解码
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.32f))
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.month_picker_month_label, m),
                                        color = if (mAgg != null) Color.White else p.secondaryTextColor,
                                        fontSize = LqFont.Body,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    )
                                    if (selected) {
                                        Text(
                                            text = "✓",
                                            color = Color.White,
                                            fontSize = LqFont.Caption,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(LqRadius.MicroChip))
                                                .background(p.accentColor)
                                                .padding(horizontal = 5.dp)
                                        )
                                    } else if (hasAny) {
                                        Text(
                                            text = "•",
                                            color = Color.White,
                                            fontSize = LqFont.Callout,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp)
                                        )
                                    }
                                    Text(
                                        // r562：月格加占用；Micro 字号两行内放得下（与含视频同段）。
                                        text = if (mAgg == null) "—"
                                        else stringResource(
                                            R.string.month_picker_month_note,
                                            mAgg.total,
                                            com.tabula.v3.ui.util.LqSizeFormat.of(mAgg.bytes),
                                            mAgg.videos
                                        ),
                                        color = if (mAgg != null) Color.White else p.secondaryTextColor,
                                        fontSize = LqFont.Micro,
                                        lineHeight = LqFont.Micro * 1.3f,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    )
                                    if (isOpen) {
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .padding(1.dp)
                                                .clip(RoundedCornerShape(LqRadius.MicroChip))
                                                .background(Color.Transparent)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 日层：展开月的热力日历 ──
                val m = p.expandedMonth
                val monthAgg = m?.let { monthsOfYear[it] }
                if (m != null && monthAgg != null) {
                    CalendarDayGrid(
                        year = y,
                        month = m,
                        days = monthAgg.days.toImmutableMap(),
                        cellColor = p.cellColor,
                        rangeFill = p.rangeFill,
                        accentColor = p.accentColor,
                        textColor = p.textColor,
                        secondaryTextColor = p.secondaryTextColor,
                        periods = p.periods.toImmutableList(),
                        onTapDay = { day -> p.onTapDay(y, m, day) },
                        onDragDays = { yy, mm, ds -> p.onDragDays(yy, mm, ds) }
                    )
                }
            }
}
