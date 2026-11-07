package com.liangqing.photos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r272 / C3 验收抓到的真 bug：NAS 同步页「NAS 内重复文件」首次点击只把右值从「只读报告」
 * 变成「6 组」，展开区却整块不出现，必须点第二次才看到详情。
 *
 * 两个成因叠在一起：① 展开状态放在 Composable 的局部 `remember` 里，异步盘点期间会丢；
 * ② 展开区条件是 `expanded && !loading`，loading 期间整块隐藏，用户看到「点了没反应」。
 *
 * 这条测试钉住的是**交互语义**，与 Compose 重组无关：点击只在「收起→展开且无数据且没在盘点」时触发盘点，
 * 展开态在盘点期间必须给一个 Loading 占位（不能 Hidden），展开状态由 ViewModel 持有。
 */
class NasDuplicateUiPolicyTest {

    @Test
    fun `从收起变展开且无数据且没在盘点时才触发盘点`() {
        assertTrue(NasDuplicateUiPolicy.shouldLoadAfterToggle(wasExpanded = false, groupsEmpty = true, loading = false))
        assertFalse("已有数据不该再盘点", NasDuplicateUiPolicy.shouldLoadAfterToggle(false, false, false))
        assertFalse("正在盘点时不重复排队", NasDuplicateUiPolicy.shouldLoadAfterToggle(false, true, true))
        assertFalse("收起动作不盘点", NasDuplicateUiPolicy.shouldLoadAfterToggle(true, true, false))
    }

    @Test
    fun `收起永远隐藏展开区`() {
        assertEquals(NasDuplicateUiPolicy.DetailState.Hidden, NasDuplicateUiPolicy.detailState(false, false, true))
        assertEquals(NasDuplicateUiPolicy.DetailState.Hidden, NasDuplicateUiPolicy.detailState(false, true, false))
    }

    @Test
    fun `展开态盘点中显示占位而不是整块消失`() {
        assertEquals(
            "首次点击必须有可见反馈，不能 Hidden",
            NasDuplicateUiPolicy.DetailState.Loading,
            NasDuplicateUiPolicy.detailState(expanded = true, loading = true, groupsEmpty = true)
        )
    }

    @Test
    fun `展开且盘点完按有无数据分派空态与内容`() {
        assertEquals(NasDuplicateUiPolicy.DetailState.Content, NasDuplicateUiPolicy.detailState(true, false, false))
        assertEquals(NasDuplicateUiPolicy.DetailState.Empty, NasDuplicateUiPolicy.detailState(true, false, true))
    }
}
