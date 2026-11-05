package com.tabula.v3.data.media

import com.tabula.v3.data.model.MediaSignals

/**
 * NAS 侧条目的「实况 / 屏幕录制」判定。
 *
 * 本机的结论只能按 MediaStore URI 查（`media_feature` 表存的就是 URI），而「NAS 独有」那批
 * 在手机上压根没有副本 —— 于是整批被判成"不知道"，**哪怕它的文件名就叫
 * `MVIMG_20250712_123456.jpg`**（实测这份 NAS 里有 10183 张这种）。
 * 这里把本机早就在用的那套命名/目录规则（[CheapFeatureHints]）用到远端条目上：
 * PROPFIND 已经把路径和文件名给我们了，所以这一半判定**零额外流量**。
 *
 * 三态沿用全应用那条老规矩：`null` = 不知道，筛选时不能当成"不是"
 * （否则"扫到一半的库"会让实况凭空消失，spec 里记过这个坑）。
 */
object NasMediaFeatureRules {

    /** 值不值得为这一项去拉尾部：小于这个体积的 jpg 基本装不下一段视频。 */
    const val MIN_PROBE_BYTES = 1_048_576L

    /** 只有静态图才可能是"带内嵌视频的实况"；视频与别的格式一律归到 png 那一档处理。 */
    private val IMAGE_SUFFIXES = listOf(".jpg", ".jpeg")

    fun nameSaysLive(path: String, name: String): Boolean =
        CheapFeatureHints.isLive(signals(path, name, isVideo = false))

    fun nameSaysScreenRecording(path: String, name: String): Boolean =
        CheapFeatureHints.isScreenRecording(signals(path, name, isVideo = true))

    fun isImageCandidate(name: String): Boolean = name.lowercase().let { n -> IMAGE_SUFFIXES.any { n.endsWith(it) } }

    /**
     * 实况三态。
     *
     * 顺序很重要：命名命中直接判"是"（零流量，也盖掉"内容探针没测过"的空档）；
     * 其次才用内容级结论；两者都没有、但这条确实是张 jpg/jpeg —— 给 `null`（不知道），
     * **不能**因为"没测过"就说它不是实况。只有明确不可能是实况的（png、视频、别的扩展名）才回 false。
     */
    fun live(path: String, name: String, contentVerdict: Boolean?): Boolean? = when {
        nameSaysLive(path, name) -> true
        contentVerdict != null -> contentVerdict
        isImageCandidate(name) -> null
        else -> false
    }

    /**
     * 屏幕录制：本机是靠「归属应用」那一列判的，远端**没有这一列**，命名不命中就只能说不知道。
     * 把它当成"不是录屏"是猜，而猜错的代价是用户筛不出自己的录屏。
     */
    fun screenRecording(path: String, name: String): Boolean? =
        if (nameSaysScreenRecording(path, name)) true else null

    /** 该不该为这一项跑内容探针（体积门槛 + 只有静态图值得拉）。 */
    fun worthProbing(name: String, sizeBytes: Long?): Boolean =
        isImageCandidate(name) && sizeBytes != null && sizeBytes >= MIN_PROBE_BYTES

    private fun signals(path: String, name: String, isVideo: Boolean) = MediaSignals(
        isVideo = isVideo,
        mimeType = null,
        relativePath = path,
        displayName = name
    )
}
