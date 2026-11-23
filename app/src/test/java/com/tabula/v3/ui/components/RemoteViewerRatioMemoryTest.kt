package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r760（用户报障「NAS 独有上滑隔离，撤销后弹出的第二张照片小一圈」）。
 *
 * 现场：查看器的远端宽高比表挂在 `remember(viewerState)` 上 —— 一隔离就会把当前页从
 * 列表里摘掉，`viewerState` 变样，整张表被清空；而每个页面自己的 `aspectReported`
 * 早已置位、不会重报，于是比例跌回 1:1，页面被塞进正方形（实测 1080x2400 的竖图
 * 只剩 996x996 的框），照片就是「小一圈」。
 *
 * 表以条目 key 为键，留着旧条目无害；绝不能跟着列表重建。
 */
class RemoteViewerRatioMemoryTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `remote aspect table must survive list changes`() {
        val overlay = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        assertFalse(
            "宽高比表不许带 viewerState 之类的重建 key —— 隔离摘项会把整张表清空",
            overlay.contains("remember(viewerState) { mutableStateOf<Map<String, Float>>(emptyMap()) }")
        )
        assertTrue(
            "远端页仍要把解出的真实比例回报上来（按 key 记，不随列表重建）",
            overlay.contains("remoteRatios = remoteRatios + (pageRemote.key to ratio)")
        )
    }
}
