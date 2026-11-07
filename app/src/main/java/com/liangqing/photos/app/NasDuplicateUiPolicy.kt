package com.liangqing.photos.app

/**
 * r272：NAS 同步页「NAS 内重复文件」展开行的交互语义（纯函数，可单测）。
 *
 * C3 验收实测的旧行为：首次点击只把右值从「只读报告」变成「6 组」，展开区整块不出现，
 * 要点第二次才看得到「6 组 · 可释放 584.2 MB」。两个成因：
 * ① 展开状态放在 Composable 局部 `remember`，异步盘点（`NasSyncViewModel.loadNasDuplicates`）
 *    引起的重组会把它弄丢；② 展开区条件写成 `expanded && !loading`，盘点期间整块隐藏。
 *
 * 现在展开状态由 ViewModel 持有（重组丢不了），这里只负责「要不要触发盘点」和「展开区该显示什么」。
 * Loading 必须有自己的可见状态，否则用户仍会以为点了没反应。
 */
object NasDuplicateUiPolicy {

    enum class DetailState {
        /** 收起，或该行不该显示详情。 */
        Hidden,

        /** 展开且正在盘点：显示占位文案，不能整块消失。 */
        Loading,

        /** 展开、盘点完成、快照里没有同大小 ≥1 MB 的重复文件。 */
        Empty,

        /** 展开、盘点完成、有组可列。 */
        Content
    }

    /** 点击这一行时是否要触发一次盘点。只有「收起→展开 + 还没数据 + 没在盘点」才需要。 */
    fun shouldLoadAfterToggle(wasExpanded: Boolean, groupsEmpty: Boolean, loading: Boolean): Boolean =
        !wasExpanded && groupsEmpty && !loading

    /** 展开区按当前状态分派，决定渲染哪一段。 */
    fun detailState(expanded: Boolean, loading: Boolean, groupsEmpty: Boolean): DetailState = when {
        !expanded -> DetailState.Hidden
        loading -> DetailState.Loading
        groupsEmpty -> DetailState.Empty
        else -> DetailState.Content
    }
}
