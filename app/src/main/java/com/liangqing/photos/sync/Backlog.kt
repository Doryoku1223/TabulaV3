package com.liangqing.photos.sync

import androidx.compose.runtime.Immutable

/**
 * 积压清理被挡下的原因。任一非 null 时界面都不给「整理积压清单」的入口。
 */
enum class BacklogBlock {
    SCAN_INCOMPLETE,
    PHONE_SIDE_EMPTY,
    MATCH_RATE_TOO_LOW
}

/**
 * 一个只存在于 NAS 上的身份。[paths] 含它的**全部**副本路径 —— §2 实测有 48 组同名同大小的
 * 文件分散在「顶层散落」与「月份目录」两处，只搬一处等于没搬。
 */
@Immutable // r771：全 val + 只读 list（filter/map/listOf 快照，无原地变异），承诺不可变 ⇒ 长清单行可跳过重组。
data class NasOnlyItem(
    val identity: Identity,
    val paths: List<String>,
    val sizeBytes: Long?,
    /**
     * 该身份在 NAS 上的修改时间（毫秒，取全部副本里最晚的一个）。
     * 只用于"按新旧筛选/排序"：拿不到就是 null，界面归入"时间未知" —— 绝不拿文件名去猜。
     */
    val lastModifiedMillis: Long? = null
)

/**
 * 一个只存在于手机上的身份，以及它在手机上的**全部**可操作行。
 *
 * 它是"NAS 上没有"这件事的观测结果，不是"用户在 NAS 上删过"的证据 —— 后者只有基线能给。
 * 所以这份清单只用于**用户自己勾选后手删**，同步引擎永远不会从这里产出动作。
 */
@Immutable // r771：同上，全 val + 只读 list。
data class PhoneOnlyItem(
    val identity: Identity,
    val uris: List<String>,
    val relativePaths: List<String>,
    val mediaType: MediaType,
    /** 拍摄时间（毫秒，取全部副本里最晚的一个）；取不到为 null。 */
    val takenAtMillis: Long? = null
)

/**
 * §4.8 的历史积压报告。**与基线无关**：首次运行时基线为空，任何"vs 基线"的差集都等于全集，
 * 毫无意义，所以这里只用本轮两侧快照对照。
 */
@Immutable // r771：容器也标（全 val + 只读 list）—— 让四清单页在父层重组时可整体跳过。
data class BacklogReport(
    val nasOnly: List<NasOnlyItem>,
    val phoneOnlyCount: Int,
    val phoneOnly: List<PhoneOnlyItem>,
    /** 同名但字节数不同的配对。只展示，不产生任何动作。 */
    val sizeMismatch: List<SizeMismatchItem> = emptyList(),
    val alignedCount: Int,
    val phoneTotal: Int,
    val nasTotal: Int,
    val block: BacklogBlock?
) {
    /** 分母是手机侧而非 NAS 侧：NAS 比手机多是增量备份的正常形态，不该因此报警。 */
    val phoneMatchRate: Float
        get() = if (phoneTotal == 0) 0f else alignedCount.toFloat() / phoneTotal

    val nasOnlyBytes: Long
        get() = nasOnly.sumOf { it.sizeBytes ?: 0L }

    val canCleanUp: Boolean
        get() = block == null && nasOnly.isNotEmpty()
}

/**
 * r304：按忽略名单**就地过滤**现有报告，不重算。
 *
 * 为什么需要它：`NasSyncViewModel.currentBacklog` 优先读 `proposed?.backlog`，而缓存态
 * （`restoreCachedBacklog` 造出来的 Planned）根本没有 `proposed`、也就没有 `observed`。
 * 忽略操作在缓存态下无法重新 analyze，只能对现有报告做同一口径的过滤，
 * 否则界面表现是「已忽略 N 项」的计数涨了、清单还是原来那些项（r304 设备实测）。
 *
 * 口径与 [BacklogPlanner.analyze] 的 `ignored` 完全一致：
 * - NAS 独有 / 手机独有：按各自身份键过滤
 * - 大小不同：任一侧身份被忽略就整组隐藏（那组已经没意义了）
 * - **对齐统计不动**：忽略不允许美化匹配率
 */
