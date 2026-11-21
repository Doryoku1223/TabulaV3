package com.liangqing.photos.ui

import androidx.compose.ui.graphics.Color
import com.tabula.v3.ui.theme.LqColor
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r266：NAS 同步页把 6 种按钮写法收敛成 3 档。
 *
 * 抽成纯函数是为了让「高度 / 容器色 / 文字色」可被单测钉住，
 * 而不是靠深浅两张截图「看着差不多」。谁要改档位，这条测试先红。
 */
class NasActionStyleTest {

    @Test
    fun `主按钮 44dp 蓝底白字 实心`() {
        // r681（用户拍板：设置家族主按钮统一 AccentBlue，金退役）。
        val s = NasActionStyle.spec(NasActionKind.PRIMARY, dark = false)
        assertEquals(44, s.heightDp)
        assertEquals(LqColor.AccentBlue, s.containerColor)
        assertEquals(Color.White, s.contentColor)
        assertEquals(false, s.outlined)
    }

    @Test
    fun `主按钮在深浅主题下配色一致`() {
        assertEquals(
            NasActionStyle.spec(NasActionKind.PRIMARY, dark = false),
            NasActionStyle.spec(NasActionKind.PRIMARY, dark = true)
        )
    }

    @Test
    fun `次级按钮 44dp 描边+实色次级填充 文字按主题取色`() {
        val light = NasActionStyle.spec(NasActionKind.SECONDARY, dark = false)
        val dark = NasActionStyle.spec(NasActionKind.SECONDARY, dark = true)
        // r642：46 → 50；r650：统一到 44dp（LqButton 口径，全 App 按钮同高）。
        assertEquals(44, light.heightDp)
        assertEquals(44, dark.heightDp)
        // r683 续（用户：NAS 同步设置按钮没改到）：底色 Transparent → 与 LqButton.Secondary
        // 同值——浅色 fillOnCard 实色、深色白 6%，两套体系底色完全一致。
        assertEquals(LqColor.fillOnCard(false), light.containerColor)
        assertEquals(Color.White.copy(alpha = 0.06f), dark.containerColor)
        assertEquals(LqColor.OnPrimaryAction, light.contentColor)
        assertEquals(Color.White, dark.contentColor)
        assertEquals(true, light.outlined)
        assertEquals(true, dark.outlined)
    }

    @Test
    fun `文字按钮用唯一蓝且不设固定高度`() {
        val s = NasActionStyle.spec(NasActionKind.TEXT, dark = false)
        assertEquals(0, s.heightDp)
        assertEquals(Color.Transparent, s.containerColor)
        assertEquals(LqColor.AccentBlue, s.contentColor)
        assertEquals(false, s.outlined)
    }

    @Test
    fun `三档规格互不相同`() {
        val all = NasActionKind.values().map { NasActionStyle.spec(it, dark = false) }
        assertEquals(3, all.toSet().size)
    }
}
