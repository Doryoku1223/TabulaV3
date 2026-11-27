package com.tabula.v3.ui.screens

import androidx.annotation.StringRes
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile

/** 相册宫格里的一格：照片本身，或一个时间分组标题（r179 任务F）。 */
sealed interface GalleryCell {
    data class Tile(val image: ImageFile) : GalleryCell
    data class Header(val label: String, val count: Int) : GalleryCell

    /**
     * LazyGrid 的稳定 key（r349）。原来这条规则散在宫格的两个 `item(key = …)` 调用点，
     * 改成按下标惰性声明后收在这儿：瓦片用 uri 基 key（照片/视频两张表 _ID 会撞号），
     * 组头用标签，前缀 `t-` / `h-` 防止两类 key 撞名。语义与改动前逐字一致。
     */
    fun lazyKey(): String = when (this) {
        is Tile -> "t-${image.key}"
        is Header -> "h-$label"
    }
}

/**
 * 相册宫格「按天 / 按月 / 按年」分组的排布规则（对标系统相册，纯函数，RecycleGrouping 同款思路）。
 *
 * · 分组键取 [ImageFile.dateTaken]（真实拍摄时间），为空退回 [ImageFile.dateModified] ——
 *   与卡片上显示的时间同一来源，不会出现"卡片写着 11 月、标题却是 10 月"。
 * · 输入序列已按当前排序排好（调用方 sortImages 的产物），这里**不重排**，只按相遇顺序切组 ——
 *   组顺序永远与照片顺序一致，翻页/查看器的批次也不受影响。
 * · [Period.NONE] 原样返回 Tile 序列（不加标题）。
 */
object GalleryGrouping {

    /**
     * task: grouping-onboarding-widget-i18n —— 分组档位。
     *
     * [labelRes] 是界面文案的唯一来源（中英资源见 `strings_misc.xml`）。
     * [label] 是加法式迁移的过渡字段：它的消费点（`AlbumViewScreen.kt`、`CollectionScreen.kt`）
     * 都不在本次白名单内，直接删会打断编译，故暂留原字面量；待这两个文件放开后
     * 把调用点切到 `stringResource(period.labelRes)` 并删掉 [label]。
     */
    enum class Period(val label: String, @StringRes val labelRes: Int) {
        NONE("无", R.string.grouping_none),
        DAY("按天", R.string.grouping_day),
        MONTH("按月", R.string.grouping_month),
        YEAR("按年", R.string.grouping_year),
        // r536（用户勾选）：四清单按文件夹分组——NAS 备份的 relativePath 前两段
        // （folderTail）是文件管理的自然单元，比按月份更贴近「找某文件夹的照片」。
        FOLDER("按文件夹", R.string.grouping_folder),
        // r590（用户拍板）：手机图集按地点分组——标签由地点索引外部提供（城市+区县），
        // 只挂在「元数据里显示地点」开关后面；NAS 四清单无 EXIF GPS，不接这一档。
        PLACE("按地点", R.string.grouping_place)
    }

    fun cells(
        images: List<ImageFile>,
        period: Period,
        /** r590：PLACE 档的标签来源（image.key → 地名）。缺省一律「未知地点」。 */
        placeLabelOf: (ImageFile) -> String = { UNKNOWN_PLACE }
    ): List<GalleryCell> {
        if (period == Period.NONE) return images.map { GalleryCell.Tile(it) }
        // r536：FOLDER 模式下先按文件夹排序——切组按「连续同标签」，输入按时间序时
        // 同一文件夹的照片不相邻会碎成多组；组内仍保持时间序。
        // r590：PLACE 同款——先按地点标签稳定排序，组内保持输入（时间）序。
        val ordered = when (period) {
            Period.FOLDER -> images.sortedBy { com.liangqing.photos.ui.folderTail(it.relativePath) }
            Period.PLACE -> images.sortedBy { placeLabelOf(it).ifBlank { UNKNOWN_PLACE } }
            else -> images
        }
        val out = mutableListOf<GalleryCell>()
        var currentLabel: String? = null
        val buffer = mutableListOf<GalleryCell.Tile>()
        fun flush() {
            if (currentLabel != null && buffer.isNotEmpty()) {
                // 标题在组前：先 Header 再该组的 Tile
                out.add(GalleryCell.Header(currentLabel!!, buffer.size))
                out.addAll(buffer)
                buffer.clear()
            }
        }
        for (image in ordered) {
            val label = when (period) {
                // r536：FOLDER 标签不走 labelOf（它按时间算），直接取文件夹尾段
                Period.FOLDER -> com.liangqing.photos.ui.folderTail(image.relativePath).ifBlank { "（无路径）" }
                // r590：PLACE 标签来自外部索引，空标签归「未知地点」
                Period.PLACE -> placeLabelOf(image).ifBlank { UNKNOWN_PLACE }
                else -> labelOf(image, period)
            }
            if (label != currentLabel) {
                flush()
                currentLabel = label
            }
            buffer.add(GalleryCell.Tile(image))
        }
        flush()
        return out
    }

