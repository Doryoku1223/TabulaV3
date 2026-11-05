package com.liangqing.photos.nas

/**
 * r200 ④ 后台周期扫描的策略（纯函数，便于单测）。
 *
 * WorkManager 的 Constraints 只能管「充电 / 网络类型」，管不了「只在夜里跑」，
 * 所以允许时段要在 Worker 启动时自己判一次：不在窗口内就直接返回成功、不发通知。
 * 这里不引用任何 Android / WorkManager 类，JVM 单测直接可跑。
 */
data class NasSchedule(
    val enabled: Boolean = false,
    /** 周期小时数，只允许 [NasSchedulePolicy.PERIOD_HOURS] 里的值。 */
    val intervalHours: Int = 12,
    val requireCharging: Boolean = true,
    /** true = 仅非计费网络（WiFi）；false = 任意可用网络。 */
    val requireUnmetered: Boolean = true,
    /** 允许窗口起点（0-23）。startHour == endHour 表示全天。 */
    val startHour: Int = 0,
    val endHour: Int = 0,
    /** ⑤ 扫描完成通知开关。关掉后 Worker 照常扫、只是不弹通知。 */
    val notifyEnabled: Boolean = true
)

object NasSchedulePolicy {

    /** 「大批差异」阈值：三类差异合计达到这个数，再补发一条提醒。 */
    const val LARGE_DIFF_THRESHOLD = 50

    /** 周期选项。WorkManager 周期任务最小 15 分钟，这里最小给 6 小时，避免后台反复全库扫描。 */
    val PERIOD_HOURS: List<Int> = listOf(6, 12, 24)

    fun isValidPeriodHours(hours: Int): Boolean = hours in PERIOD_HOURS

    /** 含头不含尾；跨午夜时是两段并集；首尾相同 = 全天。 */
    fun isWithinWindow(hour: Int, startHour: Int, endHour: Int): Boolean {
        if (startHour == endHour) return true
        return if (startHour < endHour) {
            hour in startHour until endHour
        } else {
            hour >= startHour || hour < endHour
        }
    }

    fun shouldRunAt(schedule: NasSchedule, hour: Int): Boolean =
        schedule.enabled && isWithinWindow(hour, schedule.startHour, schedule.endHour)

    private fun hh(hour: Int): String = hour.toString().padStart(2, '0') + ":00"

    fun windowLabel(startHour: Int, endHour: Int): String =
        if (startHour == endHour) "全天" else "${hh(startHour)}–${hh(endHour)}"

    fun periodLabel(hours: Int): String = "每 $hours 小时"
}
