package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tabula.v3.ui.components.FilterDock
import com.tabula.v3.ui.components.FilterSectionSpec
import com.tabula.v3.ui.components.MonthTimelineRail
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.ScrollbarProgress
import com.tabula.v3.ui.screens.CustomBottomSheet
import com.tabula.v3.ui.screens.OptionItem
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import java.time.Instant
import java.time.ZoneId
import com.tabula.v3.ui.theme.LqColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    val timeMillis: Long?,
    /**
     * 细分类型的判定信号，交给「整理范围」同一套分类器 [MediaClassification]。
     * 拿不到的维度留 null —— 对应分类就匹配不上，绝不靠猜。
     */
    val relativePath: String? = null,
    val mimeType: String? = null,
    /** 深扫结论（实况/屏幕录制）。null = 不知道，与 false 严格区分。 */
    val isLive: Boolean? = null,
    val isScreenRecording: Boolean? = null,
    /** r234：视频时长（毫秒）。照片与"拿不到"都是 null —— 见 [DurationBucket] 的匹配规矩。 */
    val durationMillis: Long? = null
) {
    internal fun toSignals() = com.tabula.v3.data.model.MediaSignals(
        isVideo = isVideo,
        mimeType = mimeType,
        relativePath = relativePath ?: "",
        displayName = title,
        isLive = isLive,
        isScreenRecording = isScreenRecording
    )
}

/**
 * 网格角标文案。`null` 是"不知道"，与 `false` 一样不画 —— NAS 侧的文件深扫判不了，
 * 宁可没角标也不能凭空标一个。
 *
 * 文案沿用牌堆 / 相册详情 / 系统相册 / 回收站四处宫格的既有写法（实况 = "Live"）；
 * 「屏幕录制」全 App 此前没有角标先例，取筛选标签「屏幕录制」的短形"录屏"。
 */
fun CollectionEntry.badgeLabels(): List<String> = buildList {
    if (isLive == true) add("Live")
    if (isScreenRecording == true) add("录屏")
}

enum class SizeBucket(val label: String) {
    ALL("不限"),
    SMALL("小于 1 MB"),
    MEDIUM("1 – 10 MB"),
    LARGE("大于 10 MB")
}

/**
 * r234：按时长筛。视频占存储的大头，但"多大"不等于"多久" —— 一段 10 MB 的 4K 半分钟
 * 和一段 10 MB 的 30 分钟，值得做的事完全不同。
 *
 * 与 [SizeBucket] 同一条硬规矩：**时长未知（null）的条目在任何档位都不出现**，
 * 不把"不知道"演成"不是"。所以这一档只对从 MediaStore 取到时长的视频生效，
 * NAS 侧与手机独有的条目没有这一列，四份清单页也就根本不显示这个 chip。
 */
enum class DurationBucket(val label: String, val minMillis: Long?) {
    ALL("不限", null),
    OVER_30S("30 秒以上", 30_000L),
    OVER_1MIN("1 分钟以上", 60_000L),
    OVER_5MIN("5 分钟以上", 300_000L)
}

enum class TimeBucket(val label: String) {
    ALL("不限"),
    RECENT("近 30 天"),
    THIS_YEAR("今年"),
    OLDER("今年以前")
}

data class CollectionFilter(
    val kind: MediaFilter = MediaFilter.ALL,
    val size: SizeBucket = SizeBucket.ALL,
    val time: TimeBucket = TimeBucket.ALL,
    val duration: DurationBucket = DurationBucket.ALL,
    /**
     * r278（方案六）：「只看这月」——时间轴长按落进来的**具体某月**筛选。
     * 与 time 档位正交（month != null 时优先看这一位）；时间读不到的条目不参与，
     * 与 time 档位同一条硬规矩。四清单永远为 null，只有相册详情/系统相册的时间轴会用。
     */
    val month: java.time.YearMonth? = null
) {
    val isActive: Boolean
        get() = kind != MediaFilter.ALL || size != SizeBucket.ALL ||
            time != TimeBucket.ALL || duration != DurationBucket.ALL || month != null
}

/** 排序。默认「新→旧」—— 相册类应用的直觉顺序；每个键都给正序与倒序。标签短：挂在"排序" chip 后面读作"排序 · 新→旧"。 */
enum class CollectionSort(val label: String) {
    TIME_NEWEST("新→旧"),
    TIME_OLDEST("旧→新"),
    NAME_ASC("A→Z"),
    NAME_DESC("Z→A"),
    SIZE_LARGEST("大→小"),
    SIZE_SMALLEST("小→大")
}

