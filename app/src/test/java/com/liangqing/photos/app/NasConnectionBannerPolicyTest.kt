package com.liangqing.photos.app

import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.PathProbeReport
import com.liangqing.photos.nas.PathProbeStep
import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * r275（R274-V）：NAS 同步页扫描成功后，顶部连接横幅仍挂着上一次探针的「连接失败」，
 * 必须点「重新检测」才变「已连接」——根因是 scanAndPlan() 从不写 connectionStatus。
 *
 * 这里钉住的是**横幅刷新语义**（纯函数，与 Compose 重组无关）：
 * 扫描本身已有连通性证据——scanProblems 为空 ⇒ 整棵树都列成功 ⇒ 等价于探针全 OK；
 * 非空 ⇒ scanAndPlan 已跑过 NasConnectivityProbe，把结果喂给横幅即可，零额外请求。
 * 文案必须与 testConnection() 现有映射逐字一致。
 */
class NasConnectionBannerPolicyTest {

    private val root = NasPath.of("/share/相册备份")

    private fun step(path: String, outcome: String) = PathProbeStep(NasPath.of(path), outcome)

    private fun report(vararg steps: PathProbeStep) =
        PathProbeReport(steps.toList(), steps.firstOrNull { it.outcome != PathProbeReport.OK })

    @Test
    fun `核心回归_成功扫描清掉旧的失败横幅`() {
        assertEquals(
            ConnectionStatus.Ok(root.value),
            NasConnectionBannerPolicy.afterScan(root, null)
        )
    }

    @Test
    fun `共享根失败给共享根文案`() {
        val failed = report(step("/share", "404"), step("/share/相册备份", "ok"))
        val status = NasConnectionBannerPolicy.fromProbe(failed, root)
        assertEquals(ConnectionStatus.Failed::class, status::class)
        val f = status as ConnectionStatus.Failed
        assertEquals("/share · 404", f.reason)
        // task: i18n-pure —— 纯函数改成给资源键，文案由 UI 层解析；这里钉「选对了哪条提示」。
        assertNull(f.hint)
        assertEquals(R.string.nasx_banner_hint_share_root, f.hintRes)
    }

    @Test
    fun `更深层失败给路径文案`() {
        val failed = report(step("/share", "ok"), step("/share/相册备份", "500"))
        val f = NasConnectionBannerPolicy.fromProbe(failed, root) as ConnectionStatus.Failed
        assertEquals("/share/相册备份 · 500", f.reason)
        assertNull(f.hint)
        assertEquals(R.string.nasx_banner_hint_deeper_path, f.hintRes)
    }

    @Test
    fun `探针全OK等价已连接`() {
        val ok = report(step("/share", "ok"), step("/share/相册备份", "ok"))
        assertEquals(ConnectionStatus.Ok(root.value), NasConnectionBannerPolicy.fromProbe(ok, root))
    }

    @Test
    fun `afterScan与fromProbe对失败探针等价`() {
        val failed = report(step("/share", "timeout"))
        assertEquals(
            NasConnectionBannerPolicy.fromProbe(failed, root),
            NasConnectionBannerPolicy.afterScan(root, failed)
        )
    }
}
