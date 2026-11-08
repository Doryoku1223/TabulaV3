package com.liangqing.photos.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * r294：浏览页顶部信息 / 月度时间轴的纯计算。
 *
 * ⚠️ 语义（用户 2026-11-08 拍板）：四份清单的 `CollectionEntry.timeMillis` 含义并不一致
 * （NAS 独有 / 隔离区是 `lastModifiedMillis` 文件修改时间，手机独有的是 `takenAtMillis` 拍摄时间），
 * 而 NAS 远端条目没有本地 EXIF GPS ⇒ **拿不到地点**。所以这里统一标成「文件日期」，
 * 既不冒充拍摄日期，也不假装能显示地点；手机图集页仍保留自己的「拍摄日期 + 地点」。
 *
 * 刻意不依赖 Compose / Android，纯 JVM 可测。
 */
object CollectionViewInfo {

    private val DAY_FORMAT = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

    /** 微秒时间戳纠偏（r186 年份「58814」同源问题）：> 1e14 视为微秒。 */
    fun normalizeMillis(millis: Long): Long = if (millis > 100_000_000_000_000L) millis / 1000L else millis

    /** 顶部滚动信息；时间未知返回 null，由调用方退回显示「N 项」。 */
    fun topInfoText(timeMillis: Long?, zone: ZoneId = ZoneId.systemDefault()): String? {
        if (timeMillis == null) return null
        val day = Instant.ofEpochMilli(normalizeMillis(timeMillis)).atZone(zone).toLocalDate()
        return "文件日期 " + DAY_FORMAT.format(day)
    }

    /** 按月压缩后的月份 key（year*12+month-1），保持条目出现顺序；时间未知 / 分组标题跳过。 */
    fun monthKeys(times: List<Long?>, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        val out = LinkedHashSet<Int>()
        times.forEach { t ->
            if (t != null) {
                val d = Instant.ofEpochMilli(normalizeMillis(t)).atZone(zone).toLocalDate()
                out.add(d.year * 12 + (d.monthValue - 1))
            }
        }
        return out.toList()
    }

    fun monthLabel(key: Int): String {
        val year = key / 12
        val month = key % 12 + 1
        return "${year}年${month}月"
    }

    /** 时间轴比例 → 目标条目下标；条目为空返回 null，调用方不做滚动。 */
    fun scrubTarget(fraction: Float, total: Int): Int? {
        if (total <= 0) return null
        return (fraction.coerceIn(0f, 1f) * (total - 1)).roundToInt().coerceIn(0, total - 1)
    }
}
