package com.tabula.v3.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r947：年份条要画哪些年。
 *
 * 不能只画「聚合里有的年份」——用户先选了 2023-07 再把类型切成「视频」，2023 若一个视频都没有，
 * 这一年会从年条上消失，已选段就再也没有选中标记（与 `FilterDockSheet` 的「选中项必须保留」同一条规矩）。
 */
class MonthDrillYearsTest {

    @Test
    fun `聚合年份与已选年份取并集，去重降序`() {
        assertEquals(
            listOf(2026, 2025, 2024),
            MonthDrillYears.of(aggYears = listOf(2026, 2024), selectedYears = listOf(2025, 2026))
        )
    }

    @Test
    fun `已选年份不在聚合里也要保留`() {
        assertEquals(
            listOf(2026, 2023),
            MonthDrillYears.of(aggYears = listOf(2026), selectedYears = listOf(2023))
        )
    }

    @Test
    fun `两边都空时给空表，不渲染年条`() {
        assertEquals(
            emptyList<Int>(),
            MonthDrillYears.of(aggYears = emptyList(), selectedYears = emptyList())
        )
    }

    @Test
    fun `同一年有多段时不重复出现`() {
        assertEquals(
            listOf(2025),
            MonthDrillYears.of(aggYears = listOf(2025), selectedYears = listOf(2025, 2025))
        )
    }
}
