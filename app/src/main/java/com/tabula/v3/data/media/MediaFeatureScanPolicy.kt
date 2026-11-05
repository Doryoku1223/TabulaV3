package com.tabula.v3.data.media

/**
 * r201：冷启动要不要重扫本机「实况 / 屏幕录制」缓存。
 *
 * 纯函数，单测不碰 Android。判断只用三件事：有没有扫过、媒体张数变没变、结论有多旧。
 * 不读文件内容、不联网：深扫实测 13,342 项 711ms（真机 2.8 万项约 1.4–1.7s），
 * 但每次开 App 都白扫一遍也没必要，所以「够新就跳过」。
 *
 * 注意 [currentItemCount] 必须是**照片 + 视频都落地之后**的池子大小：
 * `MainActivity` 的 allImages 是先放照片、视频后台补入的两段加载，
 * 拿照片刚就绪的半截池子来扫，「屏幕录制」这类全视频类型会整批漏掉。
 */
object MediaFeatureScanPolicy {

    /** 结论保鲜期：6 小时。超过就重扫，不受张数是否变化影响。 */
    const val MAX_AGE_MILLIS: Long = 6 * 60 * 60 * 1000L

    fun shouldAutoScan(
        meta: MediaFeatureMeta?,
        currentItemCount: Int,
        nowMillis: Long,
        maxAgeMillis: Long = MAX_AGE_MILLIS
    ): Boolean {
        // 池子空时扫了只会把 meta 写成 0 项，反而把上一轮的结论冲掉 —— 等下一轮加载完再说。
        if (currentItemCount <= 0) return false
        if (meta == null) return true
        if (meta.scannedItems <= 0) return true
        if (currentItemCount != meta.scannedItems) return true
        val age = nowMillis - meta.scannedAt
        // 时钟被用户往回调时，不能把结论当成"还没过期"永久不扫。
        if (age < 0) return true
        return age >= maxAgeMillis
    }
}
