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
 * 新版本，不再反复重算。为避免一次重算几万张把页面卡死，每轮给计算量设上限，
 * 没算完的条目不写回，下次打开接着算（渐进式修复）。
 */
object HashCachePolicy {

    /** 版本 1 = r240 及以前（失败被钉死）；版本 2 起旧失败整体失效。 */
    const val CURRENT_VERSION = 2

    const val STATUS_SUCCESS = 0
    const val STATUS_FAILED = 1

    /** 单轮最多重新解码多少张；其余留到下次打开，避免大库首屏卡死。 */
    const val MAX_COMPUTE_PER_RUN = 1500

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

    /** 本轮实际处理多少张，超出部分不写回缓存。 */
    fun computeBudget(pending: Int): Int = pending.coerceAtLeast(0).coerceAtMost(MAX_COMPUTE_PER_RUN)
}
