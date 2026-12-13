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

    // ===== r976：小构件 / 重复清单两族收口时新开的档 =====

    @Test
    fun `浅色占位底是 E8E8E8_与近黑占位底不同值`() {
        assertEquals(Color(0xFFE8E8E8), LqSurfaceTone.PlaceholderLight)
        assertEquals(false, LqSurfaceTone.PlaceholderLight == LqSurfaceTone.PhotoBackdrop)
    }

    /** 假照片渐变两端：深色 #4D4D4D→#3D3D3D、浅色 #F0F0F0→#E0E0E0。 */
    @Test
    fun `占位渐变_深色 4D4D4D 3D3D3D_浅色 F0F0F0 E0E0E0`() {
        assertEquals(
            listOf(Color(0xFF4D4D4D), Color(0xFF3D3D3D)),
            LqSurfaceTone.placeholderGradient(dark = true)
        )
        assertEquals(
            listOf(Color(0xFFF0F0F0), Color(0xFFE0E0E0)),
            LqSurfaceTone.placeholderGradient(dark = false)
        )
    }

    /** 亮底深字 #111111 与 [LqColor.OnPrimaryAction]（#1A1A1A）是两档，不能合并。 */
    @Test
    fun `亮底深字是 111111_且与 OnPrimaryAction 不同档`() {
        assertEquals(Color(0xFF111111), LqSurfaceTone.OnBrightFill)
        assertEquals(false, LqSurfaceTone.OnBrightFill == LqColor.OnPrimaryAction)
    }

    @Test
    fun `顶栏徽标底_深色 3A3C42_浅色纯白`() {
        assertEquals(Color(0xFF3A3C42), LqSurfaceTone.badgeBackdrop(dark = true))
        assertEquals(Color.White, LqSurfaceTone.badgeBackdrop(dark = false))
    }

    /** 指示点必须比 secondaryText 更退（深色更暗、浅色更亮），否则与选中态分不开。 */
    @Test
    fun `指示点未选中_深色 666666_浅色 BDBDBD_且与次要文字不同档`() {
        assertEquals(Color(0xFF666666), LqSurfaceTone.indicatorDotInactive(dark = true))
        assertEquals(Color(0xFFBDBDBD), LqSurfaceTone.indicatorDotInactive(dark = false))
        assertEquals(false, LqSurfaceTone.indicatorDotInactive(true) == LqColor.secondaryText(true))
        assertEquals(false, LqSurfaceTone.indicatorDotInactive(false) == LqColor.secondaryText(false))
    }

    @Test
    fun `分段控件浅色未选中字是 6C6C70`() {
        assertEquals(Color(0xFF6C6C70), LqSurfaceTone.MutedLabel)
        assertEquals(false, LqSurfaceTone.MutedLabel == LqColor.secondaryText(false))
    }

    @Test
    fun `重复清单暖灰_主字 深 F2F2F7 浅 2C2C2A_次字 深 B4B2A9 浅 888780`() {
        assertEquals(Color(0xFFF2F2F7), LqSurfaceTone.warmInk(dark = true))
        assertEquals(Color(0xFF2C2C2A), LqSurfaceTone.warmInk(dark = false))
        assertEquals(Color(0xFFB4B2A9), LqSurfaceTone.warmInkSecondary(dark = true))
        assertEquals(Color(0xFF888780), LqSurfaceTone.warmInkSecondary(dark = false))
        // 暖灰不是 ink / ink2：并档会改观感。
        assertEquals(false, LqSurfaceTone.warmInk(false) == LqColor.primaryText(false))
    }

    /** r977：照片上最小方签 3dp。与 [LqShapes.thumbnail]（4dp）必须是两档。 */
    @Test
    fun `方签圆角是 3dp_且与缩略图档不同`() {
        assertEquals(3.dp, LqShapes().microTag)
        assertEquals(3.dp, LqRadius.MicroTag)
        assertEquals(false, LqRadius.MicroTag == LqRadius.Thumbnail)
    }

    /** r977：LIVE 黄与胶囊底色同住 [LqViewerTone]（不再是图标分类色）。 */
    @Test
    fun `实况黄是 FFD60A_且在查看器色板`() {
        assertEquals(Color(0xFFFFD60A), LqViewerTone.LiveYellow)
    }

    /** r977：教程紫色与 [LqIconTint.Purple] 是两个并列的紫，不合并。 */
    @Test
    fun `教程紫是 AF52DE 且与 Purple 不同值`() {
        assertEquals(Color(0xFFAF52DE), LqIconTint.PurpleAlt)
        assertEquals(false, LqIconTint.PurpleAlt == LqIconTint.Purple)
    }

    @Test
    fun `宫格小图圆角是 4dp_且低于 tile 一档`() {
        assertEquals(4.dp, LqShapes().thumbnail)
        assertEquals(4.dp, LqRadius.Thumbnail)
    }
}
