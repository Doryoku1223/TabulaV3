package com.liangqing.photos.sync

object Fixtures {

    fun identity(name: String, size: Long = 100L): Identity = Identities.of(name, size)

    fun phone(
        name: String,
        size: Long = 100L,
        uri: String = "content://media/external/images/media/${name.hashCode()}",
        relativePath: String = "DCIM/Camera/",
        mediaType: MediaType = MediaType.IMAGE,
        isLocalEntity: Boolean = true,
        isTrashed: Boolean = false
    ): PhoneEntry = PhoneEntry(
        identity = identity(name, size),
        uri = uri,
        relativePath = relativePath,
        mediaType = mediaType,
        isLocalEntity = isLocalEntity,
        isTrashed = isTrashed
    )

    fun observed(
        nasPathsByIdentity: Map<Identity, Set<String>> = emptyMap(),
        phoneEntries: List<PhoneEntry> = emptyList(),
        complete: Boolean = true,
        scanId: Long = 1L,
        outOfScope: Set<Identity> = emptySet()
    ): ObservedState = ObservedState(
        scanRun = ScanRun(id = scanId, complete = complete),
        nasPathsByIdentity = nasPathsByIdentity,
        phoneByIdentity = phoneEntries.groupBy { it.identity },
        phoneOutOfScopeIdentities = outOfScope
    )

    fun baseline(
        nasPathsByIdentity: Map<Identity, Set<String>> = emptyMap(),
        phoneEntries: List<PhoneEntry> = emptyList(),
        pending: List<PendingDelete> = emptyList()
    ): SyncBaseline = SyncBaseline(
        nasPathsByIdentity = nasPathsByIdentity,
        phoneByIdentity = phoneEntries.groupBy { it.identity },
        pending = pending
    )

    fun nasPaths(names: Collection<String>, dir: String = "Camera"): Map<Identity, Set<String>> =
        names.associate { name -> identity(name) to setOf("$dir/$name") }

    fun phones(names: Collection<String>): List<PhoneEntry> =
        names.map { phone(it, uri = "content://media/$it") }

    fun mirrorNas(policy: SyncPolicy = SyncPolicy.default()) = policy.copy(nasDelete = NasDeletePolicy.MIRROR)

    // ratio 2f 使阈值恒为基线两倍，而删除数不可能超过基线，因此熔断必然不触发。
    fun noScaleBreaker(policy: SyncPolicy) =
        policy.copy(scaleRatio = 2f, scaleCap = Int.MAX_VALUE)

    fun noGalleryGates(policy: SyncPolicy) =
        policy.copy(galleryBulkBlockedAbove = Int.MAX_VALUE, gallerySingleConfirmMax = Int.MAX_VALUE)

    fun relaxedNasSide(policy: SyncPolicy = SyncPolicy.default()) =
        noScaleBreaker(mirrorNas(policy))

    fun phoneMirroring(policy: SyncPolicy = SyncPolicy.default()) =
        noGalleryGates(
            noScaleBreaker(
                policy.copy(
                    phoneDelete = PhoneDeletePolicy.MIRROR,
                    nasDelete = NasDeletePolicy.NAS_ONLY
                )
            )
        )

    // 手机→NAS 镜像，但保留 §4.6 的真实分级阈值（30 / 300），只关掉规模熔断。
    fun phoneMirroringWithRealGates(policy: SyncPolicy = SyncPolicy.default()) =
        noScaleBreaker(
            policy.copy(
                phoneDelete = PhoneDeletePolicy.MIRROR,
                nasDelete = NasDeletePolicy.NAS_ONLY
            )
        )

    fun phoneOnly(policy: SyncPolicy = SyncPolicy.default()) =
        noScaleBreaker(
            policy.copy(
                phoneDelete = PhoneDeletePolicy.PHONE_ONLY,
                nasDelete = NasDeletePolicy.NAS_ONLY
            )
        )
}
