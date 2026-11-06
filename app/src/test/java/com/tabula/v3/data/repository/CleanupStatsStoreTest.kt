package com.tabula.v3.data.repository

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** r249：清理战果累计。钉住累加、负数防御与持久化往返。 */
@RunWith(RobolectricTestRunner::class)
class CleanupStatsStoreTest {

    private fun store() = CleanupStatsStore(ApplicationProvider.getApplicationContext())

    @Test
    fun `累加并持久化往返`() {
        val s = store()
        s.addCleaned(3, 1500L)
        val after = s.addCleaned(2, 500L)
        assertEquals(5L, after.count)
        assertEquals(2000L, after.bytes)
        assertEquals(5L, store().load().count)
        assertEquals(2000L, store().load().bytes)
    }

    @Test
    fun `初始为零`() {
        val stats = store().load()
        assertEquals(0L, stats.count)
        assertEquals(0L, stats.bytes)
    }
}
