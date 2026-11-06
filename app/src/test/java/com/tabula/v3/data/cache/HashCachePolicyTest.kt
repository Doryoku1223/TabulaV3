package com.tabula.v3.data.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** r242 / G18：失败缓存钉死机制的红测试。 */
class HashCachePolicyTest {

    @Test
    fun `缓存里没有这条就要算`() {
        assertTrue(HashCachePolicy.needsRecompute(null, 1))
        assertTrue(HashCachePolicy.needsRecompute(null, HashCachePolicy.CURRENT_VERSION))
    }

    @Test
    fun `算成功的永不重复解码`() {
        assertFalse(HashCachePolicy.needsRecompute(HashCachePolicy.STATUS_SUCCESS, 1))
        assertFalse(HashCachePolicy.needsRecompute(HashCachePolicy.STATUS_SUCCESS, HashCachePolicy.CURRENT_VERSION))
    }

    @Test
    fun `当前版本算失败的也不反复重试`() {
        assertFalse(HashCachePolicy.needsRecompute(HashCachePolicy.STATUS_FAILED, HashCachePolicy.CURRENT_VERSION))
    }

    @Test
    fun `旧版本算失败的整体失效重算`() {
        assertTrue(HashCachePolicy.needsRecompute(HashCachePolicy.STATUS_FAILED, 1))
        assertTrue(HashCachePolicy.isStaleFailure(HashCachePolicy.STATUS_FAILED, 1))
    }

    @Test
    fun `版本升级不能误伤成功条目`() {
        assertFalse(HashCachePolicy.isStaleFailure(HashCachePolicy.STATUS_SUCCESS, 1))
        assertFalse(HashCachePolicy.isStaleFailure(HashCachePolicy.STATUS_FAILED, HashCachePolicy.CURRENT_VERSION))
    }

    @Test
    fun `单轮计算量设上限且不是负数`() {
        assertEquals(1500, HashCachePolicy.computeBudget(51307))
        assertEquals(7, HashCachePolicy.computeBudget(7))
        assertEquals(0, HashCachePolicy.computeBudget(0))
        assertEquals(0, HashCachePolicy.computeBudget(-5))
    }
}
