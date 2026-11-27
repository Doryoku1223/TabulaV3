package com.tabula.v3.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * r231：分享这条链路的判断都在 ShareIntents 里，这里逐条钉住。
 * 重点是两个"看起来成功了"的坑：多文件时 ClipData 少给条目（收方静默少几张），
 * 以及图与视频混着分享时类型给窄了（收方按类型过滤丢掉另一类）。
 * 顺带一条写码规矩：KDoc 正文里不能出现通配 MIME 的字面量，那两个字符会提前闭合注释块。
 */
@RunWith(RobolectricTestRunner::class)
class ShareIntentsTest {

    private fun file(
        uri: String,
        mimeType: String? = null,
        isVideo: Boolean = false
    ) = ImageFile(
        id = 1L,
        uri = Uri.parse(uri),
        displayName = "IMG_0001.jpg",
        dateModified = 0L,
        size = 0L,
        width = 0,
        height = 0,
        bucketDisplayName = null,
        isVideo = isVideo,
        mimeType = mimeType
    )

    // ── 类型 ──

    @Test
    fun missingMimeFallsBackToSameFamilyWildcard() {
        assertEquals(IMAGE_WILDCARD, ShareIntents.targetOf(file("content://media/1")).type)
        assertEquals(VIDEO_WILDCARD, ShareIntents.targetOf(file("content://media/1", isVideo = true)).type)
    }

    @Test
    fun commonTypeKeepsSingleConcreteType() {
        val targets = listOf(ShareTarget(Uri.parse("content://m/1"), "image/heic"))
        assertEquals("image/heic", ShareIntents.commonType(targets))
    }

    @Test
    fun commonTypeWidensWithinOneFamily() {
        val targets = listOf(
            ShareTarget(Uri.parse("content://m/1"), "image/jpeg"),
            ShareTarget(Uri.parse("content://m/2"), "image/png")
        )
        assertEquals(IMAGE_WILDCARD, ShareIntents.commonType(targets))
    }

    /** 图与视频混着选，给图片类通配会让收方丢掉视频 —— 必须给全通配。 */
    @Test
    fun commonTypeGoesGenericWhenFamiliesMix() {
        val targets = listOf(
            ShareTarget(Uri.parse("content://m/1"), "image/jpeg"),
            ShareTarget(Uri.parse("content://m/2"), "video/mp4")
        )
        assertEquals(ANY_WILDCARD, ShareIntents.commonType(targets))
    }

    // ── 能不能分享 ──

    @Test
    fun onlyLocalSchemesAreShareable() {
        assertTrue(ShareIntents.isShareable(Uri.parse("content://media/external/images/media/7")))
        assertTrue(ShareIntents.isShareable(Uri.parse("file:///sdcard/a.jpg")))
        assertFalse("NAS 远端地址不能直接分享", ShareIntents.isShareable(Uri.parse("http://nas/a.jpg")))
        assertFalse("uris 为空那条已知情况", ShareIntents.isShareable(null))
    }

    // ── Intent 形状 ──

    @Test
    fun singleCarriesOneStreamWithReadGrant() {
        val target = ShareTarget(Uri.parse("content://media/external/images/media/7"), "image/jpeg")
        val send = ShareIntents.single(target)

        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/jpeg", send.type)
        assertTrue("必须带读授权，否则收方读不到",
            send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(target.uri, send.clipData?.getItemAt(0)?.uri)
        @Suppress("DEPRECATION")
        assertEquals(target.uri, send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
    }

    /** 多张时 ClipData 要包含每一条：只加 flags 的话除第一条以外都没授权，收方静默少几张。 */
    @Test
    fun multipleGrantsEveryUriThroughClipData() {
        val targets = (1..3).map { ShareTarget(Uri.parse("content://media/external/images/media/$it")) }
        val send = ShareIntents.multiple(targets)

        assertEquals(Intent.ACTION_SEND_MULTIPLE, send.action)
        assertEquals(3, send.clipData?.itemCount)
        assertEquals(
            listOf("content://media/external/images/media/1", "content://media/external/images/media/2",
                "content://media/external/images/media/3"),
            (0 until 3).map { send.clipData!!.getItemAt(it).uri.toString() }
        )
        @Suppress("DEPRECATION")
        assertEquals(3, send.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.size)
    }

    @Test
    fun chooserWrapsTheSendIntentWithOurTitle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val send = ShareIntents.single(ShareTarget(Uri.parse("content://media/external/images/media/7")))
        val chooser = ShareIntents.chooser(context, send)

        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        // task: i18n-tail-3：标题改断言「取自本 App 的资源键」，不再钉中文字面量。
        assertEquals(
            context.getString(R.string.share_chooser_title),
            chooser.extras?.getCharSequence(Intent.EXTRA_TITLE)
        )
        @Suppress("DEPRECATION")
        assertEquals(send.action, chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.action)
    }

    /** 出口那头的过滤：远端地址一条都不该进 targets（查看器不给按钮 + 这里再兜一层）。 */
    @Test
    fun remoteUrlsNeverPassTheGate() {
        assertFalse(ShareIntents.isShareable(Uri.parse("https://nas.example/a.jpg")))
        assertFalse(ShareIntents.isShareable(Uri.parse("http://10.0.2.2:8645/lqshare/a.jpg")))
    }
}
