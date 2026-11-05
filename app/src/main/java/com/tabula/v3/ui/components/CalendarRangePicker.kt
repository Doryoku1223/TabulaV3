package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.data.model.CalendarRangePolicy
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * r203：时间日历页（用户拍板方案 A —— 月历网格）。
 *
 * 从「整理范围」页的「选日期」chip 打开，**不新增独立页 / 路由**：
 * 复用 `AlbumPickerDialog` 同款全屏 Dialog 承载，选完只把范围写回
 * `CleanupScope(time = RANGE, rangeStartMillis, rangeEndMillis)`，
 * 真正开始整理仍由整理范围页底部的开始按钮触发。
 *
 * 每天一格：一张封面 + 张数角标；按住某天拖到另一天框出连续范围；
 * 面板底部「已选 N 天 · M 张」与真正进筛选的列表同源（都按 dateModified）。
 * 上次月份与范围存进 AppPreferences，下次打开直接回到那里。
 */
@Composable
fun CalendarRangePickerDialog(
    images: List<ImageFile>,
    nowMillis: Long,
    prefs: AppPreferences,
    onConfirm: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val accentColor = Color(0xFF007AFF)
    val panelColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val textColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack
    val secondaryTextColor = Color(0xFF8E8E93)
    val chipBackground = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val rangeFill = if (isDarkTheme) Color(0xFF123A5E) else Color(0xFFE6F1FB)
    val rangeText = if (isDarkTheme) Color(0xFFB5D4F4) else Color(0xFF185FA5)

    val saved = remember { CalendarRangePolicy.decode(prefs.calendarSelectionRaw) }
    val nowCal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    var viewYear by remember { mutableStateOf(saved?.year ?: nowCal.get(Calendar.YEAR)) }
    var viewMonth by remember { mutableStateOf(saved?.month ?: (nowCal.get(Calendar.MONTH) + 1)) }
    var selection by remember {
        mutableStateOf(
            saved?.takeIf { it.month == viewMonth && it.year == viewYear }
        )
    }

    val cells = remember(viewYear, viewMonth) { CalendarRangePolicy.cells(viewYear, viewMonth) }
    val summaries by produceState(
        initialValue = emptyMap<Int, CalendarRangePolicy.DaySummary>(),
        key1 = images,
        key2 = viewYear,
        key3 = viewMonth
    ) {
        value = withContext(Dispatchers.Default) {
            CalendarRangePolicy.summarize(
                images.map { CalendarRangePolicy.TimeItem(it.dateModified, it.uri.toString()) },
                viewYear, viewMonth
            )
        }
    }
    val monthTotal = summaries.values.sumOf { it.count }
    val lo = selection?.lo
    val hi = selection?.hi
    val selectedDays = if (lo != null && hi != null) hi - lo + 1 else 0
    val selectedCount = if (lo != null && hi != null) {
        CalendarRangePolicy.totalInRange(summaries, lo, hi)
    } else 0

    var gridPx by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(panelColor)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* 阻止点击穿透到遮罩 */ }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // 顶栏：与整理范围页同款返回 + 标题 + 右侧动作
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "返回",
                            tint = accentColor
                        )
                    }
                    Text(
                        text = "选日期",
                        color = textColor,
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "取消",
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onDismiss() }
                    )
                }

                // 时间 chip 行：与整理范围页同一套文案，「选日期」高亮
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("全部", "今天", "往年今日", "随机一天").forEach { label ->
                        Text(
                            text = label,
                            color = textColor,
                            fontSize = LqFont.Micro,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(chipBackground)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "选日期",
                        color = Color.White,
                        fontSize = LqFont.Micro,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }

                // 月份头
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "‹",
                        color = secondaryTextColor,
                        fontSize = LqFont.Title,
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            val next = CalendarRangePolicy.moveMonth(viewYear, viewMonth, -1)
                            viewYear = next.first; viewMonth = next.second
                            if (selection != null) selection = null
                        }.padding(horizontal = 12.dp)
                    )
                    Text(
                        text = "${viewYear} 年 ${viewMonth} 月",
                        color = textColor,
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "›",
                        color = secondaryTextColor,
                        fontSize = LqFont.Title,
                        modifier = Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            val next = CalendarRangePolicy.moveMonth(viewYear, viewMonth, 1)
                            viewYear = next.first; viewMonth = next.second
                            if (selection != null) selection = null
                        }.padding(horizontal = 12.dp)
                    )
                }

                // 星期行
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                        Text(
                            text = w,
                            color = secondaryTextColor,
                            fontSize = LqFont.Micro,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                // 6 × 7 格子；拖选在这里统一处理，按局部坐标换算格子的日月
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                        .onGloballyPositioned { gridPx = it.size }
                        .pointerInput(cells) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val firstDay = dayAt(down.position, gridPx, cells) ?: return@awaitEachGesture
                                selection = CalendarRangePolicy.Selection(viewYear, viewMonth, firstDay, firstDay)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (!event.changes.any { it.pressed }) break
                                    val day = dayAt(event.changes.first().position, gridPx, cells)
                                    if (day != null) {
                                        selection = CalendarRangePolicy.Selection(viewYear, viewMonth, firstDay, day)
                                    }
                                }
                            }
                        }
                ) {
                    (0 until 6).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            (0 until 7).forEach { col ->
                                val cell = cells[row * 7 + col]
                                val summary = if (cell.inMonth) summaries[cell.day] else null
                                val inRange = cell.inMonth && lo != null && hi != null &&
                                    cell.day in lo..hi
                                val focus = cell.inMonth && (cell.day == lo || cell.day == hi)
                                val bg = when {
                                    focus -> accentColor
                                    inRange -> rangeFill
                                    else -> Color.Transparent
                                }
                                val fg = when {
                                    focus -> Color.White
                                    inRange -> rangeText
                                    !cell.inMonth -> secondaryTextColor.copy(alpha = 0.45f)
                                    else -> textColor
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg)
                                        .padding(3.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = cell.day.toString(),
                                            color = fg,
                                            fontSize = LqFont.Micro
                                        )
                                        if (summary != null && summary.coverUri != null) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(summary.coverUri)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 34.dp, height = 20.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(chipBackground)
                                            )
                                            Text(
                                                text = summary.count.toString(),
                                                color = fg,
                                                fontSize = LqFont.Micro
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "本月 $monthTotal 张 · 按住某天拖到另一天，框出一段连续日期",
                    color = secondaryTextColor,
                    fontSize = LqFont.Micro,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                // 底部回执 + 应用范围
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (selection == null) "未选日期" else "已选 $selectedDays 天 · $selectedCount 张",
                            color = textColor,
                            fontSize = LqFont.Body,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = selection?.let { CalendarRangePolicy.formatRange(it) } ?: "点一下只选一天",
                            color = secondaryTextColor,
                            fontSize = LqFont.Micro
                        )
                    }
                    Button(
                        onClick = {
                            val sel = selection ?: return@Button
                            prefs.calendarSelectionRaw = CalendarRangePolicy.encode(sel)
                            val (start, end) = CalendarRangePolicy.rangeMillis(sel)
                            onConfirm(start, end)
                            onDismiss()
                        },
                        enabled = selection != null,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                    ) {
                        Text(text = "应用范围", color = Color.White, fontSize = LqFont.Caption)
                    }
                }
            }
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
