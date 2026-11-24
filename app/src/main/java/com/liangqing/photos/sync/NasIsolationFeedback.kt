package com.liangqing.photos.sync

/**
 * 「隔离」为什么没执行 / 执行得怎么样 —— 一律翻译成**给用户看的一句话**。
 *
 * 背景（r486）：`NasSyncViewModel.cleanBacklog` 有五条 `return` 分支，全部静默。
 * 用户勾了照片、点了「隔离」、或者在查看器里上滑，界面既不报错也不提示，
 * 表现就是「点了没反应 / 手势没用」——用户 2026-11-13 报障的正是这个观感。
 * 判断逻辑抽成纯函数，文案与判据一起被单测钉住，别让界面再各写一份。
 */
object NasIsolationFeedback {

    /** 正在扫描 / 正在搬上一批。 */
    const val SCANNING = "正在扫描或处理上一批，等这一轮结束再隔离。"

    /** 只有缓存清单、没有本轮扫描结论 —— 搬运需要本轮根路径与计划，不能拿缓存硬搬。 */
    const val NO_PROPOSAL = "现在只有上次的缓存清单，没法隔离。请下拉刷新或点「重新扫描」再执行。"

    /**
     * r491（P1-2 用户拍板 A）：缓存态点了隔离时**意图已记录**，等重新对齐完成后自动续做。
     * 与 [NO_PROPOSAL] 的区别：这一句告诉用户「不用再点一次」。
     *
     * r594：补扫现在**由这次点击直接发起**（不再让用户自己去找「重新扫描」），
     * 所以文案改成「已经开始了」，而不是「你去扫一下吧」。
     */
    const val NO_PROPOSAL_QUEUED =
        "这份清单来自缓存，已开始重新对齐；扫完会自动隔离你选的这些项，不用再点一次。"

    /** 共享名 / 备份路径没配全。 */
    const val NO_ROOT = "NAS 连接还没配好（共享或备份路径为空），没法隔离。"

    /** 清单里已经没有可隔离的项。 */
    const val EMPTY_BACKLOG = "这份清单里已经没有可隔离的项了。"

    /** 勾中的身份不在本轮清单里（多半是刚被别的入口处理过）。 */
    const val NOT_IN_BACKLOG = "这一项不在本轮清单里，可能已经被处理过。"

    /** 兜底：withClient 吞掉异常后只留下状态，没有更具体的话可说。 */
    const val FAILED_GENERIC = "隔离没有成功，请重新扫描确认 NAS 上的实际状态。"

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
    ): String? = when (block) {
        BacklogBlock.SCAN_INCOMPLETE ->
            "本轮扫描不完整（已熔断）：隔离先暂停，重新扫描一次后可用。"
        BacklogBlock.PHONE_SIDE_EMPTY ->
            "手机侧一项都没读到（已熔断）：隔离先暂停，确认相册权限后重新扫描。"
        // r784（真机实测：备用机 1080/3.375=320dp 那台，手机 11 张一张都没备份到 NAS，
        // 匹配率 0%）——原文案说「重新扫描一次后可用」是**错的**：这种情况扫一百次也不会好。
        // 现在按实情分两句：有数据就说数字 + 指出下一步；没数据退回旧说法。
        BacklogBlock.MATCH_RATE_TOO_LOW -> {
            val percent = report?.let { (it.phoneMatchRate * 100).toInt() }
            if (report != null && report.phoneTotal > 0 && percent != null) {
                "手机上有 ${report.phoneTotal} 张，只有 ${report.alignedCount} 张在 NAS 上对得上（$percent%）。" +
                    "为避免误删，隔离先暂停：这些照片多半还没备份到 NAS —— " +
                    "先用 NAS 厂商的 App 或电脑把它们传到 NAS，再回来重新扫描" +
                    "（本 App 只做整理，不能上传）。" +
                    "若确认已备份，再查手机相册权限是否只读到一部分。"
            } else {
                // r799：原文案「重新扫描一次后可用」在匹配率过低时是错的（扫一百次也不会好），
                // 且不能让用户以为本 App 能上传 —— `NasClient` 没有 PUT 能力，只能手动备份。
                "手机与 NAS 的匹配率过低（已熔断）：隔离先暂停。" +
                    "多半是手机照片还没备份到 NAS —— 先用 NAS 厂商的 App 或电脑传上去，" +
                    "再回来重新扫描（本 App 只做整理，不能上传）。"
            }
        }
        null -> null
    }

    /** 一次隔离的结论：成功摘除、部分失败、整批失败，三种说法不能混。 */
    fun result(quarantined: Int, movedPaths: Int, failures: Int): String = when {
        failures > 0 && quarantined == 0 ->
            "隔离没成功：$failures 项都没搬走。文件可能已在 NAS 上被移走或改名，" +
                "重新扫描一次就能对齐。"
        failures > 0 ->
            "部分成功：$quarantined 项已移入隔离区，$failures 项失败（多半已不在 NAS 上），" +
                "重新扫描可以对齐。"
        else ->
            "已把 $quarantined 项移入隔离区（共 $movedPaths 个文件），可在隔离区还原。"
    }
}