fun BacklogReport.hidingIgnored(ignored: Set<String>): BacklogReport {
    if (ignored.isEmpty()) return this
    val nas = nasOnly.filter { it.identity.key !in ignored }
    val phone = phoneOnly.filter { it.identity.key !in ignored }
    val mismatch = sizeMismatch.filter {
        it.nasIdentity.key !in ignored && it.phoneIdentity.key !in ignored
    }
    if (nas.size == nasOnly.size && phone.size == phoneOnly.size && mismatch.size == sizeMismatch.size) {
        return this
    }
    val removedPhone = phoneOnly.size - phone.size
    return copy(
        nasOnly = nas,
        phoneOnly = phone,
        phoneOnlyCount = (phoneOnlyCount - removedPhone).coerceAtLeast(0),
        sizeMismatch = mismatch
    )
}

/**
 * r762（用户报障「撤销后在 NAS 独有里面也没有」）：撤销隔离要把条目**放回清单**。
 *
 * [hidingQuarantinedNas] 把条目从 proposed / state / stickyBacklog 和 Room 缓存里撤了，
 * 撤销却只做反向 MOVE —— 文件回到 NAS，清单还停在「已经搬走」的样子，用户看到的就是
 * 「照片在两边都不见了」。这里把当初摘掉的那几条原样并回去（按身份键去重，不动其它条目）。
 *
 * @param removed 撤销窗口里摘掉的条目（只用它的 nasOnly / sizeMismatch）。
 */
fun BacklogReport.restoringQuarantined(removed: BacklogReport): BacklogReport {
    if (removed.nasOnly.isEmpty() && removed.sizeMismatch.isEmpty()) return this
    val haveMismatch = sizeMismatch.mapTo(HashSet()) { it.nasIdentity.key }
    val addMismatch = removed.sizeMismatch.filter { it.nasIdentity.key !in haveMismatch }
    val withNas = restoringQuarantinedNas(removed.nasOnly)
    if (addMismatch.isEmpty()) return withNas
    return withNas.copy(sizeMismatch = withNas.sizeMismatch + addMismatch)
}

/**
 * r763（用户报障「隔离区下滑恢复后，NAS 独有里面恢复的比较慢」）：隔离区「还原」成功后，
 * 立刻把这几条并回 NAS 独有清单，而不是等下一轮自动扫描（节流 15 分钟）才冒出来。
 *
 * 只按身份键补缺，不重排、不动手机侧与对齐统计；隔离区页手里没有 `NasOnlyItem`，
 * 用「原路径 + 文件名 + 大小」就地拼一条（身份键 = 文件名@字节数，与扫描口径一致）。
 */
fun BacklogReport.restoringQuarantinedNas(items: List<NasOnlyItem>): BacklogReport {
    if (items.isEmpty()) return this
    val haveNas = nasOnly.mapTo(HashSet()) { it.identity.key }
    val addNas = items.filter { it.identity.key !in haveNas }
    if (addNas.isEmpty()) return this
    // r787（用户拍板「用 NAS 侧字节数」）：NAS 侧刚多回一条，它可能正是「大小不同」缺的那半边 ——
    // 同名但字节数与手机那份不同。原来这条路径只并 NAS 独有、不并大小不同，于是隔离区还原后
    // 用户去大小不同页找不到（撤销路径 `restoringQuarantined` 两清单都回，两条路不一致）。
    //
    // 只拿**新并回的这几条**去过检测器，再把结果增量补进现有清单：
    //   · 不整体重算 —— 现有 sizeMismatch 是扫描时按"未隐藏"的全量算的，`hidingIgnored` /
    //     `hidingQuarantinedNas` 之后再整体重算会把已隐藏条目的配对**复活**；
    //   · 身份键里的字节数就是刚 `stat` 到的 NAS 侧 size，配对规则与扫描同源（SizeMismatchDetector）。
    val extraMismatch = SizeMismatchDetector.detect(addNas, phoneOnly)
        .filter { it.nasIdentity.key !in sizeMismatch.mapTo(HashSet()) { existing -> existing.nasIdentity.key } }
    return if (extraMismatch.isEmpty()) copy(nasOnly = nasOnly + addNas)
    else copy(nasOnly = nasOnly + addNas, sizeMismatch = sizeMismatch + extraMismatch)
}

