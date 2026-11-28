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
// 它只回答一个问题：「命名判不出的那些 jpg，尾部里到底有没有内嵌视频」。输入是当前清单的
// NAS 独有条目 + 配置的两个下游产物（URL / 认证头），输出是一份 TailProbeState 与一批落库结论，
// 与扫描链、执行、清理都不共享写回。
//
// 留在宿主的：`tailProbe` 这个 Compose 状态（界面读 `vm.tailProbe`，这里只回写）、
// `currentBacklog`（按调用时点取值，[TailProbeHost.nasOnly] 是 getter 不是快照）。
//
// 以前这块绑在 AndroidViewModel 上（直接拿 Room + 网络），所以零单测；现在探针与落库
// 都走构造参数，命中 / 不是 / 拉不到三条分支都能在纯 JVM 里钉住，见 `NasTailProbeActionsTest`。

/** 探针要读写的宿主面：当前 NAS 独有条目、当前状态、配置的下游产物、取文案、回写状态。 */
internal interface TailProbeHost {
    /** 当前可用清单里的「NAS 独有」条目（缓存态也算，与宿主 `currentBacklog` 同源）。 */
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

/** 结论缓存要读写的那一小面（`MediaFeatureRepository` 的替身）。 */
internal interface TailProbeFeatureStore {
    /** 合成键（`nasurl|<url>`）→ 是否实况。已测过的不重复下载。 */
    val knownVerdicts: Map<String, Boolean>

    /** 落库并返回库里实际的条数（回执读的是这个数，不是「测到多少」）。 */
    suspend fun record(results: Map<String, Boolean>): Int

    /** 落库位置，只用于诊断日志（r196「命中 63 项但表里 0 行」就是这么发现的）。 */
    val storePath: String
}

/**
 * task: p1-7-tail-probe —— NAS 抽样内容探针的完整动作。
 *
 * **不是 ViewModel**：不持有状态，只在 [run] 里起一个 Job，其余全走 [TailProbeHost] /
 * [TailProbeFeatureStore]。行为与搬出前逐行一致。
 */
internal class NasTailProbeActions(
    private val scope: CoroutineScope,
    private val host: TailProbeHost,
    private val features: TailProbeFeatureStore,
    /** 拉尾部判定。生产实现是 [NasTailProbe.verdict]（一次 Range GET，只认 206）。 */
    private val probe: suspend (url: String, authHeader: String, sizeBytes: Long?) -> Boolean? =
        NasTailProbe::verdict,
    /** 诊断日志。生产写 logcat；单测换成内存收集（纯 JVM 里 android.util.Log 是桩）。 */
    private val log: (String) -> Unit = { android.util.Log.i("NasProbe", it) }
) {

    /**
     * 抽样内容探针：从「NAS 独有」里挑命名判不出、体积够大的 jpg/jpeg，随机取 [sampleSize] 项，
     * 每项只拉尾部 64 KB 找内嵌 MP4/QuickTime 头，结论写进缓存（含「测过但不是」，下次不再重复下载）。
     *
     * 返回 Job 只为让单测能 `join()`，界面侧照样当 Unit 用；已经在跑或没有候选时返回 null。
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
            host.setState(TailProbeState(note = host.string(R.string.nasx_probe_nothing)))
            return null
        }
        host.setState(TailProbeState(running = true, total = candidates.size))
        return scope.launch {
            var done = 0
            var hits = 0
            var failed = 0
            val results = mutableMapOf<String, Boolean>()
            // 计数直接累加是安全的：mapLimited 的 async 跑在调用方上下文（Main.immediate），
            // 四个任务只是交错、并不并行，下载本身在 NasTailProbe 内部切到 IO。
            mapLimited(candidates, limit = 4) { item ->
                val url = host.urlFor(item.paths.firstOrNull().orEmpty())
                val verdict = probe(url, host.authHeader(), item.sizeBytes)
                done += 1
                // 键必须走 nasFeatureKey：读侧（NasLiveResolver）查的是 "nasurl|<url>"，
                // 写裸 URL 时实测库里 147 条全对不上，等于每开一次 App 就重测一遍。
                when (verdict) {
                    true -> {
                        hits += 1
                        results[nasFeatureKey(url)] = true
                    }
                    false -> results[nasFeatureKey(url)] = false
                    // 拉不到 = 不知道，不写「不是」，下次还能重测
                    null -> failed += 1
                }
                host.setState(host.state.copy(done = done, hits = hits, failed = failed))
            }
            // 回执读的是库里的条数，不是「测到多少」：r196 实测「命中 63 项」而表里始终 0 行。
            val stored = features.record(results)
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
