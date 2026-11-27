package com.liangqing.photos.ui

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewModeTogglePolicyTest {

    @Test
    fun `单图标点一下在两种模式间来回切`() {
        assertEquals(MediaViewMode.LIST, ViewModeTogglePolicy.next(MediaViewMode.GRID))
        assertEquals(MediaViewMode.GRID, ViewModeTogglePolicy.next(MediaViewMode.LIST))
    }

    /**
     * task: i18n-tail-3：文案进资源后断言改成「资源键」，原意不变 ——
     * 提示说的是切换后的模式，无障碍描述说清当前模式与点击结果。
     */
    @Test
    fun `提示的是切换后的模式`() {
        assertEquals(R.string.vmt_switch_list, ViewModeTogglePolicy.switchMessageRes(MediaViewMode.LIST))
        assertEquals(R.string.vmt_switch_grid, ViewModeTogglePolicy.switchMessageRes(MediaViewMode.GRID))
    }

    @Test
    fun `无障碍描述同时说明当前模式与点击结果`() {
        assertEquals(
            R.string.vmt_desc_grid,
            ViewModeTogglePolicy.contentDescriptionRes(MediaViewMode.GRID)
        )
        assertEquals(
            R.string.vmt_desc_list,
            ViewModeTogglePolicy.contentDescriptionRes(MediaViewMode.LIST)
        )
    }
}
