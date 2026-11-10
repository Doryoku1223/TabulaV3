package com.tabula.v3.notify

import kotlin.math.floor

/**
 * r362：§0.4 #10 克制版周提醒的纯决策函数（口径用户 2026-11-10 21:4x 拍板）：
 * **有疑似重复才提醒 + 默认关 + 设置可关 + 一周最多一条**。
 *
 * 抽成纯函数是因为这条通知打扰的是用户本人，错发一次就是"又来烦我"；
 * 四个闸门（开关 / 有重复 / 有权限 / 间隔一周）必须能在没有 Android 的单测里逐个钉住。
 */
object WeeklyReminder {

    /** 一周 = 7 天（滚动周，不做自然周对齐——"最多一条"的间隔语义比"每逢周一"更克制）。 */
    const val WEEK_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L

    /**
     * 滚动周序号：自 epoch 起每 [weekMillis] 一格。
     * Worker 只比较序号是否推进过一格，不存时间戳本身（免受时钟回拨影响）。
     */
    fun weekIndexOf(nowMillis: Long, weekMillis: Long = WEEK_MILLIS): Long =
        if (nowMillis <= 0L) 0L else floor(nowMillis.toDouble() / weekMillis).toLong()

    /**
     * 是否应该发本周提醒。
     *
     * @param enabled 设置开关（**默认关**，用户显式打开才有打扰资格）
     * @param hasDuplicates 检测到疑似重复组（**有重复才提醒**，绝不每周固定推）
     * @param permissionGranted POST_NOTIFICATIONS 已授权（未授权时不打扰，也不记录"已提醒"）
     * @param lastNotifiedWeekIndex 上次发出提醒时的周序号（0 = 从未提醒过）
     * @param currentWeekIndex 当前周序号
     */
    fun shouldNotify(
        enabled: Boolean,
        hasDuplicates: Boolean,
        permissionGranted: Boolean,
        lastNotifiedWeekIndex: Long,
        currentWeekIndex: Long
    ): Boolean =
        enabled &&
            hasDuplicates &&
            permissionGranted &&
            currentWeekIndex > lastNotifiedWeekIndex
}
