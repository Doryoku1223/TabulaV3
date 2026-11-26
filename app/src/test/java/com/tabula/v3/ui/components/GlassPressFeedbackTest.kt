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
        assertTrue("聚光层必须 clip(shape)",
            s.contains("clip(shape)") && s.contains("drawCircle("))
    }

    @Test
    fun `viewer page bar and hint pill opt out of press glow`() {
        val s = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        val off = Regex("pressGlowAlpha = 0f").findAll(s).count()
        assertEquals("查看器两处玻璃（页码条 + 提示胶囊）都必须关闭聚光", 2, off)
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

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }
}
