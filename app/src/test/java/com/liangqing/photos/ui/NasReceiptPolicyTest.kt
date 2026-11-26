package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r877：钉住回执的**时长与可撤销性**。
 *
 * 这三个数字（6s / 4s / 3s）不是随手定的，各自连着一条真实 bug：
 * - 6s：隔离后要留出反应时间去点「撤销」；
 * - 4s：**必须比 UndoSnackbar 的 3s 长** —— 归档靠超时提交，先清掉回执就只入队不复制；
 * - 3s：撤销后的确认帧。
 *
 * 改这几个数字之前，先回 HANDOFF 看 r690 / r694 / r776 三段。
 */
class NasReceiptPolicyTest {

    @Test
    fun `dwell times match the historical decisions`() {
        assertEquals(6_000L, NasReceiptPolicy.dwellMs(NasReceiptKind.QUARANTINED))
        assertEquals(4_000L, NasReceiptPolicy.dwellMs(NasReceiptKind.CLASSIFIED))
        assertEquals(3_000L, NasReceiptPolicy.dwellMs(NasReceiptKind.UNDONE))
        assertEquals(2_500L, NasReceiptPolicy.dwellMs(NasReceiptKind.RECYCLED))
        assertEquals(2_500L, NasReceiptPolicy.dwellMs(NasReceiptKind.OTHER))
        assertEquals(2_500L, NasReceiptPolicy.dwellMs(NasReceiptKind.NONE))
    }

    @Test
    fun `classified must outlast the undo snackbar`() {
        // UndoSnackbar 是 3 秒（r781 起撤销窗口 6s，但胶囊本身 3s）；4s > 3s 才是安全区。
        assertTrue(
            "归类回执必须比 3000ms 长，否则超时提交归档那一步会被吞掉",
            NasReceiptPolicy.dwellMs(NasReceiptKind.CLASSIFIED) > 3_000L
        )
    }

    @Test
    fun `undoable only covers the three real undo paths`() {
        assertTrue(NasReceiptPolicy.undoable(NasReceiptKind.QUARANTINED))
        assertTrue(NasReceiptPolicy.undoable(NasReceiptKind.CLASSIFIED))
        assertTrue(NasReceiptPolicy.undoable(NasReceiptKind.RECYCLED))
        assertFalse("纯提示不该给撤销按钮", NasReceiptPolicy.undoable(NasReceiptKind.OTHER))
        assertFalse(NasReceiptPolicy.undoable(NasReceiptKind.UNDONE))
        assertFalse(NasReceiptPolicy.undoable(NasReceiptKind.NONE))
    }

    @Test
    fun `legacy text fallback still recognises chinese copy`() {
        assertEquals(NasReceiptKind.NONE, NasReceiptPolicy.fromLegacyText(null))
        assertEquals(NasReceiptKind.NONE, NasReceiptPolicy.fromLegacyText("  "))
        assertEquals(NasReceiptKind.UNDONE, NasReceiptPolicy.fromLegacyText("已撤销，这张没有归入图集。"))
        assertEquals(NasReceiptKind.CLASSIFIED, NasReceiptPolicy.fromLegacyText("已添加到「旅行」"))
        assertEquals(NasReceiptKind.RECYCLED, NasReceiptPolicy.fromLegacyText("已移入回收站"))
        assertEquals(NasReceiptKind.QUARANTINED, NasReceiptPolicy.fromLegacyText("已移入隔离区"))
        assertEquals(NasReceiptKind.OTHER, NasReceiptPolicy.fromLegacyText("范围已放大"))
    }

    @Test
    fun `english copy degrades to OTHER instead of crashing`() {
        // 这条钉住"改了语言也不会崩"：英文文案走兜底只会变成 OTHER（丢掉撤销按钮），
        // 但不会抛、不会把窗口时长算错成 6s。
        val en = NasReceiptPolicy.fromLegacyText("Moved to quarantine")
        assertEquals(NasReceiptKind.OTHER, en)
        assertEquals(2_500L, NasReceiptPolicy.dwellMs(en))
    }
}
