package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.data.model.CalendarRangePolicy
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import com.tabula.v3.ui.theme.LqColor

/**
 * r204：月历卡，内联在「整理范围」页的月份 Tab 顶部（用户拍板方案 A —— 月历并入月份 Tab）。
 * 取代 r203 的全屏 `CalendarRangePickerDialog`（时间行不再有「选日期」入口）。
 *
 * 与 r203 面板的差异（用户 2026-11-06 报的四点）：
 * - 封面撑满格子、格子按宽度等比放大（原来写死 34×20dp，比例怪异）；
 * - 整卡高度由格子撑出，不再有大片底部留白；
 * - 内联进页面，底部不再被手势条遮挡；
 * - 点「2026 年 11 月」标题就地选年月，不用 ‹ › 按十几下跨年。
 *
 * 框选结束**立即写回** `CleanupScope(time = RANGE, ...)`（月份列表与开始按钮张数同源）；
 * 上次浏览的年月与范围仍存 `AppPreferences.calendarSelectionRaw`。
 */
@Composable
fun MonthCalendarCard(
    images: List<ImageFile>,
    nowMillis: Long,
    prefs: AppPreferences,
    scope: CleanupScope,
    isDarkTheme: Boolean,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    /** 拖选结束（手指抬起）时回传范围毫秒；调用方写进 scope，不在这里开始整理。 */
    onApplyRange: (Long, Long) -> Unit,
    /** 清除已生效的范围（回「全部」）。 */
    onClearRange: () -> Unit
) {
    val context = LocalContext.current
    val cardColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val chipBackground = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val rangeFill = if (isDarkTheme) Color(0xFF123A5E) else Color(0xFFE6F1FB)
    val rangeText = if (isDarkTheme) Color(0xFFB5D4F4) else Color(0xFF185FA5)

    val saved = remember { CalendarRangePolicy.decode(prefs.calendarSelectionRaw) }
    val nowCal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    var viewYear by remember { mutableStateOf(saved?.year ?: nowCal.get(Calendar.YEAR)) }
    var viewMonth by remember { mutableStateOf(saved?.month ?: (nowCal.get(Calendar.MONTH) + 1)) }
    var showYearMonthPicker by remember { mutableStateOf(false) }
    // 拖动中的临时选择；手指抬起写回 scope 并清空（高亮改由 scope 恢复）。
    var dragSelection by remember { mutableStateOf<CalendarRangePolicy.Selection?>(null) }

    val cells = remember(viewYear, viewMonth) { CalendarRangePolicy.cells(viewYear, viewMonth) }
    val summaries by produceState(
        initialValue = emptyMap<Int, CalendarRangePolicy.DaySummary>(),
        key1 = images,
        key2 = viewYear,
        key3 = viewMonth
    ) {
        value = withContext(Dispatchers.Default) {
            CalendarRangePolicy.summarize(
                images.map { CalendarRangePolicy.TimeItem(it.dateModified, it.uri.toString(), it.isVideo) },
                viewYear, viewMonth
            )
        }
    }
    val monthTotal = summaries.values.sumOf { it.count }

    // 已生效范围在当前显示月的部分（高亮 + 底部回执）；拖动中优先显示拖动选择。
    val effectiveRange = if (scope.time == TimePreset.RANGE) {
        CalendarRangePolicy.selectedDaysInMonth(
            scope.rangeStartMillis, scope.rangeEndMillis, viewYear, viewMonth
        )
    } else null
    val lo = dragSelection?.lo ?: effectiveRange?.first
    val hi = dragSelection?.hi ?: effectiveRange?.last
    val rangeLabel = dragSelection?.let { CalendarRangePolicy.formatRange(it) }
        ?: CalendarRangePolicy.formatRangeFromMillis(scope.rangeStartMillis, scope.rangeEndMillis)
    val hintCount = if (lo != null && hi != null) {
        CalendarRangePolicy.totalInRange(summaries, lo, hi)
    } else 0

    var gridPx by remember { mutableStateOf(IntSize.Zero) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // 月份头：‹ 标题 › ；点标题就地选年月（r204，跨年不用按十几下）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "‹",
                color = secondaryTextColor,
                fontSize = LqFont.Title,
                modifier = Modifier
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        val next = CalendarRangePolicy.moveMonth(viewYear, viewMonth, -1)
                        viewYear = next.first; viewMonth = next.second
                    }
                    .padding(horizontal = 12.dp)
            )
            Text(
                text = "${viewYear}年${viewMonth}月",
                color = if (showYearMonthPicker) accentColor else textColor,
                fontSize = LqFont.Body,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { showYearMonthPicker = !showYearMonthPicker }
            )
            Text(
                text = "›",
                color = secondaryTextColor,
                fontSize = LqFont.Title,
                modifier = Modifier
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        val next = CalendarRangePolicy.moveMonth(viewYear, viewMonth, 1)
                        viewYear = next.first; viewMonth = next.second
                    }
                    .padding(horizontal = 12.dp)
            )
        }

        if (showYearMonthPicker) {
            // 年月选择：年份横滑一行 + 12 个月格子；选完回月历视图。
            YearMonthPicker(
                viewYear = viewYear,
                viewMonth = viewMonth,
                thisYear = nowCal.get(Calendar.YEAR),
                accentColor = accentColor,
                textColor = textColor,
                chipBackground = chipBackground,
                onPickYear = { viewYear = it },
                onPickMonth = {
                    viewMonth = it
                    showYearMonthPicker = false
                }
            )
        } else {
            // 星期行
            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                    Text(
                        text = w,
                        color = secondaryTextColor,
                        fontSize = LqFont.Micro,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 6 × 7 格子：封面撑满格子（r204，不再写死 34×20dp）。
            // 手势三态（r204 实测修的冲突）：点一下=选单日；长按后拖=框连续范围；
            // 普通滑动不响应（交给外层 LazyColumn 滚列表）——否则从月历起手滚列表会误框范围。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .onGloballyPositioned { gridPx = it.size }
                    .pointerInput(cells) {
                        detectTapGestures { pos ->
                            val day = dayAt(pos, gridPx, cells) ?: return@detectTapGestures
                            val sel = CalendarRangePolicy.Selection(viewYear, viewMonth, day, day)
                            prefs.calendarSelectionRaw = CalendarRangePolicy.encode(sel)
                            val (start, end) = CalendarRangePolicy.rangeMillis(sel)
                            onApplyRange(start, end)
                        }
                    }
                    .pointerInput(cells) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { pos ->
                                val day = dayAt(pos, gridPx, cells) ?: return@detectDragGesturesAfterLongPress
                                dragSelection = CalendarRangePolicy.Selection(viewYear, viewMonth, day, day)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val day = dayAt(change.position, gridPx, cells) ?: return@detectDragGesturesAfterLongPress
                                val startDay = dragSelection?.startDay ?: day
                                dragSelection = CalendarRangePolicy.Selection(viewYear, viewMonth, startDay, day)
                            },
                            // 手指抬起：只把范围写回 scope（不开始整理），高亮随后由 scope 恢复。
                            onDragEnd = {
                                dragSelection?.let { sel ->
                                    prefs.calendarSelectionRaw = CalendarRangePolicy.encode(sel)
                                    val (start, end) = CalendarRangePolicy.rangeMillis(sel)
                                    onApplyRange(start, end)
                                }
                                dragSelection = null
                            },
                            onDragCancel = { dragSelection = null }
                        )
                    }
            ) {
                (0 until 6).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        (0 until 7).forEach { col ->
                            val cell = cells[row * 7 + col]
                            val summary = if (cell.inMonth) summaries[cell.day] else null
                            CalendarDayCell(
                                day = cell.day,
                                inMonth = cell.inMonth,
                                summary = summary,
                                focus = cell.inMonth && (cell.day == lo || cell.day == hi),
                                inRange = cell.inMonth && lo != null && hi != null && cell.day in lo..hi,
                                accentColor = accentColor,
                                rangeFill = rangeFill,
                                rangeText = rangeText,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 提示行 + 回执行（内联进页面后不再有被手势条遮挡的问题）
        Text(
            text = "本月 $monthTotal 张 · 点一下选一天，长按拖选框一段范围",
            color = secondaryTextColor,
            fontSize = LqFont.Micro,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    dragSelection != null -> "已选 ${hi!! - lo!! + 1} 天 · $hintCount 张"
                    scope.time == TimePreset.RANGE -> "范围 $rangeLabel · 本月 $hintCount 张"
                    else -> "未选日期"
                },
                color = if (lo != null) textColor else secondaryTextColor,
                fontSize = LqFont.Micro,
                modifier = Modifier.weight(1f)
            )
            if (scope.time == TimePreset.RANGE) {
                Text(
                    text = "清除",
                    color = accentColor,
                    fontSize = LqFont.Micro,
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onClearRange() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** 年月选择（r204）：年份横滑一行 + 4 行 3 列月份格子，选完回月历。拆出来只为压主卡的寄存器。 */
@Composable
private fun YearMonthPicker(
    viewYear: Int,
    viewMonth: Int,
    thisYear: Int,
    accentColor: Color,
    textColor: Color,
    chipBackground: Color,
    onPickYear: (Int) -> Unit,
    onPickMonth: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // r209：下限放宽到 30 年前——真机有 2016 前的老照片时原「今年-10」选不到；
        // 并把 viewYear（可能已被 ‹ › 切到更早）动态含进列表，保证打开时当前年份可见可选。
        val firstYear = minOf(viewYear, thisYear - 30)
        val lastYear = maxOf(viewYear, thisYear + 1)
        (firstYear..lastYear).forEach { year ->
            Text(
                text = year.toString(),
                color = if (year == viewYear) Color.White else textColor,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (year == viewYear) accentColor else chipBackground)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onPickYear(year) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        (1..12 step 3).forEach { startMonth ->
            Row(modifier = Modifier.fillMaxWidth()) {
                (startMonth until startMonth + 3).forEach { m ->
                    Text(
                        text = "${m}月",
                        color = if (m == viewMonth) Color.White else textColor,
                        fontSize = LqFont.Micro,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (m == viewMonth) accentColor else chipBackground)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onPickMonth(m) }
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/** 月历单格（r204）：天数在上、封面撑满剩余空间、张数角标压在封面右下。 */
@Composable
private fun CalendarDayCell(
    day: Int,
    inMonth: Boolean,
    summary: CalendarRangePolicy.DaySummary?,
    focus: Boolean,
    inRange: Boolean,
    accentColor: Color,
    rangeFill: Color,
    rangeText: Color,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fg = when {
        focus -> Color.White
        inRange -> rangeText
        !inMonth -> secondaryTextColor.copy(alpha = 0.45f)
        else -> textColor
    }
    Box(
        modifier = modifier
            .padding(1.dp)
            .aspectRatio(0.95f)
            .clip(RoundedCornerShape(6.dp))
            .background(
                when {
                    focus -> accentColor
                    inRange -> rangeFill
                    else -> Color.Transparent
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
        ) {
            Text(
                text = day.toString(),
                color = fg,
                fontSize = LqFont.Micro
            )
            if (summary != null && summary.coverUri != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LqColor.secondaryText().copy(alpha = 0.25f))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(summary.coverUri)
                            .crossfade(true)
                            .listener(
                                onError = { _, result ->
                                    android.util.Log.w(
                                        "MonthCalendar",
                                        "cover load failed: ${result.throwable.message} uri=${summary.coverUri}"
                                    )
                                }
                            )
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        // r204：张数角标独立于封面——纯视频的天（或封面恰好解不出）也要报数。
        if (summary != null) {
            Text(
                text = summary.count.toString(),
                color = Color.White,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }
    }
}

/** 把 pointerInput 的局部坐标换成格子里的「日」；上/下月占位与越界一律返回 null。 */
private fun dayAt(
    position: androidx.compose.ui.geometry.Offset,
    size: IntSize,
    cells: List<CalendarRangePolicy.DayCell>
): Int? {
    if (size.width <= 0 || size.height <= 0) return null
    if (position.x < 0f || position.y < 0f || position.x >= size.width || position.y >= size.height) return null
    val col = (position.x * 7f / size.width).toInt().coerceIn(0, 6)
    val row = (position.y * 6f / size.height).toInt().coerceIn(0, 5)
    val cell = cells.getOrNull(row * 7 + col) ?: return null
    return if (cell.inMonth) cell.day else null
}
