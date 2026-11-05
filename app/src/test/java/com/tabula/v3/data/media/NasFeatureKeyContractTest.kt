package com.tabula.v3.data.media

import com.liangqing.photos.nas.NasLiveResolver
import com.liangqing.photos.nas.nasFeatureKey
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 探针结论的键契约。
 *
 * r196 实测过一次完整的失效链：写侧把结论按**裸 URL** 存进 `nas_content_feature`（库里 146 条都是裸 URL），
 * 读侧查的却是 `nasurl|<url>` —— 两边都"成功"，于是每次开机都把同一批尾部字节重拉一遍，
 * 而界面上照样显示"已入库"。这里把两侧对齐到同一个键，钉死这条链。
 */
class NasFeatureKeyContractTest {

    private val url = "http://10.0.2.2:8645/lqshare/Backup/Albums/IMG_20260902_200013.jpg"
    private val path = "/lqshare/Backup/Albums/IMG_20260902_200013.jpg"
    private val name = "IMG_20260902_200013.jpg"

    @Test
    fun `写侧用的键就是读侧查的键`() {
        val stored = nasFeatureKey(url)
        val resolver = NasLiveResolver(contentVerdicts = mapOf(stored to true))
        assertEquals(true, resolver.live(url, path, name, 2_600_000L))
        // 已经测过的条目不该再占探针名额，否则每次开机重拉一遍
        assertEquals(false, resolver.needsContentProbe(url, path, name, 2_600_000L))
    }

    @Test
    fun `裸 URL 存进去等于没存`() {
        val resolver = NasLiveResolver(contentVerdicts = mapOf(url to true))
        // 命名认不出、内容又"测过但不是"，却因为键对不上而查不到 —— 只能回到"不知道"
        assertEquals(null, resolver.live(url, path, name, 2_600_000L))
        assertEquals(true, resolver.needsContentProbe(url, path, name, 2_600_000L))
    }

    @Test
    fun `测过但不是的结论同样要拦住重复探测`() {
        val resolver = NasLiveResolver(contentVerdicts = mapOf(nasFeatureKey(url) to false))
        assertEquals(false, resolver.live(url, path, name, 2_600_000L))
        assertEquals(false, resolver.needsContentProbe(url, path, name, 2_600_000L))
    }
}
