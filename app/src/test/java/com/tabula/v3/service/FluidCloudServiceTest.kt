package com.tabula.v3.service

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * r916 行为测试：`FluidCloudService` 从「前台服务」改成「object 工具」之后，
 * 真正干活的只剩两步 —— `show()` 里 `notify()`、`hide()` 里 `cancel()`。
 *
 * 这些以前一条测试都没有，只有 `BatchProgressReminderTest`（源码字符串护栏）在管，
 * 它拦得住「别退回前台服务」，但拦不住「notify 的 id 改了 / 渠道参数被覆盖 /
 * hide 忘了 cancel」这类**改了照样编译通过、用户却收不到提醒**的回归。
 *
 * 沙箱里 `Build.MANUFACTURER == "robolectric"`，`supportsLiveCapsule()` 为 false，
 * 所以这里覆盖的是**通用通知通道**（小米 / 三星 / 原生走的那条）。
 * 胶囊通道（OPPO / OnePlus / realme）依赖 `MediaSessionCompat`，在 Robolectric 下
 * 行为不可靠，本类不覆盖 —— 那条路由 `BatchProgressReminderTest` 的分流护栏保证不被误用。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FluidCloudServiceTest {

    /** 常量写死：这两个 id 一变，用户的渠道设置与「同一条通知」的语义就全丢了。 */
    private val channelId = "tabula_fluid_cloud"
    private val notificationId = 1001

    private lateinit var app: Application
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Application>()

        // AppPreferences.getInstance() 是进程级单例：不重置会把上一条用例写入的
        // 开关 / 剩余张数带进来（Robolectric 同一沙箱内静态字段存活）。
        resetPreferencesSingleton()
        AppPreferences.getInstance(app).apply {
            fluidCloudEnabled = true
            pendingBatchRemaining = 0
        }

        // sdk 34 上 canNotify() 走 POST_NOTIFICATIONS 运行时权限，Robolectric 默认拒绝；
        // 不显式授权的话 show() 会在 notify() 之前就 return，所有断言都会假阴性。
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        manager = app.getSystemService(NotificationManager::class.java)
        manager.cancelAll()
    }

    private fun resetPreferencesSingleton() {
        AppPreferences::class.java
            .getDeclaredField("instance")
            .apply { isAccessible = true }
            .set(null, null)
    }

    private fun prefs() = AppPreferences.getInstance(app)

    private fun posted() = shadowOf(manager).getNotification(notificationId)

    private fun channel() = manager.getNotificationChannel(channelId)

    // ---------------------------------------------------------------- show

    /** 用例 #2 + #6：show() 必须真的发出一条 id=1001、渠道=tabula_fluid_cloud 的常驻通知。 */
    @Test
    fun `show 发出 id=1001、渠道=tabula_fluid_cloud 的通知`() {
        FluidCloudService.show(app, 7)

        assertNotNull("show() 必须真的 notify() 出一条通知，否则用户完全收不到提醒", posted())
        val n = posted()!!
        assertEquals("渠道 id 变了，用户已存的渠道设置（声音/震动/锁屏）就全丢了", channelId, n.channelId)
        assertEquals(
            "标题必须带剩余张数",
            app.getString(R.string.fcs_remaining_count, 7),
            n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        )
        assertEquals(Notification.CATEGORY_PROGRESS, n.category)
        assertTrue("必须是常驻通知（FLAG_ONGOING_EVENT）", (n.flags and Notification.FLAG_ONGOING_EVENT) != 0)
    }

    /**
     * 通用通道的形态：一个「继续」动作、没有进度条、不是 MediaStyle。
     * 任何一条破了，小米 / 三星上就会退回 r613 那个「像在放音乐」的媒体卡。
     */
    @Test
    fun `通用通道只有一个继续动作、不带进度条、不是 MediaStyle`() {
        FluidCloudService.show(app, 5)

        val n = posted()!!
        val actions = n.actions
        assertNotNull("通用通知必须挂一个「继续」动作", actions)
        assertEquals("只该有一个动作，多了会被当成播放器控件", 1, actions.size)
        assertEquals(
            app.getString(R.string.fcs_action_continue),
            actions[0].title.toString()
        )
        assertEquals(
            "正文只说动作，不要再重复应用名",
            app.getString(R.string.fcs_tap_continue_organizing),
            n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        )
        // 判"有没有确定进度条"要看**取值**，不是"key 在不在"：
        // NotificationCompat/框架会给 extras 写一个默认 EXTRA_PROGRESS（-1），
        // 所以 containsKey 恒真 —— 那样写出来是条永远红的断言，测不到任何东西。
        // setProgress(max, progress, false) 会把 EXTRA_PROGRESS 写成 >= 0 的值，这才是要拦的。
        // 判"有没有确定进度条"要看 **EXTRA_PROGRESS_MAX**，不是 EXTRA_PROGRESS、更不是 containsKey：
        //   · 平台 Builder 默认就会往 extras 写 EXTRA_PROGRESS=0、EXTRA_PROGRESS_MAX=0，所以 containsKey 恒真
        //   · NotificationManager 只在 progressMax > 0 时才画进度条（progress=0 且 max=0 = 没有进度条）
        // setProgress(max, progress, false) 才会把 max 写成 >0，这才是要拦的形态。
        assertTrue(
            "不画静止进度条：剩余张数不会实时刷新，进度条会让人以为整理卡住了",
            n.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) <= 0
        )
        assertFalse(
            "通用通道不许用 MediaStyle，小米/三星会把它渲染成音乐播放器",
            (n.extras.getString(Notification.EXTRA_TEMPLATE) ?: "").contains("MediaStyle")
        )
    }

    /** 连续 show 是「刷新同一条」，不是「再发一条」——否则通知栏会堆叠。 */
    @Test
    fun `重复 show 只刷新同一条通知，不叠加`() {
        FluidCloudService.show(app, 9)
        FluidCloudService.show(app, 4)

        assertEquals("同一个 id 只应存在一条通知", 1, shadowOf(manager).size())
        assertEquals(
            "后一次的张数必须覆盖前一次",
            app.getString(R.string.fcs_remaining_count, 4),
            posted()!!.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        )
    }

    // ------------------------------------------------------------- channel

    /** 用例 #1 前半：渠道不存在时按约定参数创建（Android 8+ 没渠道的通知会被直接丢弃）。 */
    @Test
    fun `首次 show 创建渠道，参数与约定一致`() {
        assertNull("前置条件：渠道尚未存在", channel())

        FluidCloudService.show(app, 3)

        assertNotNull("show() 必须先建渠道，否则通知发不出去", channel())
        val ch = channel()!!
        assertEquals(NotificationManager.IMPORTANCE_LOW, ch.importance)
        assertEquals(app.getString(R.string.fcs_channel_name), ch.name.toString())
        assertEquals(app.getString(R.string.fcs_channel_desc), ch.description)
        assertNull("纯展示型进度不发声", ch.sound)
        assertFalse(ch.shouldVibrate())
        assertFalse(ch.canShowBadge())
        assertEquals(Notification.VISIBILITY_PUBLIC, ch.lockscreenVisibility)
    }

    /**
     * 用例 #1 后半（r916 新加）：`ensureChannel()` 幂等 —— 渠道已存在就**一个字都不改**。
     *
     * ShadowNotificationManager.createNotificationChannel 对已存在的渠道会覆盖 name/description，
     * 所以「用户改过的名字还在」就等价于「没有第二次 createNotificationChannel」。
     */
    @Test
    fun `渠道已存在时 show 不再覆盖用户改过的参数`() {
        manager.createNotificationChannel(
            NotificationChannel(channelId, "用户改过的名字", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "用户改过的描述"
                enableVibration(true)
            }
        )

        FluidCloudService.show(app, 6)
        FluidCloudService.show(app, 2)

        val ch = channel()!!
        assertEquals("幂等破了：用户已存的渠道名被覆盖", "用户改过的名字", ch.name.toString())
        assertEquals("幂等破了：用户已存的渠道描述被覆盖", "用户改过的描述", ch.description)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, ch.importance)
        assertTrue("幂等破了：用户打开的振动被关掉", ch.shouldVibrate())
        assertNotNull("跳过建渠道不能连带跳过发通知", posted())
    }

    // ---------------------------------------------------------------- hide

    /** 用例 #3：hide() 必须 cancel 掉 id=1001，否则通知栏一直挂着过期的剩余张数。 */
    @Test
    fun `hide 撤掉通知`() {
        FluidCloudService.show(app, 8)
        assertNotNull("前置条件：通知已发出", posted())

        FluidCloudService.hide(app)

        assertNull("回到应用必须撤掉提醒", posted())
        assertEquals(0, shadowOf(manager).size())
    }

    /** 用例 #4：状态别残留 —— 否则下一次 show 之前读到的是上一批的数字。 */
    @Test
    fun `show 记录剩余张数，hide 归零`() {
        FluidCloudService.show(app, 11)
        assertEquals(11, prefs().pendingBatchRemaining)

        FluidCloudService.hide(app)
        assertEquals("状态残留会让下次显示错误的数字", 0, prefs().pendingBatchRemaining)
    }

    // -------------------------------------------------------------- 边界

    /** 用例 #5：remaining=0 直接不发（不是发一条「还剩 0 张」）。 */
    @Test
    fun `remaining=0 时不发通知也不建渠道`() {
        FluidCloudService.show(app, 0)

        assertNull("0 张没什么可提醒的", posted())
        assertEquals(0, shadowOf(manager).size())
        assertNull("提前返回，不该白建渠道", channel())
    }

    /** 开关默认关；关着就一个字都不写、一条都不发。 */
    @Test
    fun `开关关闭时不发通知、不写状态`() {
        prefs().fluidCloudEnabled = false

        FluidCloudService.show(app, 5)

        assertNull(posted())
        assertEquals(0, prefs().pendingBatchRemaining)
    }

    /** Android 13+ 没授权时 notify() 会被系统静默丢掉，这里不该假装发成功了。 */
    @Test
    fun `没有通知权限时不发通知`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        FluidCloudService.show(app, 5)

        assertNull(posted())
        assertEquals(0, shadowOf(manager).size())
    }
}
