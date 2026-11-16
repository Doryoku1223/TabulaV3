package com.liangqing.photos.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.liangqing.photos.nas.QuarantineListing

/**
 * 隔离区全树扫描结果的进程级短缓存。
 *
 * 「图库段头计数」「牌堆隔离区条目」「隔离区页面」以前各自 `QuarantineRepository.list()`
 * 一次，同一棵树连扫三遍（PROPFIND 逐目录）。任何搬入/还原/删除后调用方必须 [invalidate]，
 * 否则会拿着旧清单被人点了没有的条目 —— 所以 TTL 只设 30 秒，且写入口统一在一处。
 *
 * r481：[invalidateTick] 是**进程级失效信号**（Compose state）。图库四瓦片的
 * refreshQuarantineCount 之前只挂在「扫描收尾 / 进入图库 tab / ON_RESUME」上——
 * 隔离区页「标记待删、离开时提交」（r358）的 DELETE 是**异步**的，完成时回图库的
 * ON_RESUME 已经放过、动作桥随页面销毁，瓦片从此拿不到通知，封面就一直是被删掉的
 * 那张。invalidate 的**全部**调用点（还原/删除/搬入）都会递增这个 tick，瓦片侧
 * snapshotFlow 观察它 → 必然补一次刷新，不再依赖任何页面存活。
 */
object QuarantineListCache {

    private const val TTL_MS = 30_000L
    private var key: String? = null
    private var listing: QuarantineListing? = null
    private var atMillis = 0L

    /** r481：每次 [invalidate] 递增；瓦片侧观察它补刷。初始 0，put/get 不动它。 */
    var invalidateTick by mutableIntStateOf(0)
        private set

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
        invalidateTick++
    }
}
