package com.liangqing.photos.nas

import java.io.IOException

/**
 * r268：后台周期扫描 Worker 的异常分类。
 *
 * 原来 `catch (e: Exception) { Result.retry() }` 一视同仁：网络抖动该重试没错，
 * 但编程错误 / 配置错误重试多少次都不会自己变好，只会安静地一轮轮空转 ——
 * 用户看到的是「后台扫过却没有任何报告」，其实是每一轮都被吞掉了。
 * 终态失败必须落成一条可见的 `FAILED` 历史，再让 WorkManager 结束本轮。
 */
internal enum class WorkFailure { RETRY, TERMINAL }

internal object NasWorkFailurePolicy {

    /** 只有 I/O 类（含超时、DNS、连接拒绝）才值得退避重试。 */
    fun classify(error: Throwable): WorkFailure = when (error) {
        is IOException -> WorkFailure.RETRY
        else -> WorkFailure.TERMINAL
    }

    /**
     * 写进历史报告的一行原因。只取异常类名与 message：
     * 凭据在 Authorization 头里，不在这个字段，但也不把整条堆栈 / 换行塞进单列 TEXT。
     */
    fun note(error: Throwable): String {
        val name = error.javaClass.simpleName
        val message = error.message?.replace('\n', ' ')?.replace('\r', ' ')?.take(MAX_NOTE_CHARS)
        return if (message.isNullOrBlank()) name else "$name: $message"
    }

    private const val MAX_NOTE_CHARS = 160
}
