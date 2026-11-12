package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/** r454：已浏览照片永久排除的纯函数护栏。 */
class SeenKeysFilterTest {

    @Test fun `没有已浏览记录时原样返回`() {
        val items = listOf("a", "b", "c")
        assertEquals(items, SeenKeysFilter.withoutSeen(items, emptySet()) { it })
    }

    @Test fun `已浏览的条目被剔除且保序`() {
        val items = listOf("a", "b", "c", "d")
        assertEquals(
            listOf("a", "c"),
            SeenKeysFilter.withoutSeen(items, setOf("b", "d")) { it }
        )
    }

    @Test fun `集合里不存在的key不影响结果`() {
        val items = listOf("a", "b")
        assertEquals(items, SeenKeysFilter.withoutSeen(items, setOf("gone")) { it })
    }

    @Test fun `全部看过时返回空池让界面走完成页`() {
        assertEquals(
            emptyList<String>(),
            SeenKeysFilter.withoutSeen(listOf("a", "b"), setOf("a", "b")) { it }
        )
    }

    @Test fun `自定义keyOf生效`() {
        data class Item(val key: String, val label: String)
        val items = listOf(Item("k1", "一"), Item("k2", "二"))
        assertEquals(
            listOf("二"),
            SeenKeysFilter.withoutSeen(items, setOf("k1")) { it.key }.map { it.label }
        )
    }
}
