package com.liangqing.photos.ui

import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.tabula.v3.ui.components.FilterDock
import com.tabula.v3.ui.components.FilterSectionSpec
import com.tabula.v3.ui.components.yearFilterSection
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.MonthTimelineRail
import com.tabula.v3.ui.components.PageInsets
import com.tabula.v3.ui.components.ScrollbarProgress
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.Immutable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import com.tabula.v3.R
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import java.time.Instant
import java.time.ZoneId
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import com.tabula.v3.ui.theme.LqColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqRadius

/**
 * 「NAS 多 / 手机多 / 大小不同 / 隔离区」四份清单共用的整理页。
 *
 * 之前这四份清单是三套完全不同的界面：两份内联折叠在同步页里、一份独立页、一份带自己的工具栏。
 * 同一个动作（挑几张、勾上、批量处理）在四处长得不一样，用户得学四遍。
 * 现在只剩这一份：顶栏 + 筛选 + 宫格（可捏合缩放）+ 底部批量条。
 */

/** 一条待整理的条目。四份清单各自把自家数据映射成它，页面本身不认识 NAS 或 MediaStore。 */
@Immutable // r586n：全 val 基础类型本就 stable，显式钉住防未来加 Android 类字段后悄悄退化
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
    /**
     * r541：**「按文件夹」分组用的目录名**（不含文件名）。
     *
     * 不能直接用 [relativePath] 当分组键：手机侧给的是目录（`RELATIVE_PATH`），
     * NAS 扫描与隔离区给的是**文件全路径** —— 拿文件路径切组，每个文件都会自成一组
     * （用户报障：NAS 独有 / 隔离区「按文件夹」把每个文件当成一个文件夹）。
     * 各页用 `folderTail(path, isFilePath = true)` 算好后传进来；
     * null 时回退到 [relativePath]（手机侧两清单本就给目录，行为不变）。
     */
    val folderLabel: String? = null,
    val mimeType: String? = null,
    /** 深扫结论（实况/屏幕录制）。null = 不知道，与 false 严格区分。 */
    val isLive: Boolean? = null,
    val isScreenRecording: Boolean? = null,
    /** r234：视频时长（毫秒）。照片与"拿不到"都是 null —— 见 [DurationBucket] 的匹配规矩。 */
    val durationMillis: Long? = null,
    /**
     * r591：像素总量 = 宽 × 高（已按旋转换过宽高）。null = 读不到分辨率
     * （NAS 清单只有路径与字节数，拿不到尺寸），**未知一律排末尾**，与时间/大小同一条规矩。
     */
    val pixelCount: Long? = null,
    /**
     * r643：列表行副标题最多几行。默认 1 行；NAS 重复清单要给**完整文件路径**，
     * 那边传 `Int.MAX_VALUE` —— 用户报障「第二行的文件路径显示不全」，而取舍全靠它。
     */
    val subtitleMaxLines: Int = 1,
    /**
     * r764：本机照片的 HDR 角标探针（MediaStore id + content URI）。
     *
     * 只有手机侧清单有；NAS 独有 / 大小不同 / 隔离区一律 null —— 远端文件判 HDR 要整份下载，
     * 代价远大于一个角标。只放基础类型（见 [HdrProbe]），别塞 `ImageFile`/`Uri`。
     */
    val hdrProbe: HdrProbe? = null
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
 * r764：宫格 HDR 角标的探针。
 *
 * 为什么不是直接放 `ImageFile`：`CollectionEntry` 钉了 `@Immutable`（r586n），
 * 而 `ImageFile` 里带 `Uri` 这类 Android 类型，塞进来会让整个条目退化成 unstable，
 * 四清单几千项的重组成本跟着涨。检测器只需要 id 与 uri 两样，就只留这两样。
 */
@Immutable
data class HdrProbe(val id: Long, val uri: String)

/**
 * 网格角标文案。`null` 是"不知道"，与 `false` 一样不画 —— NAS 侧的文件深扫判不了，
 * 宁可没角标也不能凭空标一个。
 *
 * 文案沿用牌堆 / 相册详情 / 系统相册 / 回收站四处宫格的既有写法（实况 = "Live"）；
 * 「屏幕录制」全 App 此前没有角标先例，取筛选标签「屏幕录制」的短形"录屏"。
 */
fun CollectionEntry.badgeLabels(recordingLabel: String): List<String> = buildList {
    // r542：实况不再走文字方签 —— 与手机图集宫格统一成右下角同心圆小徽标
    // （见 [entryBadges] / MediaBrowser 的 isLive 位），这里只剩「录屏」。
    if (isScreenRecording == true) add(recordingLabel)
}

/**
 * r542：NAS 四清单的类型标注（文字方签 + 实况位），**统一受「显示 Live 照片」开关控制**。
 *
 * 以前这两类标注是常显的：用户在设置里关掉「显示 Live 照片」后，手机图集/牌堆的标注消失了，
 * NAS 四清单却照旧挂着老样式的「Live」文字签 —— 既不受开关控制，又和手机侧两套画法。
 * 录屏没有独立开关，跟随同一个开关（都属于「非普通照片的类型标注」）。
 */
internal data class EntryBadges(val texts: List<String>, val isLive: Boolean)

internal fun CollectionEntry.entryBadges(showMotionBadges: Boolean, recordingLabel: String): EntryBadges =
    if (!showMotionBadges) {
        EntryBadges(emptyList(), false)
    } else {
        EntryBadges(badgeLabels(recordingLabel), isLive == true)
    }

/**
 * r541：「按文件夹」的组头文案 / 排序键。
 *
 * 优先用各页算好的 [CollectionEntry.folderLabel]（NAS 侧要先把文件名去掉）；
 * 没给就回退 [CollectionEntry.relativePath] —— 手机侧 `RELATIVE_PATH` 本身就是目录。
 * 两者都拿不到时归入「（无路径）」，不拿文件名凑一个假目录。
 */
