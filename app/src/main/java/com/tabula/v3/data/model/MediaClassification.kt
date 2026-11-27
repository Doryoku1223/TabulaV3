package com.tabula.v3.data.model

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * 媒体类型维度。
 *
 * 分两档是有意的：[isCheap] 为真的那些**查询时就能定**（MIME_TYPE 与 RELATIVE_PATH 都是 MediaStore
 * 的列，一次查询顺带拿到，零额外开销）；为假的那两类系统根本没有列，只能读文件内嵌元数据，
 * 必须走全库扫描 + 缓存，见 `MediaFeatureStore`。
 */
enum class MediaFilter {
    ALL,

    /**
     * 「图片」= 非视频，**包含** GIF、RAW、实况 —— 因为系统只有"照片表 / 视频表"这一刀是真的，
     * 再往下细分要么没列要么得扫。所以这里刻意不叫"照片"：叫照片会让人以为选了它就看不到动图，
     * 而实际上动图会在里面。界面标签用 [labelResOf] 统一取，别在 UI 里各写一份。
     */
    PHOTO,
    VIDEO,
    GIF,
    RAW,
    LIVE,
    SCREENSHOT,
    SCREEN_RECORDING,
    PANORAMA;

    val isCheap: Boolean
        get() = this != LIVE && this != SCREEN_RECORDING
}

/**
 * 一条媒体的深扫结论。`null` = 不知道，和 `false` 严格区分：
 * 筛选时"不知道"不能被当成"不是实况"，否则扫到一半的库会让实况项凭空消失。
 */
data class MediaFeature(
    val isLive: Boolean?,
    val isScreenRecording: Boolean?
) {
    companion object {
        val UNKNOWN = MediaFeature(null, null)
    }
}

/** 只读口：筛选器依赖它，不依赖缓存实现。 */
fun interface MediaFeatureLookup {
    fun lookup(uri: String): MediaFeature?

    companion object {
        /** 还没扫过（或没有缓存）时用这个：深扫类型一律不匹配，界面据此提示"需先扫描"。 */
        val NONE = MediaFeatureLookup { null }
    }
}

/**
 * 一条媒体在查询时就能确定的信号，外加深扫缓存补进来的两项。
 */
data class MediaSignals(
    val isVideo: Boolean,
    val mimeType: String?,
    val relativePath: String,
    val displayName: String,
    /** 还没扫过 / 扫不出来时为 null：宁可说"不知道"，也不要把"不知道"当成"不是实况"。 */
    val isLive: Boolean? = null,
    val isScreenRecording: Boolean? = null
)

object MediaClassification {

    /** 界面标签集中一处，避免"图片/照片"两种叫法在不同屏里并存。返回资源 id，由调用处 stringResource/getString 取词。 */
    // task: classification-collectionpages-i18n
    @StringRes
    fun labelResOf(filter: MediaFilter): Int = when (filter) {
        MediaFilter.ALL -> R.string.mc_all
        MediaFilter.PHOTO -> R.string.mc_photo
        MediaFilter.VIDEO -> R.string.mc_video
        MediaFilter.GIF -> R.string.mc_gif
        MediaFilter.RAW -> R.string.mc_raw
        MediaFilter.LIVE -> R.string.mc_live
        MediaFilter.SCREENSHOT -> R.string.mc_screenshot
        MediaFilter.SCREEN_RECORDING -> R.string.mc_screen_recording
        MediaFilter.PANORAMA -> R.string.mc_panorama
    }

    private val RAW_MIME_PREFIXES = listOf("image/x-", "image/vnd.")
    private val RAW_MIMES = setOf("image/dng", "image/arw", "image/cr2", "image/nef", "image/raf", "image/orf", "image/pef")

    /** 截图与全景没有列，只能靠路径与前缀。命中是可信的，**没命中不代表不是** —— 所以这两个只用于"包含"式筛选。 */
    private val SCREENSHOT_HINTS = listOf("screenshot", "screenshots/", "截屏", "截图")
    private val PANORAMA_HINTS = listOf("panorama", "pano/", "全景")

    fun matches(signals: MediaSignals, filter: MediaFilter): Boolean = when (filter) {
        MediaFilter.ALL -> true
        MediaFilter.PHOTO -> !signals.isVideo
        MediaFilter.VIDEO -> signals.isVideo
        MediaFilter.GIF -> signals.mimeType?.equals("image/gif", ignoreCase = true) == true
        MediaFilter.RAW -> isRaw(signals.mimeType)
        MediaFilter.SCREENSHOT -> containsAny(signals, SCREENSHOT_HINTS)
        MediaFilter.PANORAMA -> containsAny(signals, PANORAMA_HINTS)
        // 需要扫描结果，交给上层拿缓存补；这里没有信号可判，一律算不匹配而不是猜一个。
        MediaFilter.LIVE -> signals.isLive == true
        MediaFilter.SCREEN_RECORDING -> signals.isScreenRecording == true
    }

    fun isRaw(mimeType: String?): Boolean {
        val mime = mimeType?.lowercase() ?: return false
        return RAW_MIMES.any { mime.startsWith(it) } ||
            RAW_MIME_PREFIXES.any { mime.startsWith(it) } && !mime.contains("heic") && !mime.contains("jpeg")
    }

    private fun containsAny(signals: MediaSignals, hints: List<String>): Boolean {
        val haystack = (signals.relativePath + "/" + signals.displayName).lowercase()
        return hints.any { haystack.contains(it) }
    }
}
