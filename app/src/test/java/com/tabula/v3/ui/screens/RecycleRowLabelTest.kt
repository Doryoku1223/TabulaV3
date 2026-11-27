package com.tabula.v3.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.tabula.v3.R

/**
 * r304（用户 2026-11-09 拍板）：回收站**列表**行副标题补「删除时间」，
 * 让字段组合向 NAS 清单的「… · 大小 · 时间」靠。宫格瓦片本来没有文字，
 * 列表比宫格多一项信息是既有事实，不算分歧。
 *
 * 另一个必须钉住的点：老账本迁移时给缺 `deletedAt` 的条目按插入顺序补 `index + 1`
 * （见 `RecycleBinManager` 的迁移分支），那是**假时间戳**。若照直格式化，
 * 界面会出现「1970-01-01 08:00」这种一眼假的删除时间。
 *
 * task: i18n-tail-3：类型名进资源 ⇒ 解析需要 Context，断言仍是同一条成句（行为没变）。
 */
@RunWith(RobolectricTestRunner::class)
class RecycleRowLabelTest {

    // i18n：文案已迁资源，期望值也必须从同一资源取（Robolectric 默认 en-US，写死中文会红）。
    private val photoLabel get() = context.getString(R.string.rrl_photo)
    private val videoLabel get() = context.getString(R.string.rrl_video)

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val shanghai = ZoneId.of("Asia/Shanghai")

    // 真实毫秒值由 python 现算（2026-11-08 13:58:00 +08），不手算。
    private val nov8 = 1794117480000L

    // 2026-01-02 03:04:00 +08
    private val jan2 = 1767294240000L

    @Test
    fun `照片副标题是大小_类型_删除时间`() {
        assertEquals(
            "414 B · $photoLabel · 11-08 13:58",
            RecycleRowLabel.subtitle(context, "414 B", false, nov8, shanghai)
        )
    }

    @Test
    fun `视频副标题同样带时间`() {
        assertEquals(
            "12 MB · $videoLabel · 01-02 03:04",
            RecycleRowLabel.subtitle(context, "12 MB", true, jan2, shanghai)
        )
    }

    @Test
    fun `没有删除时间时退回大小_类型`() {
        assertEquals("414 B · $photoLabel", RecycleRowLabel.subtitle(context, "414 B", false, 0L, shanghai))
    }

    @Test
    fun `老账本迁移补的假时间戳不显示`() {
        // 迁移分支给的是 1L / 2L / 3L…… 不是真实删除时刻。
        assertEquals("414 B · $photoLabel", RecycleRowLabel.subtitle(context, "414 B", false, 1L, shanghai))
        assertEquals("414 B · $videoLabel", RecycleRowLabel.subtitle(context, "414 B", true, 3L, shanghai))
    }

    @Test
    fun `两千年这条线上下分开处理`() {
        // 2000-01-01 00:00:00 +08 正好是边界：这一天起算真实时间。
        assertEquals(
            "414 B · $photoLabel · 01-01 00:00",
            RecycleRowLabel.subtitle(context, "414 B", false, 946656000000L, shanghai)
        )
        assertEquals(
            "414 B · $photoLabel",
            RecycleRowLabel.subtitle(context, "414 B", false, 946655999999L, shanghai)
        )
    }
}
