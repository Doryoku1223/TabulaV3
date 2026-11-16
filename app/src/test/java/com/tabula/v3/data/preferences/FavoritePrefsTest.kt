package com.tabula.v3.data.preferences

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * r565（收藏夹第一刀）：favoriteImageIds 偏好的读写往返。
 *
 * 钉三件事：
 * ① toggle 语义（加→含、再加不重复、再减→空）；
 * ② 持久化跨实例（新 AppPreferences 实例读得到——查看器关掉重开心形还在）；
 * ③ 默认空集（没收藏过的人读出来是空，不是 null 崩）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FavoritePrefsTest {

    private fun prefs() = AppPreferences(
        androidx.test.core.app.ApplicationProvider.getApplicationContext<Context>()
    )

    @Test
    fun `默认空集`() {
        assertTrue(prefs().favoriteImageIds.isEmpty())
    }

    @Test
    fun `toggle往返_加含再减空_重复加不涨`() {
        val p = prefs()
        p.favoriteImageIds = setOf("42")
        assertTrue("42" in p.favoriteImageIds)
        p.favoriteImageIds = p.favoriteImageIds + "42"
        assertEquals(1, p.favoriteImageIds.size)
        p.favoriteImageIds = p.favoriteImageIds - "42"
        assertFalse("42" in p.favoriteImageIds)
    }

    @Test
    fun `跨实例持久化`() {
        val writer = prefs()
        writer.favoriteImageIds = setOf("1", "2", "3")
        assertEquals(setOf("1", "2", "3"), prefs().favoriteImageIds)
    }
}