/**
 * 「按文件夹」的**分组键 / 排序键**，不是给人看的可翻译文案。
 *
 * 为什么停在中文：`folderGroupLabel()` 的返回值同时被 `groupBy`、`sortedBy` 和组头显示消费
 * （见 `CollectionDerived` 三处），且 `CollectionPagesHelpersTest` 直接钉住中文。
 * 迁成资源会让键随语言变化 —— 同一份数据在切换语言后分组对不上。
 * **本地化要留在渲染处另开资源，不要动这两个常量**（`docs/i18n-locked.txt` D 类已登记）。
 */
private const val NO_PATH_KEY = "（无路径）"

internal fun CollectionEntry.folderGroupLabel(): String {
    folderLabel?.takeIf { it.isNotBlank() }?.let { return it }
    return com.liangqing.photos.ui.folderTail(relativePath).ifBlank { NO_PATH_KEY }
}

// task: collection-shell-i18n
// task: collection-enum-finalize
// 界面文案走 labelRes（本页已全部改用 stringResource/getString 取词）。
// 过渡期的旁挂 `label: String` 已随 AlbumViewScreen 一起删掉，现在只有 labelRes 一个来源。
enum class SizeBucket(@StringRes val labelRes: Int) {
    ALL(R.string.cs_filter_any),
    SMALL(R.string.cs_size_small),
    MEDIUM(R.string.cs_size_medium),
    LARGE(R.string.cs_size_large)
}

/**
 * r234：按时长筛。视频占存储的大头，但"多大"不等于"多久" —— 一段 10 MB 的 4K 半分钟
 * 和一段 10 MB 的 30 分钟，值得做的事完全不同。
 *
 * 与 [SizeBucket] 同一条硬规矩：**时长未知（null）的条目在任何档位都不出现**，
 * 不把"不知道"演成"不是"。所以这一档只对从 MediaStore 取到时长的视频生效，
 * NAS 侧与手机独有的条目没有这一列，四份清单页也就根本不显示这个 chip。
 */
enum class DurationBucket(@StringRes val labelRes: Int, val minMillis: Long?) {
    ALL(R.string.cs_filter_any, null),
    OVER_30S(R.string.cs_duration_30s, 30_000L),
    OVER_1MIN(R.string.cs_duration_1min, 60_000L),
    OVER_5MIN(R.string.cs_duration_5min, 300_000L)
}

enum class TimeBucket(@StringRes val labelRes: Int) {
    ALL(R.string.cs_filter_any),
    RECENT(R.string.cs_time_recent),
    THIS_YEAR(R.string.cs_time_this_year),
    OLDER(R.string.cs_time_older)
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
    val month: java.time.YearMonth? = null,
    /**
     * r361（§0.4 #9）：精确拍摄年份（如 2023 年）。与 time / month 正交，按 AND 叠加；
     * 时间读不到的条目在任何年份档都不出现 —— 与 TimeBucket / month 同一条硬规矩。
     * 选项由「未筛选条目的实际年份」生成，见 [CollectionFilters.availableYears]。
     */
    val year: Int? = null
) {
    val isActive: Boolean
        get() = kind != MediaFilter.ALL || size != SizeBucket.ALL ||
            time != TimeBucket.ALL || duration != DurationBucket.ALL || month != null || year != null
}

/** 排序。默认「新→旧」—— 相册类应用的直觉顺序；每个键都给正序与倒序。标签短：挂在"排序" chip 后面读作"排序 · 新→旧"。 */
enum class CollectionSort(@StringRes val labelRes: Int) {
    TIME_NEWEST(R.string.cs_sort_newest),
    TIME_OLDEST(R.string.cs_sort_oldest),
    NAME_ASC(R.string.cs_sort_name_asc),
    NAME_DESC(R.string.cs_sort_name_desc),
    SIZE_LARGEST(R.string.cs_sort_size_largest),
    SIZE_SMALLEST(R.string.cs_sort_size_smallest),

