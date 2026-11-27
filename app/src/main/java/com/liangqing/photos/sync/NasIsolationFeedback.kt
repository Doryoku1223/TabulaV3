package com.liangqing.photos.sync

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * 「隔离」为什么没执行 / 执行得怎么样 —— 一律翻译成**给用户看的一句话**。
 *
 * 背景（r486）：`NasSyncViewModel.cleanBacklog` 有五条 `return` 分支，全部静默。
 * 用户勾了照片、点了「隔离」、或者在查看器里上滑，界面既不报错也不提示，
 * 表现就是「点了没反应 / 手势没用」——用户 2026-11-13 报障的正是这个观感。
 * 判断逻辑抽成纯函数，文案与判据一起被单测钉住，别让界面再各写一份。
 *
 * task: nas-sync-i18n —— 无参常量改走 `@StringRes`，调用点用 `getString`。
 * task: feedback-blocked-i18n —— [blockedByScan] / [result] 的带参文案也收进资源：
 * 本对象是纯函数、拿不到 Context，所以返回 [FeedbackText]（资源键 + 参数），
 * 由调用点解析（同 `NasScanReport.ReportText` / `MediaInfo.InfoText` 的既有做法）。
 *
 * ⚠️ 这两句**不进** `NasReceiptPolicy.fromLegacyText`：判型只认显式 `NasReceiptKind`，
 * 回执文本仅用于显示（`lastActionOutcome.message` → UndoSnackbar），所以可以安全迁英文。
 */
object NasIsolationFeedback {

    /** 一段待显示的文案：资源键 + 格式化参数。 */
    data class FeedbackText(@StringRes val resId: Int, val args: List<Any> = emptyList()) {
        /**
         * 落地成字符串。本对象是纯函数、拿不到 Context，所以由调用点把 `Resources` 递进来。
         *
         * `@Suppress("SpreadOperator")`：`Resources.getString(int, vararg Object)` 是 Android
         * 标准 API，参数个数运行时才知道（0–3 个），spread 是唯一写法（同 `NasHistoryScreen`）。
         */
        @Suppress("SpreadOperator")
        fun format(resources: android.content.res.Resources): String =
            resources.getString(resId, *args.toTypedArray())
    }

    private fun text(@StringRes resId: Int, vararg args: Any): FeedbackText =
        FeedbackText(resId, args.toList())

    /** 正在扫描 / 正在搬上一批。 */
    @StringRes val SCANNING: Int = R.string.nasx_isolation_scanning

    /** 只有缓存清单、没有本轮扫描结论 —— 搬运需要本轮根路径与计划，不能拿缓存硬搬。 */
    @StringRes val NO_PROPOSAL: Int = R.string.nasx_isolation_no_proposal

    /**
     * r491（P1-2 用户拍板 A）：缓存态点了隔离时**意图已记录**，等重新对齐完成后自动续做。
     * 与 [NO_PROPOSAL] 的区别：这一句告诉用户「不用再点一次」。
     *
     * r594：补扫现在**由这次点击直接发起**（不再让用户自己去找「重新扫描」），
     * 所以文案改成「已经开始了」，而不是「你去扫一下吧」。
     */
    @StringRes val NO_PROPOSAL_QUEUED: Int = R.string.nasx_isolation_no_proposal_queued

    /** 共享名 / 备份路径没配全。 */
    @StringRes val NO_ROOT: Int = R.string.nasx_isolation_no_root

    /** 清单里已经没有可隔离的项。 */
    @StringRes val EMPTY_BACKLOG: Int = R.string.nasx_isolation_empty_backlog

    /** 勾中的身份不在本轮清单里（多半是刚被别的入口处理过）。 */
    @StringRes val NOT_IN_BACKLOG: Int = R.string.nasx_isolation_not_in_backlog

    /** 兜底：withClient 吞掉异常后只留下状态，没有更具体的话可说。 */
    @StringRes val FAILED_GENERIC: Int = R.string.nasx_isolation_failed_generic

    /**
     * 熔断状态下用户**看得见的原因**。
     *
     * NAS 独有页在熔断时仍然给清单（除扫描残缺），但隔离一律被 `canCleanUp` 拦下 ——
     * 以前页面上一个字都不提，用户只会以为按钮坏了。null = 没熔断。
     */
    fun blockedByScan(
        block: BacklogBlock?,
        /** r784：带上清单原始数据，匹配率过低时才能说清「为什么」并给出能做的事。 */
        report: com.liangqing.photos.sync.BacklogReport? = null
    ): FeedbackText? = when (block) {
        BacklogBlock.SCAN_INCOMPLETE ->
            text(R.string.nasx_isolation_blocked_scan_incomplete)
        BacklogBlock.PHONE_SIDE_EMPTY ->
            text(R.string.nasx_isolation_blocked_phone_empty)
        // r784（真机实测：备用机 1080/3.375=320dp 那台，手机 11 张一张都没备份到 NAS，
        // 匹配率 0%）——原文案说「重新扫描一次后可用」是**错的**：这种情况扫一百次也不会好。
        // 现在按实情分两句：有数据就说数字 + 指出下一步；没数据退回旧说法。
        BacklogBlock.MATCH_RATE_TOO_LOW -> {
            val percent = report?.let { (it.phoneMatchRate * 100).toInt() }
            if (report != null && report.phoneTotal > 0 && percent != null) {
                text(
                    R.string.nasx_isolation_blocked_match_low_data,
                    report.phoneTotal,
                    report.alignedCount,
                    percent
                )
            } else {
                // r799：原文案「重新扫描一次后可用」在匹配率过低时是错的（扫一百次也不会好），
                // 且不能让用户以为本 App 能上传 —— `NasClient` 没有 PUT 能力，只能手动备份。
                text(R.string.nasx_isolation_blocked_match_low)
            }
        }
        null -> null
    }

    /** 一次隔离的结论：成功摘除、部分失败、整批失败，三种说法不能混。 */
    fun result(quarantined: Int, movedPaths: Int, failures: Int): FeedbackText = when {
        failures > 0 && quarantined == 0 ->
            text(R.string.nasx_isolation_result_all_failed, failures)
        failures > 0 ->
            text(R.string.nasx_isolation_result_partial, quarantined, failures)
        else ->
            text(R.string.nasx_isolation_result_ok, quarantined, movedPaths)
    }
}
