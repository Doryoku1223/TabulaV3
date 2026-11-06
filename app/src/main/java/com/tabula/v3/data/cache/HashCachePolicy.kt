package com.tabula.v3.data.cache

/**
 * r242 / G18：图像指纹缓存的「失效与重算」策略，纯函数。
 *
 * 真机实测 `tabula_image_hash_cache.xml` 有 51307 条 `status=FAILED` + `Long.MIN_VALUE`，
 * 而 `getHashesBatch()` 把失败记录也当「已缓存」返回，`ensureHashesComputed` 的
 * 「未缓存才计算」于是永远跳过 ⇒ 这些失败结果被永久钉死，dHash 从未参与过判定。
 *
 * 修法不是简单「允许重试」（那会每次冷启动重解码几万张），而是**给缓存加版本号**：
 * 升级时把旧版本的失败条目整体清掉，让它们重新参与一次计算；之后算成功或失败都写回
 * 新版本，不再反复重算。
 *
 * r243 起「分批补算」的编排搬到 [HashBackfillPolicy]：页面只读已有指纹立刻出结果，
 * 后台 Worker 按 HashBackfillPolicy.BATCH_SIZE 分批算完。这里只保留失效判定，
 * 不再有第二套预算常量。
 */
object HashCachePolicy {

    /** 版本 1 = r240 及以前（失败被钉死）；版本 2 起旧失败整体失效。 */
    const val CURRENT_VERSION = 2

    const val STATUS_SUCCESS = 0
    const val STATUS_FAILED = 1

    /** 是否属于「旧版本留下的失败记录」，需要在升级时清掉。 */
    fun isStaleFailure(status: Int, storedVersion: Int): Boolean =
        status == STATUS_FAILED && storedVersion < CURRENT_VERSION

    /**
     * 这张图本轮要不要重算指纹。
     * @param cachedStatus null = 缓存里没有这条；否则为 [STATUS_SUCCESS] / [STATUS_FAILED]
     */
    fun needsRecompute(cachedStatus: Int?, storedVersion: Int): Boolean {
        if (cachedStatus == null) return true
        return isStaleFailure(cachedStatus, storedVersion)
    }
}
