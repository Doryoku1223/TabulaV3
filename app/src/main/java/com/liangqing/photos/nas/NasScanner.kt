package com.liangqing.photos.nas

import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.Identity
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout

data class NasScanResult(
    val identities: Map<Identity, Set<String>>,
    /**
     * 每个身份在 NAS 上最晚的修改时间（毫秒）。只给"按新旧筛选"用，不参与身份键、不参与同步判断。
     * 拿不到时间的身份不会出现在这里 —— 缺就是缺，不拿别的字段顶替。
     */
    val lastModifiedByIdentity: Map<Identity, Long> = emptyMap(),
    val mediaFiles: Int,
    val directoriesVisited: Int,
    val incompleteBecause: List<String>,
    /**
     * 这轮**实际跳过没列**的目录数。用来在界面上说清"这次是真扫了还是抄了上次"，
     * 也方便出问题时判断某目录有没有被误剪。
     */
    val directoriesPruned: Int = 0,
    /** 本轮靠快照回放、没真去 PROPFIND 的目录名单；与 [directoriesPruned] 同一批，可展开核对。 */
    val prunedRoots: List<String> = emptyList(),
    /** 本轮结束时各目录的最新快照，调用方整份存下来给下一轮用。 */
    val snapshots: DirSnapshots = emptyMap()
) {
    val isComplete: Boolean get() = incompleteBecause.isEmpty()
}

