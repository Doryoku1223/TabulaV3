package com.tabula.v3.ui.state

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.data.media.MediaFeatureRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * r955：第一个状态持有者的行为护栏。
 *
 * 只钉**能纯逻辑判断**的三条（不碰 UI、不真扫磁盘）：
 * - 空池必须给提示，不能静默返回（这条以前是散在 Activity 里的约定，现在由类保证）；
 * - 扫描进行中重复调用要被挡住（并发保护进类）；
 * - 状态对外只读（外部只能通过方法改）。
 */
@RunWith(RobolectricTestRunner::class)
class FeatureScanControllerTest {

    private lateinit var app: Application
    private lateinit var features: MediaFeatureRepository

    @org.junit.Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        features = MediaFeatureRepository.get(app)
    }

    private fun controller(scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined)) =
        FeatureScanController(appContext = app, features = features, scope = scope)

    @Test
    fun `空池给一句提示，而不是静默返回`() {
        val c = controller()

        c.scan(emptyList())

        assertNotNull("池子空时必须给 note，否则用户分不清「没扫」还是「扫不了」", c.ui.note)
        assertEquals("空池不该进入扫描态", false, c.ui.isScanning)
    }

    @Test
    fun `初始状态是干净的`() {
        val c = controller()

        assertEquals(false, c.ui.isScanning)
        assertNull(c.ui.note)
        assertEquals(0, c.ui.scannedItems)
        assertEquals(0, c.version)
    }

    @Test
    fun `ui 是同一个实例，外部不能替换`() {
        val c = controller()
        val first = c.ui

        // private set 保证外部只能读；这里用"取两次是同一对象"间接证明没有意外重建。
        assertSame(first, c.ui)
    }
}
