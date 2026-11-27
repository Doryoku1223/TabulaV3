package com.tabula.v3.permission

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * 通知权限常驻入口的判定（r343，销 r243 遗留）。
 *
 * 原来只有重复清单顶部细条上一枚「开启通知」，算完就消失；真机一旦拒绝过就再也找不到入口，
 * 而永久拒绝后 `launch()` 系统一声不响，用户视角是「点了没反应」。
 * 判定与 UI 分开，才能用 JVM 单测钉住「绝不静默无反应」这条。
 */
object NotificationPermissionPolicy {

    enum class Action { REQUEST_DIALOG, SYSTEM_SETTINGS }

    /** Android 13 以下通知默认开着，没有运行时权限这回事。 */
    fun entryVisible(sdkInt: Int): Boolean = sdkInt >= 33

    /**
     * task: i18n-batch —— 纯策略对象拿不到 Context，所以只回资源键（设置行有 `env.context`，
     * 就地 `getString` 解析）。中文「已开启 / 未开启」对应英文「On / Off」。
     */
    @StringRes
    fun statusTextRes(granted: Boolean): Int =
        if (granted) R.string.notif_perm_granted else R.string.notif_perm_denied

    /**
     * 已授权时弹框不会出现，要关只能去系统设置；
     * 永久拒绝（问过一次且系统不再允许弹）同样只能去系统设置。
     * 其余情况走系统授权弹框。
     */
    fun actionFor(
        granted: Boolean,
        askedBefore: Boolean,
        shouldShowRationale: Boolean
    ): Action =
        if (granted || (askedBefore && !shouldShowRationale)) {
            Action.SYSTEM_SETTINGS
        } else {
            Action.REQUEST_DIALOG
        }
}
