package com.tabula.v3.ui.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StringDragSelectStateTest {
    @Test
    fun dragSelect_addsItemsDuringDrag() {
        val items = listOf("a", "b")
        var selected = emptySet<String>()
        var entered = false
        val state = StringDragSelectState(
            items = { items },
            itemKey = { it },
            selectedIds = { selected },
            onSelectionChange = { selected = it },
            onEnterSelectionMode = { entered = true }
        )

        state.registerGridPosition(Offset.Zero)
        state.registerItemBounds("a", ItemBounds(0f, 0f, 100f, 100f))
        state.registerItemBounds("b", ItemBounds(120f, 0f, 220f, 100f))

        // r293：DOWN 只记起点，不激活拖选、不改选区（单击交给 onClick toggle）。
        state.onDragStart(Offset(10f, 10f), NoOpHaptic)
        assertEquals(emptySet<String>(), selected)

        // 手指真正跨到另一格才激活：补上起点 a，再加选 b。
        state.onDrag(Offset(150f, 10f), NoOpHaptic)
        assertTrue(entered)
        assertEquals(setOf("a", "b"), selected)
    }

    /**
     * r293：拖选改成「回退即取消」（用户拍板）。
     *
     * r292 的「只加选」是为了绕开「选区空自动退出多选」；现在统一改成不自动退出，
     * 就可以用路径栈实现同一轮里前进加选、原路回退撤销本轮新增。
     * 拖动前已选中的项不算本轮新增，回退不能动它。
     */
    /**
     * r293 设备实测（模拟器列表模式）：多选态下点一下**未选中**的项，
     * 父层 gridDragHandlerString 在 DOWN 时先把它加选，随后列表项 onClick 的
     * toggle 看到已选中又取消 ⇒ 净效果为零，「点选增加」失效。
     * 修法：父层只在手指真正跨到另一格时才激活拖选，同格内的单击完全交给 onClick。
     */
    @Test
    fun dragSelect_singleTapDoesNotTouchSelection() {
        val items = listOf("a", "b")
        var selected = emptySet<String>()
        var entered = false
        val state = StringDragSelectState(
            items = { items },
            itemKey = { it },
            selectedIds = { selected },
            onSelectionChange = { selected = it },
            onEnterSelectionMode = { entered = true }
        )

        state.registerGridPosition(Offset.Zero)
        state.registerItemBounds("a", ItemBounds(0f, 0f, 100f, 100f))
        state.registerItemBounds("b", ItemBounds(120f, 0f, 220f, 100f))

        // 一次单击 = down → 同位置的 move → end，父层不该改选区
        state.onDragStart(Offset(10f, 10f), NoOpHaptic)
        state.onDrag(Offset(10f, 10f), NoOpHaptic)
        state.onDragEnd()
        assertEquals(emptySet<String>(), selected)
        assertEquals(false, entered)
    }

    @Test
    fun dragSelect_rollsBackNewlyAddedButKeepsPresetSelection() {
        val items = listOf("a", "b", "c")
        var selected = setOf("a") // 拖动前已选中的项
        val state = StringDragSelectState(
            items = { items },
            itemKey = { it },
            selectedIds = { selected },
            onSelectionChange = { selected = it },
            onEnterSelectionMode = { }
        )

        state.registerGridPosition(Offset.Zero)
        state.registerItemBounds("a", ItemBounds(0f, 0f, 100f, 100f))
        state.registerItemBounds("b", ItemBounds(120f, 0f, 220f, 100f))
        state.registerItemBounds("c", ItemBounds(240f, 0f, 340f, 100f))

        state.onDragStart(Offset(10f, 10f), NoOpHaptic) // 从已选中的 a 起手，不该被清空
        assertEquals(setOf("a"), selected)
        state.onDrag(Offset(150f, 10f), NoOpHaptic) // 前进到 b
        state.onDrag(Offset(270f, 10f), NoOpHaptic) // 前进到 c
        assertEquals(setOf("a", "b", "c"), selected)
        state.onDrag(Offset(10f, 10f), NoOpHaptic) // 原路回到 a：撤销 b、c，保留 a
        assertEquals(setOf("a"), selected)
    }

    @Test
    fun dragSelect_reAdvanceAfterRollbackRestoresSelection() {
        val items = listOf("a", "b")
        var selected = emptySet<String>()
        val state = StringDragSelectState(
            items = { items },
            itemKey = { it },
            selectedIds = { selected },
            onSelectionChange = { selected = it },
            onEnterSelectionMode = { }
        )

        state.registerGridPosition(Offset.Zero)
        state.registerItemBounds("a", ItemBounds(0f, 0f, 100f, 100f))
        state.registerItemBounds("b", ItemBounds(120f, 0f, 220f, 100f))

        state.onDragStart(Offset(10f, 10f), NoOpHaptic)
        state.onDrag(Offset(150f, 10f), NoOpHaptic)
        state.onDrag(Offset(10f, 10f), NoOpHaptic) // 回到 a，撤销 b
        assertEquals(setOf("a"), selected)
        state.onDrag(Offset(150f, 10f), NoOpHaptic) // 再前进到 b，应重新加选
        assertEquals(setOf("a", "b"), selected)
    }
}

private object NoOpHaptic : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        // no-op for tests
    }
}
