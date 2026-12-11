package com.tabula.v3.ui.state

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.repository.AlbumCleanupEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * r959：图集会话状态持有者的行为护栏。
 *
 * 只钉**能纯逻辑判断**的四条（不起界面、不碰真实照片）：
 * - 初始状态干净（不带着上一轮的图集 id 或图库态启动）；
 * - 每个写入入口只改自己那一个字段（搬错了最容易出现「改一个顺带改另一个」）；
 * - `refreshCleanupInfos` 的输入输出一一对应（长度与顺序照传进来的 albums，不排序、不去重）；
 * - 空列表要把清理信息清空，而不是留着上一轮。
 */
@RunWith(RobolectricTestRunner::class)
class AlbumSessionControllerTest {

    private lateinit var controller: AlbumSessionController

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        controller = AlbumSessionController(AlbumCleanupEngine.getInstance(app))
    }

    private fun album(id: String) = Album(id = id, name = id)

    @Test
    fun `初始状态是干净的`() {
        assertNull("启动时不该带着图集 id", controller.currentAlbumId)
        assertFalse("启动时不该是图库态", controller.isAlbumMode)
        assertTrue("启动时不该有清理信息", controller.cleanupInfos.isEmpty())
        assertFalse(controller.isCleanupMode)
        assertNull(controller.cleanupAlbum)
    }

    @Test
    fun `每个写入入口只改自己那一个字段`() {
        controller.openAlbum("a")
        assertEquals("a", controller.currentAlbumId)
        assertFalse("开图集不该顺带切图库态", controller.isAlbumMode)

        controller.enterAlbumMode()
        assertTrue(controller.isAlbumMode)
        assertEquals("enterAlbumMode 不该改图集 id", "a", controller.currentAlbumId)

        controller.updateAlbumMode(false)
        assertFalse("updateAlbumMode(false) 要能退回牌堆态", controller.isAlbumMode)
    }

    @Test
    fun `清理信息按传入的 albums 一一对应`() {
        val list = listOf(album("z"), album("a"), album("m"))

        controller.refreshCleanupInfos(list)

        assertEquals("长度要等于传进来的图集数", list.size, controller.cleanupInfos.size)
        assertEquals(
            "顺序要照传进来的顺序（不排序、不去重）",
            list.map { it.id },
            controller.cleanupInfos.map { it.album.id }
        )
    }

    @Test
    fun `空列表要把清理信息清空`() {
        controller.refreshCleanupInfos(listOf(album("a")))
        assertEquals(1, controller.cleanupInfos.size)

        controller.refreshCleanupInfos(emptyList())

        assertTrue("图集删光后不能留着上一轮的条目", controller.cleanupInfos.isEmpty())
    }
}
