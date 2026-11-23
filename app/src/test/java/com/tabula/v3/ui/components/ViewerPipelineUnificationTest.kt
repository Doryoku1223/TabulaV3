package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r745：查看器两条管线**合并成一条接口**的守卫。
 *
 * 背景：以前 `SwipeableViewerState` 是 `images` / `remoteItems` 二选一，动作还成对给两套回调。
 * 代价是「换数据源时两条都要接」——r201 提示条漏远端回调、r735 渲染接了手势没接（r736 全失效）。
 *
 * 现在只有一条 `items` + 一套回调，[ViewerItem] 自己说明数据从哪来。
 * 这条守卫钉住「旧的双管线参数不许回来」，否则下次又会有人只接一半。
 */
class ViewerPipelineUnificationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /**
     * 只留代码行：注释里保留「以前是 onDeleteImage/onDeleteEntry 两套」这类历史说明是有价值的，
     * 不该被守卫误伤。判据 = 去掉行首是行注释或 KDoc 续行的行。
     */
    private fun codeOnly(text: String): String =
        text.lineSequence()
            .filterNot { line ->
                val t = line.trimStart()
                t.startsWith("//") || t.startsWith("*")
            }
            .joinToString("\n")

    private fun allMainSources(): List<Pair<String, String>> =
        File(sourceRoot(), "com").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { it.path to it.readText() }
            .toList()

    @Test
    fun `viewer state has a single item list`() {
        val s = codeOnly(source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt"))
        assertTrue(
            "状态必须只有一条 items 列表",
            s.contains("data class SwipeableViewerState(") && s.contains("val items: List<ViewerItem>")
        )
        assertFalse("旧的 images 参数不许回来", s.contains("val images: List<ImageFile>"))
        assertFalse("旧的 remoteItems 参数不许回来", s.contains("remoteItems"))
    }

    @Test
    fun `viewer exposes one callback set instead of paired local and remote ones`() {
        val s = codeOnly(source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt"))
        for (old in listOf(
            "onDeleteImage", "onDeleteEntry",
            "onClassifyImage", "onClassifyEntry",
            "onShareEntry", "onKeepImage"
        )) {
            assertFalse("旧的双管线参数 $old 不许回来", s.contains(old))
        }
        for (now in listOf(
            "onDelete: ((ViewerItem) -> Unit)?",
            "onClassify: ((ViewerItem) -> Unit)?",
            "onShare: ((ViewerItem) -> Unit)?",
            "onKeep: ((ViewerItem) -> Unit)?"
        )) {
            assertTrue("统一回调 $now 必须存在", s.contains(now))
        }
    }

    @Test
    fun `no call site still wires the old paired callbacks`() {
        val offenders = allMainSources().filter { (path, text) ->
            // 组件自身与纯数据模型文件除外（它们本来就要提到这些类型）
            !path.endsWith("SwipeableViewerOverlay.kt") &&
                !path.endsWith("ViewerItem.kt") &&
                listOf("onDeleteImage", "onDeleteEntry", "onShareEntry", "onClassifyEntry", "onKeepImage")
                    .any { old -> codeOnly(text).let { it.contains("$old =") || it.contains("$old(") } }
        }.map { it.first.substringAfterLast("com/") }
        assertTrue("还有调用点接着旧回调：$offenders", offenders.isEmpty())
    }

    @Test
    fun `viewer item tells where the data comes from`() {
        val s = source("com/tabula/v3/ui/components/ViewerItem.kt")
        assertTrue("本机项", s.contains("data class Local(val image: ImageFile)"))
        assertTrue("远端项", s.contains("data class Remote(val entry: RemoteViewerEntry)"))
        assertTrue("调用点只需要一个转换函数", s.contains("fun ImageFile.asViewerItem()"))
        assertTrue(s.contains("fun RemoteViewerEntry.asViewerItem()"))
    }
}
