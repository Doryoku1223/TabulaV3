package com.liangqing.photos.nas

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * r200 ⑤ 后台扫描通知的文案与阈值（纯函数）。
 *
 * 通知**只由后台 Worker 发**：用户在 App 前台时正看着同步页，再弹一条是打扰；
 * 后台扫完用户不在场，才需要一条带结论的消息。
 *
 * task: i18n-tail-3：文案进资源。本对象保持「不碰 Android」以便 JVM 单测，
 * 只返回 [Text]（资源键 + 参数），真正的字符串由 [NasNotifier] 用 Context 解析。
 */
object NasNotificationText {

    const val CHANNEL_ID = "liangqing_nas_scan"

    /** 阈值本体在调度策略里，这里给通知模块一个同源别名，避免两处各写一个数。 */
    const val LARGE_DIFF_THRESHOLD = NasSchedulePolicy.LARGE_DIFF_THRESHOLD

    /** 一段待显示的通知文案：资源键 + 格式化参数。 */
    data class Text(@StringRes val resId: Int, val args: List<Any> = emptyList())

    fun diffCount(nasOnly: Int, phoneOnly: Int, sizeMismatch: Int): Int =
        nasOnly + phoneOnly + sizeMismatch

    fun shouldNotifyLargeDiff(diff: Int): Boolean =
        diff >= NasSchedulePolicy.LARGE_DIFF_THRESHOLD

    /** 扫描完成通知的标题（原先是中文字面量常量）。 */
    val scanTitleRes: Int = R.string.nas_notif_scan_title

    fun scanBody(
        nasTotal: Int,
        phoneTotal: Int,
        aligned: Int,
        nasOnly: Int,
        phoneOnly: Int,
        sizeMismatch: Int,
        outcomeLabel: String
    ): Text = Text(
        R.string.nas_notif_scan_body,
        listOf(outcomeLabel, nasTotal, phoneTotal, aligned, nasOnly, phoneOnly, sizeMismatch)
    )

    fun largeDiffTitle(diff: Int): Text =
        Text(R.string.nas_notif_big_diff_title, listOf(diff))

    fun largeDiffBody(diff: Int): Text =
        Text(R.string.nas_notif_big_diff_body, listOf(diff))
}
