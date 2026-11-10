package com.tabula.v3.data.repository

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * r151：重置标签排序必须把使用记录一起清掉。
 *
 * 只清手动锁时，排序会走"无锁但有记录 → 按频率得分排"这条分支，
 * order 只当并列兜底 —— 重置当帧看起来生效，下一次刷新/重启就被频率顶回去。
 * 模拟器上已复现（A/B/C 三个相册：重置后立刻 A→B→C，重启又回到 C→B→A）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlbumUsageTrackerResetTest {

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    /**
     * 直接写文件播种，避免 recordUsage 的异步写盘和本测试的同步写盘抢时序。
     * r351：原来把时间戳硬编码成绝对毫秒值，`manualLocks` 的过期时间 1794308108000
     * = 2026-11-10 18:55，而 `hasAnyManualOrderLock()` 判的是 `it > now` ⇒ 到点后前置断言恒挂，
     * 是颗定时炸弹（本轮门禁首次踩到）。改成相对 now：锁在未来一天、记录在过去几小时。
     */
    private fun seedUsageFile() {
        val now = System.currentTimeMillis()
        val file = File(context.filesDir, "album_usage.json")
        file.writeText(
            """
            {
              "records": [
                {"albumId": "C-家人", "timestamp": ${now - 3_600_000L}},
                {"albumId": "B-旅行", "timestamp": ${now - 7_200_000L}},
                {"albumId": "A-老照片", "timestamp": ${now - 10_800_000L}}
              ],
              "manualLocks": {"C-家人": ${now + 86_400_000L}}
            }
            """.trimIndent()
        )
    }

    @Test
    fun resetClearsUsageRecordsAndLocksSoTheDefaultOrderSticks() = runBlocking {
        seedUsageFile()

        val tracker = AlbumUsageTracker(context)
        tracker.initialize()
        assertTrue("前置：应读到使用记录", tracker.getAlbumScores().isNotEmpty())
        assertTrue("前置：应读到手动锁", tracker.hasAnyManualOrderLock())

        tracker.clearAllUsageRecords()

        assertTrue("重置后不能再有频率得分", tracker.getAlbumScores().isEmpty())
        assertFalse("重置后不能再有手动锁", tracker.hasAnyManualOrderLock())

        // 落盘且同步：换一个实例重新读，记录不能复活。
        val reloaded = AlbumUsageTracker(context)
        reloaded.initialize()
        assertTrue("重启后也不能复活使用记录", reloaded.getAlbumScores().isEmpty())
        assertFalse("重启后也不能复活手动锁", reloaded.hasAnyManualOrderLock())
    }
}
