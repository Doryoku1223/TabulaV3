package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r842 护栏：回收站的「全选」。
 *
 * 由来：为了验证 P2-04，我在备用机上把 10 张测试图删进回收站，还原时发现回收站**没有全选** ——
 * 只能一条条长按 + 点还原。共享顶栏 `LqSelectionTopBar` 本来就支持全选，是 r750 当时本页没接。
 */
class RecycleBinSelectAllTest {

    private val src = File("src/main/java/com/tabula/v3/ui/screens/RecycleBinScreen.kt").readText()

    @Test
    fun `selection bar offers select all`() {
        assertTrue("要传 selectAllLabel", src.contains("selectAllLabel = selectAllLabel"))
        assertTrue("要传 onToggleSelectAll", src.contains("onToggleSelectAll = onToggleSelectAll"))
        // r879：文案迁进 strings.xml ⇒ 钉资源键（文案本体由 i18n 基线管）。
        assertTrue("选中数等于总数时显示取消全选", src.contains("R.string.common_deselect_all"))
        assertTrue("全选未选中时显示全选", src.contains("R.string.common_select_all"))
    }

    @Test
    fun `select all uses the same key as manual selection`() {
        // 手动点选用的是 it.key（见 StringDragSelectState 的 itemKey），全选必须同一口径，
        // 否则会出现「全选了但底部按钮说只选了 N 项」。
        assertTrue(
            "全选要用 it.key",
            src.contains("sortedImages.mapTo(HashSet()) { it.key }")
        )
        assertTrue("空列表不该进入全选分支", src.contains("sortedImages.isNotEmpty()"))
    }
}
