package com.liangqing.photos.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.QuarantineListing
import com.liangqing.photos.nas.QuarantineRepository
import com.liangqing.photos.nas.StagedDeleteState
import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.nas.WebDavConfig
import com.liangqing.photos.nas.WebDavNasClient
import com.liangqing.photos.nas.mapLimited
import com.tabula.v3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface QuarantineUiState {
    data object Loading : QuarantineUiState
    data class Listed(val listing: QuarantineListing) : QuarantineUiState
    data class Failed(val message: String) : QuarantineUiState
    data object MissingConfiguration : QuarantineUiState
}

/** 一轮批量还原的汇总：成功集合按调用顺序保留，失败逐条带原因。 */
internal data class RestoreBatchSummary(
    val restored: List<QuarantinedItem>,
    val failures: List<String>
) {
    val okCount: Int get() = restored.size
    val failedCount: Int get() = failures.size
}

/**
 * 把并发还原的结果按调用方给出的顺序汇总。**成功集合从结果精确反推**，
 * 不再用 `items.take(ok)` 之类的前缀猜测 —— 失败与成功交错时前缀猜测会把没搬回去的文件当成已还原。
 *
 * task: i18n-batch2 —— [noResultLabel] 由调用点按当前语言传入（本函数是纯函数、拿不到 Context）；
 * 拼法是「文件名: 说明」，中英都能读通。
 */
internal fun summarizeRestoreBatch(
    items: List<QuarantinedItem>,
    results: Map<QuarantinedItem, NasOutcome>,
    noResultLabel: String
): RestoreBatchSummary {
    val restored = items.filter { results[it] is NasOutcome.Success }
    val failures = items.mapNotNull { item ->
        when (val outcome = results[item]) {
            is NasOutcome.Failed -> "${item.displayName}: ${outcome.lastError}"
            // 并发结果丢条目是异常情况：宁可算失败让人重试，也不能静默当成成功。
            null -> "${item.displayName}: $noResultLabel"
            NasOutcome.Success -> null
        }
    }
    return RestoreBatchSummary(restored, failures)
}

class QuarantineViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = NasPreferences(application)

    /** task: albummanager-batch-quarantine-i18n —— 取一条资源文案（与 NasSyncViewModel 同款）。 */
    private fun ui(@androidx.annotation.StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    var state: QuarantineUiState by mutableStateOf(QuarantineUiState.Loading)
        private set

    /** 本会话已还原成功的条数，界面用它给出"已还原 N 项"的可感知反馈。 */
    var restoredCount: Int by mutableIntStateOf(0)
        private set

    var lastRestoreFailure: String? by mutableStateOf(null)
        private set

    /** 上一轮批量还原里没搬回去的条目：「只重试失败项」用，不用让用户重新勾一遍。 */
    var lastFailedItems: List<QuarantinedItem> by mutableStateOf(emptyList())
        private set

    /** 批量操作的进度/结果提示。 */
    var lastActionMessage: String? by mutableStateOf(null)
        private set

    var working: Boolean by mutableStateOf(false)
        private set

    /**
     * r358 / P1-4：隔离区批删的「待提交」状态机（纯数据，见 [StagedDeleteState]）。
     * ⚠️ WebDAV DELETE 不可逆：stage 只标记、**不发任何请求**；只有 [commitStaged]
     * 才真正逐条 DELETE。用户 2026-11-10 拍板「离开页面必须提交，不能静默取消」。
     */
    var staged: StagedDeleteState by mutableStateOf(StagedDeleteState())
        private set

    /**
     * 还原成功后待确认"要不要在手机端也恢复"的条目。
     * 非空即让界面弹询问框 —— 恢复是两件事：NAS 上搬回原位，手机上从回收站捞回来，不该替用户一起做。
     */
    var phoneRestorePrompt: List<QuarantinedItem> by mutableStateOf(emptyList())
        private set

    fun dismissPhoneRestorePrompt() {
        phoneRestorePrompt = emptyList()
    }

    /**
     * r776（用户拍板「有就弹，没就给回执」）：还原成功、但手机上没得恢复时的一句话回执。
     *
     * 为什么不能复用 [lastActionMessage]：它挂在页面 notice 槽里，**查看器盖在上面时看不到**——
     * 而「查看器里下滑还原」正是用户报障的那条路径（松手后什么都没发生）。
     * 这里单独持一个状态，界面在查看器之上用同款回执胶囊浮一层。
     */
    var restoreReceipt: String? by mutableStateOf(null)

    fun dismissRestoreReceipt() {
        restoreReceipt = null
    }

    /**
     * r763：本轮还原成功、已经搬回 NAS 的条目。隔离区页取走它，立刻并回「NAS 独有」清单
     * （否则要等下一轮自动扫描，用户看到的就是「恢复得很慢」）。
     */
    var restoredForSync: List<QuarantinedItem> by mutableStateOf(emptyList())
        private set

    /** r763：手机上确实没有这份文件时的反馈（不弹空系统框）。 */
    fun noticePhoneRestoreEmpty() {
        lastActionMessage = ui(R.string.qvm_phone_empty)
    }

    fun takeRestoredForSync(): List<QuarantinedItem> {
        val pending = restoredForSync
        restoredForSync = emptyList()
        return pending
    }

    /**
     * r763（用户报障「点去手机恢复，手机上面找不到」）：这批条目在手机相册里还找得到几个。
     * 隔离区里的东西大多本来只存在于 NAS（「NAS 独有」），手机上没行 → 不该再问用户。
     */
    private suspend fun phoneCopyCount(items: List<QuarantinedItem>): Int = withContext(Dispatchers.IO) {
        val identities = items.mapNotNull { item ->
            item.sizeBytes?.let { com.liangqing.photos.sync.Identities.of(item.displayName, it) }
        }
        if (identities.isEmpty()) return@withContext 0
        val source = com.liangqing.photos.phone.PhoneMediaSource(
            com.liangqing.photos.phone.AndroidMediaRowSource(getApplication<Application>().contentResolver)
        )
        runCatching { source.urisForIdentities(identities).values.sumOf { it.size } }.getOrDefault(0)
    }

    /**
     * r774（用户报障「隔离区下滑还原后『手机上也要恢复吗』弹窗没了」）：隔离区**牌堆下拉**
     * 还原走的是 NasSyncViewModel.restoreFromDeckQuarantine，弹窗状态却在本题 VM ⇒ 永不弹。
     * 隔离区页把「刚放回的那条」转交到这里，用同一条 phoneCopyCount 逻辑决定是否询问，
     * 与批量还原（restoreMany 尾部）口径一致：手机有副本、或有条目查不到字节数，才问。
     */
    suspend fun offerPhoneRestore(items: List<com.liangqing.photos.nas.QuarantinedItem>) {
        if (items.isEmpty()) return
        val unverifiable = items.count { it.sizeBytes == null }
        val phoneCopies = phoneCopyCount(items)
        android.util.Log.i(
            "LqQuarantine",
            "deck restore prompt: items=${items.size} unverifiable=$unverifiable phoneCopies=$phoneCopies"
        )
        if (phoneCopies > 0 || unverifiable > 0) {
            phoneRestorePrompt = items
        } else {
            // r776（用户拍板「有就弹，没就给回执」）：手机侧连回收站记录都没有时，
            // 弹「去手机端恢复」只会打开一个空列表（r763 的报障）。但**静默**更糟 ——
            // 用户以为「什么都没发生」。给一行明确回执：只还原了 NAS 那一份。
            restoreReceipt = ui(R.string.qvm_receipt_deck_no_phone, items.size)
        }
    }

    /**
     * 把待确认条目映射成手机上的 URI，并生成系统"从回收站恢复"请求。
     * 返回 null 表示手机上已经找不到这些文件（或系统版本不支持），界面据此只提示、不弹框。
     */
    suspend fun buildPhoneRestoreSender(items: List<QuarantinedItem>): android.content.IntentSender? =
        withContext(Dispatchers.IO) {
            // r267：这个函数是从 AlertDialog 的 onClick 直接调的，原来在 UI 线程做
            // 两次 MediaStore 全表查询 + createTrashRequest。挪到 IO，调用方再回主线程发 IntentSender。
            val identities = items.mapNotNull { item ->
                item.sizeBytes?.let { com.liangqing.photos.sync.Identities.of(item.displayName, it) }
            }
            if (identities.isEmpty()) return@withContext null
            val source = com.liangqing.photos.phone.PhoneMediaSource(
                com.liangqing.photos.phone.AndroidMediaRowSource(getApplication<Application>().contentResolver)
            )
            val uris = source.urisForIdentities(identities).values.flatten().map { android.net.Uri.parse(it) }
            if (uris.isEmpty()) return@withContext null
            runCatching {
                android.provider.MediaStore.createTrashRequest(
                    getApplication<Application>().contentResolver,
                    uris,
                    false
                ).intentSender
            }.getOrNull()
        }

    /** 批量还原：并发 MOVE（限流 4，不挤死 WebDAV 连接池）；成功的从清单摘掉，失败逐条汇报。 */
    fun restoreMany(items: List<QuarantinedItem>) {
        val root = root() ?: run { state = QuarantineUiState.MissingConfiguration; return }
        if (items.isEmpty() || working) return
        working = true
        viewModelScope.launch {
            var summary: RestoreBatchSummary = RestoreBatchSummary(emptyList(), emptyList())
            var failedItems: List<QuarantinedItem> = emptyList()
            withClient(root) { client, quarantineRoot, photosRoot ->
                val repository = QuarantineRepository(client, photosRoot, quarantineRoot)
                // 限流 4 真的生效：以前声明了 Semaphore 却没 withPermit，几百个 MOVE 一起发。
                val results = mapLimited(items, limit = 4) { item -> item to repository.restore(item) }.toMap()
                summary = summarizeRestoreBatch(items, results, ui(R.string.qvm_no_result))
                failedItems = items.filterNot { results[it] is NasOutcome.Success }
            }
            // 清单/提示等状态更新全部回到主线程做（withClient 内部在 IO）。
            for (item in summary.restored) removeFromListing(item)
            restoredCount += summary.okCount
            summary.failures.lastOrNull()?.let { lastRestoreFailure = it }
            // 搬回去的条目已经不在隔离区了：共享缓存必须作废，否则图库段头还数着旧数量。
            QuarantineListCache.invalidate()
            lastFailedItems = failedItems
            working = false
            lastActionMessage = if (summary.failedCount == 0) {
                ui(R.string.qvm_restore_done, summary.okCount)
            } else {
                ui(R.string.qvm_restore_done_partial, summary.okCount, summary.failedCount)
            }
            // 还原成功才问手机端；失败的没搬回去，问了也没有意义。
            restoredForSync = summary.restored
            if (summary.okCount > 0) {
                // r763：先确认手机上真的有副本，再问「要不要去手机端恢复」。只有 NAS 那一份时
                // 弹了也白弹 —— 用户点进去只能看到空列表。
                // r765（用户报障「手机上也要恢复吗的弹窗没有了」）：拿不到字节数的条目没法查，
                // 不能把它当成「手机上没有」而把询问吞掉 —— 有一条查不了就照旧问。
                val unverifiable = summary.restored.count { it.sizeBytes == null }
                val phoneCopies = phoneCopyCount(summary.restored)
                android.util.Log.i(
                    "LqQuarantine",
                    "phone restore prompt: restored=${summary.restored.size} unverifiable=$unverifiable " +
                        "phoneCopies=$phoneCopies"
                )
                if (phoneCopies > 0 || unverifiable > 0) {
                    phoneRestorePrompt = summary.restored
                } else {
                    lastActionMessage =
                        ui(R.string.qvm_phone_not_found_append, lastActionMessage.orEmpty())
                    // r776：同一句话也进回执胶囊 —— 查看器开着时 notice 槽被它盖住，
                    // 用户唯一能看到的反馈就是这枚胶囊。
                    restoreReceipt =
                        ui(R.string.qvm_receipt_no_phone, summary.okCount)
                }
            }
        }
    }

    /** 批量「删除」/ 查看器上滑：只标记待删，零网络请求、零 DELETE。 */
    fun stageDelete(items: List<QuarantinedItem>) {
        if (items.isEmpty() || working) return
        staged = staged.stage(items.map { it.path.value })
    }

    fun unstage(key: String) { staged = staged.unstage(key) }

    fun cancelStaged() { staged = staged.cancelAll() }

    fun isStaged(key: String): Boolean = key in staged

    /**
     * 点「提交」并确认、或离开页面时：把待删队列真正逐条删掉（不静默取消）。
     * VM 是 Activity 级 owner（MainActivity 无 NavHost），离开页面组合不会清 VM，
     * 这里的 viewModelScope 协程能跑完。失败项在下次 refresh 时重新出现在清单里。
     */
    fun commitStaged() {
        val keys = staged.requestsOnSubmit()
        if (keys.isEmpty() || working) return
        val targets = (state as? QuarantineUiState.Listed)?.listing?.items
            ?.filter { it.path.value in keys }.orEmpty()
        // 页面还没加载完时保留意图，别把用户勾的 N 项静默丢掉。
        if (targets.isEmpty()) return
        staged = staged.cancelAll()
        executeDelete(targets)
    }

    /** 顶栏返回 / 系统返回键 / 切页：必须提交，不能把离开当成隐式取消键。 */
    fun leaveWithCommit() = commitStaged()

    /** 真正的逐条 WebDAV DELETE。只允许由 [commitStaged] 调用；界面上必须已有确认。 */
    private fun executeDelete(items: List<QuarantinedItem>) {
        val root = root() ?: run { state = QuarantineUiState.MissingConfiguration; return }
        if (items.isEmpty() || working) return
        working = true
        viewModelScope.launch {
            var ok = 0
            var failed = 0
            withClient(root) { client, quarantineRoot, photosRoot ->
                val repository = QuarantineRepository(client, photosRoot, quarantineRoot)
                for (item in items) {
                    when (val outcome = repository.delete(item)) {
                        NasOutcome.Success -> {
                            ok++
                            removeFromListing(item)
                        }
                        is NasOutcome.Failed -> {
                            failed++
                            lastRestoreFailure = "${item.displayName}: ${outcome.lastError}"
                        }
                    }
                }
            }
            QuarantineListCache.invalidate()
            working = false
            lastActionMessage = if (failed == 0) {
                ui(R.string.qvm_delete_done, ok)
            } else {
                ui(R.string.qvm_delete_done_partial, ok, failed)
            }
        }
    }

    private fun removeFromListing(item: QuarantinedItem) {
        val current = state as? QuarantineUiState.Listed ?: return
        state = QuarantineUiState.Listed(
            current.listing.copy(items = current.listing.items.filter { it.path != item.path })
        )
    }

    fun refresh() {
        val root = root()
        if (root == null) {
            state = QuarantineUiState.MissingConfiguration
            return
        }
        state = QuarantineUiState.Loading
        viewModelScope.launch {
            withClient(root) { client, quarantineRoot, photosRoot ->
                val listing = QuarantineRepository(client, photosRoot, quarantineRoot).list()
                QuarantineListCache.put(quarantineRoot.value, listing)
                state = QuarantineUiState.Listed(listing)
            }
        }
    }

    /**
     * 等待刷新/加载真正收尾（state 离开 Loading）。
     * 隔离区的下拉刷新圈要用它——`refresh()` 内部是 launch 不挂起，不 await 的话
     * 圈只转满最短停留时长（600ms）就消失，而隔离区 PROPFIND 实测更久。
     * 这是 r150 在 NAS 四清单修过的同款问题，隔离区是第 6 处被漏的。
     */
    suspend fun awaitSettled() {
        androidx.compose.runtime.snapshotFlow { state }
            .first { it !is QuarantineUiState.Loading }
    }

    /**
     * 逐项还原。一次只动一个文件，失败就地报告 —— 不做批量还原，因为还原目标目录可能需要新建，
     * 而"目标已存在"（服务器回 412）是逐项才解释得清的状态。
     */
    fun restore(item: QuarantinedItem) {
        val root = root() ?: run { state = QuarantineUiState.MissingConfiguration; return }
        viewModelScope.launch {
            withClient(root) { client, quarantineRoot, photosRoot ->
                val outcome = QuarantineRepository(client, photosRoot, quarantineRoot).restore(item)
                when (outcome) {
                    NasOutcome.Success -> {
                        restoredCount++
                        lastFailedItems = emptyList()
                        QuarantineListCache.invalidate()
                        // 从当前清单里摘掉，避免用户以为没生效而重复点。
                        val current = state as? QuarantineUiState.Listed
                        if (current != null) {
                            state = QuarantineUiState.Listed(
                                current.listing.copy(items = current.listing.items.filter { it.path != item.path })
                            )
                        }
                    }

                    is NasOutcome.Failed -> {
                        lastRestoreFailure = outcome.lastError
                        lastFailedItems = listOf(item)
                    }
                }
            }
        }
    }

    private fun root() = preferences.configuredPhotosRoot()

    /**
     * 缩略图要拼成完整 URL 才能交给 Coil / MediaMetadataRetriever 去取 —— NasPath 里的中文段
     * 必须逐段编码，否则服务器按字面量找路径会 404。
     *
     * r485：与 [NasSyncViewModel.urlFor] 同步改用 `NasEncoding.encode`（严格编码，含括号等
     * 子分隔符）——`Uri.encode` 不编码 `( )`，极空间对这类路径取图失败 ⇒ 空白/灰封面。
     */
    fun thumbnailUrl(item: QuarantinedItem): String =
        preferences.endpoint.trimEnd('/') + item.path.value
            .split('/')
            .joinToString("/") { com.liangqing.photos.nas.NasEncoding.encode(it) }

    /** Basic 头自己拼：这条链路不经过 okhttp 的 Credentials，且凭证只在内存里流动、绝不入日志。 */
    fun authHeader(): String {
        val raw = "${preferences.username}:${preferences.password}"
        return "Basic " + android.util.Base64.encodeToString(raw.toByteArray(), android.util.Base64.NO_WRAP)
    }

    private suspend fun withClient(
        photosRoot: com.liangqing.photos.nas.NasPath,
        block: suspend (NasClient, com.liangqing.photos.nas.NasPath, com.liangqing.photos.nas.NasPath) -> Unit
    ) {
        val client = WebDavNasClient(WebDavConfig(preferences.endpoint, preferences.username, preferences.password))
        try {
            withContext(Dispatchers.IO) {
                val quarantineRoot =
                    preferences.configuredQuarantineRoot() ?: photosRoot.child(NasPreferences.LEGACY_QUARANTINE_DIR_NAME)
                block(client, quarantineRoot, photosRoot)
            }
        } catch (e: Exception) {
            state = QuarantineUiState.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            client.close()
        }
    }

}
