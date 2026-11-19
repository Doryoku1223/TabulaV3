package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r647：对齐内容抽查。只输出「疑似不同」的提示清单 —— 任何情况下都不该产出动作。
 */
class AlignmentAuditTest {

    private val single = Fixtures.identity("one.jpg")
    private val multi = Fixtures.identity("multi.jpg")
    private val nasOnly = Fixtures.identity("nas-only.jpg")

    private fun observed() = Fixtures.observed(
        nasPathsByIdentity = mapOf(
            single to setOf("Backup/Albums/Camera/one.jpg"),
            multi to setOf("Backup/Albums/Camera/multi.jpg", "Backup/Albums/WeChat/multi.jpg"),
            nasOnly to setOf("Backup/Albums/Camera/nas-only.jpg")
        ),
        phoneEntries = listOf(Fixtures.phone("one.jpg"), Fixtures.phone("multi.jpg"))
    )

    @Test
    fun `先抽查 NAS 上多副本的身份`() {
        assertEquals(listOf(multi, single), AlignmentAudit.targets(observed(), max = 10))
    }

    @Test
    fun `只抽两侧都有的身份`() {
        val targets = AlignmentAudit.targets(observed(), max = 10)

        assertEquals(false, targets.contains(nasOnly))
    }

    @Test
    fun `max 限制生效`() {
        assertEquals(1, AlignmentAudit.targets(observed(), max = 1).size)
        assertEquals(0, AlignmentAudit.targets(observed(), max = 0).size)
    }

    @Test
    fun `摘要有两种就记疑似不同`() {
        val suspect = AlignmentAudit.suspectOf(
            single, listOf("a.jpg"), listOf("content://a"),
            digests = listOf("aaa", "bbb")
        )

        assertNotNull(suspect)
        assertEquals(1, suspect?.nasCopies)
        assertEquals(1, suspect?.phoneCopies)
    }

    @Test
    fun `全部一致不提示`() {
        assertNull(
            AlignmentAudit.suspectOf(single, listOf("a.jpg"), listOf("content://a"), listOf("aaa", "aaa"))
        )
    }

    @Test
    fun `拉不到不提示也不冒充一致`() {
        // 一份拉到、一份没拉到 ⇒ UNKNOWN，既不是「不同」也不是「相同」。
        assertNull(
            AlignmentAudit.suspectOf(single, listOf("a.jpg"), listOf("content://a"), listOf("aaa", null))
        )
    }
}
