package com.liangqing.photos.sync

data class DeletableMedia(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long
)

interface PendingLedger {
    suspend fun enqueue(identity: Identity, source: DeletionSource)
}

interface UriIdentityLookup {
    /** 从索引里回查 URI 对应的身份键；未收录过的 URI 不会出现在结果里。 */
    suspend fun identityKeysFor(uris: List<String>): Map<String, String>
}

/**
 * 本 App 筛选会话的删除意图记账点。
 *
 * 刻意**不读方向开关**：账本记录的是"用户确实主动筛掉了这张"，
 * 而要不要连带 NAS 由执行时的档位决定。若在记账时就固化档位，
 * 用户事后打开镜像开关将无法补做此前主动筛掉的内容。
 */
class DeletePipeline(
    private val ledger: PendingLedger,
    private val uriLookup: UriIdentityLookup
) {

    suspend fun recordCull(deleted: List<DeletableMedia>): Int {
        deleted.forEach { media ->
            ledger.enqueue(
                identity = Identities.of(media.displayName, media.sizeBytes),
                source = DeletionSource.CULL_SESSION
            )
        }
        return deleted.size
    }

    /**
     * 只按 URI 删除的路径（相册清理）。身份只能从索引回查，
     * 回查不到就不记账 —— 宁可 NAS 上留一份没同步的副本，也不凭猜测去删。
     */
    suspend fun recordCullByUris(deletedUris: List<String>): UriRecording {
        if (deletedUris.isEmpty()) return UriRecording(0, 0)

        val resolved = uriLookup.identityKeysFor(deletedUris)

        resolved.values.forEach { key ->
            ledger.enqueue(Identity(key), DeletionSource.CULL_SESSION)
        }

        return UriRecording(recorded = resolved.size, unresolved = deletedUris.size - resolved.size)
    }
}

data class UriRecording(val recorded: Int, val unresolved: Int)
