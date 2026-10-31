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

    /**
     * 全新安装（一个字段都没填）时 NAS 功能默认关闭：不该让不用 NAS 的人先看到一屏连接参数。
     */
    @Test
    fun nasFeatureDefaultsOffOnAFreshInstall() {
        assertEquals(false, prefs.nasSyncEnabled)
    }

    /**
     * 已经填过凭证的老用户升级后必须保持可用。否则一次版本更新就等于"功能消失"，
     * 而他根本没点过那个开关。
     */
    @Test
    fun nasFeatureStaysOnForUsersWhoAlreadyConfiguredIt() {
        prefs.username = "someone"
        prefs.password = "secret"

        assertEquals(true, prefs.nasSyncEnabled)
    }

    /** 点过开关就是显式的：此后不再按"填过凭证"推断，关掉也不会自己开回来。 */
    @Test
    fun explicitSwitchWinsOverTheInferredDefault() {
        prefs.username = "someone"
        prefs.password = "secret"
        prefs.nasSyncEnabled = false

        assertEquals(false, prefs.nasSyncEnabled)
    }

    /** 只填了账号没填密码不算配好 —— 半套凭证不该把功能打开。 */
    @Test
    fun partialCredentialsDoNotCountAsConfigured() {
        prefs.username = "someone"

        assertEquals(false, prefs.hasStoredCredentials)
        assertEquals(false, prefs.nasSyncEnabled)
    }

    /** 隔离区计数没读过时是 -1，界面据此不显示这个数字（而不是显示 0 项）。 */
    @Test
    fun quarantineCountStartsUnknown() {
        assertEquals(-1, prefs.quarantineCount)
    }
}
