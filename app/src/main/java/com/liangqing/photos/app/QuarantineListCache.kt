package com.liangqing.photos.app

import com.liangqing.photos.nas.QuarantineListing

/**
 * 隔离区全树扫描结果的进程级短缓存。
 *
 * 「图库段头计数」「牌堆隔离区条目」「隔离区页面」以前各自 `QuarantineRepository.list()`
 * 一次，同一棵树连扫三遍（PROPFIND 逐目录）。任何搬入/还原/删除后调用方必须 [invalidate]，
 * 否则会拿着旧清单被人点了没有的条目 —— 所以 TTL 只设 30 秒，且写入口统一在一处。
 */
object QuarantineListCache {

    private const val TTL_MS = 30_000L
    private var key: String? = null
    private var listing: QuarantineListing? = null
    private var atMillis = 0L

    fun get(cacheKey: String): QuarantineListing? = synchronized(this) {
        val cached = listing ?: return null
        if (key != cacheKey || System.currentTimeMillis() - atMillis > TTL_MS) null else cached
    }

    fun put(cacheKey: String, value: QuarantineListing) = synchronized(this) {
        key = cacheKey
        listing = value
        atMillis = System.currentTimeMillis()
    }

    fun invalidate() = synchronized(this) {
        key = null
        listing = null
        atMillis = 0L
    }
}
