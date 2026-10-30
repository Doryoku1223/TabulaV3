package com.liangqing.photos.nas

/**
 * 连接失败时的逐级定位。
 *
 * 光报一个 "404" 没法判断是共享名打错、路径写错、还是手机根本没连上家里 WiFi ——
 * 而这三种情况的修法完全不同。这里把配置的根路径拆成一层层，从共享根开始逐级 PROPFIND，
 * 报出**第一个失败的层级**，一眼就能看出该改哪里。
 */
data class PathProbeStep(
    val path: NasPath,
    val outcome: String
)

data class PathProbeReport(
    val steps: List<PathProbeStep>,
    val firstFailure: PathProbeStep?
) {
    /** 失败发生在共享根本身 —— 多半是共享名错了，或者根本没连上 NAS。 */
    val failedAtShareRoot: Boolean
        get() = firstFailure != null && firstFailure == steps.firstOrNull()

    val reachedDepth: Int get() = steps.count { it.outcome == OK }

    companion object {
        const val OK = "ok"
    }
}

class NasConnectivityProbe(private val client: NasClient) {

    /**
     * @param root 形如 `/共享名/相册备份/...` 的绝对路径
     */
    suspend fun probe(root: NasPath): PathProbeReport {
        val steps = mutableListOf<PathProbeStep>()
        for (path in ancestorsOf(root)) {
            val outcome = describe(path)
            steps += PathProbeStep(path, outcome)
            // 父目录都不存在就没必要再问下面的层级，白打请求。
            if (outcome != PathProbeReport.OK) break
        }
        return PathProbeReport(steps, steps.firstOrNull { it.outcome != PathProbeReport.OK })
    }

    private suspend fun describe(path: NasPath): String = when (val listing = client.listDirectory(path)) {
        is DirListing.Found -> PathProbeReport.OK
        is DirListing.NotFound -> "404 不存在"
        is DirListing.Failed -> "失败：${listing.lastError}"
    }

    /**
     * 共享根（第一段）+ 其后每一层目录，最后带上根本身。
     * 第一段是共享名，它单独失败说明名字错了或 NAS 上没有这个共享。
     */
    internal fun ancestorsOf(root: NasPath): List<NasPath> {
        val segments = root.value.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return emptyList()
        return (1..segments.size).map { NasPath.of("/" + segments.take(it).joinToString("/")) }
    }
}
