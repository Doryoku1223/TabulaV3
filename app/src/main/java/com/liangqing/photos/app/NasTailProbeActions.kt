package com.liangqing.photos.app

import androidx.annotation.StringRes
import com.liangqing.photos.nas.NasLiveResolver
import com.liangqing.photos.nas.NasTailProbe
import com.liangqing.photos.nas.mapLimited
import com.liangqing.photos.nas.nasFeatureKey
import com.liangqing.photos.sync.NasOnlyItem
import com.tabula.v3.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// task: p1-7-tail-probe —— NAS「抽样内容探针」从 NasSyncViewModel 原位搬出。
//
// 边界为什么是这一个函数：`runTailProbe` 的回答是**一个独立问题** ——
// 「命名判不出的那些 jpg，尾部里到底有没有内嵌视频」。它的输入只有当前清单的 NAS 独有条目、
// 两个配置下游产物（URL / 认证头），输出只有一份 `TailProbeState` 与一批落库结论，
// 与扫描链、执行、清理都不共享写回。r930 拆完连接块后这六样依赖都已经有窄口，
// 所以这一块是现成的候选（见 docs/TODO.md P1-7）。
//
// 留在宿主的（刻意不搬）：
// ① `tailProbe` 这个 Compose 状态本身 —— 界面读 `vm.tailProbe`，宿主只做 getter/setter 转发；
// ② `currentBacklog` —— 三写不变式的读法，按调用时点取值（[TailProbeHost.nasOnly] 是 getter，
//    不是快照，搬出前后一致）。
//
// 这条窄口的意义：以前它绑在 `AndroidViewModel` 上，`MediaFeatureRepository` / `NasTailProbe`
// 都是直接拿的（要 Context / 网络 / Room），所以这块**零单测**。现在探针走 `probe` 注入、
// 结论落库走 [TailProbeFeatureStore]，命中/不是/拉不到三条分支与「拉不到不写不是」
// 都能在纯 JVM 里钉住，见 `NasTailProbeActionsTest`。

/**
 * task: p1-7-tail-probe —— 探针要读写的宿主面。
 *
 * 两个读（当前清单里的 NAS 独有条目、当前探针状态）+ 两个配置下游产物（URL / 认证头）
 * + 一个取文案 + 一个回写状态。为**这一块**单独定义，不把 ViewModel 递进来 ——
 * 单测里用假实现直接构造，不需要 Context / Room / SharedPreferences。
 */
internal interface TailProbeHost {
    /** 当前可用清单里的「NAS 独有」条目（缓存态也算，与 `currentBacklog` 同源）。 */
    val nasOnly: List<NasOnlyItem>

    /** 当前探针状态（判断「已经在跑」用）。 */
    val state: TailProbeState

    /** 配置的下游产物：某条 NAS 路径的完整 URL。 */
    fun urlFor(path: String): String

    /** 配置的下游产物：Basic 认证头（只留在内存里，绝不写日志）。 */
    fun authHeader(): String

    /** 取一条资源文案（宿主是 AndroidViewModel，资源通过回调注入，便于单测）。 */
    fun string(@StringRes id: Int, vararg args: Any): String

    /** 等价于宿主的 `tailProbe = next`。 */
    fun setState(next: TailProbeState)
}

/**
 * task: p1-7-tail-probe —— 结论缓存要读写的那一小面（`MediaFeatureRepository` 的替身）。
 *
 * 只暴露探针真正用到的三样：已测结论（决定谁还要测）、落库（写结论）、库路径（诊断日志）。
 */
internal interface TailProbeFeatureStore {
    /** 合成键（`nasurl|<url>`）→ 是否实况。已测过的不重复下载。 */
    val knownVerdicts: Map<String, Boolean>

    /** 落库并返回库里实际的条数（回执读的是这个数，不是「测到多少」）。 */
    suspend fun record(results: Map<String, Boolean>): Int

    /** 落库位置，只用于诊断日志（r196 实测「命中 63 项但表里 0 行」就是这么发现的）。 */
    val storePath: String
}

