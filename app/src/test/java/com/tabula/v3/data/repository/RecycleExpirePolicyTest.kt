package com.tabula.v3.data.repository

import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** r250：回收站自动过期筛选。钉住：30 天边界、deletedAt=0 遗留不判过期、空集。 */
@RunWith(RobolectricTestRunner::class)
class RecycleExpirePolicyTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun img(deletedAt: Long) = ImageFile(
        id = 1, uri = android.net.Uri.parse("content://test/1"), displayName = "a.jpg",
        dateModified = 0L, size = 1, width = 1, height = 1,
        bucketDisplayName = "Test", deletedAt = deletedAt
    )

    @Test
    fun `超 30 天判过期_30 天内不判`() {
        val expired = RecycleExpirePolicy.expired(
            listOf(img(now - 31 * day), img(now - 10 * day)), now
        )
        assertEquals(listOf(now - 31 * day), expired.map { it.deletedAt })
    }

    @Test
    fun `边界正好 30 天不判过期_31 天判`() {
        val at30 = now - 30 * day
        val at31 = now - 31 * day - 1
        assertEquals(listOf(at31), RecycleExpirePolicy.expired(listOf(img(at30), img(at31)), now).map { it.deletedAt })
    }

    @Test
    fun `deletedAt 为 0 的遗留条目一律不判过期`() {
        assertTrue(RecycleExpirePolicy.expired(listOf(img(0L)), now).isEmpty())
    }

    @Test
    fun `cutoff 换算与天数线性`() {
        assertEquals(now - 30 * day, RecycleExpirePolicy.cutoff(now, 30))
        assertEquals(now - 7 * day, RecycleExpirePolicy.cutoff(now, 7))
    }
}