/**
 * r310：NAS 那份已移入隔离区后，把对应身份从**展示态**就地摘除。
 *
 * 与 [hidingIgnored] 的区别：隔离不动手机侧、只把 NAS 文件搬进隔离区，
 * 所以只摘 `nasOnly` 与 NAS 身份相同的 `sizeMismatch` 组；`phoneOnly` / 对齐统计一概不动。
 * 不重新 analyze —— `observed` 里那份文件还在，重算会把它又列回来。
 */
fun BacklogReport.hidingQuarantinedNas(keys: Set<String>): BacklogReport {
    if (keys.isEmpty()) return this
    val nas = nasOnly.filter { it.identity.key !in keys }
    val mismatch = sizeMismatch.filter { it.nasIdentity.key !in keys }
    if (nas.size == nasOnly.size && mismatch.size == sizeMismatch.size) return this
    return copy(nasOnly = nas, sizeMismatch = mismatch)
}

/**
 * 纯函数。注意它**不读方向开关** —— 积压不是"镜像删除"，是"承认历史"，
 * 因此 `mirrorOnPhoneDelete` / `mirrorOnNasDelete` 拨到哪边都不改变观测到的分歧。
 */
object BacklogPlanner {

    /**
     * @param ignored 用户显式忽略的身份。它们仍然参与"对齐"统计，但不再出现在任何清单里 ——
     *   否则每次重扫都要把同一批"我就是要留着"的差异重新翻一遍。
     */
    fun analyze(
        observed: ObservedState,
        policy: SyncPolicy,
        ignored: Set<String> = emptySet()
    ): BacklogReport {
        val nasIds = observed.nasPathsByIdentity.keys
        val phoneIds = observed.phoneByIdentity.keys
        val alignedCount = nasIds.count { it in phoneIds }
        val matchRate = if (phoneIds.isEmpty()) 0f else alignedCount.toFloat() / phoneIds.size

        val block = when {
            // 残缺扫描本身就把观测弄脏了，此时连清单都不给，只报"扫描不完整"。
            !observed.scanRun.complete -> BacklogBlock.SCAN_INCOMPLETE
            // 最坏的失败模式：没拿到照片权限 → 手机侧为空 → 整个 NAS 库看起来都是"手机删掉了"。
            phoneIds.isEmpty() -> BacklogBlock.PHONE_SIDE_EMPTY
            matchRate < policy.backlogMinPhoneMatchRate -> BacklogBlock.MATCH_RATE_TOO_LOW
            else -> null
        }

        val nasOnly = if (block == BacklogBlock.SCAN_INCOMPLETE) {
            emptyList()
        } else {
            (nasIds - phoneIds)
                .filter { it.key !in ignored }
                .sortedBy { it.key }
                .map { identity ->
                    NasOnlyItem(
                        identity = identity,
                        paths = observed.nasPathsByIdentity.getValue(identity).sorted(),
                        sizeBytes = Identities.sizeBytesOf(identity),
                        lastModifiedMillis = observed.nasLastModifiedByIdentity[identity]
                    )
                }
        }

        // 与 nasOnly 不同，这份清单在界面上是**可勾选删除**的，所以任何一道熔断生效时都不给：
        // 残缺扫描会把 NAS 侧读少、身份键失效会把"其实有"看成"独有"，两种都会把清单撑假。
        val phoneOnly = if (block != null) {
            emptyList()
        } else {
            (phoneIds - nasIds)
                .filter { it.key !in ignored }
                .sortedBy { it.key }
                .mapNotNull { identity ->
                val operable = observed.phoneByIdentity.getValue(identity)
                    .filter { it.isLocalEntity && !it.isTrashed }
                if (operable.isEmpty()) return@mapNotNull null
                PhoneOnlyItem(
                    identity = identity,
                    uris = operable.map { it.uri }.sorted(),
                    relativePaths = operable.map { it.relativePath }.distinct().sorted(),
                    mediaType = operable.first().mediaType,
                    takenAtMillis = operable.mapNotNull { it.dateTakenMillis }.maxOrNull()
                )
            }
        }

        return BacklogReport(
            nasOnly = nasOnly,
            phoneOnlyCount = (phoneIds - nasIds).size,
            phoneOnly = phoneOnly,
            sizeMismatch = SizeMismatchDetector.detect(nasOnly, phoneOnly),
            alignedCount = alignedCount,
            phoneTotal = phoneIds.size,
            nasTotal = nasIds.size,
            block = block
        )
    }
}
