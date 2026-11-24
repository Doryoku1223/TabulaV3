package com.liangqing.photos.app

/**
 * r201：冷启动 NAS 自动扫描的两道闸门 —— 网络 + 既有节流。
 *
 * 纯函数，单测不碰 Android；`ConnectivityManager` 的实际读值在 [NasAutoScanNetwork]。
 * 只约束「自动」这一条路径：用户手动点刷新 / 下拉刷新 / 后台 Worker 走各自的入口，
 * 一律不受这里的限制。
 */
object NasAutoScanPolicy {

    /**
     * 允许自动扫的条件：**非计费 WiFi** 或 **有 VPN 传输**。
     *
     * r775（用户拍板）：用户在外面用流量 + Tailscale 穿透回家内网，这时活动网络是「VPN、蜂窝底层」
     * （`hasWifiTransport=false`、`isMetered=true`）。只按 Wi-Fi 判会把这条常态路径挡掉，用户感觉
     * 「自动同步/核对在外面从不跑」。识别到 VPN 就放行。移动数据直连（无 VPN）、被标成计费的 WiFi、
     * 无网络仍跳过。
     */
    fun wifiAllows(hasWifiTransport: Boolean, isMetered: Boolean, hasVpnTransport: Boolean = false): Boolean =
        (hasWifiTransport && !isMetered) || hasVpnTransport

    /**
     * 首次必扫（lastScanAt=0）+ 沿用设置里的 15 分钟节流，外加 WiFi 约束。
     * 扫描失败不写 lastScanAt，所以首次/失败重试的语义由 [NasSyncViewModel.shouldAutoScan] 保持。
     */
    fun shouldAutoScan(
        intervalMinutes: Int,
        lastScanAtMillis: Long,
        nowMillis: Long,
        hasWifiTransport: Boolean,
        isMetered: Boolean,
        hasVpnTransport: Boolean = false
    ): Boolean {
        if (!wifiAllows(hasWifiTransport, isMetered, hasVpnTransport)) return false
        return NasSyncViewModel.shouldAutoScan(intervalMinutes, lastScanAtMillis, nowMillis)
    }
}
