package com.liangqing.photos.index

import androidx.room.withTransaction
import com.liangqing.photos.sync.DeletionSource
import com.liangqing.photos.sync.ExecutionLedger
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.ObservedState
import com.liangqing.photos.sync.PendingDelete
import com.liangqing.photos.sync.PendingLedger
import com.liangqing.photos.sync.PhoneEntry
import com.liangqing.photos.sync.SyncBaseline
import com.liangqing.photos.sync.UriIdentityLookup

class MediaIndexRepository(
    private val db: LiangQingDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) : PendingLedger, UriIdentityLookup, ExecutionLedger {

    suspend fun loadBaseline(): SyncBaseline = SyncBaseline(
        nasPathsByIdentity = db.nasEntries().all()
            .groupBy { it.identityKey }
            .mapKeys { (key, _) -> Identity(key) }
            .mapValues { (_, rows) -> rows.map { it.path }.toSet() },
        phoneByIdentity = db.phoneEntries().all()
            .groupBy { it.identityKey }
            .mapKeys { (key, _) -> Identity(key) }
            .mapValues { (_, rows) -> rows.map { it.toPhoneEntry() } },
        pending = db.pendingDeletes().allUnconfirmed().map { it.toPending() }
    )

    /**
     * 基线提交必须原子，且**只提交完整扫描**：把一次不完整观测写进基线会静默缩小基线，
     * 那期间真正发生的删除就永远查不出来了。
     */
    override suspend fun commitObserved(observed: ObservedState): Boolean {
        if (!observed.scanRun.complete) return false

        db.withTransaction {
            val scanId = observed.scanRun.id

            // 全量替换，不是"删掉别的扫描"：同一轮里 apply → rebase → cleanBacklog 会用同一个
            // scanId 连续提交，deleteExceptScan 对自己这一轮的行无效，刚被隔离掉的条目会留在基线里。
            db.nasEntries().clear()
            db.nasEntries().insertAll(
                observed.nasPathsByIdentity.flatMap { (identity, paths) ->
                    paths.map { NasEntryRow(identity.key, it, scanId) }
                }
            )

            db.phoneEntries().clear()
            db.phoneEntries().insertAll(
                observed.phoneByIdentity.values.flatten().map { it.toRow(scanId) }
            )
        }
        return true
    }

    override suspend fun enqueue(identity: Identity, source: DeletionSource) {
        db.pendingDeletes().insert(
            PendingDeleteRow(identity.key, source.name, confirmed = false, enqueuedAt = clock())
        )
    }

    /**
     * SQLite 的 IN 子句有变量上限，相册清理可能一次传进上千个 URI，因此按块查询。
     */
    override suspend fun identityKeysFor(uris: List<String>): Map<String, String> =
        uris.chunked(IN_CLAUSE_CHUNK)
            .flatMap { chunk -> db.phoneEntries().forUris(chunk) }
            .associate { it.uri to it.identityKey }

    override suspend fun markPendingConfirmed(identity: Identity) {
        db.pendingDeletes().markConfirmed(identity.key)
    }

    suspend fun pendingDeletes(): List<PendingDelete> =
        db.pendingDeletes().allUnconfirmed().map { it.toPending() }

    suspend fun beginScan(startedAt: Long): Long = db.scanRuns().insert(
        ScanRunRow(startedAt = startedAt, finishedAt = null, complete = false, failedPaths = "")
    )

    suspend fun finishScan(id: Long, finishedAt: Long, complete: Boolean, failedPaths: List<String>) {
        db.scanRuns().finish(id, finishedAt, complete, failedPaths.joinToString("\n"))
    }

    /** 保留最近几轮，用来区分"偶发抖动"与"同一路径反复失败"。 */
    suspend fun recentScans(limit: Int = 10): List<ScanRunRow> = db.scanRuns().recent(limit)

    suspend fun nasRowCount(): Int = db.nasEntries().count()

    suspend fun phoneRowCount(): Int = db.phoneEntries().count()

    suspend fun clearIndex() {
        db.withTransaction {
            db.nasEntries().clear()
            db.phoneEntries().clear()
        }
    }

    companion object {
        private const val IN_CLAUSE_CHUNK = 500
    }
}

fun PhoneEntry.toRow(scanId: Long) = PhoneEntryRow(
    identityKey = identity.key,
    uri = uri,
    relativePath = relativePath,
    mediaType = mediaType,
    isLocalEntity = isLocalEntity,
    isTrashed = isTrashed,
    scanId = scanId
)

private fun PhoneEntryRow.toPhoneEntry() = PhoneEntry(
    identity = Identity(identityKey),
    uri = uri,
    relativePath = relativePath,
    mediaType = mediaType,
    isLocalEntity = isLocalEntity,
    isTrashed = isTrashed
)

private fun PendingDeleteRow.toPending() = PendingDelete(
    identity = Identity(identityKey),
    source = DeletionSource.valueOf(source),
    confirmed = confirmed
)