    /**
     * r591（用户报障/需求「浏览器里要能按分辨率排，大的在前、反过来也行」）：
     * 按**像素总量**（宽×高，已考虑旋转）排序，不是文件大小 —— 一张高压缩的大图
     * 可能比小图还小，两者不能混用一个键。
     */
    RESOLUTION_LARGEST(R.string.cs_sort_res_largest),
    RESOLUTION_SMALLEST(R.string.cs_sort_res_smallest)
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
            CollectionSort.RESOLUTION_LARGEST -> entries.sortedWith(
                compareBy({ it.pixelCount == null }, { -(it.pixelCount ?: 0L) }, { it.id })
            )
            CollectionSort.RESOLUTION_SMALLEST -> entries.sortedWith(
                compareBy({ it.pixelCount == null }, { it.pixelCount ?: Long.MAX_VALUE }, { it.id })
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
        if (filter.year != null) {
            // r361：精确年份。时间读不到的条目不参与，不把「不知道」演成「不在这一年」。
            val time = entry.timeMillis ?: return false
            val y = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).year
            if (y != filter.year) return false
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

    /**
     * r361：筛选 Dock「年份」段的选项来源 —— 取**未筛选**条目里能读到时间的年份，去重降序。
     * 与 [matches] 的 year 分支用同一个时区 / 同一个时间字段，保证选项与判据不会错位。
     * 调用方必须 remember 缓存（大图集是 O(N)），并在返回空表时不显示这一段。
     */
    fun availableYears(timesMillis: Iterable<Long>): List<Int> =
        timesMillis.map { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year }
            .distinct().sortedDescending()
}

@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun CollectionScreen(
    title: String,
    /** 一行说明：这份清单是怎么来的、能不能动。 */
    subtitle: String,
    // r815（性能审计 §五）：清单条目可能上千，入口吃不可变；三个调用点都在既有的
    // `remember(...) { items.map { … } }` 块内转（不新增 remember、不加局部量）。
    entries: ImmutableList<CollectionEntry>,
    emptyText: String,
    onBack: () -> Unit,
    /**
     * 打开大图；带被点格子的根坐标矩形，查看器据此做 Genie 入场（与相册页一致）。
     *
     * r486：第三个参数是**当前屏幕上真正显示的顺序**（筛过、排过、分组标题已剔除）。
     * 以前四清单页把未排序的原始清单塞进查看器，于是「点第一格却打开第 1865 张」
     * （真机实证 1865/1880），左右翻页翻的也是另一套顺序 —— 用户报的
     * 「打开图片后手势不对」就是它。查看器必须按这个顺序构造。
     */
    onOpen: (String, com.tabula.v3.ui.components.SourceRect, List<String>) -> Unit,
    /**
     * r542：是否显示类型标注（实况同心圆 / 录屏文字签），由「设置 → 标识显示 → 显示 Live 照片」
     * 驱动。以前 NAS 四清单常显、不认开关，与手机图集/牌堆不一致（用户报障）。
     *
     * ⚠️ 必须放在「无默认值」区：compose-lint 的 ComposeParameterOrder 要求
     * 带默认值的参数排在所有无默认值参数之后（r537 同款教训）。
     */
    showMotionBadges: Boolean,
    /** 底部批量动作。只在有选中时可用，具体动作由四份清单各自决定。 */
    actions: @Composable androidx.compose.foundation.layout.RowScope.(selectedIds: Set<String>) -> Unit,
    /** 额外的提示块（熔断说明、已忽略恢复等），放在筛选行下面。 */
    notice: (@Composable () -> Unit)? = null,
    /** r507：常驻操作条（如隔离区「N 项待删除 · 撤销/提交」）——不随「详情 ▾」折叠。 */
    pinnedNotice: (@Composable () -> Unit)? = null,
    /** r734（用户：各区域上滑手势弹出的胶囊统一为手机牌堆撤销胶囊样式）——
     *  底部覆盖槽（BottomCenter）：四清单的回执胶囊（UndoSnackbar）从这里浮出，
     *  与手机/NAS 牌堆同款同位。 */
    bottomOverlay: (@Composable () -> Unit)? = null,
    /** 下拉刷新：给真实的重载（重扫 NAS / 重查 MediaStore）。null = 这页不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    thumbnail: @Composable (CollectionEntry, Modifier) -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = com.tabula.v3.ui.components.lqCardColor(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

    // r506（图库优化②用户勾选）：视图状态记忆——宫格/列表、列数、分组不再是临时状态，
    // 进页读上次的选择、变化即写回（全局一套键，四清单与手机图集页同一语义）。
    val browsePrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    // r525（⑨全局搜索）：按文件名模糊搜当前清单；与筛选 Dock 正交叠加（AND）。
    // r189：清单按天/月/年分组（无 = 平铺）。时间取条目 takenAtMillis（毫秒，可能为 null → 未知时间组）。
    // r590：NAS 四清单不接 PLACE 档（远端无 EXIF GPS，用户拍板只加手机图集页）。
    // 偏好键与图集页共享，图集页可能写入 PLACE——本页读取与选择都要滤掉。
    val collectionGroupingPeriods = com.tabula.v3.ui.screens.GalleryGrouping.Period.entries
        .filter { it != com.tabula.v3.ui.screens.GalleryGrouping.Period.PLACE }
    // r610：宫格/列表、列数、分组、排序、搜索、筛选、多选、滚动提示共 13 个状态
    // 收进 CollectionLocalState（每个 `by remember` 都是一个寄存器，理由见类注释）。
    val local = remember {
        CollectionLocalState(
            initialMode = MediaViewMode.entries.firstOrNull { it.name == browsePrefs.browseViewMode }
                ?: MediaViewMode.GRID,
            initialColumns = browsePrefs.browseColumns.coerceIn(2, 5),
            // r189/r590 口径：分组偏好读上次选择，PLACE 档对四清单无效。
            initialGroupPeriod = collectionGroupingPeriods.firstOrNull {
                it.name == browsePrefs.browseGroupPeriod
            } ?: com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE,
            // r506：排序也读上次选择（退出重进不再总是回「新→旧」）。
            initialSort = CollectionSort.entries.firstOrNull { it.name == browsePrefs.browseSort }
                ?: CollectionSort.TIME_NEWEST
        )
    }
    // 与视图三态同一口径：排序也读上次选择（r506 漏了这一键，退出重进总是回「新→旧」）。
    // 视图四态变化即写回偏好（写 String/Int，开销可忽略）。
    LaunchedEffect(local.mode, local.columns, local.groupPeriod, local.sort) {
        browsePrefs.browseViewMode = local.mode.name
        browsePrefs.browseColumns = local.columns
        browsePrefs.browseGroupPeriod = local.groupPeriod.name
        browsePrefs.browseSort = local.sort.name
    }

    // r294：与手机图集页对齐的滚动状态。state 注入 MediaBrowser，顶部「文件日期」、
    // 点顶部回最新、月度时间轴比例拖动都读同一份，宫格与列表两种模式分别取。
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val viewScope = rememberCoroutineScope()
    fun scrollToIndex(index: Int) {
        viewScope.launch {
            if (local.mode == MediaViewMode.GRID) gridState.scrollToItem(index) else listState.scrollToItem(index)
        }
    }
    val firstVisibleIndex by remember(local.mode) {
        derivedStateOf {
            if (local.mode == MediaViewMode.GRID) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
        }
    }
    val isScrolling by remember(local.mode) {
        derivedStateOf {
            if (local.mode == MediaViewMode.GRID) gridState.isScrollInProgress else listState.isScrollInProgress
        }
    }
    // r500（B6 用户报障对齐）：时间轴行程端点 = 第一行照片中线 / 最后一行照片中线——
    // 与手机图集页（AlbumViewScreen railHalfRow）同一口径，不再用写死的 60/240dp。
    // 行高取照片那一行（分组模式下 header 行比图片矮，不取）。
    val railItemHeightPx by remember(local.mode) {
        derivedStateOf {
            if (local.mode == MediaViewMode.GRID) {
                gridState.layoutInfo.visibleItemsInfo
                    .firstOrNull { item -> (item.key as? String)?.startsWith("header:") != true }
                    ?.let { item: androidx.compose.foundation.lazy.grid.LazyGridItemInfo -> item.size.height }
                    ?: gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { item: androidx.compose.foundation.lazy.grid.LazyGridItemInfo -> item.size.height }
                    ?: 0
            } else {
                listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
            }
        }
    }
    val railHalfRow = with(LocalDensity.current) { (railItemHeightPx / 2f).toDp() }
    val railNavBarHeight = with(LocalDensity.current) {
        androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(this).toDp()
    }
    // task: a11y-dock —— 宽屏档（≥600dp）筛选胶囊会被抬到「状态栏高 + 8dp」，
    // 右侧时间轴的端点要跟宫格底部预留一起抬（手机档 dockExtra = 0dp，逐像素不变）。
    // 宫格/列表本身的底部预留由 MediaBrowser 内部读同一个 token 处理。
    val dockBottomPadding = com.tabula.v3.ui.components.LqResponsive.bottomDockBottomPadding()
    val dockExtra = dockBottomPadding - 24.dp
    // r303：右缘滚动条跟着页面滚（与手机图集页同一口径，用 ScrollbarProgress 算进度）。
    val railProgress by remember(local.mode) {
        derivedStateOf {
            if (local.mode == MediaViewMode.GRID) {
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
    LaunchedEffect(isScrolling) {
        if (isScrolling) {
            local.scrollInfoVisible = true
            local.scrollInfoHideJob?.cancel()
        } else {
            local.scrollInfoHideJob?.cancel()
            local.scrollInfoHideJob = launch {
                delay(1000)
                local.scrollInfoVisible = false
            }
        }
    }

    // r294：多选态按返回键先退出多选（与手机图集页 / 回收站同款），不再直接退页。
    BackHandler(enabled = local.selectionMode) {
        local.selectionMode = false
        local.selected = emptySet()
    }

    val now = remember(entries) { System.currentTimeMillis() }
    // task: i18n-pure —— 组头「N 项」走复数资源；容器拿不到 Context，这里取一次 Resources 传进去。
    val derivedResources = LocalContext.current.resources
    // r861（P1-01）：这一段原本是 11 个裸 val（每个都是一个 dex 寄存器），收进 @Immutable 容器。
    // 逻辑与缓存语义见 CollectionDerived.kt 的类注释；这里只保留「一个引用 + 一次 build」。
    val derived = remember(
        entries, local.filter, local.sort, local.searchText, local.groupPeriod, showMotionBadges, now
    ) {
        CollectionDerived.build(
            entries = entries,
            filter = local.filter,
            sort = local.sort,
            searchText = local.searchText,
            groupPeriod = local.groupPeriod,
            showMotionBadges = showMotionBadges,
            now = now,
            resources = derivedResources
        )
    }
    // r351（跨页一致性）：r350 已把浏览页 AlbumViewScreen 的轨道闸门从「月份数 ≥ 3」改成
    // 「能不能滚」，这里（四清单 + 隔离区共用外壳）漏改。两处调用的是同一个 MonthTimelineRail，
    // onScrub 也是 scrubTarget(frac, displayItems.size) 按位置比例跳 index，药丸只报该位置的月份，
    // 所以「跨几个月」跟轨道该不该出现毫无关系。列表模式沿用 r350 口径：gridState 无布局 ⇒ 不显示。
    val railAvailable by remember {
        derivedStateOf {
            // r880（真机 320dp 实测）：只读 gridState —— 从宫格切到列表后，gridState 保留着
            // 上一次的测量结果（列表模式不再驱动它），于是 railAvailable 仍是 true，
            // 时间轴滑轨继续画在列表右侧，正好压在文件名末尾（看起来像"图标叠字"）。
            // 列表模式一律不画。
            if (local.mode != MediaViewMode.GRID) return@derivedStateOf false
            val info = gridState.layoutInfo
            info.totalItemsCount > info.visibleItemsInfo.size
        }
    }
    val topInfo = if (local.scrollInfoVisible) {
        CollectionViewInfo.topInfoText(derived.displayTimes.getOrNull(firstVisibleIndex))
    } else null

    // 勾选必须跟着筛出结果走：筛到「视频」之后，之前勾的照片就不该还算在"已选"里 ——
    // 否则按钮上写着 3 项，实际会去隔离 3 张你根本看不见的照片。
    LaunchedEffect(derived.shown) {
        val visible = derived.shown.mapTo(HashSet()) { it.id }
        if (!visible.containsAll(local.selected)) local.selected = local.selected.filter { it in visible }.toSet()
    }

    // 根改成 Box：多选底栏要像相册页 / 回收站一样浮在内容上，
    // 不能作为 Column 的最后一个 child 把网格顶短（r174 用户报障）。
    Box(
        Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
        // 顶栏与图集/系统相册页同一套：返回箭头 + 左对齐标题 + 计数，右侧宫格/列表切换。
        // 选择模式下顶栏切换成相册页同款（取消 | 已选 N 项 | 全选）——
        // 此前计数/全选/完成挤在底栏第一行，与相册页（计数在顶栏、底栏只有图标动作）两种形态。
        // r573c：顶栏+搜索行抽顶层（寄存器降压，块内不持状态）
        // r671（用户：「三个浏览器顶部的详情按钮移到搜索图标左边，用统一样式」）：
        // 展开态从说明行行尾提到顶栏，状态随页面保存。
        var headerExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        CollectionTopBarArea(
            selectionMode = local.selectionMode,
            selectedCount = local.selected.size,
            selectAllLabel = if (local.selected.isNotEmpty() && local.selected.size == derived.shown.size) {
                stringResource(R.string.cs_deselect_all)
            } else {
                stringResource(R.string.cs_select_all)
            },
            onExitSelection = {
                local.selectionMode = false
                local.selected = emptySet()
            },
            onToggleSelectAll = {
                local.selected = if (local.selected.size == derived.shown.size && derived.shown.isNotEmpty()) emptySet()
                else derived.shown.mapTo(HashSet()) { it.id }
            },
            onBack = onBack,
            title = title,
            countLine = topInfo ?: if (derived.shown.size == entries.size) {
                // task: plurals
                pluralStringResource(R.plurals.cs_item_count, entries.size, entries.size)
            } else {
                stringResource(R.string.cs_filtered_count, derived.shown.size, entries.size)
            },
            hasEntries = entries.isNotEmpty(),
            topInfo = topInfo,
            mode = local.mode,
            onViewModeChange = { local.mode = it },
            searchActive = local.searchActive,
            onSearchActiveChange = { local.searchActive = it },
            searchText = local.searchText,
            onSearchTextChange = { local.searchText = it },
            scrollToTop = { scrollToIndex(0) },
            detailAvailable = subtitle.isNotBlank(),
            detailExpanded = headerExpanded,
            onToggleDetail = { headerExpanded = !headerExpanded },
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )

        // r308（用户报障「顶部小字右边没有和上面的图标对齐」）：r298 加的
        // `TextAlign.Justify` 对中文**根本没生效**（Compose 只拉伸词间空白，中文没空格）。
        // 四份清单 + 隔离区共用此外壳，改这一处五页同时生效；7 处 notice 是单行状态提示，不换。
        // r506（图库优化①用户勾选）：说明+notice 整块收纳——以前标题下两三行说明加
        // 缓存蓝字加两条操作链接占了小半屏，照片网格被推到半屏以下（真机实测第一屏
        // y≈874px 才见图）。默认只露一行说明（尾部「详情 ▾」），点开才给完整说明与
        // notice（重新扫描/清理失效条目/恢复忽略等低频操作都住在里面）。
        // r506b：块体抽成顶层 composable——直接内联把本函数寄存器顶到 274（红线 255）。
        CollapsibleCollectionHeader(
            subtitle = subtitle,
            notice = notice,
            pinnedNotice = pinnedNotice,
            secondaryTextColor = secondaryTextColor,
            expanded = headerExpanded
        )

        // r506（图库优化③用户勾选）：筛选生效时把条件亮在明处——往下翻几百张
        // 不至于忘了自己在筛什么；每枚可单删。排序/分组不进 chips（它们在 Dock 里
        // 始终可见，且不属于"筛掉内容"）。r506b：抽顶层 composable 降寄存器。
        if (local.filter.isActive) {
            FilterChipsRow(
                filter = local.filter,
                onFilterChange = { local.filter = it },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                cardColor = cardColor
            )
        }

        // r506b：notice 只在 CollapsibleCollectionHeader 的展开区渲染——这里原来的
        // 裸调用是抽取时漏删的，导致「详情 ▾」收起态下 notice（清理失效条目等）
        // 仍然漏在页面上（真机目视实锤）。

        // r458：FilterDock 真 backdrop 玻璃的内容采样层——挂在下方 MediaBrowser 上
        //（Dock 在其外，不自我采样）。
        val contentLayer = rememberGraphicsLayer()
        // r484：录制节点坐标对象——前台页入场动画用绘制期 translationX，
        // positionInRoot 会量到「滑动中」的位置且动画后不再回调，必须走相对偏移。

        when {
            entries.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                // 空态统一（U4）：图标圆底 + 描述，与回收站/相册详情同一观感。
                com.tabula.v3.ui.components.EmptyStateView(
                    icon = Icons.Outlined.Image,
                    title = emptyText
                )
            }

            derived.shown.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                com.tabula.v3.ui.components.EmptyStateView(
                    icon = Icons.Outlined.FilterAlt,
                    title = stringResource(R.string.cs_empty_filtered),
                    actionText = stringResource(R.string.cs_clear_filter),
                    onAction = { local.filter = CollectionFilter() }
                )
            }

            else -> Box(Modifier.weight(1f)) {
                // r278（方案五）：宫格容器包一层 Box，筛选 Dock 悬浮在底部。
                MediaBrowser(
                items = derived.displayItems,
                mode = local.mode,
                gridState = gridState,
                listState = listState,
                columns = local.columns,
                onColumnsChange = { local.columns = it },
                selected = local.selected,
                selectionMode = local.selectionMode,
                onSelect = { id ->
                    local.selectionMode = true
                    local.selected = local.selected + id
                },
                // r293：拖选原路回退时撤销本轮新增；选区减到空也不自动退出多选
                // （退出只走顶栏「取消」或返回动作，与手机图集页统一）。
                onDeselect = { id -> local.selected = local.selected - id },
                onToggle = { id ->
                    local.selectionMode = true
                    local.selected = if (id in local.selected) local.selected - id else local.selected + id
                },
                onOpen = { id, rect -> onOpen(id, rect, derived.shown.map { it.id }) },
                tileColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                modifier = Modifier.fillMaxSize().recordBackdrop(
                    contentLayer,
                    onCoordinates = { local.contentCoords = it }
                ),
                onRefresh = onRefresh,
                refreshing = refreshing
            ) { item, thumbModifier ->
                derived.byId[item.id]?.let { thumbnail(it, thumbModifier) }
            }
                // r278（方案五）：底部筛选 Dock（本页五维度，无时长）。
                // r298（用户报障）：多选态必须让位给批量动作条，否则两条都贴底互相压住。
                // 与 AlbumViewScreen / SystemAlbumViewScreen / 回收站同一口径。
                // r619：dockYears/activeCount/六个 sections lambda 整块抽顶层 composable
                // 降寄存器（同 r506b CollapsibleCollectionHeader 手法）。
                if (!local.selectionMode) {
                    CollectionFilterDock(
                        local = local,
                        shownCount = derived.shown.size,
                        totalCount = entries.size,
                        yearsSource = remember(entries) { entries.toImmutableList() },
                        groupingPeriods = remember(collectionGroupingPeriods) {
                            collectionGroupingPeriods.toImmutableList()
                        },
                        backdropLayer = contentLayer,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            // task: a11y-dock —— 手机档仍是 24dp；宽屏档抬到「状态栏高 + 8dp」
                            // （a11y 根节点少算一条状态栏，胶囊贴 24dp 时会整块落到可见区外）。
                            .padding(bottom = dockBottomPadding)
                    )
                }

                // r294：与手机图集页同款右缘月度时间轴（复用既有构件，不新造轮子）。
                // r351：闸门由「月份数 ≥ 3」改成「能不能滚」（见 railAvailable），与 r350 的
                // AlbumViewScreen 对齐；多选态仍不显示；远端条目没有地点，药丸只报「年月 + 项数」。
                // r536：按文件夹分组时时间轴语义不适用（分组键不是时间），隐藏。
                if (!local.selectionMode && railAvailable && local.groupPeriod != com.tabula.v3.ui.screens.GalleryGrouping.Period.FOLDER) {
                    // task: collection-shell-i18n —— 项数文案在 onScrub 回调里拼，非组合上下文，
                    // 只能提前取 Context 带进闭包（stringResource 不能在这里调）。
                    val railContext = LocalContext.current
                    MonthTimelineRail(
                        onScrub = { frac ->
                            val target = CollectionViewInfo.scrubTarget(frac, derived.displayItems.size)
                            if (target != null) {
                                scrollToIndex(target)
                                val key = derived.displayTimes.getOrNull(target)
                                    ?.let { CollectionViewInfo.monthKeys(listOf(it)).firstOrNull() }
                                    ?: derived.monthKeys.firstOrNull()
                                local.scrubLines = listOfNotNull(
                                    key?.let { CollectionViewInfo.monthLabel(it) },
                                    key?.let { m ->
                                        railContext.resources.getQuantityString(R.plurals.cs_item_count, derived.monthCounts[m] ?: 0, derived.monthCounts[m] ?: 0)
                                    }
                                )
                                local.scrollInfoVisible = true
                                local.scrollInfoHideJob?.cancel()
                                local.scrollInfoHideJob = viewScope.launch {
                                    delay(1000)
                                    local.scrollInfoVisible = false
                                }
                            }
                        },
                        scrubLines = local.scrubLines.toImmutableList(),
                        progress = railProgress,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxHeight()
                            .padding(
                                // r500/r502（B6 对齐手机图集页）：padding = 拇指中心的活动范围——
                                // 顶/底各内缩 railHalfRow，配合 r502 MonthTimelineRail 的
                                // 「端点=拇指中心」语义，frac=0/1 时拇指中心正好落在第一行/
                                // 最后一行照片中线；底部让出导航栏 + 筛选 Dock。
                                top = railHalfRow,
                                // task: a11y-dock —— 与胶囊同步抬升（手机档 dockExtra = 0dp，端点不动）。
                                bottom = railNavBarHeight + 64.dp + dockExtra + railHalfRow
                            )
                    )
                }
            }
        }

        } // Column 结束：内容占满整屏，底栏不再参与排布

        // 多选底栏：浮在网格上（与相册页 / 回收站的 align(BottomCenter) 一致），
        // 整条随多选滑入、取消多选时滑出，未勾选时不出现。
        androidx.compose.animation.AnimatedVisibility(
            visible = entries.isNotEmpty() && local.selectionMode && local.selected.isNotEmpty(),
            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            com.tabula.v3.ui.components.BatchActionBar {
                actions(local.selected)
            }
        }

        // r734/r742：底部覆盖槽——回执胶囊（UndoSnackbar）浮在网格上，与手机/NAS 牌堆同款同位。
        // ⚠️ 必须留在根 Box **内部**并自己给对齐：以前它写在 Box 外面（直接 invoke()），
        // 于是按父容器的默认位置渲染 —— 用户报障「NAS 独有里撤销胶囊跑到顶部了」。
        // 位移量取 UndoSnackbarAnchor，与手机/NAS 牌堆同一个数。
        // task: bottom-bar —— 这里拿的是**裸** UndoSnackbar（没有 UndoSnackbarBottom 帮忙读 inset），
        // 旧写法只写「离屏幕底 74dp」⇒ 三键导航下整条落进系统栏带。根 Box 只吃 statusBarsPadding
        // （见本函数开头），没有祖先消费过导航栏 inset，所以这里补一次 navigationBarsPadding 不会叠双倍。
        bottomOverlay?.let { overlay ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = com.tabula.v3.ui.components.UndoSnackbarAnchor.PaddingAboveNavigationBar)
            ) { overlay() }
        }
    }
}

/**
 * r619：四清单页底部筛选 Dock 的参数装配块（dockYears 缓存 + activeCount + 六个维度
 * sections）从 [CollectionScreen] 整块抽出降寄存器——177 → 目标 ~155。
 * 状态写入全部经由 [CollectionLocalState]（与 r610 同一口径），本函数不持任何新状态。
 */
@Composable
private fun CollectionFilterDock(
    local: CollectionLocalState,
    shownCount: Int,
    totalCount: Int,
    /** 年份选项的数据源（未筛选条目）；remember 缓存避免组合期 O(N)（r355/r356 教训）。 */
    // r814：条目数可变且可能上千，调用点 remember 转成不可变后再传。
    yearsSource: ImmutableList<CollectionEntry>,
    groupingPeriods: ImmutableList<com.tabula.v3.ui.screens.GalleryGrouping.Period>,
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    modifier: Modifier = Modifier
) {
    val dockYears = remember(yearsSource) {
        CollectionFilters.availableYears(yearsSource.mapNotNull { it.timeMillis })
    }
    FilterDock(
        backdropLayer = backdropLayer,
        backdropCoordinates = local.contentCoords,
        activeCount = listOf(
            local.filter.kind != MediaFilter.ALL,
            local.filter.size != SizeBucket.ALL,
            local.filter.time != TimeBucket.ALL,
            local.filter.year != null,
            local.sort != CollectionSort.TIME_NEWEST,
            local.groupPeriod != com.tabula.v3.ui.screens.GalleryGrouping.Period.NONE
        ).count { it },
        sections = listOfNotNull(
            FilterSectionSpec(
                // task: classification-collectionpages-i18n —— 「类型」选项也改走 labelResOf 取资源。
                label = stringResource(R.string.cs_filter_label_kind),
                optionLabels = MediaFilter.entries.map { stringResource(com.tabula.v3.data.model.MediaClassification.labelResOf(it)) },
                selectedLabel = stringResource(com.tabula.v3.data.model.MediaClassification.labelResOf(local.filter.kind))
            ) { i -> local.filter = local.filter.copy(kind = MediaFilter.entries[i]) },
            FilterSectionSpec(
                label = stringResource(R.string.cs_filter_label_size),
                optionLabels = SizeBucket.entries.map { stringResource(it.labelRes) },
                selectedLabel = stringResource(local.filter.size.labelRes)
            ) { i -> local.filter = local.filter.copy(size = SizeBucket.entries[i]) },
            FilterSectionSpec(
                label = stringResource(R.string.cs_filter_label_time),
                optionLabels = TimeBucket.entries.map { stringResource(it.labelRes) },
                selectedLabel = stringResource(local.filter.time.labelRes)
            ) { i -> local.filter = local.filter.copy(time = TimeBucket.entries[i]) },
            yearFilterSection(dockYears, local.filter.year) { y -> local.filter = local.filter.copy(year = y) },
            FilterSectionSpec(
                label = stringResource(R.string.cs_filter_label_sort),
                optionLabels = CollectionSort.entries.map { stringResource(it.labelRes) },
                selectedLabel = stringResource(local.sort.labelRes)
            ) { i -> local.sort = CollectionSort.entries[i] },
            FilterSectionSpec(
                // 「分组」的选项文案来自 GalleryGrouping.Period.label（别的文件），同上只迁段标题。
                label = stringResource(R.string.cs_filter_label_group),
                optionLabels = groupingPeriods.map { stringResource(it.labelRes) },
                selectedLabel = stringResource(local.groupPeriod.labelRes)
            ) { i -> local.groupPeriod = groupingPeriods[i] }
        ).toImmutableList(),
        resultLine = stringResource(R.string.cs_result_line, shownCount, totalCount),
        onReset = { local.filter = CollectionFilter() },
        modifier = modifier
    )

}

/**
 * r506（图库优化①）：浏览页说明+notice 收纳。默认只露一行说明（尾部「详情 ▾」），
 * 点开才给完整说明与 notice（重新扫描/清理失效条目/恢复忽略等低频操作都住在里面）。
 * 独立顶层 composable——内联在 CollectionScreen 里时把该函数寄存器顶爆红线（213→274）。
 */
@Composable
private fun CollapsibleCollectionHeader(
    subtitle: String,
    notice: (@Composable () -> Unit)?,
    // r522：textColor 从未使用（收起态 Text 与展开态 JustifiedNoteText 都走
    // secondaryTextColor，「详情 ▾」链接用 AccentBlue），删除。
    secondaryTextColor: Color,
    /** r507：常驻操作条（如隔离区「N 项待删除 · 撤销/提交」）——高优先级动作入口，
     *  不许随「详情 ▾」折叠（r506 收纳曾把它藏进折叠区，真机验收抓到）。 */
    pinnedNotice: (@Composable () -> Unit)? = null,
    /** r671：展开态由顶栏的「ⓘ 详情」图标控制。 */
    expanded: Boolean = false
) {
    // r672（用户：「详情内容并没有收起来，还有一行，要全部收起来，点击时才显示」）：
    // 收起态整块说明（含单行预览）不占任何空间，点顶栏 ⓘ 才展开。
    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(Modifier.weight(1f)) {
                // 展开态用 JustifiedNoteText（r308 精调的逐行拉伸排版）。
                JustifiedNoteText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.fillMaxWidth()
                    // r306/r307：20dp 这条线同时是「左侧可见笔画 / 右侧可见笔画 / 小字左右缘」。
                )
            }
        }
        if (notice != null) {
            androidx.compose.foundation.layout.Column {
                notice.invoke()
            }
        }
    }
    // r507：常驻操作条无条件渲染（不随「详情 ▾」折叠）——高优先级动作入口。
    if (pinnedNotice != null) {
        pinnedNotice.invoke()
    }

}

