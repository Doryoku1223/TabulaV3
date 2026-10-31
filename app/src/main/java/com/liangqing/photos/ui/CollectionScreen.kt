package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import java.time.Instant
import java.time.ZoneId

/**
 * 「NAS 多 / 手机多 / 大小不同 / 隔离区」四份清单共用的整理页。
 *
 * 之前这四份清单是三套完全不同的界面：两份内联折叠在同步页里、一份独立页、一份带自己的工具栏。
 * 同一个动作（挑几张、勾上、批量处理）在四处长得不一样，用户得学四遍。
 * 现在只剩这一份：顶栏 + 筛选 + 宫格（可捏合缩放）+ 底部批量条。
 */

/** 一条待整理的条目。四份清单各自把自家数据映射成它，页面本身不认识 NAS 或 MediaStore。 */
data class CollectionEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val isVideo: Boolean,
    val sizeBytes: Long?,
    /** 拍摄/修改时间（毫秒）；拿不到为 null，界面归入"时间未知"。 */
    val timeMillis: Long?
)

enum class MediaKind(val label: String) {
    ALL("全部"), PHOTO("照片"), VIDEO("视频")
}

enum class SizeBucket(val label: String) {
    ALL("不限"),
    SMALL("小于 1 MB"),
    MEDIUM("1 – 10 MB"),
    LARGE("大于 10 MB")
}

enum class TimeBucket(val label: String) {
    ALL("不限"),
    RECENT("近 30 天"),
    THIS_YEAR("今年"),
    OLDER("今年以前")
}

data class CollectionFilter(
    val kind: MediaKind = MediaKind.ALL,
    val size: SizeBucket = SizeBucket.ALL,
    val time: TimeBucket = TimeBucket.ALL
) {
    val isActive: Boolean get() = kind != MediaKind.ALL || size != SizeBucket.ALL || time != TimeBucket.ALL
}

/**
 * 筛选逻辑单独拿出来：它决定"下一屏出现哪些照片"，而选中之后的动作是隔离/删除。
 * 筛错一类，用户就会在不该动的清单上动手 —— 所以每条边界都要能在单测里钉住。
 */
object CollectionFilters {

    private const val MB = 1024L * 1024L
    private const val RECENT_WINDOW_MILLIS = 30L * 24 * 60 * 60 * 1000

    fun apply(entries: List<CollectionEntry>, filter: CollectionFilter, nowMillis: Long): List<CollectionEntry> =
        if (!filter.isActive) entries else entries.filter { matches(it, filter, nowMillis) }

    fun matches(entry: CollectionEntry, filter: CollectionFilter, nowMillis: Long): Boolean {
        if (filter.kind != MediaKind.ALL) {
            val wantsVideo = filter.kind == MediaKind.VIDEO
            if (entry.isVideo != wantsVideo) return false
        }
        if (filter.size != SizeBucket.ALL) {
            // 大小未知的条目在任何大小档位下都不出现 —— 不能靠猜。
            val bytes = entry.sizeBytes ?: return false
            val inBucket = when (filter.size) {
                SizeBucket.SMALL -> bytes < MB
                SizeBucket.MEDIUM -> bytes in MB..(10 * MB)
                SizeBucket.LARGE -> bytes > 10 * MB
                SizeBucket.ALL -> true
            }
            if (!inBucket) return false
        }
        if (filter.time != TimeBucket.ALL) {
            val time = entry.timeMillis ?: return false
            val yearStart = startOfYear(nowMillis)
            val inBucket = when (filter.time) {
                TimeBucket.RECENT -> time >= nowMillis - RECENT_WINDOW_MILLIS
                TimeBucket.THIS_YEAR -> time >= yearStart
                TimeBucket.OLDER -> time < yearStart
                TimeBucket.ALL -> true
            }
            if (!inBucket) return false
        }
        return true
    }

    /** 筛掉多少条是因为"时间读不到"，界面要如实说，否则用户以为照片丢了。 */
    fun unknownTimeCount(entries: List<CollectionEntry>): Int = entries.count { it.timeMillis == null }

