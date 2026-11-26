package com.tabula.v3.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: P1-2 snooze 落盘 —— 「稍后处理」记忆的清理规则与编解码。
 *
 * 全部是纯 JVM 断言：SnoozeEntry 只带 String/Long，不碰 android.net.Uri。
 *
 * 边界口径（写死在这里，改口径先改测试）：
 * **从记下那一刻起满 7×24 小时就算过期**（elapsed >= SNOOZE_TTL_MILLIS 丢），
 * 所以「恰好 7 天」会被丢弃，差 1 毫秒没满则仍保留。
 */
class SnoozePruneTest {

    private val now = 1_700_000_000_000L
    private val day = 24L * 3600 * 1000

    private fun entry(uri: String, agoMillis: Long) = SnoozeEntry(uri, now - agoMillis)

    @Test
    fun `未超期且源文件还在则保留`() {
        val entries = listOf(entry("content://media/external/images/media/1", 3 * day))
        val kept = SnoozeStore.pruneSnooze(entries, now, setOf("content://media/external/images/media/1"))
        assertEquals(entries, kept)
    }

    @Test
    fun `源文件已不在 alive 里就丢弃`() {
        val aliveUri = "content://media/external/images/media/1"
        val deletedUri = "content://media/external/images/media/2"
        val entries = listOf(entry(aliveUri, day), entry(deletedUri, day))
        val kept = SnoozeStore.pruneSnooze(entries, now, setOf(aliveUri))
        assertEquals(listOf(aliveUri), kept.map { it.uri })
    }

    @Test
    fun `恰好 7 天按口径算过期而丢弃`() {
        val uri = "content://media/external/images/media/boundary"
        val exactlySevenDays = listOf(entry(uri, SnoozeStore.SNOOZE_TTL_MILLIS))
        // 满 7 天整 = 过期。这条断言就是口径本身，改规则必须先改它。
        assertTrue(SnoozeStore.pruneSnooze(exactlySevenDays, now, setOf(uri)).isEmpty())
        // 差 1 毫秒没满 -> 还在。
        val justUnder = listOf(entry(uri, SnoozeStore.SNOOZE_TTL_MILLIS - 1))
        assertEquals(1, SnoozeStore.pruneSnooze(justUnder, now, setOf(uri)).size)
    }

    @Test
    fun `超过 7 天就丢弃`() {
        val uri = "content://media/external/images/media/old"
        val entries = listOf(entry(uri, 8 * day))
        assertTrue(SnoozeStore.pruneSnooze(entries, now, setOf(uri)).isEmpty())
    }

    @Test
    fun `编码解码 round-trip 不丢字段（空格 中文 百分号 Tab）`() {
        val trickyUris = listOf(
            "content://media/external/images/media/42",
            "content://media/external/images/media/43 带 空格",
            "content://media/external/images/media/44%3A%E4%B8%AD%E6%96%87%20",
            "content://media/external/images/media/45\t含Tab",
            "file:///storage/emulated/0/DCIM/相册 2026/照片%20一.jpg"
        )
        val original = trickyUris.mapIndexed { index, uri -> SnoozeEntry(uri, now - index * 1000L) }
        val restored = SnoozeStore.decode(SnoozeStore.encode(original))
        assertEquals(original.toSet(), restored.toSet())
    }

    @Test
    fun `坏行与重复 uri 不会带崩解码`() {
        val raw = setOf(
            "没有分隔符的一行",
            "content://media/external/images/media/9\t不是数字",
            "content://media/external/images/media/9\t" + (now - 5000L),   // 同一 uri，更旧
            "content://media/external/images/media/9\t" + (now - 1000L)    // 同一 uri，更新
        )
        val decoded = SnoozeStore.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals(now - 1000L, decoded.single().snoozedAt)
    }

    @Test
    fun `钟往回拨时不误删记录`() {
        val uri = "content://media/external/images/media/skew"
        // snoozedAt 在未来（用户手动改了系统时间再改回来）：按未超期保留。
        val entries = listOf(SnoozeEntry(uri, now + day))
        assertEquals(1, SnoozeStore.pruneSnooze(entries, now, setOf(uri)).size)
    }
}
