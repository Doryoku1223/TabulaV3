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

    /**
     * r922 查看器拆分后的四个文件。原来是一整个 `SwipeableViewerOverlay.kt`（2073 行），
     * 现在拆成：主体（~908）+ 本地页（572）+ 远端页（330）+ 顶栏等 chrome（303）。
     *
     * 这些护栏钉的是「全仓只许有 N 份」这类**跨文件不变量**，所以必须把所有分片都算进去。
     * 以后再加分片，只改这一个列表即可。
     */
    private val VIEWER_SOURCES = listOf(
        "com/tabula/v3/ui/components/SwipeableViewerOverlay.kt",
        "com/tabula/v3/ui/components/SwipeableImagePage.kt",
        "com/tabula/v3/ui/components/RemoteViewerPage.kt",
        "com/tabula/v3/ui/components/ViewerViewChrome.kt",
    )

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
    fun `video viewer page and close share one top bar`() {
        // r922：查看器拆成 4 个文件 —— 顶栏（VideoViewerTopBar）搬到 ViewerViewChrome.kt，
        // 两个页面各在自己文件里。护栏的意图不变（「关闭」全仓只许有一份），
        // 所以**跨文件求和**，不能只看单个文件（那样护栏只盖半边，正是这条要防的事）。
        val overlay = VIEWER_SOURCES.joinToString("\n") { source(it) }
        // r849（用户第二次报障「页码与关闭又错位；白底竖版视频看不清」）：
        // 上次 r763 只是把两个独立布局的高度差值调成 0，改任一边内距就重新错开。
        assertEquals(
            "「关闭」只该出现在顶栏里 —— 页面内再写一份就回到「两处数值对齐」的老路",
            1,
            // r903：「关闭」已迁资源（common_close），锚点改钉资源键。
            countOf(overlay, "text = stringResource(R.string.common_close)")
        )
        assertTrue(
            "页码与关闭必须在同一条横条里（唯一实现 VideoViewerTopBar）",
            // r922：搬到 ViewerViewChrome.kt 后 private → internal（跨文件调用必需），
            // 锚点跟着放宽可见性修饰符，但「唯一实现」这个意图不变。
            overlay.contains("fun VideoViewerTopBar(")
        )
        assertTrue(
            "顶栏要固定 44dp，页码与关闭才共享同一个垂直中心",
            overlay.contains(".statusBarsPadding()\n            .height(44.dp)")
        )
        assertTrue(
            "白底视频上白字要压得住：渐变至少 50% 黑",
            overlay.contains("Color.Black.copy(alpha = 0.55f)")
        )
        assertTrue(
            "页码与「关闭」都要有半透明胶囊底，否则白底竖版视频看不清",
            countOf(overlay, "RoundedCornerShape(50)") >= 2
        )
    }

    @Test
    fun `landscape video puts the controls below the picture`() {
        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        assertTrue(
            "必须有横版/竖版分支（宽 > 高 = 横版）",
            sheet.contains("val isLandscapeVideo = videoAspect > 1f")
        )
        // task: guardrail —— 原来三条都是文件级 contains：`VIDEO_CONTROLS_RESERVE` 出现 4 次
        // （常量、计算、扣高、卡槽），controlsBar 还有竖版分支。文件级判断无法区分「横版真的把栏
        // 放在画面后面」还是「竖版浮层那处存在」。现在只切横版分支，并检查**先后顺序**。
        val branchAt = sheet.indexOf("if (isLandscapeVideo) {")
        assertTrue("找不到横版分支（护栏要跟着改）", branchAt >= 0)
        val branchEnd = sheet.indexOf("} else {", branchAt)
        assertTrue("横版分支缺少 else 边界（护栏要跟着改）", branchEnd > branchAt)
        val landscape = sheet.substring(branchAt, branchEnd)

        val picture = landscape.indexOf("{ videoCanvas() }")
        val controls = landscape.indexOf("controlsBar(")
        assertTrue(
            "横版画面必须渲染在控制栏之前（当前 picture=$picture controls=$controls）",
            picture >= 0 && controls > picture
        )
        assertTrue(
            "横版控制栏必须装在固定高的卡槽里，且不能贴底浮在画面上",
            landscape.contains(".height(VIDEO_CONTROLS_RESERVE),") &&
                !landscape.contains(".align(Alignment.BottomCenter)")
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
        // r922：本地页 → SwipeableImagePage.kt、远端页 → RemoteViewerPage.kt。
        // 「各一处、只改一处会漏另一边」的意图不变 ⇒ 两个文件求和仍须 == 2。
        val overlay = VIEWER_SOURCES.joinToString("\n") { source(it) }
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
