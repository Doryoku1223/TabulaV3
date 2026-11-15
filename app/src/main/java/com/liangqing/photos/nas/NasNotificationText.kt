package com.liangqing.photos.nas

/**
 * r200 ⑤ 后台扫描通知的文案与阈值（纯函数）。
 *
 * 通知**只由后台 Worker 发**：用户在 App 前台时正看着同步页，再弹一条是打扰；
 * 后台扫完用户不在场，才需要一条带结论的消息。
 */
object NasNotificationText {

    const val CHANNEL_ID = "liangqing_nas_scan"

    /** 阈值本体在调度策略里，这里给通知模块一个同源别名，避免两处各写一个数。 */
    const val LARGE_DIFF_THRESHOLD = NasSchedulePolicy.LARGE_DIFF_THRESHOLD

    fun diffCount(nasOnly: Int, phoneOnly: Int, sizeMismatch: Int): Int =
        nasOnly + phoneOnly + sizeMismatch

    fun shouldNotifyLargeDiff(diff: Int): Boolean =
        diff >= NasSchedulePolicy.LARGE_DIFF_THRESHOLD

    // r532：恒定返回值改 const（detekt FunctionOnlyReturningConstant）
    const val SCAN_TITLE = "NAS 后台扫描完成"

    fun scanBody(
        nasTotal: Int,
        phoneTotal: Int,
        aligned: Int,
        nasOnly: Int,
        phoneOnly: Int,
        sizeMismatch: Int,
        outcomeLabel: String
    ): String =
        "$outcomeLabel · NAS $nasTotal 项 / 手机 $phoneTotal 项 / 对齐 $aligned 项\n" +
            "NAS 独有 $nasOnly · 手机独有 $phoneOnly · 大小不同 $sizeMismatch"

    fun largeDiffTitle(diff: Int): String = "发现 $diff 项差异待核对"

    fun largeDiffBody(diff: Int): String =
        "这一轮共 $diff 项差异。打开两清 → NAS 同步页看清单；没有你的确认不会动任何文件。"
}
