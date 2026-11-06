package com.tabula.v3.data.repository

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * r248：重复清理已处理记录的持久化。钉住：roundtrip、upsert、remove/clear、坏 JSON 兜底、
 * pairId 排序拼接（顺序无关）。
 */
@RunWith(RobolectricTestRunner::class)
class DuplicateHandledStoreTest {

    private fun store() = DuplicateHandledStore(ApplicationProvider.getApplicationContext())

    @Test
    fun `add 与 load 往返一致`() {
        val s = store()
        s.add("g1", DuplicateHandledStore.DECISION_SKIP)
        s.add(DuplicateHandledStore.pairId("a", "b"), DuplicateHandledStore.DECISION_KEEP)
        val loaded = s.load()
        assertEquals(2, loaded.size)
        assertTrue(loaded.any { it.id == "g1" && it.decision == DuplicateHandledStore.DECISION_SKIP })
        assertTrue(loaded.any { it.id == DuplicateHandledStore.pairId("a", "b") && it.decision == DuplicateHandledStore.DECISION_KEEP })
        assertTrue(loaded.all { it.atMillis > 0 })
    }

    @Test
    fun `pairId 与键的先后顺序无关`() {
        assertEquals(DuplicateHandledStore.pairId("a", "b"), DuplicateHandledStore.pairId("b", "a"))
        assertEquals("pair:a>b", DuplicateHandledStore.pairId("b", "a"))
    }

    @Test
    fun `同 id upsert 覆盖不重复`() {
        val s = store()
        s.add("g1", DuplicateHandledStore.DECISION_SKIP)
        s.add("g1", DuplicateHandledStore.DECISION_SKIP)
        assertEquals(1, s.load().size)
    }

    @Test
    fun `remove 与 clear`() {
        val s = store()
        s.add("g1", DuplicateHandledStore.DECISION_SKIP)
        s.add("g2", DuplicateHandledStore.DECISION_KEEP)
        s.remove("g1")
        assertEquals(listOf("g2"), s.load().map { it.id })
        s.clear()
        assertTrue(s.load().isEmpty())
    }

    @Test
    fun `坏 JSON 与非法决定一律当没存过`() {
        val s = store()
        val sp = s.javaClass.getDeclaredField("prefs")
        sp.isAccessible = true
        val prefs = sp.get(s) as android.content.SharedPreferences
        prefs.edit().putString("handled_entries", "not-json{[").apply()
        assertTrue(s.load().isEmpty())
        prefs.edit().putString(
            "handled_entries",
            """[{"id":"g1","decision":"bogus","at":5},{"id":"g2","decision":"skip","at":6}]"""
        ).apply()
        assertEquals(listOf("g2"), s.load().map { it.id })
    }
}