    internal fun startOfYear(nowMillis: Long): Long =
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            .withDayOfMonth(1).withMonth(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

@Composable
fun CollectionScreen(
    title: String,
    /** 一行说明：这份清单是怎么来的、能不能动。 */
    subtitle: String,
    entries: List<CollectionEntry>,
    emptyText: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    /** 额外的提示块（熔断说明、已忽略恢复等），放在筛选行下面。 */
    notice: (@Composable () -> Unit)? = null,
    /** 底部批量动作。只在有选中时可用，具体动作由四份清单各自决定。 */
    actions: @Composable (selectedIds: Set<String>) -> Unit,
    thumbnail: @Composable (CollectionEntry, Modifier) -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val cardColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color.Black
    val secondaryTextColor = Color(0xFF8E8E93)

    var mode by remember { mutableStateOf(MediaViewMode.GRID) }
    var columns by remember { mutableStateOf(3) }
    var filter by remember { mutableStateOf(CollectionFilter()) }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }

    val now = remember(entries) { System.currentTimeMillis() }
    val shown = remember(entries, filter, now) { CollectionFilters.apply(entries, filter, now) }
    val byId = remember(entries) { entries.associateBy { it.id } }
    // 拖选时每勾一格都会重组一次；2 万多项的清单如果每次都重新映射一遍 BrowserItem，
    // 一次拖动就是几万次对象分配。按"当前筛出的结果"缓存。
    val browserItems = remember(shown) { shown.map { BrowserItem(it.id, it.title, it.subtitle, it.isVideo) } }

    // 勾选必须跟着筛出结果走：筛到「视频」之后，之前勾的照片就不该还算在"已选"里 ——
    // 否则按钮上写着 3 项，实际会去隔离 3 张你根本看不见的照片。
    LaunchedEffect(shown) {
        val visible = shown.mapTo(HashSet()) { it.id }
        if (!visible.containsAll(selected)) selected = selected.filter { it in visible }.toSet()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        // 顶栏与图集/系统相册页同一套：返回箭头 + 左对齐标题 + 计数，右侧宫格/列表切换。
        // 原来标题是居中的、计数压在标题下面一行，从「图库」点进来会像换了个 App。
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = textColor, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = textColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entries.isNotEmpty()) {
                    Text(
                        if (shown.size == entries.size) "${entries.size} 项" else "筛出 ${shown.size} / 共 ${entries.size} 项",
                        color = secondaryTextColor,
                        fontSize = 13.sp
                    )
                }
            }
            ViewModeToggle(mode, textColor) { mode = it }
        }

        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChipMenu(
                label = "类型",
                value = filter.kind.label,
                active = filter.kind != MediaKind.ALL,
                textColor = textColor,
                options = MediaKind.entries
            ) { picked -> filter = filter.copy(kind = picked) }
            FilterChipMenu(
                label = "大小",
                value = filter.size.label,
                active = filter.size != SizeBucket.ALL,
                textColor = textColor,
                options = SizeBucket.entries
            ) { picked -> filter = filter.copy(size = picked) }
            FilterChipMenu(
                label = "时间",
                value = filter.time.label,
                active = filter.time != TimeBucket.ALL,
                textColor = textColor,
                options = TimeBucket.entries
            ) { picked -> filter = filter.copy(time = picked) }
        }

        if (filter.isActive) {
            val unknown = CollectionFilters.unknownTimeCount(entries)
            Text(
                if (filter.time != TimeBucket.ALL && unknown > 0) {
                    "有 $unknown 项读不到时间，已被排除在时间筛选之外。"
                } else {
                    "筛选中：显示 ${shown.size} / ${entries.size} 项 · 点上方标签可改"
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        notice?.invoke()

        when {
            entries.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(emptyText, color = secondaryTextColor, style = MaterialTheme.typography.bodyMedium)
            }

            shown.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("这个筛选下没有内容", color = textColor, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "清除筛选",
                        color = Color(0xFF0A84FF),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable { filter = CollectionFilter() }
                    )
                }
            }

            else -> MediaBrowser(
                items = browserItems,
                mode = mode,
                columns = columns,
                onColumnsChange = { columns = it },
                selected = selected,
                selectionMode = selectionMode,
                onSelect = { id ->
                    selectionMode = true
                    selected = selected + id
                },
                onToggle = { id ->
                    selectionMode = true
                    selected = if (id in selected) selected - id else selected + id
                },
                onOpen = onOpen,
                tileColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                modifier = Modifier.weight(1f)
            ) { item, thumbModifier ->
                byId[item.id]?.let { thumbnail(it, thumbModifier) }
            }
        }

        if (entries.isNotEmpty()) {
            BatchBar(
                total = shown.size,
                selectedCount = selected.size,
                allSelected = selected.isNotEmpty() && selected.size == shown.size,
                selectionMode = selectionMode,
                textColor = textColor,
                onToggleAll = {
                    selectionMode = true
                    selected = if (selected.size == shown.size && shown.isNotEmpty()) emptySet()
                    else shown.mapTo(HashSet()) { it.id }
                },
                onExitSelection = { selectionMode = false },
                actions = { actions(selected) }
            )
        }
    }
}

@Composable
private fun BatchBar(
    total: Int,
    selectedCount: Int,
    allSelected: Boolean,
    selectionMode: Boolean,
    textColor: Color,
    onToggleAll: () -> Unit,
    onExitSelection: () -> Unit,
    actions: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (LocalIsDarkTheme.current) Color(0xFF1C1C1E) else Color.White)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (selectedCount == 0) {
                    if (selectionMode) "已选 0 / $total（单击勾选）" else "长按任意一张开始勾选"
                } else {
                    "已选 $selectedCount / $total"
                },
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
            Spacer(Modifier.width(12.dp))
            Text(
                if (allSelected) "取消全选" else "全选",
                color = Color(0xFF0A84FF),
                fontSize = 13.sp,
                modifier = Modifier.clickable { onToggleAll() }
            )
            Box(Modifier.weight(1f))
            if (selectionMode) {
                Text(
                    "完成",
                    color = Color(0xFF0A84FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { onExitSelection() }
                )
            }
        }
        if (selectedCount > 0) actions()
    }
}

/** 筛选标签：标签名 + 当前值，点开是选项菜单。三个维度共用这一个，保证长相一致。 */
@Composable
private fun <T> FilterChipMenu(
    label: String,
    value: String,
    active: Boolean,
    textColor: Color,
    options: List<T>,
    onPick: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(if (active) Color(0xFF0A84FF) else Color(0xFF8E8E93).copy(alpha = 0.18f))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "$label · $value",
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else textColor
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option), fontSize = 14.sp) },
                    onClick = {
                        expanded = false
                        onPick(option)
                    }
                )
            }
        }
    }
}

private fun optionLabel(option: Any?): String = when (option) {
    is MediaKind -> option.label
    is SizeBucket -> option.label
    is TimeBucket -> option.label
    else -> option.toString()
}
