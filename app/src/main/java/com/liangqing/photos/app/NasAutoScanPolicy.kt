package com.liangqing.photos.app

/**
 * r201：冷启动 NAS 自动扫描的两道闸门 —— 网络 + 既有节流。
 *
 * 纯函数，单测不碰 Android；`ConnectivityManager` 的实际读值在 [NasAutoScanNetwork]。
 * 只约束「自动」这一条路径：用户手动点刷新 / 下拉刷新 / 后台 Worker 走各自的入口，
 * 一律不受这里的限制。
 */
object NasAutoScanPolicy {

    /** WiFi 且非计费网络才允许自动扫；移动数据、被标成计费的 WiFi、无网络一律跳过。 */
    fun wifiAllows(hasWifiTransport: Boolean, isMetered: Boolean): Boolean =
        hasWifiTransport && !isMetered

    /**
     * 首次必扫（lastScanAt=0）+ 沿用设置里的 15 分钟节流，外加 WiFi 约束。
     * 扫描失败不写 lastScanAt，所以首次/失败重试的语义由 [NasSyncViewModel.shouldAutoScan] 保持。
     */
    fun shouldAutoScan(
        intervalMinutes: Int,
        lastScanAtMillis: Long,
        nowMillis: Long,
        hasWifiTransport: Boolean,
        isMetered: Boolean
    ): Boolean {
        if (!wifiAllows(hasWifiTransport, isMetered)) return false
        return NasSyncViewModel.shouldAutoScan(intervalMinutes, lastScanAtMillis, nowMillis)
    }
}
