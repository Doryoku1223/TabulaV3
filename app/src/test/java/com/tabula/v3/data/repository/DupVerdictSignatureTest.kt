package com.tabula.v3.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * r663（用户拍板：自动校验 + 结果持久化）：签名必须能识别「文件变了」，
 * 且与成员顺序无关（快照返回顺序不应造成假 miss）。
 */
class DupVerdictSignatureTest {

    private fun group(vararg members: Pair<String, Long?>) = NasDuplicatePolicy.Group(
        members = members.map { (path, mtime) ->
            NasDuplicatePolicy.Entry(path, path.substringAfterLast('/'), 2L * 1024 * 1024, mtime)
        }.toList(),
        sizeBytes = 2L * 1024 * 1024
    )

    @Test
    fun `signature is stable for the same group regardless of member order`() {
        val a = group("/a/1.jpg" to 100L, "/a/2.jpg" to 200L)
        val b = group("/a/2.jpg" to 200L, "/a/1.jpg" to 100L)
        assertEquals(DupVerdictSignature.of(a), DupVerdictSignature.of(b))
    }

    @Test
    fun `signature changes when a file is modified`() {
        val before = group("/a/1.jpg" to 100L, "/a/2.jpg" to 200L)
        val after = group("/a/1.jpg" to 101L, "/a/2.jpg" to 200L)
        assertNotEquals(DupVerdictSignature.of(before), DupVerdictSignature.of(after))
    }

    @Test
    fun `signature changes when a member is replaced`() {
        val before = group("/a/1.jpg" to 100L, "/a/2.jpg" to 200L)
        val after = group("/a/1.jpg" to 100L, "/a/3.jpg" to 200L)
        assertNotEquals(DupVerdictSignature.of(before), DupVerdictSignature.of(after))
    }
}