package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r447 护栏：**内容层卡片不许再画玻璃层**。
 *
 * 背景：设置分组卡与统计卡属于「内容层」。Apple HIG 明确 Liquid Glass 是控件层材质、
 * 不要用在内容层；iOS 自己的设置页是近实色的分组列表。
 *
 * 但 r437→r443 连着五轮在这两个组件上加高光 / 亮线 / 折射环 / 亮边，越加越「白雾 / 脏灰 / 塑料倒角」。
 * r446 对照 HIG 才定位到是用错层；r447 改成近实色（白 0.92）+ 12dp 圆角 + 极淡描边。
 *
 * 这条测试防的就是「下次又有人觉得不够亮，把高光加回来」。
 * 注意：**按压时的中心径向高光允许保留**（瞬态交互反馈，属规范允许的例外），
 * 所以这里只禁 `verticalGradient`（顶部亮线）与 `drawRoundRect`（内壁折射环）这两个**静态**材质层。
 *
 * 玻璃仍在控件层（`ActionIconButton` / `FilterDock` / `ModeToggle`），别拿这条当借口把控件层一起改平。
 */
class ContentCardMaterialTest {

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
    fun `content cards keep standard material without static glass layers`() {
        val s = source("com/tabula/v3/ui/components/GlassGroupCard.kt")

        assertTrue(
            "内容层卡片被加回了「顶部亮线」（Brush.verticalGradient）：这是玻璃语言，" +
                "HIG 规定内容层用标准材质（r446/r447 结论，别再加回来）",
            !s.contains("Brush.verticalGradient")
        )
        assertTrue(
            "内容层卡片被加回了「内壁折射环」（drawRoundRect）：这是玻璃语言，" +
                "r439→r443 五轮加它就换来「白雾 / 塑料倒角」，别再加回来",
            !s.contains("drawRoundRect")
        )
        assertTrue(
            "内容层卡片应使用**完全实色**纸面（lqCardColor 实色，r495 Q3 纸面层次用户拍板）——" +
                "原「近实色 0.92」仍有 8% 透出让流动底发灰，Q3 语义=内容层彻底不透",
            s.contains("lqCardColor(isDark)")
        )
    }

    @Test
    fun `both content card entry points share one implementation`() {
        val s = source("com/tabula/v3/ui/components/GlassGroupCard.kt")
        assertTrue(
            "缺少统一入口 fun Modifier.lqContentCardSurface( —— 设置卡与统计卡必须共用一份材质",
            s.contains("fun Modifier.lqContentCardSurface(")
        )
        // task: guardrail —— `lqContentCardSurface(isDark, cornerRadius)` 在文件里出现 2 次
        // （glassCardSurface 的委托 + GlassGroupCard 自身）。文件级 contains 分不清是谁在委托：
        // 就算 glassCardSurface 退回自写一套材质，GlassGroupCard 那处仍能让断言保持绿。
        // 改成只切 glassCardSurface 的函数体。
        val start = s.indexOf("fun Modifier.glassCardSurface(")
        assertTrue("找不到 glassCardSurface（护栏要跟着改）", start >= 0)
        val delegate = s.substring(start, minOf(s.length, start + 200))
        assertTrue(
            "glassCardSurface 必须委托给 lqContentCardSurface，不许各写一份（会再次分裂成两套观感）",
            delegate.contains("lqContentCardSurface(isDark, cornerRadius)")
        )
    }
}
