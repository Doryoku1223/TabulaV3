package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r846（P1-03：播放器 VideoView → Media3 ExoPlayer）。
 *
 * 只钉**迁移后的结构**，不钉像素与文案 —— 观感回归靠设备实测，这里保证没人把旧解码栈悄悄带回来、
 * 也不会出现「只改卡片漏了查看器」或「远端鉴权/离屏释放被删」这类静默退化。
 */
class VideoPlaybackMigrationTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun allSources(): List<Pair<String, String>> =
        sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(sourceRoot()).path to it.readText() }
            .toList()

    @Test
    fun `platform VideoView is gone from production sources`() {
        // 不看裸词 "VideoView"（注释里还留着历史说明），只看真实的 import —— 回退一定会带回它。
        val offenders = allSources()
            .filter { (_, text) -> text.contains("import android.widget.VideoView") }
            .map { it.first }
        assertTrue("还有文件在用平台 VideoView：$offenders", offenders.isEmpty())
    }

    @Test
    fun `both playback surfaces share the same engine`() {
        val card = source("com/tabula/v3/ui/components/ImageCard.kt")
        assertTrue("牌堆卡片必须走共享引擎", card.contains("rememberVideoPlayback("))
        assertTrue("牌堆卡片必须用共享渲染面", card.contains("VideoRenderSurface("))
        assertTrue("卡片是自动循环的小窗：loop = true", card.contains("loop = true"))

        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        assertTrue("查看器必须走同一个引擎（只改一处会漏另一边）", sheet.contains("rememberVideoPlayback("))
        assertTrue("查看器必须用共享渲染面", sheet.contains("VideoRenderSurface("))
        // 查看器不能裁视频内容；卡片才是 ZOOM 盖满。
        assertTrue(
            "查看器要用 FIT（容器已按真实比例算尺寸，ZOOM 会在拿到比例前裁掉画面）",
            sheet.contains("AspectRatioFrameLayout.RESIZE_MODE_FIT")
        )
    }

    @Test
    fun `player view keeps the app's own control bar`() {
        val surface = source("com/tabula/v3/ui/components/VideoRenderSurface.kt")
        assertTrue(
            "PlayerView 自带控制栏必须关掉：它正是 r759 报障「进度条遮挡视频」的那条浮层",
            surface.contains("useController = false")
        )
        assertTrue(
            "卡片铺满靠 resizeMode=ZOOM，别再手写改 layoutParams",
            surface.contains("RESIZE_MODE_ZOOM")
        )
        // 两处播放面此前各写了一个"不碰触摸"的容器，合并后只留一份；重新分裂会让手势问题复发。
        assertEquals(
            "PassthroughFrame 只该有一份实现（它负责把触摸还给 Compose 手势识别器）",
            1,
            allSources().count { (_, text) -> text.contains("class PassthroughFrame(") }
        )
    }

    @Test
    fun `remote playback keeps the Authorization header`() {
        val engine = source("com/tabula/v3/ui/components/VideoPlaybackState.kt")
        assertTrue(
            "NAS 视频走 WebDAV，没有 Authorization 头会 401 —— 旧版靠 VideoView.setVideoURI(uri, headers)",
            engine.contains("DefaultHttpDataSource")
        )
        assertTrue("请求头必须是 Authorization", engine.contains("\"Authorization\" to authHeader"))
    }

    @Test
    fun `leaving the composition releases the player`() {
        val engine = source("com/tabula/v3/ui/components/VideoPlaybackState.kt")
        assertTrue(
            "离屏必须 release：否则下一张还在放上一段的声音（旧版是 stopPlayback）",
            engine.contains("player.release()")
        )
        assertTrue("释放要挂在 onDispose 上", engine.contains("onDispose {"))
    }

    @Test
    fun `opening the viewer stops the card player`() {
        // r927：牌堆引擎拆成两个文件（`CardStack.kt` = 入口/参数；`SwipeableCardStackContent.kt` = 手势/渲染本体），
        // 所以这里把整块引擎并起来读 —— 探针换到哪个文件都继续有效，但删了依旧会红。
        val stack = listOf(
            source("com/tabula/v3/ui/components/CardStack.kt"),
            source("com/tabula/v3/ui/components/SwipeableCardStackContent.kt"),
        ).joinToString("\n")
        // r847 实测：卡片播中点开大图，logcat 只有新 Init、没有旧 Release（两个实例共存）。
        assertTrue(
            "查看器是浮层、卡片不离屏，必须由牌堆主动把 videoPlaying 置 false",
            stack.contains("LaunchedEffect(p.viewerOpen)")
        )
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue(
            "牌堆要把查看器开关透传进来（viewerOpen = local.viewerState != null）",
            deck.contains("viewerOpen = local.viewerState != null")
        )
    }

    @Test
    fun `playing after the end restarts from the beginning`() {
        val engine = source("com/tabula/v3/ui/components/VideoPlaybackState.kt")
        // r846 设备实测（SM-G970U）：播到末尾后点播放键毫无反应，进度条钉在末尾。
        assertTrue(
            "STATE_ENDED 下点播放必须先 seekTo(0)，否则 play() 立刻又结束",
            engine.contains("if (current.playbackState == Player.STATE_ENDED) current.seekTo(0)")
        )
    }

    @Test
    fun `playback speed has the four agreed steps`() {
        val engine = source("com/tabula/v3/ui/components/VideoPlaybackState.kt")
        assertTrue(
            "用户 r846 拍板四档 0.5 / 1 / 1.5 / 2；顺序按「点一下加速」",
            engine.contains("listOf(1f, 1.5f, 2f, 0.5f)")
        )
        assertTrue("倍速要真的落到播放器上", engine.contains("setPlaybackSpeed(next)"))
        // 单按钮循环，不弹菜单：控制栏只有 30dp 高。
        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        assertTrue("查看器控制栏要有倍速按钮", sheet.contains("cycleSpeed()"))
        assertFalse("倍速不该退化成弹层菜单", sheet.contains("DropdownMenu"))
    }
}
