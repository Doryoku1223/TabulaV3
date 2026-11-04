package com.liangqing.photos.nas

import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.Identity

/** 隔离区里的一个文件，连同它应当被还原回的原路径。 */
data class QuarantinedItem(
    val path: NasPath,
    val originalPath: NasPath,
    val month: String,
    val displayName: String,
    val sizeBytes: Long?,
    /** 搬进隔离区的时间（NAS 上的修改时间，毫秒）；拿不到为 null。 */
    val lastModifiedMillis: Long? = null
)

data class QuarantineListing(
    val items: List<QuarantinedItem>,
    val incompleteBecause: List<String>,
    /** 路径不符合「隔离区/年月/原相对路径」、没法还原、因此没列进 [items] 的条目数。 */
    val skippedMalformedPaths: Int = 0
) {
    val isComplete: Boolean get() = incompleteBecause.isEmpty()
}

/**
 * 隔离区浏览与逐项还原（§5.2）。
 *
 * 还原走 `MOVE`，不是复制：搬回去之后隔离区里就不再有它，不会出现"两处都在"的歧义状态。
 * 目标目录可能已被用户删掉（例如整个月份目录空了），所以先逐级 `ensureCollection`。
 */
class QuarantineRepository(
    private val client: NasClient,
    private val photosRoot: NasPath,
    private val quarantineRoot: NasPath
) {

    // 批量还原是并发的（限流 4）：这个去重集合必须线程安全，否则并发 ensure 会撞坏 HashSet。
    private val ensuredDirectories: MutableSet<String> =
        java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())

    suspend fun list(): QuarantineListing {
        // 从没隔离过任何东西时目录根本不存在。扫描器会把"目录不存在"记成扫描不完整，
        // 但在这里它是正常的空状态，必须先单独判掉，否则界面会误报"扫描有问题"。
        when (val root = client.listDirectory(quarantineRoot)) {
            is DirListing.NotFound -> return QuarantineListing(emptyList(), emptyList())
            is DirListing.Failed -> return QuarantineListing(emptyList(), listOf(root.lastError))
            is DirListing.Found -> Unit
        }

        val scan = NasScanner(client).scan(listOf(quarantineRoot))
        var malformed = 0
        val items = scan.identities.flatMap { (identity, paths) ->
            paths.mapNotNull { path ->
                val item = toQuarantinedItem(identity, path, scan.lastModifiedByIdentity[identity])
                if (item == null) malformed++
                item
            }
        }.sortedWith(compareBy<QuarantinedItem> { it.month }.thenBy { it.path.value })

        // 路径畸形的条目以前被 mapNotNull 悄悄丢掉：界面上凭空少几项，用户完全看不出来。
        // 现在计数并写进 incompleteBecause（界面已有这个展示位），文件本身仍在 NAS 上。
        val problems = scan.incompleteBecause.toMutableList()
        if (malformed > 0) {
            problems += "有 $malformed 个隔离文件路径不符合「隔离区/年月/原相对路径」格式，界面未列出；" +
                "文件仍在 NAS 上，可到隔离区目录里查看。"
        }

        return QuarantineListing(items, problems, malformed)
    }

    private fun toQuarantinedItem(identity: Identity, path: String, modifiedMillis: Long?): QuarantinedItem? {
        val nasPath = NasPath.of(path)
        val original = QuarantinePaths.originalOf(nasPath, photosRoot, quarantineRoot) ?: return null
        return QuarantinedItem(
            path = nasPath,
            originalPath = original,
            month = QuarantinePaths.monthOf(nasPath, quarantineRoot).orEmpty(),
            displayName = nasPath.name,
            sizeBytes = Identities.sizeBytesOf(identity),
            lastModifiedMillis = modifiedMillis
        )
    }

    /** 彻底删除。不可恢复，界面必须二次确认。 */
    suspend fun delete(item: QuarantinedItem): NasOutcome = client.delete(item.path)

    suspend fun restore(item: QuarantinedItem): NasOutcome {
        val parent = item.originalPath.parent()
        if (parent.value !in ensuredDirectories) {
            val ensured = client.ensureCollection(parent)
            if (ensured is NasOutcome.Failed) return ensured
            ensuredDirectories += parent.value
        }
        return client.move(item.path, item.originalPath)
    }
}
