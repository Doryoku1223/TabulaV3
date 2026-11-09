package com.liangqing.photos.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.QuarantineListing
import com.liangqing.photos.nas.QuarantineRepository
import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.nas.WebDavConfig
import com.liangqing.photos.nas.WebDavNasClient
import com.liangqing.photos.nas.mapLimited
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
 */
internal fun summarizeRestoreBatch(
    items: List<QuarantinedItem>,
    results: Map<QuarantinedItem, NasOutcome>
): RestoreBatchSummary {
    val restored = items.filter { results[it] is NasOutcome.Success }
    val failures = items.mapNotNull { item ->
        when (val outcome = results[item]) {
            is NasOutcome.Failed -> "${item.displayName}: ${outcome.lastError}"
            // 并发结果丢条目是异常情况：宁可算失败让人重试，也不能静默当成成功。
            null -> "${item.displayName}: 没有返回结果"
            NasOutcome.Success -> null
        }
    }
    return RestoreBatchSummary(restored, failures)
}

class QuarantineViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = NasPreferences(application)

    var state: QuarantineUiState by mutableStateOf(QuarantineUiState.Loading)
        private set

    /** 本会话已还原成功的条数，界面用它给出"已还原 N 项"的可感知反馈。 */
    var restoredCount: Int by mutableStateOf(0)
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
     * 还原成功后待确认"要不要在手机端也恢复"的条目。
     * 非空即让界面弹询问框 —— 恢复是两件事：NAS 上搬回原位，手机上从回收站捞回来，不该替用户一起做。
     */
    var phoneRestorePrompt: List<QuarantinedItem> by mutableStateOf(emptyList())
        private set

    fun dismissPhoneRestorePrompt() {
        phoneRestorePrompt = emptyList()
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
                summary = summarizeRestoreBatch(items, results)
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
                "已还原 ${summary.okCount} 项。"
            } else {
                "已还原 ${summary.okCount} 项，${summary.failedCount} 项失败。"
            }
            // 还原成功才问手机端；失败的没搬回去，问了也没有意义。
            if (summary.okCount > 0) phoneRestorePrompt = summary.restored
        }
    }

    /** 批量彻底删除。调用方必须先做二次确认 —— 这里没有撤销。
     *  ⚠️ r304 例外：查看器「上滑 = 彻底删除」是用户 2026-11-09 明确拍板的**松手即删、不加确认框**，
     *  护栏只有 180px 阈值 + 红色提示条。别按「批量删除有确认框」的直觉把它补回去。 */
    fun deleteMany(items: List<QuarantinedItem>) {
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
            lastActionMessage = if (failed == 0) "已永久删除 $ok 项。" else "已删除 $ok 项，$failed 项失败。"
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
     */
    fun thumbnailUrl(item: QuarantinedItem): String =
        preferences.endpoint.trimEnd('/') + item.path.value
            .split('/')
            .joinToString("/") { android.net.Uri.encode(it) }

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
