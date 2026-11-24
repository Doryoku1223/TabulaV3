package com.liangqing.photos.sync

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r772 护栏：r771 给大清单元素类加的 `@Immutable` 不许被删。
 *
 * 这些类含 `List<String>` / `List<...>`，不加 `@Immutable` 时 Compose 判为 unstable ⇒
 * 四清单（NAS 独有 / 手机独有 / 大小不同，可达 1800+ 项）每行在父层重组时无法跳过。
 * r771 已去代码里逐一核对「这些 list 不被原地 mutate」后才承诺的，删注解等于撤回这项收益。
 *
 * 只有真正把 list 改成可变时才该删注解 —— 那时也必须同时处理重组语义，别静默删。
 */
class ModelImmutabilityTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** 断言 [className] 的 `data class` 声明前 240 字符内出现 `@Immutable`（含全限定注解写法）。 */
    private fun assertImmutable(file: String, className: String) {
        val s = source(file)
        val idx = s.indexOf("data class $className")
        assertTrue("$file 里找不到 data class $className", idx >= 0)
        val before = s.substring(0, idx).takeLast(240)
        assertTrue(
            "$file 的 $className 丢了 @Immutable（r771 的稳定性修复会被撤销，长清单行又无法跳过重组）",
            before.contains("@Immutable") || before.contains("@androidx.compose.runtime.Immutable")
        )
    }

    @Test
    fun `backlog item classes stay immutable`() {
        val f = "com/liangqing/photos/sync/Backlog.kt"
        assertImmutable(f, "NasOnlyItem")
        assertImmutable(f, "PhoneOnlyItem")
        assertImmutable(f, "BacklogReport")
    }

    @Test
    fun `size mismatch item stays immutable`() {
        assertImmutable("com/liangqing/photos/sync/SizeMismatch.kt", "SizeMismatchItem")
    }

    @Test
    fun `viewer state stays immutable`() {
        assertImmutable(
            "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt",
            "SwipeableViewerState"
        )
    }
}
