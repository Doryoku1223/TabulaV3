package com.liangqing.photos.app

import com.liangqing.photos.index.MediaIndexRepository
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.NasScanner
import com.liangqing.photos.phone.PhoneMediaSource
import com.liangqing.photos.sync.BacklogPlanner
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.ExecutionReport
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.ScanRun
import com.liangqing.photos.sync.SyncBaseline
import com.liangqing.photos.sync.SyncExecutor
import com.liangqing.photos.sync.SyncPlan
import com.liangqing.photos.sync.SyncPlanner
import com.liangqing.photos.sync.SyncPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class ProposedSync(
    val scanId: Long,
    /** 与 `observed` 成对保存：rebase 必须作用于用户当时看到的那一份基线，不能重读。 */
    val baseline: SyncBaseline,
    val observed: ObservedState,
    val plan: SyncPlan,
    val backlog: BacklogReport,
    val nasMediaFiles: Int,
    val phoneEntries: Int,
    val scanProblems: List<String>,
    /** 本轮实际 PROPFIND 过的目录数 / 因 mtime 未变被跳过的目录数。界面上要能看出这次是真扫还是抄上次。 */
    val nasDirectoriesVisited: Int = 0,
    val nasDirectoriesPruned: Int = 0,
    /** 本轮被 mtime 剪掉的目录名单：界面要能展开核对，只给「跳过 N 个」不够。 */
    val prunedDirectories: List<String> = emptyList()
) {
    val isTrusted: Boolean get() = scanProblems.isEmpty() && plan.abort == null
}

/**
 * 一轮同步的编排：扫描 → 规划 → （用户确认后）执行。
 *
 * 完整性只由 [ObservedState.scanRun] 的 `complete` 一个标志承载：任一侧扫描有问题都会让它为
 * false，于是 `SyncPlanner` 熔断、`SyncExecutor` 拒绝提交基线。不在两处各自解释"什么算扫坏了"。
 */
class SyncCoordinator(
    private val index: MediaIndexRepository,
    private val nasScanner: NasScanner,
    private val phoneSource: PhoneMediaSource,
    private val executor: SyncExecutor,
    private val policy: () -> SyncPolicy,
    /** 用户显式忽略的身份；这些差异不再进入任何清单。 */
    private val ignoredIdentities: () -> Set<String> = { emptySet() },
    /** 读上一轮的目录快照。没有快照 = 首轮全量扫，正常。 */
    private val loadSnapshots: suspend () -> com.liangqing.photos.nas.DirSnapshots = { emptyMap() },
    /** 存这一轮的目录快照，供下轮剪枝。 */
    private val saveSnapshots: suspend (com.liangqing.photos.nas.DirSnapshots) -> Unit = { },
    private val now: () -> Long = System::currentTimeMillis
) {

    /**
     * 一轮扫描要发几百次 PROPFIND 并查 MediaStore，两者都是阻塞调用。
     * `viewModelScope.launch` 默认落在 Main.immediate 上，不显式切 IO 就是主线程网络，
     * 真机直接 NetworkOnMainThreadException（单测在 JVM 里跑，永远发现不了）。
     */
    /**
     * @param phoneScope 只统计这些手机文件夹（见 `NasPreferences.syncFolders`）。空集合 = 全部。
     * @param prune 是否允许跳过"mtime 没变的目录"。冷启动自动扫描开，手动刷新必须关 ——
     *   用户点刷新就是要一份确定的新答案，不能拿上次的快照糊弄过去。
     */
    suspend fun scanAndPlan(
        roots: List<NasPath>,
        phoneScope: Set<String> = emptySet(),
        prune: Boolean = false
    ): ProposedSync = withContext(Dispatchers.IO) {
        val scanId = index.beginScan(now())
        val snapshots = if (prune) loadSnapshots() else emptyMap()
        // 两侧互不依赖：NAS 要几百次 PROPFIND（实测 320 目录 2.7 秒），手机侧要查 MediaStore（2.8 万项约 3 秒）。
        // 串行等于把两段相加，并行取较慢的那一段。
        val (nasScan, phoneSnapshot) = coroutineScope {
            val nas = async { nasScanner.scan(roots, snapshots) }
            val phone = async { phoneSource.snapshot(phoneScope) }
            nas.await() to phone.await()
        }

        val problems = nasScan.incompleteBecause + phoneSnapshot.unreadableRows.map { "phone $it" }
        val observed = ObservedState(
            scanRun = ScanRun(scanId, complete = problems.isEmpty()),
            nasPathsByIdentity = nasScan.identities,
            phoneByIdentity = phoneSnapshot.entriesByIdentity,
            phoneOutOfScopeIdentities = phoneSnapshot.outOfScopeIdentities,
            nasLastModifiedByIdentity = nasScan.lastModifiedByIdentity
        )

        index.finishScan(scanId, now(), observed.scanRun.complete, problems)

        // 只在整轮完整时落快照：不完整的轮次里"哪些目录没读到"是模糊的，
        // 存下来会让下轮把模糊当确定。不存的最坏结果只是下轮多扫一次。
        if (problems.isEmpty()) saveSnapshots(nasScan.snapshots)

        val baseline = index.loadBaseline()
        val currentPolicy = policy()
        val plan = SyncPlanner.plan(baseline, observed, currentPolicy)

        ProposedSync(
            scanId = scanId,
            baseline = baseline,
            observed = observed,
            plan = plan,
            backlog = BacklogPlanner.analyze(observed, currentPolicy, ignoredIdentities()),
            nasMediaFiles = nasScan.mediaFiles,
            phoneEntries = phoneSnapshot.totalEntries,
            scanProblems = problems,
            nasDirectoriesVisited = nasScan.directoriesVisited,
            nasDirectoriesPruned = nasScan.directoriesPruned,
            prunedDirectories = nasScan.prunedRoots
        )
    }

    suspend fun apply(proposed: ProposedSync): ExecutionReport = withContext(Dispatchers.IO) {
        executor.execute(proposed.plan, proposed.observed)
    }

    /** §4.5.1：熔断后唯一的出口。零删除，只把"NAS 上已消失"承认进基线。 */
    suspend fun rebase(proposed: ProposedSync): ExecutionReport = withContext(Dispatchers.IO) {
        executor.execute(SyncPlanner.planRebase(proposed.baseline, proposed.observed, policy()), proposed.observed)
    }

    /** §4.5（r170）：熔断后的逐项放行。只对用户勾中的身份生成动作，规模闸不再拦。 */
    suspend fun releaseSelected(
        proposed: ProposedSync,
        approvedKeys: Set<String>
    ): ExecutionReport = withContext(Dispatchers.IO) {
        executor.execute(
            SyncPlanner.planCircuitBreakerRelease(proposed.baseline, proposed.observed, policy(), approvedKeys),
            proposed.observed
        )
    }

    /** §4.8.3：一次性清理历史积压。清单被任何一道闸拦下时计划为空，自然什么都不会动。 */
    suspend fun cleanBacklog(
        proposed: ProposedSync,
        selectedNasIdentities: Set<String> = emptySet()
    ): ExecutionReport = withContext(Dispatchers.IO) {
        executor.execute(
            SyncPlanner.planBacklog(proposed.observed, proposed.backlog, policy(), selectedNasIdentities),
            proposed.observed
        )
    }
}
