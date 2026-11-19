package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r647：隔离前的父目录弱校验。口径全部朝「少搬」这一侧偏移 —— 判断不出来就原样放行，
 * 判错了也只是把疑似另一张照片的副本留在原处。
 */
class NasCopyScopeTest {

    @Test
    fun `只有一份副本时原样放行`() {
        val scoped = NasCopyScope.narrow(listOf("Backup/Albums/Camera/a.jpg"), listOf("DCIM/Camera/a.jpg"))

        assertEquals(listOf("Backup/Albums/Camera/a.jpg"), scoped.paths)
        assertTrue(scoped.heldBack.isEmpty())
    }

    @Test
    fun `读不到手机相对路径时原样放行`() {
        val paths = listOf("Backup/Albums/Camera/a.jpg", "Backup/Albums/WeChat/a.jpg")

        val scoped = NasCopyScope.narrow(paths, emptyList())

        assertEquals(paths, scoped.paths)
        assertTrue(scoped.heldBack.isEmpty())
    }

    @Test
    fun `父目录对上时只搬那一份其余保留`() {
        val paths = listOf("Backup/Albums/Camera/a.jpg", "Backup/Albums/WeChat/a.jpg")

        val scoped = NasCopyScope.narrow(paths, listOf("DCIM/Camera/a.jpg"))

        assertEquals(listOf("Backup/Albums/Camera/a.jpg"), scoped.paths)
        assertEquals(listOf("Backup/Albums/WeChat/a.jpg"), scoped.heldBack)
    }

    @Test
    fun `一份都对不上时原样放行`() {
        val paths = listOf("Backup/Albums/Camera/a.jpg", "Backup/Albums/WeChat/a.jpg")

        // 目录被改过名 / 备份工具换了目录层级 —— 拿不到归属证据，不做猜测。
        val scoped = NasCopyScope.narrow(paths, listOf("DCIM/BackupOld/a.jpg"))

        assertEquals(paths, scoped.paths)
        assertTrue(scoped.heldBack.isEmpty())
    }

    @Test
    fun `全部对得上时原样放行`() {
        val paths = listOf("Backup/Albums/Camera/a.jpg", "Backup/Albums/Camera/a (1).jpg")

        val scoped = NasCopyScope.narrow(paths, listOf("DCIM/Camera/a.jpg"))

        // 两份的父目录都是 Camera，没有可切的分歧（返回值按路径排序过）。
        assertEquals(paths.sorted(), scoped.paths)
        assertTrue(scoped.heldBack.isEmpty())
    }

    @Test
    fun `带尾巴的目录路径也能认出最后一段`() {
        assertEquals("Camera", NasCopyScope.folderOf("DCIM/Camera/"))
        assertEquals("Camera", NasCopyScope.folderOf("DCIM/Camera/IMG_0001.jpg"))
        assertNull(NasCopyScope.folderOf("IMG_0001.jpg"))
    }

    @Test
    fun `计划器真的会少搬一份并记账`() {
        val identity = Fixtures.identity("a.jpg")
        val base = Fixtures.baseline(nasPathsByIdentity = emptyMap(), phoneEntries = listOf(Fixtures.phone("a.jpg")))
        val observed = Fixtures.observed(
            // 本轮手机侧读不到这份了 ⇒ 镜像隔离；NAS 上有两份，只有 Camera 那份对得上。
            nasPathsByIdentity = mapOf(
                identity to setOf("Backup/Albums/Camera/a.jpg", "Backup/Albums/WeChat/a.jpg")
            ),
            phoneEntries = emptyList()
        )

        val policy = Fixtures.noGalleryGates(SyncPolicy.default())
            .copy(phoneDelete = PhoneDeletePolicy.MIRROR)
        val plan = SyncPlanner.plan(base, observed, policy)

        val action = plan.actions.filterIsInstance<SyncAction.MirrorPhoneDeletionToNas>().single()
        assertEquals(listOf("Backup/Albums/Camera/a.jpg"), action.nasPaths)
        assertEquals(1, plan.counts.nasCopiesHeldBack)
    }
}
