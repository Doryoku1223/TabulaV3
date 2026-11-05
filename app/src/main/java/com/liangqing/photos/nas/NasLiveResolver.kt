package com.liangqing.photos.nas

import com.tabula.v3.data.media.NasMediaFeatureRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * NAS 内容探针结论的缓存键。
 *
 * 用**下载 URL** 而不是 MediaStore URI：「NAS 独有」那批条目在手机上根本没有副本，
 * 拿不到 URI，也就查不到本机那份 `media_feature` 表。URL 也是缩略图缓存一直在用的键，
 * 两处对齐，不用再造一个身份。
 */
fun nasFeatureKey(url: String) = "nasurl|$url"

/**
 * 一条 NAS 条目的「实况 / 屏幕录制」结论。
 *
 * 顺序：命名规则先判（零流量，实测这份 NAS 一下就能认出 10183 张 `MVIMG_*`）→
 * 命名判不出时看有没有内容级结论 → 两者都没有就是**不知道**（null）。
 * 最后这一步是硬要求：把"没测过"当成"不是"，用户筛「实况」时会看到"库里一条都没有"，
 * 而那只是我们还没下载过而已（这个坑在 spec 里记过：unknown 不能当 false）。
 */
class NasLiveResolver(private val contentVerdicts: Map<String, Boolean>) {

    fun live(url: String?, path: String, name: String, sizeBytes: Long?): Boolean? {
        val content = url?.let { contentVerdicts[nasFeatureKey(it)] }
        return NasMediaFeatureRules.live(path, name, content)
    }

    /** 远端没有「归属应用」这一列，录屏只认命名，认不出就说不知道。 */
    fun screenRecording(path: String, name: String): Boolean? =
        NasMediaFeatureRules.screenRecording(path, name)

    /** 值不值得为这条下载尾部：命名已经认出的不占名额，已经测过的也不重复测。 */
    fun needsContentProbe(url: String?, path: String, name: String, sizeBytes: Long?): Boolean {
        if (NasMediaFeatureRules.nameSaysLive(path, name)) return false
        if (!NasMediaFeatureRules.worthProbing(name, sizeBytes)) return false
        val key = url?.let { nasFeatureKey(it) } ?: return true
        return contentVerdicts[key] == null
    }
}

/**
 * 内容级探针：只拉文件**尾部** 64 KB 找内嵌的 MP4/QuickTime 头。
 *
 * 极空间支持 Range（实测 `bytes=0-1023` 回 206），所以这一段不会变成整份下载。
 * 拉不到 / 大小未知 / 服务器不认 Range → 返回 null（不知道），不返回"不是"。
 */
object NasTailProbe {

    suspend fun verdict(url: String, authHeader: String, sizeBytes: Long?): Boolean? =
        withContext(Dispatchers.IO) {
            val window = MotionPhotoTail.tailWindow(sizeBytes) ?: return@withContext null
            val tail = fetchRange(url, authHeader, window.first, window.second) ?: return@withContext null
            MotionPhotoTail.hasEmbeddedVideo(tail)
        }

    private fun fetchRange(url: String, authHeader: String, from: Long, length: Long): ByteArray? = try {
        val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", authHeader)
            setRequestProperty("Range", "bytes=$from-${from + length - 1}")
            connectTimeout = 8_000
            readTimeout = 20_000
        }
        try {
            val code = connection.responseCode
            if (code >= 400) null
            // 只认 206：服务器忽略 Range 时会回 200 + 整份文件，那种情况下不能把整份读进内存。
            else if (code != java.net.HttpURLConnection.HTTP_PARTIAL) null
            else connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    } catch (t: Throwable) {
        null
    }
}
