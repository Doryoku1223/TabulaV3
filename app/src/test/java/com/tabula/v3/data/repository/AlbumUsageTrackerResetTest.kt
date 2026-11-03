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

    /** 直接写文件播种，避免 recordUsage 的异步写盘和本测试的同步写盘抢时序。 */
    private fun seedUsageFile() {
        val file = File(context.filesDir, "album_usage.json")
        file.writeText(
            """
            {
              "records": [
                {"albumId": "C-家人", "timestamp": 1793708108000},
                {"albumId": "B-旅行", "timestamp": 1793704508000},
                {"albumId": "A-老照片", "timestamp": 1793697308000}
              ],
              "manualLocks": {"C-家人": 1794308108000}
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
