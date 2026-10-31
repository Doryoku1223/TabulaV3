package com.liangqing.photos.sync

import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed interface PhoneDeletion {
    data object Done : PhoneDeletion
    data object NeedsUserConsent : PhoneDeletion
    data class Failed(val reason: String) : PhoneDeletion
}

interface PhoneMediaDeleter {
    suspend fun moveToTrash(uris: List<String>): PhoneDeletion
}

interface ExecutionLedger {
    suspend fun markPendingConfirmed(identity: Identity)
    suspend fun commitObserved(observed: ObservedState): Boolean
}

data class ExecutionReport(
    val identitiesQuarantinedOnNas: Int,
    val nasPathsMoved: Int,
    val nasFailures: List<String>,
    val phoneEntriesTrashed: Int,
    val phoneAwaitingConsent: Int,
    val phoneFailures: List<String>,
    val heldForBulkGate: Int,
    val baselineCommitted: Boolean
)

/**
 * 把 `SyncPlan` 真正落地。NAS 侧一律 MOVE 进隔离区，绝不硬删（§3.3）。
 */
class SyncExecutor(
    private val nas: NasClient,
    private val phone: PhoneMediaDeleter,
    private val ledger: ExecutionLedger,
    private val photosRoot: NasPath,
    private val quarantineRoot: NasPath,
    private val now: () -> Long = System::currentTimeMillis
) {

    private val ensuredDirectories = HashSet<String>()

    suspend fun execute(plan: SyncPlan, observed: ObservedState): ExecutionReport {
        if (plan.abort != null) {
            return ExecutionReport(0, 0, listOf("本轮被熔断：${plan.abort}"), 0, 0, emptyList(), 0, false)
        }

        val nasFailures = mutableListOf<String>()
        val phoneFailures = mutableListOf<String>()
        val nasAfter = observed.nasPathsByIdentity.toMutableMap()
        val phoneAfter = observed.phoneByIdentity.toMutableMap()
        var identitiesQuarantined = 0
        var pathsMoved = 0
        var trashed = 0
        var awaitingConsent = 0
        var held = 0

        // 一个身份的全部副本必须整体 MOVE：只搬走一处等于没搬，下一轮还会被当成存活副本。
        suspend fun quarantine(
            identity: Identity,
            paths: List<String>,
            index: MutableMap<Identity, Set<String>>
        ): List<String> {
            val failures = mutableListOf<String>()
            for (source in paths) {
                val destination = quarantinePathFor(source)
                when (val outcome = quarantineFile(NasPath.of(source), destination)) {
                    is NasOutcome.Success -> {
                        pathsMoved++
                        dropFromNasIndex(index, identity, source)
                    }

                    is NasOutcome.Failed -> failures += "$source -> ${destination.value} : ${outcome.lastError}"
                }
            }
            return failures
        }

        for (action in plan.actions) {
            when (action) {
                is SyncAction.MirrorPhoneDeletionToNas -> {
                    val failures = quarantine(action.identity, action.nasPaths, nasAfter)
                    if (failures.isEmpty()) {
                        identitiesQuarantined++
                        // 账本兑现：这条待删记录对应的 NAS 副本已全部进隔离区。
                        ledger.markPendingConfirmed(action.identity)
                    } else {
                        nasFailures += failures
                    }
                }

                // 积压清理与上面唯一的区别：账本里没有它的待确认记录，不该去 mark。
                is SyncAction.QuarantineBacklog -> {
                    val failures = quarantine(action.identity, action.nasPaths, nasAfter)
                    if (failures.isEmpty()) identitiesQuarantined++ else nasFailures += failures
                }

                is SyncAction.MirrorNasDeletionToPhone -> {
                    val deletion = phone.moveToTrash(action.phoneUris)
                    when (deletion) {
                        PhoneDeletion.Done -> {
                            trashed += action.phoneUris.size
                            action.phoneUris.forEach { dropPhoneUri(phoneAfter, action.identity, it) }
                        }

                        PhoneDeletion.NeedsUserConsent -> awaitingConsent += action.phoneUris.size
                        is PhoneDeletion.Failed -> phoneFailures += "${action.identity.key} 的 ${action.phoneUris.size} 项 - ${deletion.reason}"
                    }
                }

                is SyncAction.HoldForBulkGate -> held++

                is SyncAction.RewriteNasPaths,
                is SyncAction.IndexNewOnNas,
                is SyncAction.SkipUnresolved -> Unit
            }
        }

        val postExecution = observed.copy(
            nasPathsByIdentity = nasAfter,
            phoneByIdentity = phoneAfter,
            // 时间表跟着身份一起裁剪：搬走的身份还留着时间，已经不在 nasAfter 里的就不该再出现，
            // 否则界面上一份"已搬走"的清单还带着旧时间。
            nasLastModifiedByIdentity = observed.nasLastModifiedByIdentity.filterKeys { it in nasAfter }
        )
        val committed = nasFailures.isEmpty() && ledger.commitObserved(postExecution)

        return ExecutionReport(
            identitiesQuarantinedOnNas = identitiesQuarantined,
            nasPathsMoved = pathsMoved,
            nasFailures = nasFailures,
            phoneEntriesTrashed = trashed,
            phoneAwaitingConsent = awaitingConsent,
            phoneFailures = phoneFailures,
            heldForBulkGate = held,
            baselineCommitted = committed
        )
    }

    private suspend fun quarantineFile(source: NasPath, destination: NasPath): NasOutcome {
        val ensure = ensureDirectory(destination.parent())
        if (ensure is NasOutcome.Failed) return ensure

        return nas.move(source, destination)
    }

    private suspend fun ensureDirectory(path: NasPath): NasOutcome {
        if (!ensuredDirectories.add(path.value)) return NasOutcome.Success

        return nas.ensureCollection(path).also { outcome ->
            if (outcome is NasOutcome.Failed) ensuredDirectories.remove(path.value)
        }
    }

    /**
     * 隔离路径 = 隔离区根 / 本轮年月 / 相册备份根之下的相对路径。
     * 保留原相对路径是为了**无需额外存储就能还原**；按动作日期分月是因为大部分散落文件本身就没有月份可依据。
     */
    private fun quarantinePathFor(nasPath: String): NasPath {
        val absolute = NasPath.of(nasPath)
        val relative = if (absolute.startsWith(photosRoot)) {
            absolute.value.removePrefix(photosRoot.value).trim('/')
        } else {
            absolute.value.trim('/')
        }

        return quarantineRoot.child(monthOfAction()).child(relative)
    }

    private fun monthOfAction(): String =
        MONTH_FORMAT.format(Instant.ofEpochMilli(now()).atZone(ZoneId.systemDefault()))

    private fun dropFromNasIndex(index: MutableMap<Identity, Set<String>>, identity: Identity, path: String) {
        val remaining = index[identity].orEmpty().toMutableSet()
        remaining.remove(path)
        if (remaining.isEmpty()) index.remove(identity) else index[identity] = remaining
    }

    private fun dropPhoneUri(index: MutableMap<Identity, List<PhoneEntry>>, identity: Identity, uri: String) {
        val remaining = index[identity].orEmpty().filterNot { it.uri == uri }
        if (remaining.isEmpty()) index.remove(identity) else index[identity] = remaining
    }

    companion object {
        private val MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    }
}
