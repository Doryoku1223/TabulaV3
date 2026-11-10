package com.liangqing.photos.nas

/**
 * r358 / P1-4：隔离区批删「延迟提交」的纯状态机。
 *
 * ⚠️ WebDAV DELETE 不可逆（[QuarantineRepository.delete] 逐条真删，NAS 上没有二级
 * 回收站 / PUT 回写 / 内容副本）。本类**不提供事后撤销**：stage 只是标记，
 * 标记阶段调用方不得发出任何 DELETE；只有 [requestsOnSubmit] 的返回值才允许
 * 交给 Repository。「撤销」= 提交前取消标记，不是删完把文件捞回来。
 *
 * 用户 2026-11-10 拍板：确认弹窗 + 延迟提交 + **离开页面必须提交（不能静默取消）**。
 */
data class StagedDeleteState(val pending: List<String> = emptyList()) {
    val size: Int get() = pending.size
    val isEmpty: Boolean get() = pending.isEmpty()

    /** 标记待删，去重保序；不产生网络请求。 */
    fun stage(keys: Collection<String>): StagedDeleteState =
        StagedDeleteState((pending + keys).distinct())

    fun unstage(key: String): StagedDeleteState =
        StagedDeleteState(pending.filter { it != key })

    fun cancelAll(): StagedDeleteState = StagedDeleteState()

    /** 标记阶段恒为空 —— 显式钉死「零 DELETE」，防止调用方误发请求。 */
    fun requestsWhileStaged(): List<String> = emptyList()

    /** 点「提交」或离开页面时才返回真删队列。 */
    fun requestsOnSubmit(): List<String> = pending.toList()

    /** 离开页面必须提交：非空时调用方必须触发提交，不允许静默丢弃意图。 */
    fun shouldCommitOnLeave(): Boolean = pending.isNotEmpty()

    operator fun contains(key: String): Boolean = key in pending
}
