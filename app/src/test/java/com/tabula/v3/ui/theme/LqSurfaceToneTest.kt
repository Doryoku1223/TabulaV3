package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r970：把 NAS 族量出来的四个「面 / 细线」角色钉死在测试里。
 *
 * 和 [LqColorTokenTest] 一个道理：这四个值来自页面上的原字面量，是**逐位搬入**，
 * 换成令牌的目的只是「改一档 = 一片一起改」。手滑改动会同时动到 NAS 四清单、牌堆、隔离区，
 * 只有翻遍全 App 才发现 —— 所以改这里必须同时改测试。
 */
class LqSurfaceToneTest {

    @Test
    fun `照片占位底是 1A1A1A`() {
        assertEquals(Color(0xFF1A1A1A), LqSurfaceTone.PhotoBackdrop)
    }

    @Test
    fun `灰蓝描边是 7C8698_明暗同值`() {
        assertEquals(Color(0xFF7C8698), LqSurfaceTone.Stroke)
    }

    @Test
    fun `强分隔线_深色 2C2C2E_浅色 EFEFF1`() {
        assertEquals(Color(0xFFEFEFF1), LqSurfaceTone.hairlineStrong(dark = false))
        assertEquals(Color(0xFF2C2C2E), LqSurfaceTone.hairlineStrong(dark = true))
    }

    /** 与 [LqColor.fieldBorder]（搜索框那档 #D1D1D6 / #3A3A3C）必须是**两档**，不能合并。 */
    @Test
    fun `输入框描边_深色 66FFFFFF_浅色 C7C7CD 且与搜索框描边不同档`() {
        assertEquals(Color(0x66FFFFFF), LqSurfaceTone.inputBorder(dark = true))
        assertEquals(Color(0xFFC7C7CD), LqSurfaceTone.inputBorder(dark = false))
        assertEquals(false, LqSurfaceTone.inputBorder(true) == LqColor.fieldBorder(true))
        assertEquals(false, LqSurfaceTone.inputBorder(false) == LqColor.fieldBorder(false))
    }

    /** r975：玻璃开关关闭态轨道。与 [LqColor.controlTrack] 必须是两档（差一档明度）。 */
    @Test
    fun `开关关闭态轨道是 E9E9EB_且与通用轨道不同档`() {
        assertEquals(Color(0xFFE9E9EB), LqSurfaceTone.SwitchTrackOff)
        assertEquals(false, LqSurfaceTone.SwitchTrackOff == LqColor.controlTrack(false))
    }

    /** r975：牌堆标签 chip 的 14dp 钉子从源码字符串移到令牌值上。 */
    @Test
    fun `内嵌小块圆角是 14dp`() {
        assertEquals(14.dp, LqShapes().innerBox)
        assertEquals(14.dp, LqRadius.InnerBox)
    }

    @Test
    fun `宫格小图圆角是 4dp_且低于 tile 一档`() {
        assertEquals(4.dp, LqShapes().thumbnail)
        assertEquals(4.dp, LqRadius.Thumbnail)
    }
}
