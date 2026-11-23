package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r759（用户报障「从牌堆、浏览器打开视频，横版视频的进度条会遮挡视频，请放到视频下方，
 * 竖版视频进度条的位置就不动了」）。
 *
 * 收口点只有一个：`VideoPlayerSurface` —— 本地页与远端页（`SwipeableViewerOverlay` 两处调用）
 * 都渲染它，所以改这一处两边同时生效。这条测试钉住三件事：
 * ① 横版判定存在；② 横版控制栏是画面**外面的兄弟节点**（不是浮层）；③ 竖版保持 r675 的浮层口径。
 */
class VideoControlsPlacementTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun countOf(s: String, needle: String): Int {
        var i = 0
        var n = 0
        while (true) {
            val k = s.indexOf(needle, i)
            if (k < 0) return n
            n++
            i = k + needle.length
        }
    }

    @Test
    fun `landscape video puts the controls below the picture`() {
        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        assertTrue(
            "必须有横版/竖版分支（宽 > 高 = 横版）",
            sheet.contains("val isLandscapeVideo = videoAspect > 1f")
        )
        assertTrue(
            "横版的控制栏必须作为画面之后的兄弟节点渲染（不是叠在画面上的浮层）",
            sheet.contains("controlsBar(Modifier.fillMaxWidth())")
        )
        assertTrue(
            "横版要预留控制栏高度，否则画面与栏会一起挤出可用区",
            sheet.contains("VIDEO_CONTROLS_RESERVE")
        )
        // r761（用户报障「进度条显示/隐藏会让视频一上一下」）：占位必须恒定。
        assertTrue(
            "控制栏必须装在固定高的卡槽里：直接当 Column 子项会让栏一淡出就重新居中，画面上下跳",
            sheet.contains(".height(VIDEO_CONTROLS_RESERVE),")
        )
    }

    @Test
    fun `portrait video keeps the floating controls`() {
        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        assertTrue(
            "竖版维持 r675 拍板：控制栏浮在画面底部",
            sheet.contains("Modifier\n                        .align(Alignment.BottomCenter)\n                        .padding(bottom = controlsBottomInset)")
        )
    }

    @Test
    fun `local and remote viewers share the same player`() {
        val overlay = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        assertEquals(
            "本地页与远端页各一处 VideoPlayerSurface —— 只改一处会漏另一边",
            2,
            countOf(overlay, "VideoPlayerSurface(")
        )
        assertTrue(
            "两页都要把底部操作行高度传下去（横版栏与竖版浮层都靠它让位）",
            overlay.contains("controlsBottomInset = videoActionsInset")
        )
    }
}
