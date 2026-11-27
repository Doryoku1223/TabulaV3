package com.liangqing.photos.nas

import com.tabula.v3.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r200 ⑤：后台扫描完成通知与「大批差异」第二条通知的文案/阈值。
 * 通知只由后台 Worker 发（前台用户正看着，不该被同一条消息打扰）。
 *
 * task: i18n-tail-3：文案迁进 `strings_i18n_tail2.xml` ⇒ 断言「资源键 + 参数」，
 * 并读 XML 校验模板仍带两侧总数与四类差异，原意不丢。
 */
class NasNotificationTextTest {

    private fun stringXml(name: String): String {
        val xml = File("src/main/res/values/strings_i18n_tail2.xml").readText()
        val match = Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)
        assertTrue("缺少资源键 $name", match != null)
        return match!!.groupValues[1]
    }

    @Test
    fun `差异总数是三类之和`() {
        assertEquals(0, NasNotificationText.diffCount(0, 0, 0))
        assertEquals(13, NasNotificationText.diffCount(5, 6, 2))
    }

    @Test
    fun `达到阈值才发第二条 临界值要包含`() {
        assertFalse(NasNotificationText.shouldNotifyLargeDiff(0))
        assertFalse(NasNotificationText.shouldNotifyLargeDiff(NasNotificationText.LARGE_DIFF_THRESHOLD - 1))
        assertTrue(NasNotificationText.shouldNotifyLargeDiff(NasNotificationText.LARGE_DIFF_THRESHOLD))
        assertTrue(NasNotificationText.shouldNotifyLargeDiff(300))
    }

    @Test
    fun `扫描完成文案带两侧总数与四类差异`() {
        val body = NasNotificationText.scanBody(
            nasTotal = 228, phoneTotal = 2563, aligned = 0,
            nasOnly = 228, phoneOnly = 2563, sizeMismatch = 0,
            outcomeLabel = "规模熔断"
        )

        assertEquals(R.string.nas_notif_scan_body, body.resId)
        assertEquals(
            listOf<Any>("规模熔断", 228, 2563, 0, 228, 2563, 0),
            body.args
        )

        val template = stringXml("nas_notif_scan_body")
        assertTrue(template.contains("NAS %2\$d 项"))
        assertTrue(template.contains("手机 %3\$d 项"))
        assertTrue(template.contains("对齐 %4\$d 项"))
        assertTrue(template.contains("NAS 独有 %5\$d"))
        assertTrue(template.contains("手机独有 %6\$d"))
    }

    @Test
    fun `大批差异标题带确切项数 不写模糊词`() {
        val title = NasNotificationText.largeDiffTitle(128)
        assertEquals(R.string.nas_notif_big_diff_title, title.resId)
        assertEquals(listOf<Any>(128), title.args)

        val body = NasNotificationText.largeDiffBody(128)
        assertEquals(R.string.nas_notif_big_diff_body, body.resId)
        assertEquals(listOf<Any>(128), body.args)
        assertTrue(stringXml("nas_notif_big_diff_title").contains("%1\$d"))
        assertTrue(stringXml("nas_notif_big_diff_body").contains("%1\$d"))
    }

    @Test
    fun `通知渠道固定 不随轮次变`() {
        assertEquals("liangqing_nas_scan", NasNotificationText.CHANNEL_ID)
        assertEquals(R.string.nas_notif_scan_title, NasNotificationText.scanTitleRes)
    }
}
