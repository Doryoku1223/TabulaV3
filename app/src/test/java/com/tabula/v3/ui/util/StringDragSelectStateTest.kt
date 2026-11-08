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

        state.onDragStart(Offset(10f, 10f), NoOpHaptic)
        assertTrue(entered)
        assertEquals(setOf("a"), selected)

        state.onDrag(Offset(150f, 10f), NoOpHaptic)
        assertEquals(setOf("a", "b"), selected)
    }

    /**
     * r292：拖选改成「只加选」。
     *
     * 旧语义是「起点已选中 → 取消它」；但从已选中的那张起手拖会把选区清空，
     * 而页面在多选模式下选区为空时会自动退出多选 —— 用户看到的就是「一拖就没反应」。
     * 单项取消仍走点击 toggle，拖动只做累加，行为可预期。
     */
    @Test
    fun dragSelect_keepsSelectionWhenStartItemAlreadySelected() {
        val items = listOf("a")
        var selected = setOf("a")
        val state = StringDragSelectState(
            items = { items },
            itemKey = { it },
            selectedIds = { selected },
            onSelectionChange = { selected = it },
            onEnterSelectionMode = { }
        )

        state.registerGridPosition(Offset.Zero)
        state.registerItemBounds("a", ItemBounds(0f, 0f, 100f, 100f))

        state.onDragStart(Offset(10f, 10f), NoOpHaptic)
        assertEquals(setOf("a"), selected)
    }
}

private object NoOpHaptic : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        // no-op for tests
    }
}