/**
 * r506（图库优化③）：筛选生效时把条件亮在明处——往下翻几百张不至于忘了自己在筛什么；
 * 每枚可单删，「清除全部」在 Dock 的 onReset。排序/分组不进 chips（在 Dock 里始终可见）。
 * 独立顶层 composable，理由同 [CollapsibleCollectionHeader]。
 */
@Composable
private fun FilterChipsRow(
    filter: CollectionFilter,
    onFilterChange: (CollectionFilter) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    cardColor: Color
) {
    fun CollectionFilter.cleared(): CollectionFilter = CollectionFilter()
    // task: collection-shell-i18n —— chips 要在 buildList 的惰性 lambda 里取词，用 Context 直取。
    // task: classification-collectionpages-i18n —— 「类型」那枚也走 labelResOf 取资源。
    val chipsContext = LocalContext.current
    val chips: List<Pair<String, () -> Unit>> = buildList {
        if (filter.kind != MediaFilter.ALL) {
            add(chipsContext.getString(com.tabula.v3.data.model.MediaClassification.labelResOf(filter.kind)) to { onFilterChange(filter.copy(kind = MediaFilter.ALL)) })
        }
        if (filter.size != SizeBucket.ALL) {
            add(chipsContext.getString(filter.size.labelRes) to { onFilterChange(filter.copy(size = SizeBucket.ALL)) })
        }
        if (filter.time != TimeBucket.ALL) {
            add(chipsContext.getString(filter.time.labelRes) to { onFilterChange(filter.copy(time = TimeBucket.ALL)) })
        }
        if (filter.duration != DurationBucket.ALL) {
            add(chipsContext.getString(filter.duration.labelRes) to { onFilterChange(filter.copy(duration = DurationBucket.ALL)) })
        }
        filter.year?.let { y ->
            add(chipsContext.getString(R.string.cs_chip_year, y) to { onFilterChange(filter.copy(year = null)) })
        }
        filter.month?.let { m ->
            add(chipsContext.getString(R.string.cs_chip_only_month, m.monthValue) to { onFilterChange(filter.copy(month = null)) })
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.cs_chips_active),
            color = LqColor.AccentBlue,
            fontSize = LqFont.Caption,
            fontWeight = FontWeight.Medium
        )
        chips.forEach { (label, clear) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(LqRadius.Chip))
                    .background(cardColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { clear() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(label, color = textColor, fontSize = LqFont.Caption)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = chipsContext.getString(R.string.cs_remove_filter, label),
                    tint = secondaryTextColor,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

/**
 * 底部批量动作栏现在统一用 `BatchActionBar`（渐变底 + 图标纵排），
 * 外壳只有一份，别再在这里长第二份。
 */


// r573c：顶栏（选择/普通双态）+ 搜索输入行——从 CollectionScreen 抽顶层（寄存器降压）。
// 状态写入全部改为回调；标签文案由调用点算好传入（块内不持状态）。
@Composable
private fun CollectionTopBarArea(
    selectionMode: Boolean,
    selectedCount: Int,
    selectAllLabel: String,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBack: () -> Unit,
    title: String,
    countLine: String,
    hasEntries: Boolean,
    topInfo: String?,
    mode: MediaViewMode,
    onViewModeChange: (MediaViewMode) -> Unit,
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    scrollToTop: () -> Unit,
    /** r671：说明行有内容时才给顶栏「ⓘ 详情」入口。 */
    detailAvailable: Boolean,
    detailExpanded: Boolean,
    onToggleDetail: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
if (selectionMode) {
    // r750：四处选择态顶栏合为同一组件（观感沿用 r307/r374 拍板口径）。
    com.tabula.v3.ui.components.LqSelectionTopBar(
        selectedCount = selectedCount,
        onCancel = onExitSelection,
        textColor = textColor,
        selectAllLabel = selectAllLabel,
        onToggleSelectAll = onToggleSelectAll
    )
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
            ) { scrollToTop() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                stringResource(R.string.cs_back),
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
            if (hasEntries) {
                // r294：滚动时原位变蓝字显示「文件日期 YYYY年M月D日」，停止 1s 淡回计数；
                // 与手机图集页同一形态，只是不带地点（远端条目没有 EXIF GPS）。
                Text(
                    countLine,
                    color = if (topInfo != null) LqColor.AccentBlue else secondaryTextColor,
                    fontSize = LqFont.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // r671（用户：「这几处只留详情图标，不要详情/收起详情的文字」「大小、风格要和顶栏其他图标一致」）：
        // 与右侧搜索图标同规格（22dp、textColor、IconButton），位于搜索图标左边。
        if (detailAvailable) {
            IconButton(onClick = onToggleDetail) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = if (detailExpanded) {
                        stringResource(R.string.cs_detail_collapse)
                    } else {
                        stringResource(R.string.cs_detail_expand)
                    },
                    tint = textColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        // r525（⑨全局搜索）：按文件名模糊搜当前清单。搜索中显示输入框行。
        IconButton(onClick = {
            onSearchActiveChange(!searchActive)
            if (!searchActive) onSearchTextChange("")
        }) {
            Icon(
                if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = if (searchActive) {
                    stringResource(R.string.cs_search_close)
                } else {
                    stringResource(R.string.cs_search_open)
                },
                tint = textColor,
                modifier = Modifier.size(22.dp)
            )
        }
        ViewModeToggle(mode, textColor) { onViewModeChange(it) }
    }
}

// r525（⑨）：搜索输入框——只在 searchActive 时渲染；输入即筛（shown 链上
// name contains ignoreCase，与筛选 Dock 正交叠加）。
if (searchActive) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInsets.CONTENT_HORIZONTAL, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.OutlinedTextField(
            value = searchText,
            onValueChange = { onSearchTextChange(it) },
            placeholder = { Text(stringResource(R.string.cs_search_placeholder), color = secondaryTextColor, fontSize = LqFont.Caption) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = textColor, fontSize = LqFont.Body),
            modifier = Modifier.weight(1f)
        )
    }
}
    }
}
