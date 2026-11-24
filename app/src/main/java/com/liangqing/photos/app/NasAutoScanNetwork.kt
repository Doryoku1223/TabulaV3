package com.liangqing.photos.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * r201：把 `ConnectivityManager` 的判定收成几个布尔，闸门那侧（[NasAutoScanPolicy]）才好单测。
 *
 * 只判「当前活动的网络」：自动扫描不负责等网络变好，跳过就等下次开 App 或用户手动刷新。
 */
object NasAutoScanNetwork {

    data class State(
        val hasWifiTransport: Boolean,
        val isMetered: Boolean,
        /**
         * r775（用户拍板）：是否有 VPN 传输（Tailscale / WireGuard 等穿透回家内网就是这一类）。
         *
         * 在外面用流量 + Tailscale 时，Android 报告的活动网络是「VPN、蜂窝底层」：
         * `hasWifiTransport=false` 且 `isMetered=true` —— 只按 Wi-Fi 判会把这种「其实连得回家里」
         * 的常态场景挡在门外。用户明确要求：识别到 VPN 就放行自动扫描/核对。
         */
        val hasVpnTransport: Boolean = false
    )

    fun current(context: Context): State {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return State(hasWifiTransport = false, isMetered = false)
        val network = manager.activeNetwork ?: return State(hasWifiTransport = false, isMetered = false)
        val caps = manager.getNetworkCapabilities(network)
            ?: return State(hasWifiTransport = false, isMetered = false)
        return State(
            hasWifiTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            // 没标 NOT_METERED 就按计费处理：用户把家里 WiFi 标成按流量时别自动打 PROPFIND。
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            // r775：VPN 传输（Tailscale 等）就是「在外面连回家里」的标志，允许自动扫描。
            hasVpnTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        )
    }
}
