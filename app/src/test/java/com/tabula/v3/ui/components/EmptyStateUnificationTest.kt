package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r755：三处空态统一到 [EmptyStateView]。
 *
 * 收口前是三种互不相干的结构：内容区小图标空态、牌堆全屏 Logo 空态、
 * 重复页全屏 + 战果统计。现在共用同一组件，差异通过 `header` / `extra` / `titleStyle` 槽保留，
 * **信息一条不少**（牌堆仍有导航出口，重复页仍有「已处理 N 组」与累计战果）。
 */
class EmptyStateUnificationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    /** 资源目录（`src/main/res`）下的文件，与 [sourceRoot] 同源定位：java 目录的兄弟目录。 */
    private fun resource(path: String): String {
        val f = File(sourceRoot().parentFile, "res/$path")
        assertTrue("找不到资源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `shared empty state exposes the slots needed by all three variants`() {
        val s = source("com/tabula/v3/ui/components/EmptyStateView.kt")
        assertTrue("全屏模式", s.contains("fullScreen: Boolean = false"))
        assertTrue("自定义头部（牌堆 Logo）", s.contains("header: (@Composable () -> Unit)? = null"))
        assertTrue("附加内容（重复页战果）", s.contains("extra: (@Composable ColumnScope.() -> Unit)? = null"))
        assertTrue("标题样式覆盖", s.contains("titleStyle:"))
        // r542/r755：modifier 必须在所有默认参数之前，否则 ComposableParamOrder 红。
        val modifierAt = s.indexOf("modifier: Modifier = Modifier")
        val firstDefaultAt = s.indexOf("description: String? = null")
        assertTrue("modifier 必须排在带默认值的参数之前", modifierAt in 0 until firstDefaultAt)
    }

    @Test
    fun `deck and duplicate pages delegate to the shared component`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreenStates.kt")
        assertTrue("牌堆空态必须用共享件", deck.contains("com.tabula.v3.ui.components.EmptyStateView("))
        assertTrue("牌堆的 Logo 走 header 槽", deck.contains("header = {"))
        assertTrue("牌堆仍要有导航出口（历史教训：无权限时困死空屏）", deck.contains("actionText = actionLabel"))

        val dup = source("com/tabula/v3/ui/screens/DuplicateListScreen.kt")
        assertTrue("重复页空态必须用共享件", dup.contains("com.tabula.v3.ui.components.EmptyStateView("))
        assertTrue("重复页战果走 extra 槽", dup.contains("extra = {"))
        // task: i18n-dup-list —— 战果两行已迁进资源池，锚点从 Kotlin 字面量下沉到
        // values/strings_dup_list.xml 的**值**：语义不变，仍是"这两行用户可见文案没丢"，
        // 而不是断言源码里还留着中文字面量。
        val dupStrings = resource("values/strings_dup_list.xml")
        assertTrue("累计清理仍要显示", dupStrings.contains(">累计清理 "))
        assertTrue(
            "回收站待释放仍要显示",
            dupStrings.contains(">回收站现存 ") && dupStrings.contains("待释放 ")
        )
    }

    @Test
    fun `no page hand-rolls its own empty state body anymore`() {
        val dup = source("com/tabula/v3/ui/screens/DuplicateListScreen.kt")
        assertFalse(
            "重复页不应再自己拼「没有需要对比的照片了」的 Box+Column 结构",
            dup.contains("Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {\n        Column(horizontalAlignment = Alignment.CenterHorizontally) {\n            Text(\n                text = \"没有需要对比的照片了\"")
        )
    }
}
