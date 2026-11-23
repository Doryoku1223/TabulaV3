package com.liangqing.photos.sync

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

/**
 * r760（用户报障「NAS 独有上滑隔离后点撤销提示撤销失败」）：一次 MOVE 的原始去向。
 *
 * 撤销 = 把隔离区那份搬回原位，以前只在「单份直搬」那条路上记了「最近一次」的路径，
 * 批量路径（`cleanBacklog`）一个都没记 ⇒ 从查看器上滑（走的就是批量路径）点撤销
 * 必然拿到 null 直接失败；更糟的是如果之前牌堆隔离过一张，还会把**那**一张搬回来。
 * 现在执行器逐条上报，上层按这一批的真实去向撤销。
 */
data class NasMove(
    val identityKey: String,
    val originPath: String,
    val quarantinePath: String
)

data class ExecutionReport(
    val identitiesQuarantinedOnNas: Int,
    val nasPathsMoved: Int,
    val nasFailures: List<String>,
    val phoneEntriesTrashed: Int,
    val phoneAwaitingConsent: Int,
    val phoneFailures: List<String>,
    val heldForBulkGate: Int,
    val baselineCommitted: Boolean,
    /** r760：本轮真实搬走的 NAS 副本（原路径 → 隔离区路径），供「撤销」反向搬回。 */
    val nasMoves: List<NasMove> = emptyList()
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
    private val now: () -> Long = System::currentTimeMillis,
    /** r200 ⑥：每兑现一个会动文件的动作就报一次身份键，供上层落断点。不传 = 零开销。 */
    private val onActionDone: suspend (String) -> Unit = {}
) {

    private val ensuredDirectories = HashSet<String>()

    suspend fun execute(
        plan: SyncPlan,
        observed: ObservedState,
        /** r524（⑦批量进度）：动作循环逐条上报（done 含失败项），零开销默认。 */
        onProgress: suspend (done: Int, total: Int) -> Unit = { _, _ -> }
    ): ExecutionReport {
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
        // r760：逐条记下真实搬走的副本，撤销时反向搬回（只记成功，失败的原位没动）。
        val nasMoves = mutableListOf<NasMove>()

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
                        nasMoves += NasMove(identity.key, source, destination.value)
                        dropFromNasIndex(index, identity, source)
                    }

                    is NasOutcome.Failed -> failures += "$source -> ${destination.value} : ${outcome.lastError}"
                }
            }
            return failures
        }

        var actionIndex = 0
        val actionTotal = plan.actions.size
        for (action in plan.actions) {
            // r524：批量隔离上千项时响应「取消」——协程被 cancel 后这里抛
            // CancellationException 向上冒，已完成的动作由 onActionDone 逐条兑现断点。
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            actionIndex++
            onProgress(actionIndex, actionTotal)
            when (action) {
                is SyncAction.MirrorPhoneDeletionToNas -> {
                    val failures = quarantine(action.identity, action.nasPaths, nasAfter)
                    if (failures.isEmpty()) {
                        identitiesQuarantined++
                        // 账本兑现：这条待删记录对应的 NAS 副本已全部进隔离区。
                        ledger.markPendingConfirmed(action.identity)
                        onActionDone(action.identity.key)
                    } else {
                        nasFailures += failures
                    }
                }

                // 积压清理与上面唯一的区别：账本里没有它的待确认记录，不该去 mark。
                is SyncAction.QuarantineBacklog -> {
                    val failures = quarantine(action.identity, action.nasPaths, nasAfter)
                    if (failures.isEmpty()) {
                        identitiesQuarantined++
                        onActionDone(action.identity.key)
                    } else {
                        nasFailures += failures
                    }
                }

                is SyncAction.MirrorNasDeletionToPhone -> Unit // 手机侧整批一次请求，见循环之后

                is SyncAction.HoldForBulkGate -> held++

                is SyncAction.RewriteNasPaths,
                is SyncAction.IndexNewOnNas,
                is SyncAction.SkipUnresolved -> Unit
            }
        }

        // 手机侧必须整轮只发一个"移入回收站"请求：`MediaStorePhoneDeleter` 只存一个
        // pendingIntentSender，逐身份调用会把前面的覆盖掉，界面却按总数报"待确认 N 项" ——
        // 用户确认完只扔掉最后一个身份，剩下的既没删也没第二个入口。
        val phoneMirrors = plan.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>()
        if (phoneMirrors.isNotEmpty()) {
            val uris = phoneMirrors.flatMap { it.phoneUris }.distinct()
            when (val deletion = phone.moveToTrash(uris)) {
                PhoneDeletion.Done -> {
                    trashed = uris.size
                    phoneMirrors.forEach { action ->
                        action.phoneUris.forEach { dropPhoneUri(phoneAfter, action.identity, it) }
                        // 整批一次请求成功 = 这批身份都兑现了，逐身份记进度。
                        onActionDone(action.identity.key)
                    }
                }

                PhoneDeletion.NeedsUserConsent -> awaitingConsent = uris.size
                is PhoneDeletion.Failed ->
                    phoneFailures += "${phoneMirrors.size} 项身份共 ${uris.size} 个条目 - ${deletion.reason}"
            }
        }

        val postExecution = observed.copy(
            nasPathsByIdentity = nasAfter,
            phoneByIdentity = phoneAfter,
            // 时间表跟着身份一起裁剪：搬走的身份还留着时间，已经不在 nasAfter 里的就不该再出现，
            // 否则界面上一份"已搬走"的清单还带着旧时间。
            nasLastModifiedByIdentity = observed.nasLastModifiedByIdentity.filterKeys { it in nasAfter }
        )
        // 搬失败的那些副本仍留在 nasAfter 里（原位还在），搬成功的已经去掉 —— 这份映射恰好等于磁盘现状，
        // 所以失败也照样提交。反过来（整轮不提交）会把已经进隔离区的副本继续写成"还在 NAS"：扫描器排除了
        // 隔离区前缀，下一轮它读起来就是"NAS 上消失了"，于是镜像成"删掉手机原件"。
        // 提交本身仍由 commitObserved 把关：不完整的扫描它直接拒写。
        val committed = ledger.commitObserved(postExecution)

        return ExecutionReport(
            identitiesQuarantinedOnNas = identitiesQuarantined,
            nasPathsMoved = pathsMoved,
            nasFailures = nasFailures,
            phoneEntriesTrashed = trashed,
            phoneAwaitingConsent = awaitingConsent,
            phoneFailures = phoneFailures,
            heldForBulkGate = held,
            baselineCommitted = committed,
            nasMoves = nasMoves.toList()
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
