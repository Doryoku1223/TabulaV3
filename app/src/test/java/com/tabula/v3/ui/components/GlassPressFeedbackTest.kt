package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r883 护栏：液态玻璃的**输入响应**（按压聚光 + 拇指液滴）。
 *
 * 这一轮把「玻璃只对内容响应、不对手指响应」补上。三条最容易被后续重构悄悄破坏：
 *
 * 1. 聚光挂在 `PointerEventPass.Initial` 上**只读不消费** —— 一旦有人为了"确保收到事件"
 *    改成 `event.changes.forEach { it.consume() }`，下面所有 clickable / 滚动手势会立刻失效
 *    （玻璃包里包的是整个控件的内容，消费 = 把点击吃掉）。
 * 2. 查看器两处必须显式 `pressGlowAlpha = 0f` —— 那里触摸语义是切图/关闭，
 *    玻璃亮一下会和「点一下关掉大图」的反馈打架。
 * 3. 拇指液滴是**独立脉冲**，不许改写已经真机验收过的 offsetX 主动画
 *    （改成 Animatable 会丢掉 reduceMotion 的 snap 分支）。
 */
class GlassPressFeedbackTest {

    @Test
    fun `press glow observes the initial pass without consuming touches`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue("按压聚光必须走 Initial pass（早于子元素，但不消费）",
            s.contains("PointerEventPass.Initial"))
        assertTrue("聚光强度必须是可关的参数（查看器/性能敏感处要能传 0f）",
            s.contains("pressGlowAlpha: Float = 0.14f"))
        assertTrue("提亮倍率必须是可调参数",
            s.contains("pressTintBoost: Float = 0.30f"))
        assertFalse(
            "不许在玻璃面里消费指针事件 —— 会把子元素的 clickable / 滚动全部吃掉",
            s.contains("consume()")
        )
        // 高光必须裁剪在玻璃形状内，否则会在圆角外溢出一片白光。
        // task: guardrail —— `clip(shape)` 在这个文件里出现 3 次（染色层 / 内容层 / 聚光层），
        // `drawCircle(` 只有 1 次。原来拆成两句 contains 单独判断：即便聚光层没裁剪，
        // 另外两处 clip 也能让它保持绿（保护错了对象）。改成只在聚光层自己的代码块里判断。
        val glowStart = s.indexOf("if (pressProgress > 0.001f && pressPos != Offset.Unspecified)")
        assertTrue("找不到按压聚光层（实现被搬走/改名？护栏要跟着改）", glowStart >= 0)
        val glow = s.substring(glowStart, minOf(s.length, glowStart + 900))
        assertTrue("聚光层必须 clip(shape)，否则圆角外会溢出一片白光", glow.contains("clip(shape)"))
        assertTrue("聚光层必须 drawCircle 画径向高光", glow.contains("drawCircle("))
    }

    @Test
    fun `viewer page bar and hint pill opt out of press glow`() {
        // task: viewer-split —— 页码条玻璃留在主体，动作胶囊玻璃随刀四进 ViewerViewChrome.kt。
        // 「查看器两处」仍是 2：求和跨这两个文件，任一处漏传 0f 都会把总数打到 1。
        val s = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt") +
            source("com/tabula/v3/ui/components/ViewerViewChrome.kt")
        val off = Regex("pressGlowAlpha = 0f").findAll(s).count()
        assertEquals("查看器两处玻璃（页码条 + 提示胶囊）都必须关闭聚光", 2, off)
        // r886：缩放在查看器里也要关 —— 那里触摸是切图/关闭，缩一下会被读成按钮反馈。
        val scaleOff = Regex("pressScale = 0f").findAll(s).count()
        assertEquals("查看器两处也必须关闭按压缩放", 2, scaleOff)
    }

    @Test
    fun `thumb stretch does not replace the validated offset animation`() {
        val s = source("com/tabula/v3/ui/components/ModeToggle.kt")
        assertTrue("液滴拉伸必须存在", s.contains("scaleX = thumbStretch.value"))
        assertTrue("拉伸是 1.045 的短脉冲", s.contains("thumbStretch.animateTo(1.045f"))
        assertTrue(
            "offsetX 主动画必须仍是 animateDpAsState —— 换成 Animatable 会丢 reduceMotion 的 snap 分支",
            s.contains("animateDpAsState(")
        )
        assertTrue("位移与拉伸必须是两个独立动画", s.contains("label = \"toggle_offset\""))
    }

    @Test
    fun `press scale is a draw-time transform so hit area stays intact`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue("r886：按压缩放必须是可关参数", s.contains("pressScale: Float = 0.03f"))
        // 必须是 graphicsLayer 的绘制期变换，而不是把 size 改小 —— 后者会缩小热区，
        // 手指按在边缘会点不到（44dp 图标缩到 42.7dp 就掉出触控标准）。
        val layer = Regex("graphicsLayer \\{[\\s\\S]{0,220}scaleX = scale[\\s\\S]{0,80}scaleY = scale")
        assertTrue("r886：按压缩放必须走 graphicsLayer 变换（不能改布局尺寸）",
            layer.containsMatchIn(s))
        assertTrue("r886：缩放量必须由 pressProgress 驱动（否则会常驻缩小）",
            s.contains("1f - pressScale * pressProgress"))
    }

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }
}
