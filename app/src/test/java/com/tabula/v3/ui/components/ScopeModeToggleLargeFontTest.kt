package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r837 护栏：整理范围四段控件在大字号下的降级，以及**点击回调不能丢**。
 *
 * 背景：font_scale 2.0 时四段中文标签各自折成两行（「NAS」→ NA/S），挤成一团 ⇒ 字大时只留图标。
 * 另一件事：这轮改这段时，我的替换把 `clickable(...) { onModeChange(...) }` 的尾随 lambda 吃掉了
 * —— 编译直接报「No value passed for parameter 'onClick'」才拦住。所以这里把点击回调也钉上。
 */
class ScopeModeToggleLargeFontTest {

    private val page = "com/tabula/v3/ui/components/AlbumCleanupScopePage.kt"

    private fun source() = File("src/main/java/$page").readText()

    @Test
    fun `large font falls back to icons only`() {
        val s = source()
        assertTrue("要读系统字号倍率", s.contains("LocalDensity.current.fontScale > 1.5f"))
        assertTrue("字大时不画标签文字", s.contains("if (!iconOnly) {"))
    }

    @Test
    fun `segment keeps its click handler and announces state`() {
        val s = source()
        assertTrue("四段点击回调不能丢", s.contains("onModeChange(item.mode)"))
        assertTrue("只留图标时读屏要报段名", s.contains("contentDescription = item.label"))
        assertTrue("读屏要报选中态", s.contains("selected = showAsSelected"))
    }
}
