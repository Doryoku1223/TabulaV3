package com.tabula.v3.ui.util

/** 一次 [DragSelectPathState.apply] 相对上一状态的增量。 */
data class DragSelectDelta(
    val added: Set<String>,
    val removed: Set<String>
) {
    val changed: Boolean get() = added.isNotEmpty() || removed.isNotEmpty()
}

/**
 * r293：拖选「回退即取消」的共享状态机。
 *
 * 两套浏览页（手机图集 / 回收站 / 相册瓦片用 [StringDragSelectState]，
 * NAS 四清单与隔离区用 MediaBrowser）共用这一份语义，避免两边漂移。
 *
 * 规则（用户 2026-11-08 拍板）：
 * - 手指前进到没走过的一格 → 加选，并记成「本轮新增」；
 * - **原路回退**到路径里已有的那一格 → 撤销它之后本轮新增的项；
 * - 拖动前就已选中的项不属于「本轮新增」，回退不会动它；
 * - 拖动期间选区减到空也不退出多选（由调用方保证，见各处注释）。
 *
 * ⚠️ 状态机**自己维护本轮选区快照**（[selection]），不每步回读外部 `selected`：
 * Compose 的 `rememberUpdatedState` 要等重组才更新，同一帧里连续几个 pointer 事件
 * 会一直读到旧值，增量 diff 就会算错、回退撤销失效。所以一轮只在 [begin] 时取一次外部真值。
 *
 * 刻意不依赖 Compose / Android，纯 JVM 可测。
 */
class DragSelectPathState {
    /** 手指经过的格子顺序；回到路径中已有的一格即视为「回退」。 */
    private val path = mutableListOf<String>()
    /** 本轮真正新加的项。拖动前就已选中的项不在这里，回退不会动它。 */
    private val addedThisDrag = mutableSetOf<String>()
    private var current = emptySet<String>()

    val steps: Int get() = path.size
    val head: String? get() = path.lastOrNull()
    val selection: Set<String> get() = current

    /** 一轮拖动开始：用外部真实选区初始化，此后不依赖重组。 */
    fun begin(selected: Set<String>) {
        path.clear()
        addedThisDrag.clear()
        current = selected
    }

    fun reset() {
        begin(emptySet())
    }

    /**
     * 手指落到 [itemId]（前进或原路回退），返回相对上一状态的增量。
     * 调用方把 [DragSelectDelta.added] / [DragSelectDelta.removed] 落到自己的多选状态里即可。
     */
    fun apply(itemId: String): DragSelectDelta {
        val before = current
        val pos = path.indexOf(itemId)
        val after = if (pos >= 0) {
            // 原路回退：把 pos 之后本轮新增的项一并撤销，路径截断到 pos+1。
            // 之后若再前进，这些项会重新被加选（回退 → 重做是可逆的）。
            val tail = path.subList(pos + 1, path.size).toList()
            path.subList(pos + 1, path.size).clear()
            val removed = tail.filter { addedThisDrag.remove(it) }
            if (removed.isEmpty()) before else before - removed.toSet()
        } else {
            path.add(itemId)
            if (itemId in before) {
                before
            } else {
                addedThisDrag.add(itemId)
                before + itemId
            }
        }
        current = after
        return DragSelectDelta(added = after - before, removed = before - after)
    }
}
