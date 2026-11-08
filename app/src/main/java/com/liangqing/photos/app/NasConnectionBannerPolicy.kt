package com.liangqing.photos.app

import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.PathProbeReport

/**
 * r275（R274-V）：扫描后刷新连接横幅。
 *
 * 症状：NAS 同步页扫描成功后，顶部横幅仍挂着上一次探针的「连接失败」，必须点「重新检测」
 * 才变「已连接」——根因是 `scanAndPlan()` 从不写 `connectionStatus`。
 *
 * 扫描本身已有连通性证据，零额外请求就能刷新横幅：
 * - `probe == null` ⇔ 扫描没有任何问题（`scanAndPlan` 的既有约定）⇒ 配置的整棵树都被
 *   成功列出，等价于探针全 OK；
 * - `probe != null` ⇒ `scanAndPlan` 已经跑过 [com.liangqing.photos.nas.NasConnectivityProbe]，
 *   把结果喂给横幅即可。
 *
 * `fromProbe` 是 `testConnection()` 现有映射的逐字提取：reason/hint 文案一个字都不改，
 * 两个写点共用同一份映射，不再各写一份。
 */
object NasConnectionBannerPolicy {

    fun fromProbe(report: PathProbeReport, root: NasPath): ConnectionStatus {
        val failure = report.firstFailure
        return if (failure == null) {
            ConnectionStatus.Ok(root.value)
        } else {
            ConnectionStatus.Failed(
                reason = "${failure.path.value} · ${failure.outcome}",
                hint = when {
                    report.failedAtShareRoot ->
                        "共享根就不通：多半是共享名写错，或手机没连上家里的 WiFi。"
                    else -> "共享根能通，问题在更深的路径，检查「相册备份相对路径」。"
                }
            )
        }
    }

    /** probe == null ⇔ 扫描没有任何问题（scanAndPlan 的既有约定）。 */
    fun afterScan(root: NasPath, probe: PathProbeReport?): ConnectionStatus =
        if (probe == null) ConnectionStatus.Ok(root.value)
        else fromProbe(probe, root)
}
