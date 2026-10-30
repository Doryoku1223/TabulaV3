package com.liangqing.photos.sync

data class SyncBaseline(
    val nasPathsByIdentity: Map<Identity, Set<String>>,
    val phoneByIdentity: Map<Identity, List<PhoneEntry>>,
    val pending: List<PendingDelete>
) {
    companion object {
        val EMPTY = SyncBaseline(emptyMap(), emptyMap(), emptyList())
    }
}

data class ObservedState(
    val scanRun: ScanRun,
    val nasPathsByIdentity: Map<Identity, Set<String>>,
    val phoneByIdentity: Map<Identity, List<PhoneEntry>>,
    /**
     * 手机上有、但不在本次「备份范围」里的身份。
     *
     * 引擎必须把这些身份**排除在所有删除判断之外**：范围收窄后它们从 phoneByIdentity 里消失，
     * 若按"手机删了"处理就会把 NAS 上的对应文件搬进隔离区（实测就是这么误隔离的）。
     */
    val phoneOutOfScopeIdentities: Set<Identity> = emptySet(),
    /**
     * NAS 上每个身份最晚的修改时间。只喂给「按新旧筛选」，**不参与任何同步判断** ——
     * 时间缺失时只是筛不了，绝不会因为"读不到时间"而产出删除。
     */
    val nasLastModifiedByIdentity: Map<Identity, Long> = emptyMap()
)

data class PendingDelete(
    val identity: Identity,
    val source: DeletionSource,
    val confirmed: Boolean
)
