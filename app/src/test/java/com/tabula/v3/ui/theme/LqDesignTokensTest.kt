package com.tabula.v3.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r260：把散落的视觉常量收进 token，这条测试钉住"token 等于历史实测值"。
 *
 * 值不是随手写的：蓝是真机浅色下抠出来的 rgb(0,122,255)，圆角是各角色一直在用的那一档。
 * 谁要改档位，得先让这条测试红，再连同各页一起过一遍深浅两主题。
 */
class LqDesignTokensTest {

    @Test
    fun `生效态蓝等于真机实测的 0,122,255`() {
        assertEquals(Color(0xFF007AFF), LqColor.AccentBlue)
    }

    @Test
    fun `圆角档位按角色固定`() {
        assertEquals(10.dp, LqRadius.Chip)
        assertEquals(12.dp, LqRadius.Tile)
        assertEquals(22.dp, LqRadius.Pill)
        assertEquals(24.dp, LqRadius.Sheet)
    }
}
