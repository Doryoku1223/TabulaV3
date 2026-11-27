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

    // task: split-cleanup-scope —— 筛选胶囊（ScopeChip）已拆到同包 CleanupScopeSection.kt，
    // 大字号降级的钉法不变，只是要连那个文件一起读。
    private val scopeSection = "com/tabula/v3/ui/components/CleanupScopeSection.kt"

    /**
     * task: guardrail —— 原来这里把两份源码拼成一个字符串再 contains。
     * 四段控件的全部判据都只可能落在 AlbumCleanupScopePage.kt，拼接只会让「同一字符串搬到
     * 另一个文件」也算数（护栏保护错文件）。各用例直接读它要保护的那份。
     */
    private fun pageSource() = File("src/main/java/$page").readText()
    private fun sectionSource() = File("src/main/java/$scopeSection").readText()

    @Test
    fun `large font falls back to icons only`() {
        val s = pageSource()
        assertTrue("要读系统字号倍率", s.contains("LocalDensity.current.fontScale > 1.5f"))
        assertTrue("字大时不画标签文字", s.contains("if (!iconOnly) {"))
    }

    @Test
    fun `filter chip grows instead of clipping at large font`() {
        // r855：筛选胶囊（全部 / 今天 / 图片 …）原来是死高 34dp。字体 2.0 时 12sp 正文已经贴到上下边缘，
        // 再大一点就会切字。改成下限后常规字号高度不变，字号放大时胶囊自己长高。
        // task: guardrail —— 判据只钉 ScopeChip 的函数体，避免「文件里别处有 .heightIn(min = 34.dp)」
        // 或「别处有 .height(34.dp)」造成的假绿/假红。
        val section = sectionSource()
        val at = section.indexOf("internal fun ScopeChip(")
        assertTrue("找不到 ScopeChip（护栏要跟着改）", at >= 0)
        val chip = section.substring(at, minOf(section.length, at + 900))
        assertTrue("筛选胶囊要用高度下限", chip.contains(".heightIn(min = 34.dp)"))
        assertTrue("筛选胶囊不能再写死高度", !chip.contains(".height(34.dp)"))
    }

    @Test
    fun `segment keeps its click handler and announces state`() {
        val s = pageSource()
        assertTrue("四段点击回调不能丢", s.contains("onModeChange(item.mode)"))
        // r886：段名迁进 strings_scope（item.labelRes + stringResource），改钉解析后的局部变量。
        assertTrue("只留图标时读屏要报段名", s.contains("contentDescription = itemLabel"))
        assertTrue("读屏要报选中态", s.contains("selected = showAsSelected"))
    }
}
