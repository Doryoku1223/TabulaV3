package com.liangqing.photos.nas

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.liangqing.photos.app.NasPreferences
import com.liangqing.photos.app.SyncCoordinator
import com.liangqing.photos.cache.NasBacklogCacheRepository
import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.cache.NasScanSnapshotRepository
import com.liangqing.photos.di.SyncGraph
import com.liangqing.photos.phone.AndroidMediaRowSource
import com.liangqing.photos.phone.PhoneMediaSource
import com.liangqing.photos.sync.SyncExecutor
import kotlinx.coroutines.CancellationException
import java.util.Calendar

/**
 * r200 ④/⑤：后台周期扫描 Worker。
 *
 * **红线（§11）**：这里只做 `scanAndPlan`（PROPFIND 只读对账）+ 写本地缓存/历史 + 发通知，
 * 绝不调用 `apply` / `execute` / `rebase` / `cleanBacklog`，任何情况下都不动 NAS 文件或手机照片。
 * 允许时段由 Worker 启动那一刻自判（WorkManager 的 Constraints 管不了时段）。
 */
class NasBackgroundScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = NasPreferences(applicationContext)
        val schedule = prefs.schedule()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        // 双重短路：任务可能被系统补跑，总开关/时段变了就安静跳过（不重试、不发通知）。
        if (!NasSchedulePolicy.shouldRunAt(schedule, hour)) return Result.success()

        val root = prefs.configuredPhotosRoot() ?: return Result.success()
        val client = WebDavNasClient(WebDavConfig(prefs.endpoint, prefs.username, prefs.password))
        return try {
            val proposal = coordinator(prefs, client, root)
                .scanAndPlan(listOf(root), prefs.syncFolders, prune = true)
            val scopeKey = scopeKey(prefs)
            val cache = NasBacklogCacheRepository(SyncGraph.backlogCache(applicationContext))
            // 整表替换写最新清单：App 下次打开时看到的就是后台扫出来的这份。
            cache.save(scopeKey, proposal.backlog)
            recordReport(cache, prefs, scopeKey, proposal)
            prefs.lastScanAtMillis = System.currentTimeMillis()

            if (schedule.notifyEnabled) {
                NasNotifier.notifyScanResult(
                    applicationContext,
                    // task: nas-scan-report-i18n —— 未知 outcome 回落到原始值，通知/日志里仍能看出是什么
                    outcomeLabel = NasScanReport.outcomeOf(
                        proposal.plan.abort,
                        proposal.backlog.block,
                        proposal.scanProblems.size
                    ).let { outcome ->
                        NasScanReport.outcomeLabelRes(outcome)
                            ?.let { res -> applicationContext.getString(res) } ?: outcome
                    },
                    nasTotal = proposal.backlog.nasTotal,
                    phoneTotal = proposal.backlog.phoneTotal,
                    aligned = proposal.backlog.alignedCount,
                    nasOnly = proposal.backlog.nasOnly.size,
                    phoneOnly = proposal.backlog.phoneOnlyCount,
                    sizeMismatch = proposal.backlog.sizeMismatch.size
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            // r267：catch(Exception) 会把协程取消吞成 retry，系统已经不要这次任务了
            // 却还被排进下一次。照 HashBackfillWorker 的写法原样抛出。
            throw e
        } catch (e: Exception) {
            // r268：只有网络抖动才重试；终态错误必须留一条可见的失败历史，
            // 否则用户看到的是「后台扫过却没报告」，其实是每轮都被静默吞掉。
            when (NasWorkFailurePolicy.classify(e)) {
                WorkFailure.RETRY -> Result.retry()
                WorkFailure.TERMINAL -> {
                    recordTerminalFailure(e)
                    Result.failure()
                }
            }
        } finally {
            runCatching { client.close() }
        }
    }

    /** 与 NasSyncViewModel.cacheScopeKey() 同一套规则，换了 NAS/照片根旧缓存必须作废。 */
    private fun scopeKey(prefs: NasPreferences): String =
        "${prefs.endpoint}|${prefs.shareName}|${prefs.photosBackupRelativePath}"

    /** r268：终态失败也要留一行。历史报告页把 OUTCOME_FAILED 显示成「扫描失败：<原因>」。 */
    private suspend fun recordTerminalFailure(error: Throwable) {
        val prefs = NasPreferences(applicationContext)
        runCatching {
            NasBacklogCacheRepository(SyncGraph.backlogCache(applicationContext)).recordReport(
                NasScanReportRow(
                    scopeKey = scopeKey(prefs),
                    atMillis = System.currentTimeMillis(),
                    outcome = NasScanReport.OUTCOME_FAILED,
                    note = NasWorkFailurePolicy.note(error)
                )
            )
        }
    }

    private suspend fun recordReport(
        cache: NasBacklogCacheRepository,
        prefs: NasPreferences,
        scopeKey: String,
        proposal: com.liangqing.photos.app.ProposedSync
    ) {
        val backlog = proposal.backlog
        cache.recordReport(
            NasScanReportRow(
                scopeKey = scopeKey,
                atMillis = System.currentTimeMillis(),
                outcome = NasScanReport.outcomeOf(
                    proposal.plan.abort, backlog.block, proposal.scanProblems.size
                ),
                nasTotal = backlog.nasTotal,
                phoneTotal = backlog.phoneTotal,
                alignedCount = backlog.alignedCount,
                nasOnly = backlog.nasOnly.size,
                phoneOnly = backlog.phoneOnlyCount,
                sizeMismatch = backlog.sizeMismatch.size,
                quarantined = prefs.quarantineCount,
                dirsVisited = proposal.nasDirectoriesVisited,
                dirsPruned = proposal.nasDirectoriesPruned,
                problems = proposal.scanProblems.size,
                note = proposal.scanProblems.firstOrNull().orEmpty(),
                prunedDirs = NasScanReport.encodeList(proposal.prunedDirectories),
                problemItems = NasScanReport.encodeList(proposal.scanProblems)
            )
        )
    }

    /** 与 ViewModel 同一套装配（只读扫描用不到 phoneDeleter 的执行路径，但构造要齐）。 */
    private fun coordinator(
        prefs: NasPreferences,
        client: WebDavNasClient,
        root: NasPath
    ): SyncCoordinator {
        val index = SyncGraph.repository(applicationContext)
        val quarantineRoot = prefs.configuredQuarantineRoot()
            ?: root.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
        val snapshots = NasScanSnapshotRepository(
            SyncGraph.backlogCache(applicationContext).snapshotDao()
        )
        val scopeKey = scopeKey(prefs)
        return SyncCoordinator(
            index = index,
            nasScanner = NasScanner(client, excludedPrefixes = setOf(quarantineRoot)),
            phoneSource = PhoneMediaSource(AndroidMediaRowSource(applicationContext.contentResolver)),
            executor = SyncExecutor(
                nas = client,
                phone = com.liangqing.photos.app.MediaStorePhoneDeleter(applicationContext.contentResolver),
                ledger = index,
                photosRoot = root,
                quarantineRoot = quarantineRoot
            ),
            policy = { prefs.policy() },
            ignoredIdentities = { prefs.ignoredIdentities },
            loadSnapshots = { snapshots.load(scopeKey) },
            saveSnapshots = { snapshots.save(scopeKey, it) }
        )
    }
}
