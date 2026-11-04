package com.liangqing.photos.nas

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * 并发跑但限制同时在途数，结果按输入顺序返回。
 *
 * 批量还原以前声明了 `Semaphore(4)` 却从没 `withPermit`，注释写着限流、实际是全量并发
 * （r170 报障）；抽成函数后并发上限可以由单测直接钉住。
 */
internal suspend fun <T, R> mapLimited(
    items: List<T>,
    limit: Int,
    block: suspend (T) -> R
): List<R> {
    require(limit > 0) { "limit must be positive" }
    return coroutineScope {
        val gate = Semaphore(limit)
        items.map { item -> async { gate.withPermit { block(item) } } }.awaitAll()
    }
}
