package com.liangqing.photos.index

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r850（P1-05）：OCR 与场景标签两套索引的「要不要重算」判定收口。
 *
 * 钉两件事：① 规则本身的真值表；② 两个索引器都必须调 [IndexFreshness]，
 * 不许再各自写 `indexedSizes[it.key] != it.size`（那正是这次要收掉的重复）。
 */
class IndexFreshnessTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `never indexed always needs work`() {
        assertTrue("库里没有这张 ⇒ 必须索引", IndexFreshness.needsIndex(null, 1024L))
    }

    @Test
    fun `identical size is considered fresh`() {
        assertFalse("大小没变 ⇒ 跳过（照片被编辑后 size 一般会变）", IndexFreshness.needsIndex(1024L, 1024L))
    }

    @Test
    fun `size change needs reindex`() {
        assertTrue("大小变了 ⇒ 旧索引内容已不属于这张图", IndexFreshness.needsIndex(1024L, 2048L))
        assertTrue("缩小同样要重跑", IndexFreshness.needsIndex(2048L, 1024L))
    }

    @Test
    fun `both indexers go through the shared rule`() {
        val paths = listOf(
            "com/liangqing/photos/ocr/OcrIndexer.kt",
            "com/liangqing/photos/vision/VisionIndexer.kt"
        )
        for (path in paths) {
            val text = source(path)
            assertTrue("$path 的 pendingCount 必须走 IndexFreshness", text.contains("IndexFreshness.needsIndex("))
            assertFalse(
                "$path 不许再自己写 size 比较 —— 两处各写一套正是 P1-05 要收掉的",
                text.contains("indexedSizes[it.key] != it.size")
            )
        }
    }
}