class NasScanner(
    private val client: NasClient,
    private val extensions: Set<String> = DEFAULT_EXTENSIONS,
    private val excludedPrefixes: Set<NasPath> = emptySet(),
    /**
     * 同时发几个 PROPFIND。
     *
     * 实测（现网 NAS，320 目录 / 28276 文件 / 25 MB）：
     * 串行 8.4 秒（冷机首轮 46 秒，磁盘刚唤醒），并发 4 → 4.3 秒，并发 8 → 3.05 秒，并发 16 → 2.17 秒。
     * 极空间只接受 `Depth: 0/1`（2 / 3 / infinity 一律 403），所以拿不到"一个请求整棵树"，
     * 并发是这里唯一的杠杆。默认 8 是拐点前后最稳的一档：再抬收益递减，而并发越高越容易撞上服务端限流。
     */
    private val concurrency: Int = DEFAULT_CONCURRENCY,
    /**
     * 单个目录的最长等待，**墙钟上限**。超时按失败记进 `problems`（完整性熔断自动生效），
     * 而不是悄悄当空目录。单测传小值，不必真等 40 秒。
     *
     * r274 之前这个上限是摆设：`withTimeout` 取消不了阻塞的 socket 读，真实等待由
     * `WebDavConfig.readTimeoutMillis`（120s）决定。现在 `WebDavNasClient` 把取消接到
     * `Call.cancel()`，取消即断流，这里的数字才真的是上限。
     */
    private val directoryTimeoutMillis: Long = DEFAULT_DIRECTORY_TIMEOUT_MS
) {

    private val identities = LinkedHashMap<Identity, MutableSet<String>>()
    private val lastModified = LinkedHashMap<Identity, Long>()
    private val problems = mutableListOf<String>()
    private var mediaFiles = 0
    private var directoriesVisited = 0
    private var pruned = 0
    private val prunedRoots = mutableListOf<String>()
    private val fresh = LinkedHashMap<NasPath, DirSnapshot>()

    suspend fun scan(roots: List<NasPath>, snapshots: DirSnapshots = emptyMap()): NasScanResult {
        identities.clear()
        lastModified.clear()
        problems.clear()
        mediaFiles = 0
        directoriesVisited = 0
        fresh.clear()
        pruned = 0
        prunedRoots.clear()

        // 逐层并发：同一层里并发受限，合并时按发起顺序串起来，结果与串行版本逐项一致。
        // 这样"哪一轮读了哪些目录"完全可复现，出问题能直接和串行实现对照。
        var frontier = roots.filterNot(::isExcluded)
        val gate = Semaphore(concurrency.coerceAtLeast(1))
        val carryIndex = ScanPruning.CarryIndex(snapshots)

        while (frontier.isNotEmpty()) {
            val listings = coroutineScope {
                frontier.map { directory ->
                    async {
                        gate.withPermit {
                            try {
                                withTimeout(directoryTimeoutMillis) { client.listDirectory(directory) }
                            } catch (e: TimeoutCancellationException) {
                                DirListing.Failed(1, "单目录读取超过 ${directoryTimeoutMillis}ms")
                            }
                        }
                    }
                }.awaitAll()
            }

            val next = mutableListOf<NasPath>()
            frontier.forEachIndexed { index, directory ->
                directoriesVisited++
                when (val listing = listings[index]) {
                    is DirListing.Found -> recordDirectory(directory, listing.entries, snapshots, carryIndex, next)

                    // 404 也记为问题：配置的前缀打错或共享被改名时，宁可整轮不产出删除候选，
                    // 也不能把它读成"这个目录空了"，那会伪装成全库被删。
                    // 注意这里**不回放快照**：扫不动就是扫不动，让这轮不完整，由熔断挡住删除。
                    DirListing.NotFound -> problems += "${directory.value} (404)"

                    is DirListing.Failed -> problems += "${directory.value} (${listing.lastError})"
                }
            }
            frontier = next
        }

        return NasScanResult(identities, lastModified, mediaFiles, directoriesVisited, problems, pruned, prunedRoots.toList(), fresh)
    }

    /**
     * 处理一个刚列出来的目录：记下它自己的快照，决定它的子目录是入队还是跳过。
     *
     * 目录自身的 mtime 从 `Depth:1` 响应里的"自己那一条"拿 —— 所以连根目录也能被快照，
     * 只是根目录永远要列（它不是任何目录的子项，没人给它做跳过判定）。
     */
    private fun recordDirectory(
        directory: NasPath,
        entries: List<NasItem>,
        previous: DirSnapshots,
        carryIndex: ScanPruning.CarryIndex,
        enqueue: MutableList<NasPath>
    ) {
        val selfMtime = entries.firstOrNull { it.path == directory }?.lastModified?.let(NasDates::parseMillis)
        val files = entries.filter { !it.isCollection && it.path != directory }
        if (selfMtime != null) fresh[directory] = DirSnapshot(selfMtime, files)

        entries.forEach { item ->
            when {
                // Depth:1 的响应包含目录自身，不跳过就会无限自环。
                item.path == directory -> Unit

                item.isCollection -> {
                    if (isExcluded(item.path)) return@forEach
                    val snapshot = previous[item.path]
                    if (!ScanPruning.shouldSkip(NasDates.parseMillis(item.lastModified), snapshot)) {
                        enqueue.add(item.path)
                        return@forEach
                    }
                    // 跳过 ≠ 当它不存在：必须把**整棵子树**上次的内容原样喂回同一套统计。
                    // 只回放这一层是不够的 —— 相册目录本身往往不放文件，照片都在月份子目录里，
                    // 少回放一层就会少一批身份，规划器把它读成"NAS 上删了"，进而去删手机上的原件。
                    val carried = carryIndex.under(item.path)
                    pruned += carried.size
                    carried.forEach { (heldPath, held) ->
                        // 名单与计数用同一批目录：凡是这轮回放、没真去 PROPFIND 的都列出来。
                        prunedRoots += heldPath.value
                        fresh[heldPath] = held
                        held.entries.forEach { acceptFile(heldPath, it) }
                    }
                }

                else -> acceptFile(directory, item)
            }
        }
    }

    private fun acceptFile(directory: NasPath, item: NasItem) {
        val extension = item.displayName.substringAfterLast('.', "").lowercase()
        if (extension !in extensions) return

        val size = item.sizeBytes
        if (size == null) {
            problems += "${item.path.value} (无 getcontentlength)"
            return
        }

        val identity = Identities.of(item.displayName, size)
        identities.getOrPut(identity) { LinkedHashSet() }.add(item.path.value)
        // 同一身份可能有多个副本（顶层散落 + 月份目录），按最晚的那个算 —— 用户看到的是"最近一次动过它"。
        NasDates.parseMillis(item.lastModified)?.let { millis ->
            val previous = lastModified[identity]
            if (previous == null || millis > previous) lastModified[identity] = millis
        }
        mediaFiles++
    }

    private fun isExcluded(path: NasPath): Boolean =
        excludedPrefixes.any { path.startsWith(it) }

    companion object {
        const val DEFAULT_CONCURRENCY = 8

        /** 单目录最长等待；40s 足够极空间冷盘唤醒，又不会让 120s×3 拖死整层。 */
        const val DEFAULT_DIRECTORY_TIMEOUT_MS = 40_000L

        val DEFAULT_EXTENSIONS = setOf(
            "jpg", "jpeg", "heic", "heif", "png", "gif", "webp", "dng",
            "mp4", "mov", "3gp", "mkv", "avi", "webm"
        )
    }
}