/**
 * task: p1-7-tail-probe —— NAS 抽样内容探针的完整动作。
 *
 * 从 [NasSyncViewModel] 原位搬出（r196 那一段）。**不是 ViewModel**：它不持有任何状态，
 * 只在 [run] 里起一个 Job，其余全走 [TailProbeHost] / [TailProbeFeatureStore]。
 *
 * 行为与搬出前逐行一致：已经在跑就不再起第二个；候选取「命名判不出 + 体积够大 + 没测过」
 * 的 jpg/jpeg 随机抽样；每个结论按 `nasFeatureKey(url)` 落库（**不能写裸 URL**，
 * 读侧查的是 `nasurl|` 前缀，r196 实测 147 条对不上）；拉不到（null）只计失败、
 * 不写「不是」，下次还能重测。
 */
internal class NasTailProbeActions(
    private val scope: CoroutineScope,
    private val host: TailProbeHost,
    private val features: TailProbeFeatureStore,
    /**
     * 拉尾部判定的实现。生产实现是 [NasTailProbe.verdict]（一次 Range GET，只认 206）；
     * 抽成构造参数是为了让三条结论分支能在纯 JVM 单测里跑（不需要真 NAS）。
     */
    private val probe: suspend (url: String, authHeader: String, sizeBytes: Long?) -> Boolean? =
        NasTailProbe::verdict,
    /** 诊断日志。生产写 logcat；单测里换成内存收集，免得 android.util.Log 在纯 JVM 里报未实现。 */
    private val log: (String) -> Unit = { android.util.Log.i("NasProbe", it) }
) {

    /**
     * 抽样内容探针：从「NAS 独有」里挑命名判不出、体积够大的 jpg/jpeg，随机取 [sampleSize] 项，
     * 每项只拉尾部 64 KB 找内嵌 MP4/QuickTime 头，结论写进缓存（含"测过但不是"，下次不再重复下载）。
     *
     * 返回 Job（搬出前是 Unit）只为让单测能 `join()`：界面侧的调用点照样当 Unit 用。
     * 已经在跑、或者没有候选时返回 null（没有 Job 可等）。
     */
    fun run(sampleSize: Int = 200): Job? {
        if (host.state.running) return null
        val resolver = NasLiveResolver(features.knownVerdicts)
        val candidates = host.nasOnly.filter { item ->
            val name = item.identity.key.substringBeforeLast('@')
            val path = item.paths.firstOrNull().orEmpty()
            resolver.needsContentProbe(host.urlFor(path), path, name, item.sizeBytes)
        }.shuffled().take(sampleSize)
        if (candidates.isEmpty()) {
            host.setState(
                TailProbeState(
                    note = host.string(R.string.nasx_probe_nothing)
                )
            )
            return null
        }
        host.setState(TailProbeState(running = true, total = candidates.size))
        return scope.launch {
            var done = 0
            var hits = 0
            var failed = 0
            val results = mutableMapOf<String, Boolean>()
            // 计数在这里直接累加是安全的：mapLimited 的 async 跑在调用方上下文（Main.immediate），
            // 四个任务只是交错、并不并行，下载本身在 NasTailProbe 内部切到 IO。
            mapLimited(candidates, limit = 4) { item ->
                val path = item.paths.firstOrNull().orEmpty()
                val url = host.urlFor(path)
                val verdict = probe(url, host.authHeader(), item.sizeBytes)
                done += 1
                // 键必须走 nasFeatureKey：读侧（NasLiveResolver）查的是 "nasurl|<url>"，
                // 这里以前直接写裸 URL，实测库里 147 条全对不上，等于每开一次 App 就重测一遍。
                val cacheKey = nasFeatureKey(url)
                when (verdict) {
                    true -> { hits += 1; results[cacheKey] = true }
                    false -> results[cacheKey] = false
                    // 拉不到 = 不知道，不写"不是"，下次还能重测
                    null -> failed += 1
                }
                host.setState(host.state.copy(done = done, hits = hits, failed = failed))
                Unit
            }
            val stored = features.record(results)
            // 回执要读回库里的条数，不能只报"测到多少"：r196 在模拟器上实测「命中 63 项」
            // 而 `nas_content_feature` 始终 0 行 —— 结论没落库，下次开机就白测一遍。
            log("wrote=${results.size} stored=$stored db=${features.storePath}")
            host.setState(
                host.state.copy(
                    running = false,
                    note = host.string(R.string.nasx_probe_head, done, hits) +
                        (if (failed > 0) host.string(R.string.nasx_probe_failed, failed) else "") +
                        host.string(R.string.nasx_probe_stored, stored) +
                        if (stored < results.size) host.string(R.string.nasx_probe_partial, results.size)
                        else host.string(R.string.nasx_note_end)
                )
            )
        }
    }
}