/**
 * 排序逻辑单独拿出来，和筛选一样要能在单测里钉住。
 * 三条硬规则：
 * 1. 读不到时间/大小的条目**排在末尾**，不参与正序倒序的翻面 —— 不能因为排序让"未知"看起来像"最新"；
 * 2. 同键时按 id 定序，保证任意两次排序结果完全一致；
 * 3. 名称比较不区分大小写。
 */
object CollectionSorts {

    fun apply(entries: List<CollectionEntry>, sort: CollectionSort): List<CollectionEntry> {
        if (entries.size <= 1) return entries
        return when (sort) {
            CollectionSort.TIME_NEWEST -> entries.sortedWith(
                compareBy({ it.timeMillis == null }, { -(it.timeMillis ?: 0L) }, { it.id })
            )
            CollectionSort.TIME_OLDEST -> entries.sortedWith(
                compareBy({ it.timeMillis == null }, { it.timeMillis ?: Long.MAX_VALUE }, { it.id })
            )
            CollectionSort.NAME_ASC -> entries.sortedWith(
                compareBy({ it.title.lowercase() }, { it.id })
            )
            CollectionSort.NAME_DESC -> entries.sortedWith(
                // 与 A→Z 完全互逆：名称降序，同键（不区分大小写）时按 id 倒序
                compareByDescending<CollectionEntry> { it.title.lowercase() }
                    .thenByDescending { it.id }
            )
            CollectionSort.SIZE_LARGEST -> entries.sortedWith(
                compareBy({ it.sizeBytes == null }, { -(it.sizeBytes ?: 0L) }, { it.id })
            )
            CollectionSort.SIZE_SMALLEST -> entries.sortedWith(
                compareBy({ it.sizeBytes == null }, { it.sizeBytes ?: Long.MAX_VALUE }, { it.id })
            )
        }
    }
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
        if (filter.kind != MediaFilter.ALL) {
            // 细分类型交给「整理范围」同一套分类器：图片=非视频（含动图/RAW/实况）、
            // 截图/全景靠路径与前缀、实况/屏幕录制只认深扫结论 —— 拿不到就匹配不上，绝不猜。
            if (!com.tabula.v3.data.model.MediaClassification.matches(entry.toSignals(), filter.kind)) return false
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
        if (filter.duration != DurationBucket.ALL) {
            // 时长未知在任何档位都不出现 —— 不能把 null 当成 0 秒或当成"够长"。
            val millis = entry.durationMillis ?: return false
            val min = filter.duration.minMillis ?: 0L
            if (millis < min) return false
        }
        if (filter.month != null) {
            // r278：只看具体某月。时间读不到的条目不参与 —— 不把"不知道"演成"不在"。
            val time = entry.timeMillis ?: return false
            val ym = java.time.YearMonth.from(
                java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault())
            )
            if (ym != filter.month) return false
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
    /** 打开大图；带被点格子的根坐标矩形，查看器据此做 Genie 入场（与相册页一致）。 */
    onOpen: (String, com.tabula.v3.ui.components.SourceRect) -> Unit,
    /** 额外的提示块（熔断说明、已忽略恢复等），放在筛选行下面。 */
    notice: (@Composable () -> Unit)? = null,
    /** 底部批量动作。只在有选中时可用，具体动作由四份清单各自决定。 */
    actions: @Composable androidx.compose.foundation.layout.RowScope.(selectedIds: Set<String>) -> Unit,
    /** 下拉刷新：给真实的重载（重扫 NAS / 重查 MediaStore）。null = 这页不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    thumbnail: @Composable (CollectionEntry, Modifier) -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = LqColor.card(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

    var mode by remember { mutableStateOf(MediaViewMode.GRID) }
    var columns by remember { mutableStateOf(3) }
    var filter by remember { mutableStateOf(CollectionFilter()) }
    // r189：清单按天/月/年分组（无 = 平铺）。时间取条目 takenAtMillis（毫秒，可能为 null → 未知时间组）。
    var groupPeriod by remember { mutableStateOf(com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE) }
    var sort by remember { mutableStateOf(CollectionSort.TIME_NEWEST) }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }

    // r294：与手机图集页对齐的滚动状态。state 注入 MediaBrowser，顶部「文件日期」、
    // 点顶部回最新、月度时间轴比例拖动都读同一份，宫格与列表两种模式分别取。
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val viewScope = rememberCoroutineScope()
    fun scrollToIndex(index: Int) {
        viewScope.launch {
            if (mode == MediaViewMode.GRID) gridState.scrollToItem(index) else listState.scrollToItem(index)
        }
    }
    val firstVisibleIndex by remember(mode) {
        derivedStateOf {
            if (mode == MediaViewMode.GRID) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
        }
    }
    val isScrolling by remember(mode) {
        derivedStateOf {
            if (mode == MediaViewMode.GRID) gridState.isScrollInProgress else listState.isScrollInProgress
        }
    }
    // r303：右缘滚动条跟着页面滚（与手机图集页同一口径，用 ScrollbarProgress 算进度）。
    val railProgress by remember(mode) {
        derivedStateOf {
            if (mode == MediaViewMode.GRID) {
                val info = gridState.layoutInfo
                ScrollbarProgress.fraction(
                    gridState.firstVisibleItemIndex,
                    gridState.firstVisibleItemScrollOffset,
                    info.visibleItemsInfo.firstOrNull()?.let { item: androidx.compose.foundation.lazy.grid.LazyGridItemInfo -> item.size.height } ?: 0,
                    info.totalItemsCount,
                    info.visibleItemsInfo.size
                )
            } else {
                val info = listState.layoutInfo
                ScrollbarProgress.fraction(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                    info.visibleItemsInfo.firstOrNull()?.let { item: androidx.compose.foundation.lazy.LazyListItemInfo -> item.size } ?: 0,
                    info.totalItemsCount,
                    info.visibleItemsInfo.size
                )
            }
        }
    }
    var scrollInfoVisible by remember { mutableStateOf(false) }
    var scrollInfoHideJob by remember { mutableStateOf<Job?>(null) }
    var scrubLines by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(isScrolling) {
        if (isScrolling) {
            scrollInfoVisible = true
            scrollInfoHideJob?.cancel()
        } else {
            scrollInfoHideJob?.cancel()
            scrollInfoHideJob = launch {
                delay(1000)
                scrollInfoVisible = false
            }
        }
    }

    // r294：多选态按返回键先退出多选（与手机图集页 / 回收站同款），不再直接退页。
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selected = emptySet()
    }

    val now = remember(entries) { System.currentTimeMillis() }
    val shown = remember(entries, filter, sort, now) {
        CollectionSorts.apply(CollectionFilters.apply(entries, filter, now), sort)
    }
    val byId = remember(entries) { entries.associateBy { it.id } }
    // 拖选时每勾一格都会重组一次；2 万多项的清单如果每次都重新映射一遍 BrowserItem，
    // 一次拖动就是几万次对象分配。按"当前筛出的结果"缓存。
    val browserItems = remember(shown) {
        shown.map { BrowserItem(it.id, it.title, it.subtitle, it.isVideo, it.badgeLabels()) }
    }
    // r189：分组开时把「标题项」插进列表（MediaBrowser 按 isHeader 整行渲染）。
    val displayItems = remember(browserItems, groupPeriod) {
        if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE) {
            browserItems
        } else {
            com.tabula.v3.ui.screens.GalleryGrouping
                .groupByTime(shown, groupPeriod, millisOf = { it.timeMillis })
                .flatMap { g ->
                    listOf(
                        BrowserItem(
                            id = "header:${g.label}",
                            title = g.label + " · " + g.count + " 项",
                            subtitle = "",
                            isVideo = false,
                            isHeader = true
                        )
                    ) + g.items.map { entry ->
                        browserItems.firstOrNull { it.id == entry.id }
                            ?: BrowserItem(entry.id, entry.title, entry.subtitle, entry.isVideo, entry.badgeLabels())
                    }
                }
        }
    }

    // r294：与 displayItems 逐项对齐的时间数组（分组标题项为 null）。
    // 四份清单的 timeMillis 语义不统一（有的拍摄时间、有的文件修改时间），
    // 所以文案统一标「文件日期」，不冒充拍摄日期、也不假装能显示地点（远端无 EXIF GPS）。
    val displayTimes = remember(shown, groupPeriod) {
        if (groupPeriod == com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE) {
            shown.map { it.timeMillis }
        } else {
            com.tabula.v3.ui.screens.GalleryGrouping
                .groupByTime(shown, groupPeriod, millisOf = { it.timeMillis })
                .flatMap { g -> listOf<Long?>(null) + g.items.map { it.timeMillis } }
        }
    }
    val monthKeys = remember(displayTimes) { CollectionViewInfo.monthKeys(displayTimes) }
    val topInfo = if (scrollInfoVisible) {
        CollectionViewInfo.topInfoText(displayTimes.getOrNull(firstVisibleIndex))
    } else null

    // 勾选必须跟着筛出结果走：筛到「视频」之后，之前勾的照片就不该还算在"已选"里 ——
    // 否则按钮上写着 3 项，实际会去隔离 3 张你根本看不见的照片。
    LaunchedEffect(shown) {
        val visible = shown.mapTo(HashSet()) { it.id }
        if (!visible.containsAll(selected)) selected = selected.filter { it in visible }.toSet()
    }

    // 根改成 Box：多选底栏要像相册页 / 回收站一样浮在内容上，
    // 不能作为 Column 的最后一个 child 把网格顶短（r174 用户报障）。
    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
        // 顶栏与图集/系统相册页同一套：返回箭头 + 左对齐标题 + 计数，右侧宫格/列表切换。
        // 选择模式下顶栏切换成相册页同款（取消 | 已选 N 项 | 全选）——
        // 此前计数/全选/完成挤在底栏第一行，与相册页（计数在顶栏、底栏只有图标动作）两种形态。
        if (selectionMode) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = PageInsets.TOP_BAR_HORIZONTAL),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    selectionMode = false
                    selected = emptySet()
                }) {
                    Icon(Icons.Rounded.Close, "取消", tint = textColor, modifier = Modifier.size(24.dp))
                }
                Text(
                    "已选 ${selected.size} 项",
                    color = textColor,
                    fontSize = LqFont.Callout,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    selected = if (selected.size == shown.size && shown.isNotEmpty()) emptySet()
                    else shown.mapTo(HashSet()) { it.id }
                }) {
                    Text(
                        if (selected.isNotEmpty() && selected.size == shown.size) "取消全选" else "全选",
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    // r307（用户改口「精确贴图标」+「顶部图标左右一致」+「连可见笔画也要严丝合缝」）：
                    // 右端不取 8dp。右侧是 34dp ViewModeToggle、ModeIcon 只画 20×0.83=16.6dp，
                    // 可见笔画距 34dp 盒边 8.7dp ⇒ end = 20 − 8.7 = 11.3dp，笔画右缘才落在 20dp。
                    // 两端数值不同是**光学补偿**（左右按钮盒 48 vs 34），别为了「对称」改回 8。
                    // 选择模式那个 Row 右侧是「全选」TextButton，不适用，仍用两端 8dp。
                    .padding(
                        start = PageInsets.TOP_BAR_HORIZONTAL,
                        end = PageInsets.TOP_BAR_END_TOGGLE
                    )
                    // r294：点顶部固定区回最新（与手机图集页同款，宫格/列表 mode-aware）。
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { scrollToIndex(0) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        "返回",
                        tint = textColor,
                        // r307 路线 A：Material ArrowBack 的 path 在 24dp viewport 里从 x=4 画到
                        // x=20，可见笔画比 24dp 图标盒内缩 4dp。用 −4dp offset 正好抵消，
                        // 让**可见笔画**（不是盒子）落在 20dp，与下方小字、右侧切换图标同线。
                        // 箭头形状/大小/48dp 点击区一概不变，用户拍板范围只限这 5 页。
                        modifier = Modifier
                            .size(24.dp)
                            .offset(x = PageInsets.ARROW_BACK_OFFSET)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = textColor,
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entries.isNotEmpty()) {
                        // r294：滚动时原位变蓝字显示「文件日期 YYYY年M月D日」，停止 1s 淡回计数；
                        // 与手机图集页同一形态，只是不带地点（远端条目没有 EXIF GPS）。
                        Text(
                            topInfo ?: (if (shown.size == entries.size) "${entries.size} 项" else "筛出 ${shown.size} / 共 ${entries.size} 项"),
                            color = if (topInfo != null) LqColor.AccentBlue else secondaryTextColor,
                            fontSize = LqFont.Caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                ViewModeToggle(mode, textColor) { mode = it }
            }
        }

        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor,
            // r298（用户报障）：说明文字此前是 wrapContent 宽度，多行时右缘参差、左右不齐；
            // 补 fillMaxWidth + 两端对齐。四清单 + 隔离区共用此外壳，改一处全改。
            textAlign = androidx.compose.ui.text.style.TextAlign.Justify,
            modifier = Modifier
                .fillMaxWidth()
                // r306（用户报障「顶部小字的左右页边距不统一，和其他组件的边距也没统一」）：
                // 原来 16dp，比返回箭头图标盒左缘（20dp）少探 4dp，一屏里出现 16/20 两条线。
                // r307 改口「精确贴图标」+「左右一致」+「连可见笔画也要严丝合缝」：
                // 顶栏左箭头加 −4dp 抵消 path 内缩、右 end padding 取 11.3dp，
                // 于是 20dp 这条线同时是「左侧可见笔画 / 右侧可见笔画 / 小字左右缘」。
                // 取值不变，改的是顶栏那两处，让它真正名副其实。
                // 四份清单 + 隔离区共用此外壳，改这一处五页同时生效。
                .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp)
        )

        notice?.invoke()

        when {
            entries.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                // 空态统一（U4）：图标圆底 + 描述，与回收站/相册详情同一观感。
                com.tabula.v3.ui.components.EmptyStateView(
                    icon = Icons.Outlined.Image,
                    title = emptyText
                )
            }

            shown.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                com.tabula.v3.ui.components.EmptyStateView(
                    icon = Icons.Outlined.FilterAlt,
                    title = "这个筛选下没有内容",
                    actionText = "清除筛选",
                    onAction = { filter = CollectionFilter() }
                )
            }

            else -> Box(Modifier.weight(1f)) {
                // r278（方案五）：宫格容器包一层 Box，筛选 Dock 悬浮在底部。
                MediaBrowser(
                items = displayItems,
                mode = mode,
                gridState = gridState,
                listState = listState,
                columns = columns,
                onColumnsChange = { columns = it },
                selected = selected,
                selectionMode = selectionMode,
                onSelect = { id ->
                    selectionMode = true
                    selected = selected + id
                },
                // r293：拖选原路回退时撤销本轮新增；选区减到空也不自动退出多选
                // （退出只走顶栏「取消」或返回动作，与手机图集页统一）。
                onDeselect = { id -> selected = selected - id },
                onToggle = { id ->
                    selectionMode = true
                    selected = if (id in selected) selected - id else selected + id
                },
                onOpen = onOpen,
                tileColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                modifier = Modifier.fillMaxSize(),
                onRefresh = onRefresh,
                refreshing = refreshing
            ) { item, thumbModifier ->
                byId[item.id]?.let { thumbnail(it, thumbModifier) }
            }
                // r278（方案五）：底部筛选 Dock（本页五维度，无时长）。
                // r298（用户报障）：多选态必须让位给批量动作条，否则两条都贴底互相压住。
                // 与 AlbumViewScreen / SystemAlbumViewScreen / 回收站同一口径。
                if (!selectionMode) {
                FilterDock(
                    activeCount = listOf(
                        filter.kind != MediaFilter.ALL,
                        filter.size != SizeBucket.ALL,
                        filter.time != TimeBucket.ALL,
                        sort != CollectionSort.TIME_NEWEST,
                        groupPeriod != com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE
                    ).count { it },
                    sections = listOf(
                        FilterSectionSpec(
                            label = "类型",
                            optionLabels = MediaFilter.entries.map { com.tabula.v3.data.model.MediaClassification.labelOf(it) },
                            selectedLabel = com.tabula.v3.data.model.MediaClassification.labelOf(filter.kind)
                        ) { i -> filter = filter.copy(kind = MediaFilter.entries[i]) },
                        FilterSectionSpec(
                            label = "大小",
                            optionLabels = SizeBucket.entries.map { it.label },
                            selectedLabel = filter.size.label
                        ) { i -> filter = filter.copy(size = SizeBucket.entries[i]) },
                        FilterSectionSpec(
                            label = "时间",
                            optionLabels = TimeBucket.entries.map { it.label },
                            selectedLabel = filter.time.label
                        ) { i -> filter = filter.copy(time = TimeBucket.entries[i]) },
                        FilterSectionSpec(
                            label = "排序",
                            optionLabels = CollectionSort.entries.map { it.label },
                            selectedLabel = sort.label
                        ) { i -> sort = CollectionSort.entries[i] },
                        FilterSectionSpec(
                            label = "分组",
                            optionLabels = com.tabula.v3.ui.screens.GalleryGrouping.Period.entries.map { it.label },
                            selectedLabel = groupPeriod.label
                        ) { i -> groupPeriod = com.tabula.v3.ui.screens.GalleryGrouping.Period.entries[i] }
                    ),
                    resultLine = "结果 ${shown.size} 项 · 原共 ${entries.size} 项",
                    onReset = { filter = CollectionFilter() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)  // r280：与首页「卡片/图库」胶囊同一放置（navigationBarsPadding+24）
                )
                }

                // r294：与手机图集页同款右缘月度时间轴（复用既有构件，不新造轮子）。
                // 月份数 < 3 或多选态不显示；远端条目没有地点，药丸只报「年月 + 项数」。
                if (!selectionMode && monthKeys.size >= 3) {
                    MonthTimelineRail(
                        onScrub = { frac ->
                            val target = CollectionViewInfo.scrubTarget(frac, displayItems.size)
                            if (target != null) {
                                scrollToIndex(target)
                                val key = displayTimes.getOrNull(target)
                                    ?.let { CollectionViewInfo.monthKeys(listOf(it)).firstOrNull() }
                                    ?: monthKeys.firstOrNull()
                                scrubLines = listOfNotNull(
                                    key?.let { CollectionViewInfo.monthLabel(it) },
                                    "${displayItems.size} 项"
                                )
                                scrollInfoVisible = true
                                scrollInfoHideJob?.cancel()
                                scrollInfoHideJob = viewScope.launch {
                                    delay(1000)
                                    scrollInfoVisible = false
                                }
                            }
                        },
                        scrubLines = scrubLines,
                        progress = railProgress,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                            .padding(top = 60.dp, bottom = 240.dp)
                    )
                }
            }
        }

        } // Column 结束：内容占满整屏，底栏不再参与排布

        // 多选底栏：浮在网格上（与相册页 / 回收站的 align(BottomCenter) 一致），
        // 整条随多选滑入、取消多选时滑出，未勾选时不出现。
        androidx.compose.animation.AnimatedVisibility(
            visible = entries.isNotEmpty() && selectionMode && selected.isNotEmpty(),
            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            com.tabula.v3.ui.components.BatchActionBar {
                actions(selected)
            }
        }
    }
}

/**
 * 底部批量动作栏现在统一用 `BatchActionBar`（渐变底 + 图标纵排），
 * 外壳只有一份，别再在这里长第二份。
 */

/**
 * 筛选标签：标签名 + 当前值，点开是选项面板。各维度共用这一个，保证长相一致；相册详情页也复用它。
 *
 * 选项面板用 App 自己的 `CustomBottomSheet` + `OptionItem`，**不用 Material 的 DropdownMenu** ——
 * 后者是浅色 Material 面板、没有选中标记，和设置页 / NAS 同步页里"选一项"的形态完全两样，
 * 在深色主题下尤其突兀（用户报"下拉筛选的条件列表 UI 没有和 APP 统一"）。
 */
@Composable
internal fun <T> FilterChipMenu(
    label: String,
    value: String,
    active: Boolean,
    textColor: Color,
    options: List<T>,
    onPick: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) LqColor.AccentBlue else LqColor.secondaryText().copy(alpha = 0.18f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { expanded = true }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // r253：未激活（默认值）只显示维度名——五个 chip 平铺进第一屏，「分组」不再藏
        // 在横滑第二屏（用户拍板 A1①）；激活时才带值（高亮蓝底已示意，值给细节）。
        Text(
            if (active) "$label · $value" else label,
            fontSize = LqFont.Caption,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else textColor
        )
    }
    if (expanded) {
        CustomBottomSheet(
            title = label,
            onDismiss = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surface,
            textColor = textColor
        ) {
            options.forEach { option ->
                OptionItem(
                    text = optionLabel(option),
                    isSelected = optionLabel(option) == value,
                    accentColor = LqColor.AccentBlue,
                    textColor = textColor
                ) {
                    expanded = false
                    onPick(option)
                }
            }
        }
    }
}

internal fun optionLabel(option: Any?): String = when (option) {
    is MediaFilter -> com.tabula.v3.data.model.MediaClassification.labelOf(option)
    is SizeBucket -> option.label
    // r239：r234 接进时长筛时漏了这一支，弹窗曾显示 ALL / OVER_30S / ... 枚举名。
    // 相册详情与系统相册两页共用 FilterChipMenu，这一行一起覆盖。
    is DurationBucket -> option.label
    is TimeBucket -> option.label
    is CollectionSort -> option.label
    is com.tabula.v3.ui.screens.GalleryGrouping.Period -> option.label
    else -> option.toString()
}
