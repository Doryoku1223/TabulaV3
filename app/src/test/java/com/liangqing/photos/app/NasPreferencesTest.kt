package com.liangqing.photos.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NasPreferencesTest {

    private lateinit var prefs: NasPreferences

    @Before
    fun setUp() {
        prefs = NasPreferences(ApplicationProvider.getApplicationContext<Application>())
        prefs.shareName = "sata11-13689098019"
        prefs.photosBackupRelativePath = "网盘备份/手机/diting/diting相册备份"
    }

    /**
     * 隔离区默认必须落在相册备份目录**之外**。放进去会被极空间相册重新索引，
     * "已隔离"的照片又会出现在相册里 —— 用户实测后手动把目录搬了出来。
     */
    @Test
    fun quarantineRootDefaultsOutsideTheBackupRoot() {
        val photosRoot = prefs.configuredPhotosRoot()!!
        val quarantineRoot = prefs.configuredQuarantineRoot()!!

        assertEquals(
            "/sata11-13689098019/临时备份/图片暂存/_liangqing_quarantine",
            quarantineRoot.value
        )
        assertEquals(
            "隔离区不能落在相册备份目录里面",
            false, quarantineRoot.startsWith(photosRoot)
        )
    }

    @Test
    fun quarantineRootFollowsUserEditedPath() {
        prefs.quarantineRelativePath = "/别处/暂存/_liangqing_quarantine/"

        assertEquals("/sata11-13689098019/别处/暂存/_liangqing_quarantine", prefs.configuredQuarantineRoot()!!.value)
    }

    /** 清空输入框不能让 MOVE 目标变成不确定 —— 退回旧位置，而不是 null 或共享根。 */
    @Test
    fun blankQuarantinePathFallsBackToTheLegacyLocationUnderTheBackupRoot() {
        prefs.quarantineRelativePath = "   "

        assertEquals(
            "/sata11-13689098019/网盘备份/手机/diting/diting相册备份/_liangqing_quarantine",
            prefs.configuredQuarantineRoot()!!.value
        )
    }

    @Test
    fun nothingResolvesWithoutAShareName() {
        prefs.shareName = "  "

        assertEquals(null, prefs.configuredPhotosRoot())
        assertEquals(null, prefs.configuredQuarantineRoot())
    }
}
