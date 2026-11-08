package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewModeTogglePolicyTest {

    @Test
    fun `单图标点一下在两种模式间来回切`() {
        assertEquals(MediaViewMode.LIST, ViewModeTogglePolicy.next(MediaViewMode.GRID))
        assertEquals(MediaViewMode.GRID, ViewModeTogglePolicy.next(MediaViewMode.LIST))
    }

    @Test
    fun `提示的是切换后的模式`() {
        assertEquals("已切到列表", ViewModeTogglePolicy.switchMessage(MediaViewMode.LIST))
        assertEquals("已切到宫格", ViewModeTogglePolicy.switchMessage(MediaViewMode.GRID))
    }

    @Test
    fun `无障碍描述同时说明当前模式与点击结果`() {
        assertEquals(
            "当前宫格，点按切换到列表",
            ViewModeTogglePolicy.contentDescription(MediaViewMode.GRID)
        )
        assertEquals(
            "当前列表，点按切换到宫格",
            ViewModeTogglePolicy.contentDescription(MediaViewMode.LIST)
        )
    }
}