    /** 分组标题：天 = 2026-11-04，月 = 2026年11月，年 = 2026年。 */
    fun labelOf(image: ImageFile, period: Period): String {
        val millis = normalizeMillis(image.dateTaken ?: image.dateModified)
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        // r253（用户拍板 A2①）：1970 边缘——坏元数据（dateModified≈0）归一后仍在 1971 前，
        // 统一归「未知时间」（与四清单 groupByTime 的未知时间组同一语义）。
        // 输入按时间排序时坏数据相邻，cells 按连续同标签切组，自动并成一个「未知时间」组。
        if (y < 1971) return "未知时间"
        return when (period) {
            Period.DAY -> "%04d-%02d-%02d".format(y, m, d)
            Period.MONTH -> "%d年%d月".format(y, m)
            Period.YEAR -> "%d年".format(y)
            // r536：FOLDER 标签在 cells 处直接走 folderTail，这里兜底空串
            // r590：PLACE 标签在 cells 处走外部索引，同样不走时间标签
            Period.FOLDER, Period.PLACE, Period.NONE -> ""
        }
    }

    // 单位纠偏阈值（毫秒）：1971-01-01 与 2101-01-01
    private const val SECONDS_FLOOR = 31_536_000_000L
    private const val MICROS_CEILING = 4_134_912_000_000L

    /**
     * r186：时间戳单位纠偏。真机实测（Screenshots 相册）部分文件的时间存成了
     * **微秒**（2026 年的微秒 ≈1.79e15，直接当毫秒解析就是「58814-03-18」这种年份），
     * 也有来源存**秒**。按合理区间归一：小于 1971 → 按秒 ×1000；大于 2101 → 按微秒 ÷1000。
     * 年份问题反复出现（r121 EXIF 天文数字 / r188 1970 边缘 / 本条单位错），统一收口在这里。
     */
    fun normalizeMillis(millis: Long): Long = when {
        millis in 1 until SECONDS_FLOOR -> millis * 1000          // 秒 → 毫秒
        millis > MICROS_CEILING -> millis / 1000                  // 微秒 → 毫秒
        else -> millis
    }

    data class Group<T>(val label: String, val count: Int, val items: List<T>)

    const val UNKNOWN_TIME = "未知时间"

    /** r590：没有 GPS（或索引还没给出标签）的照片归这一组，与「未知时间」同一语义。 */
    const val UNKNOWN_PLACE = "未知地点"

    /**
     * 任意条目序列的时间分组（r189，NAS 四清单用）——与 [cells] 同一套切组规则：
     * 按输入顺序切组（不重排）、标题在组前、时间戳先经 [normalizeMillis] 单位纠偏。
     * millisOf 返回 null 归入 [UNKNOWN_TIME] 组（不猜日期）。
     */
    fun <T> groupByTime(
        items: List<T>,
        period: Period,
        millisOf: (T) -> Long?,
        /** r537（按文件夹分组）：自定义标签（FOLDER 模式按 folderTail 分组）——
         *  非空时完全接管标签（millisOf 不参与），调用方需自行保证输入按标签有序。 */
        labelOverride: ((T) -> String)? = null
    ): List<Group<T>> {
        val out = mutableListOf<Group<T>>()
        var currentLabel: String? = null
        val buffer = mutableListOf<T>()
        fun flush() {
            if (currentLabel != null && buffer.isNotEmpty()) {
                out.add(Group(currentLabel!!, buffer.size, buffer.toList()))
                buffer.clear()
            }
        }
        for (item in items) {
            val label = labelOverride?.invoke(item)
                ?: millisOf(item)?.let { raw ->
                    if (raw == null) UNKNOWN_TIME else labelOfMillis(normalizeMillis(raw), period)
                } ?: UNKNOWN_TIME
            if (label != currentLabel) {
                flush()
                currentLabel = label
            }
            buffer.add(item)
        }
        flush()
        return out
    }

    /** 毫秒 → 分组标题（单位纠偏后）。 */
    fun labelOfMillis(millis: Long, period: Period): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return when (period) {
            Period.DAY -> "%04d-%02d-%02d".format(y, m, d)
            Period.MONTH -> "%d年%d月".format(y, m)
            Period.YEAR -> "%d年".format(y)
            // r536：FOLDER 模式不走时间标签（时间轴在该模式下隐藏）
            // r590：PLACE 同理（月份轴在地点档隐藏）
            Period.FOLDER, Period.PLACE, Period.NONE -> ""
        }
    }
}
