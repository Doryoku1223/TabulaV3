package com.liangqing.photos.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashLogTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        CrashLog.clear(context)
    }

    /** 只报最外层包装异常等于没报 —— 真正的原因在 cause 链里。 */
    @Test
    fun renderChainWalksEveryCause() {
        val root = IllegalStateException("Geocoder backend not present")
        val middle = RuntimeException("reverse geocode failed", root)
        val outer = IllegalArgumentException("card metadata", middle)

        val text = CrashLog.renderChain(outer)

        assertTrue(text, text.contains("java.lang.IllegalArgumentException: card metadata"))
        assertTrue(text, text.contains("Caused by:"))
        assertTrue(text, text.contains("java.lang.RuntimeException: reverse geocode failed"))
        assertTrue("根因必须在最后", text.contains("java.lang.IllegalStateException: Geocoder backend not present"))
    }

    @Test
    fun renderChainIncludesStackFrames() {
        val text = CrashLog.renderChain(RuntimeException("boom"))

        assertTrue(text, text.contains("at com.liangqing.photos.app.CrashLogTest"))
    }

    /**
     * JDK 禁止自引用 cause（getCause 是 final，initCause(this) 直接抛异常），
     * 但两个异常互相 initCause 是合法的 —— 那会让追链循环无限转下去，
     * 结果就是这次崩溃什么痕迹都没留下。
     */
    @Test
    fun renderChainTerminatesOnACauseCycle() {
        val a = RuntimeException("cycle-a")
        val b = RuntimeException("cycle-b")
        a.initCause(b)
        b.initCause(a)

        val text = CrashLog.renderChain(a)

        assertTrue("必须截断并说明", text.contains("cause 链超过"))
        assertTrue(text, text.contains("cycle-a"))
    }

    @Test
    fun readReturnsNullBeforeAnyCrash() {
        assertNull(CrashLog.read(context))
    }

    /**
     * 诊断信息会被粘贴到聊天里给别人看，密码绝不能进去。
     * 这条是整个文件里最要紧的断言。
     */
    @Test
    fun diagnosticsNeverContainsThePassword() {
        NasPreferences(context).apply {
            endpoint = "http://192.168.6.110:5005"
            username = "13689098019"
            password = "Sup3rS3cretNAS"
            shareName = "sata11-13689098019"
        }

        val text = CrashLog.diagnostics(context)

        assertFalse("密码不得出现在诊断信息里", text.contains("Sup3rS3cretNAS"))
        assertTrue(text, text.contains("13689098019"))
        assertTrue("要能看出密码到底填没填，但不暴露内容", text.contains("(已设置，出于安全不导出)"))
        assertTrue("连接配置本身要保留，否则没法远程排查", text.contains("http://192.168.6.110:5005"))
        assertTrue(text, text.contains("临时备份/图片暂存/_liangqing_quarantine"))
    }

    @Test
    fun diagnosticsReportsUnsetPasswordDistinctly() {
        NasPreferences(context).password = ""

        assertTrue(CrashLog.diagnostics(context).contains("(未设置)"))
    }

    /**
     * "照片有 GPS 却读成 0"有两种完全不同的原因：照片真的没坐标，或者系统因为缺权限把它抹了。
     * 诊断里必须能一眼分辨，否则远程排查永远在错误的方向上找。
     */
    @Test
    @org.robolectric.annotation.Config(sdk = [33])
    fun diagnosticsReportsTheMediaLocationPermission() {
        val shadow = org.robolectric.Shadows.shadowOf(context)
        shadow.denyPermissions(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        val denied = CrashLog.diagnostics(context)
        assertTrue(denied, denied.contains("照片位置权限"))
        assertTrue(denied, denied.contains("未授予"))

        shadow.grantPermissions(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        val granted = CrashLog.diagnostics(context)

        assertTrue(granted, granted.contains("照片位置权限：已授予"))
    }

    /** 起一个真线程抛出去，让默认未捕获处理器（install 装的那个）真的跑一遍。 */
    private fun crashWith(error: Throwable) {
        CrashLog.install(context)
        var delivered = false
        val thread = Thread {
            delivered = true
            throw error
        }
        thread.start()
        thread.join()
        assertTrue("线程没跑起来，测试无效", delivered)
    }

    /**
     * 崩在启动路径上会把 App 变成砖：偏好里开关是开的，重开又立刻重跑同一段崩溃逻辑，
     * 用户连关于页都到不了、日志也复制不出来。这条钉住看门狗能把它救回来。
     */
    @Test
    fun watchdogDisablesLocationAfterCrashingWithItOn() {
        val prefs = com.tabula.v3.data.preferences.AppPreferences(context)
        prefs.showCardLocation = true
        crashWith(RuntimeException("geocoder blew up"))
        // 崩溃记录里必须真的出现地点解析的调用栈，才说明是它崩的。
        CrashLog.read(context) // 记录存在即可，下面按栈内容判断

        // 手工把调用栈补进去：crashWith 只写了异常本身。
        java.io.File(context.filesDir, "last-crash.txt").appendText(
            "\n    at com.tabula.v3.data.repository.CardPlaceResolver.resolve(CardPlaceResolver.kt:1)\n"
        )

        assertEquals(true, CrashLog.recoverUnbootableState(context))
        assertEquals("必须关掉，否则下次启动还是崩", false, prefs.showCardLocation)
        assertTrue("要留下说明，用户才知道是谁关的", CrashLog.read(context)!!.contains("启动看门狗"))
    }

    /**
     * 用户实测报过的坑：崩溃原因是视频封面 OOM（早已修好），看门狗却把「显示地点」无条件关掉，
     * 之后每次启动都再关一次 —— 功能看起来永远不生效，诊断里却是"无失败记录"。
     */
    @Test
    fun watchdogLeavesLocationAloneWhenTheCrashIsNotAboutLocation() {
        val prefs = com.tabula.v3.data.preferences.AppPreferences(context)
        prefs.showCardLocation = true
        crashWith(OutOfMemoryError("Failed to allocate a 80 byte allocation"))
        java.io.File(context.filesDir, "last-crash.txt").appendText(
            "\n    at androidx.compose.ui.platform.AndroidComposeViewAccessibilityDelegateCompat.checkForSemanticsChanges(Unknown:1)\n"
        )

        assertEquals(false, CrashLog.recoverUnbootableState(context))
        assertEquals("与地点无关的崩溃不该动这个开关", true, prefs.showCardLocation)
    }

    @Test
    fun watchdogHandlesTheSameCrashRecordOnlyOnce() {
        val prefs = com.tabula.v3.data.preferences.AppPreferences(context)
        prefs.showCardLocation = true
        crashWith(RuntimeException("geocoder blew up"))
        java.io.File(context.filesDir, "last-crash.txt").appendText(
            "\n    at com.tabula.v3.data.repository.CardPlaceResolver.resolve(CardPlaceResolver.kt:1)\n"
        )

        assertTrue(CrashLog.recoverUnbootableState(context))
        // 用户又把开关打开：同一份旧记录不能再把它关掉。
        prefs.showCardLocation = true
        assertEquals(false, CrashLog.recoverUnbootableState(context))
        assertEquals(true, prefs.showCardLocation)
    }

    @Test
    fun watchdogLeavesLocationAloneWhenItWasOff() {
        val prefs = com.tabula.v3.data.preferences.AppPreferences(context)
        prefs.showCardLocation = false
        crashWith(RuntimeException("something else"))

        assertEquals(false, CrashLog.recoverUnbootableState(context))
        assertEquals(false, prefs.showCardLocation)
    }

    @Test
    fun watchdogDoesNothingWithoutACrashRecord() {
        val prefs = com.tabula.v3.data.preferences.AppPreferences(context)
        prefs.showCardLocation = true

        assertEquals(false, CrashLog.recoverUnbootableState(context))
        assertEquals(true, prefs.showCardLocation)
    }

    /**
     * 私有 filesDir 不接 adb 读不出来，所以只要外部存储可用就必须同时落一份能拷走的。
     * Robolectric 默认把外置存储报成不可用，因此这里断言的是契约而不是具体落点：
     * 私有副本永远要有；外部可用时外部副本也必须有，不可用时路径要明说而不是静默。
     */
    @Test
    fun crashAlwaysHasAPrivateCopyAndAnExternalOneWhenStorageIsAvailable() {
        crashWith(RuntimeException("need a readable copy"))

        val private = CrashLog.read(context)
        assertTrue("私有副本是看门狗和界面显示的依据，必须存在", private != null)
        assertTrue(private!!.contains("need a readable copy"))

        val external = CrashLog.externalLogFile(context)
        if (external != null) {
            assertTrue("外部路径解析出来了就必须真落盘", external.exists())
            assertTrue(external.readText().contains("need a readable copy"))
        } else {
            assertEquals("不可用时要说明，不能返回一个假路径", "(外部存储不可用)", CrashLog.externalLogPath(context))
        }
    }
}
