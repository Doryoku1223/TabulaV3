package com.tabula.v3.data.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r201：冷启动本机深扫的「够新就跳过」判定。
 * 三条输入：扫没扫过、张数变没变、结论有多旧；另加池子空和时钟倒拨两个坑。
 */
class MediaFeatureScanPolicyTest {

    private val now = 1_800_000_000_000L
    private val sixHours = MediaFeatureScanPolicy.MAX_AGE_MILLIS

    private fun meta(scannedAt: Long, items: Int, hits: Int = 0) =
        MediaFeatureMeta(scannedAt, items, hits)

    private fun should(meta: MediaFeatureMeta?, items: Int, nowMillis: Long = now) =
        MediaFeatureScanPolicy.shouldAutoScan(meta, items, nowMillis)

    @Test fun `从没扫过_冷启动必扫`() {
        assertTrue(should(null, 13_342))
    }

    @Test fun `池子是空的_不扫_免得把上一轮结论冲成0项`() {
        assertFalse("没扫过但池子空，也不能扫", should(null, 0))
        assertFalse("扫过但池子空，更不能扫", should(meta(now - 1_000L, 13_342), 0))
    }

    @Test fun `媒体张数变了_必扫`() {
        assertTrue("新增了照片/视频", should(meta(now - 1_000L, 13_342), 13_343))
        assertTrue("删掉了一批", should(meta(now - 1_000L, 13_342), 12_000))
    }

    @Test fun `六小时内且张数没变_跳过`() {
        assertFalse(should(meta(now - 60_000L, 13_342), 13_342))
        assertFalse(should(meta(now - sixHours + 1, 13_342), 13_342))
    }

    @Test fun `刚好六小时_算过期_要重扫`() {
        assertTrue(should(meta(now - sixHours, 13_342), 13_342))
        assertTrue(should(meta(now - sixHours - 1, 13_342), 13_342))
    }

    @Test fun `系统时钟往回调_不能当成永久新鲜`() {
        assertTrue(should(meta(now + 86_400_000L, 13_342), 13_342))
    }

    @Test fun `上一轮扫出0项_下次开机要重试`() {
        assertTrue(should(meta(now - 1_000L, 0), 13_342))
    }

    @Test fun `保鲜期可配_短保鲜期到期就扫`() {
        assertFalse(should(meta(now - 30_000L, 13_342), 13_342, nowMillis = now))
        assertTrue(
            MediaFeatureScanPolicy.shouldAutoScan(
                meta(now - 30_000L, 13_342), 13_342, now, maxAgeMillis = 10_000L
            )
        )
    }
}
