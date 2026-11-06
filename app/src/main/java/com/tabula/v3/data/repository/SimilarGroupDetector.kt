package com.tabula.v3.data.repository

import android.content.Context
import com.tabula.v3.data.cache.HashCachePolicy
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 相似组数据类
 * 
 * @param images 组内图片列表（按时间排序）
 * @param startTime 组的最早时间
 * @param endTime 组的最晚时间
 */
data class SimilarGroup(
    val images: List<ImageFile>,
    val startTime: Long,
    val endTime: Long
) {
    /** 组内图片数量 */
    val size: Int get() = images.size

    /**
     * 组的唯一标识（用于冷却机制）。
     * 用 URI 而不是首张的 id：照片表与视频表的 _ID 各自自增，同一时刻的同号两条会撞成同一个组 id。
     */
    val id: String get() = "${startTime}_${images.firstOrNull()?.key ?: ""}"
    
    /** 组的时间跨度（毫秒） */
    val durationMs: Long get() = endTime - startTime
}

/**
 * 相似组检测器
 * 
 * 使用多维度相似度 + 约束并查集聚类算法检测相似照片组。
 * 
 * 核心特点：
 * 1. 多维度判断：时间 + 尺寸 + 文件大小 + 相册 + dHash
 * 2. 约束并查集：防止 single-linkage 桥接效应
 * 3. 组代表图：earliest/latest/medoid 三类代表
 * 4. 动态门槛：大组时自动提高合并门槛
 */
class SimilarGroupDetector(
    private val context: Context,
    private val hashCache: ImageHashCache
) {
    companion object {
        private const val TAG = "SimilarGroupDetector"
        
        /** 时间窗口：只比较此范围内的照片对（10分钟） */
        const val TIME_WINDOW_MS = 10 * 60 * 1000L
        
        /** 单组最大照片数：r240 起与 SimilarPairPolicy 同一份，禁止再串出 30 张一组。 */
        const val MAX_GROUP_SIZE = SimilarPairPolicy.MAX_GROUP_SIZE
        
        /** 大组阈值：超过后提高合并门槛。 */
        const val LARGE_GROUP_THRESHOLD = SimilarPairPolicy.LARGE_GROUP_THRESHOLD
        
        /** 并发计算哈希的批次大小 */
        private const val HASH_COMPUTE_BATCH_SIZE = 10
    }
    
    /**
     * 检测相似组（两阶段优化版）
     * 
     * 阶段1：元数据预筛选（快速，不计算哈希）
     * 阶段2：哈希验证（只对候选图片计算哈希）
     * 
     * @param images 所有图片列表
     * @return 相似组列表（按组大小降序排列）
     */
    suspend fun detectSimilarGroups(
        images: List<ImageFile>
    ): List<SimilarGroup> = withContext(Dispatchers.Default) {
        // 只在照片里找相似组：dHash 解的是位图，视频 URI 只会拿到 null；而且"一段视频"
        // 本来就不是"另一张相似的照片"，混进组里会让人把不相干的东西一起删掉。
        // 类型=视频 时这里给不出组，调用方（相似推荐模式）会回退到随机漫步。
        val photos = images.filterNot { it.isVideo }
        if (photos.size < 2) return@withContext emptyList()

        android.util.Log.d(TAG, "Detecting similar groups from ${photos.size} images")

        // Step 1: 按时间排序
        val sorted = photos.sortedBy { it.dateModified }
        
        // Step 2: 元数据预筛选 - 找出时间窗口内的候选图片对
        android.util.Log.d(TAG, "Phase 1: Metadata pre-filtering...")
        val candidatePairs = mutableListOf<Pair<Int, Int>>()
        val candidateImageIndices = mutableSetOf<Int>()
        
        for (i in sorted.indices) {
            for (j in (i + 1) until sorted.size) {
                val timeDiff = sorted[j].dateModified - sorted[i].dateModified
                if (timeDiff > TIME_WINDOW_MS) {
                    break
                }
                
                // 快速元数据检查（不需要哈希）
                val metaScore = calculateMetaScoreOnly(sorted[i], sorted[j])
                if (metaScore >= 25f) {  // 宽松阈值，后续哈希验证会进一步过滤
                    candidatePairs.add(i to j)
                    candidateImageIndices.add(i)
                    candidateImageIndices.add(j)
                }
            }
        }
        
        android.util.Log.d(TAG, "Found ${candidatePairs.size} candidate pairs, ${candidateImageIndices.size} unique images")
        
        if (candidatePairs.isEmpty()) {
            return@withContext emptyList()
        }
        
        // Step 3: 只对候选图片计算哈希
        val candidateImages = candidateImageIndices.map { sorted[it] }
        val hashMap = ensureHashesComputed(candidateImages)
        android.util.Log.d(TAG, "Phase 2: Computed hashes for ${candidateImages.size} candidate images")
        
        // Step 4: 约束并查集聚类（使用哈希验证）
        val unionFind = ConstrainedUnionFind(sorted, hashMap)
        
        for ((i, j) in candidatePairs) {
            val photo1 = sorted[i]
            val photo2 = sorted[j]
            val hash1 = hashMap[photo1.key]
            val hash2 = hashMap[photo2.key]
            
            // 计算完整相似度（含哈希）
            val (metaScore, hashDist) = calculateSimilarityWithHash(
                photo1, photo2, hash1, hash2
            )
            
            // 检查组大小
            val rootI = unionFind.find(i)
            val rootJ = unionFind.find(j)
            
            if (rootI == rootJ) continue
            
            val sizeI = unionFind.getGroupSize(i)
            val sizeJ = unionFind.getGroupSize(j)
            val combinedSize = sizeI + sizeJ
            
            // 决定是否连边（考虑组大小）
            if (!shouldConnectWithGroupSize(photo1, photo2, metaScore, hashDist, combinedSize)) {
                continue
            }
            
            // 代表图检查（防桥接）
            val repsI = unionFind.getRepresentatives(i)
            val repsJ = unionFind.getRepresentatives(j)
            
            val canJoinI = canJoinGroupWithRepCheck(j, repsI, sorted, hashMap)
            val canJoinJ = canJoinGroupWithRepCheck(i, repsJ, sorted, hashMap)
            
            if (canJoinI && canJoinJ) {
                unionFind.tryUnion(i, j)
            }
        }
        
        // Step 5: 收集结果
        val groups = collectGroups(sorted, unionFind)
        android.util.Log.d(TAG, "Detected ${groups.size} similar groups")
        
        groups
    }
    
    /**
     * 快速计算元数据分数（不需要哈希）
     * 用于预筛选阶段
     */
    private fun calculateMetaScoreOnly(photo1: ImageFile, photo2: ImageFile): Float {
        var score = 0f
        
        val timeDiffSeconds = abs(photo1.dateModified - photo2.dateModified) / 1000
        
        // 时间相近度（0-25分）
        score += when {
            timeDiffSeconds < 5 -> 25f
            timeDiffSeconds < 30 -> 22f
            timeDiffSeconds < 60 -> 18f
            timeDiffSeconds < 180 -> 14f
            timeDiffSeconds < 300 -> 10f
            timeDiffSeconds < 600 -> 5f
            else -> 0f
        }
        
        // 尺寸一致（0-20分）
        if (photo1.actualWidth == photo2.actualWidth && 
            photo1.actualHeight == photo2.actualHeight) {
            score += 20f
        } else {
            val aspectDiff = abs(photo1.aspectRatio - photo2.aspectRatio)
            if (aspectDiff < 0.02f) score += 12f
            else if (aspectDiff < 0.1f) score += 6f
        }
        
        // 文件大小相近（0-10分）
        val sizeDiffPercent = abs(photo1.size - photo2.size).toFloat() / 
                              maxOf(photo1.size, 1L)
        score += when {
            sizeDiffPercent < 0.05f -> 10f
            sizeDiffPercent < 0.10f -> 8f
            sizeDiffPercent < 0.20f -> 5f
            sizeDiffPercent < 0.30f -> 2f
            else -> 0f
        }
        
        // 同一相册（0-5分）
        if (photo1.bucketDisplayName != null && 
            photo1.bucketDisplayName == photo2.bucketDisplayName) {
            score += 5f
        }
        
        return score
    }
    
    /**
     * 确保所有图片的 pHash 已计算
     * 
     * @return Map<imageId, hash?>，hash 为 null 表示计算失败
     */
    suspend fun ensureHashesComputed(
        images: List<ImageFile>
    ): Map<String, Long?> = withContext(Dispatchers.IO) {
        if (images.isEmpty()) return@withContext emptyMap()
        
        val imageKeys = images.map { it.key }
        
        // Step 1: 批量查询已缓存的哈希
        val cached = hashCache.getHashesBatch(imageKeys)
        
        // Step 2: 找出需要计算的图片。r242 / G18：旧版本的失败记录已由
        // ImageHashCache.migrateStaleFailures() 整体清掉；当前版本算失败的不再反复重试，
        // 判定统一收在 HashCachePolicy，不在这里长第二份规则。
        val needCompute = images.filter { img ->
            HashCachePolicy.needsRecompute(cached[img.key]?.status, hashCache.cacheVersion)
        }

        // r242：一次重算几万张会把首屏卡死，本轮只处理预算内的一批；没算完的不写回，
        // 下次打开接着算（渐进式修复）。真机 51307 条失败缓存就是在这一步被慢慢消化的。
        val budget = HashCachePolicy.computeBudget(needCompute.size)
        val thisRun = needCompute.take(budget)
        val deferred = needCompute.size - budget
        android.util.Log.d(
            TAG,
            "Need to compute hash for ${needCompute.size} images, this run $budget, deferred $deferred"
        )
        
        // Step 3: 并发计算哈希（分批处理避免内存压力）
        val newResults = mutableMapOf<String, PerceptualHash.HashResult>()
        
        if (thisRun.isNotEmpty()) {
            try {
                thisRun.chunked(HASH_COMPUTE_BATCH_SIZE).forEach { batch ->
                    val batchResults = batch.map { img ->
                        async {
                            try {
                                img.key to PerceptualHash.computeDHash(context, img.uri)
                            } catch (e: CancellationException) {
                                throw e  // 重新抛出取消异常
                            } catch (e: Exception) {
                                // 单张图片计算失败不影响其他图片
                                android.util.Log.w(TAG, "Hash compute failed for ${img.displayName}: ${e.message}")
                                img.key to PerceptualHash.HashResult.Failed(e.message ?: "Unknown error")
                            }
                        }
                    }.awaitAll()
                    
                    batchResults.forEach { (id, result) ->
                        newResults[id] = result
                        // r242 / G18：真机 dHash 曾 51307 条全失败但缓存里只记 status，
                        // 失败原因从没露出来过。这里把 reason 打进 logcat，下一轮真机能直接定位。
                        if (result is PerceptualHash.HashResult.Failed) {
                            android.util.Log.w(TAG, "r242 dHash failed for $id: ${result.reason}")
                        }
                    }
                }
                
                // Step 4: 批量保存新计算的哈希
                hashCache.saveHashesBatch(newResults)
            } catch (e: CancellationException) {
                // 协程取消时重新抛出，让上层正确处理
                android.util.Log.d(TAG, "Hash computation cancelled")
                throw e
            } catch (e: Exception) {
                // 其他异常记录日志但不中断流程
                android.util.Log.e(TAG, "Hash computation error: ${e.message}", e)
            }
        }
        
        // Step 5: 合并结果返回
        val result = mutableMapOf<String, Long?>()
        
        // 已缓存的
        for ((imageId, cachedHash) in cached) {
            result[imageId] = cachedHash.hash
        }
        
        // 新计算的
        for ((imageId, hashResult) in newResults) {
            result[imageId] = when (hashResult) {
                is PerceptualHash.HashResult.Success -> hashResult.hash
                is PerceptualHash.HashResult.Failed -> null
            }
        }
        
        result
    }
    
    /**
     * 计算两张照片的相似度（含内容指纹）
     * 
     * @return Pair<元数据分数, Hash Hamming 距离?>
     */
    private fun calculateSimilarityWithHash(
        photo1: ImageFile,
        photo2: ImageFile,
        hash1: Long?,
        hash2: Long?
    ): Pair<Float, Int?> {
        var metaScore = 0f
        
        val timeDiffSeconds = abs(photo1.dateModified - photo2.dateModified) / 1000
        
        // ========== 时间相近度（0-25分）==========
        metaScore += when {
            timeDiffSeconds < 5 -> 25f      // 连拍级别
            timeDiffSeconds < 30 -> 22f     // 快速切换角度
            timeDiffSeconds < 60 -> 18f     // 同一分钟内
            timeDiffSeconds < 180 -> 14f    // 3分钟内（多角度拍摄）
            timeDiffSeconds < 300 -> 10f    // 5分钟内
            timeDiffSeconds < 600 -> 5f     // 10分钟内
            else -> 0f
        }
        
        // ========== 尺寸一致（0-20分）==========
        // 使用 actualWidth/actualHeight（考虑 EXIF 旋转）
        if (photo1.actualWidth == photo2.actualWidth && 
            photo1.actualHeight == photo2.actualHeight) {
            metaScore += 20f
        } else {
            val aspectDiff = abs(photo1.aspectRatio - photo2.aspectRatio)
            if (aspectDiff < 0.02f) metaScore += 12f
            else if (aspectDiff < 0.1f) metaScore += 6f
        }
        
        // ========== 文件大小相近（0-10分）==========
        val sizeDiffPercent = abs(photo1.size - photo2.size).toFloat() / 
                              maxOf(photo1.size, 1L)
        metaScore += when {
            sizeDiffPercent < 0.05f -> 10f   // 5%以内
            sizeDiffPercent < 0.10f -> 8f    // 10%以内
            sizeDiffPercent < 0.20f -> 5f    // 20%以内
            sizeDiffPercent < 0.30f -> 2f    // 30%以内
            else -> 0f
        }
        
        // ========== 同一相册（0-5分）==========
        // 权重降低，避免截图误判
        if (photo1.bucketDisplayName != null && 
            photo1.bucketDisplayName == photo2.bucketDisplayName) {
            metaScore += 5f
        }
        
        // ========== pHash Hamming 距离 ==========
        val hashDistance = if (hash1 != null && hash2 != null) {
            PerceptualHash.hammingDistance(hash1, hash2)
        } else {
            null
        }
        
        return metaScore to hashDistance
    }
    
    /**
     * 判断两张照片是否应该连边
     */
    private fun shouldConnect(
        photo1: ImageFile,
        photo2: ImageFile,
        metaScore: Float,
        hashDistance: Int?
    ): Boolean {
        // r240：判定权交回给「画面像不像」。旧规则把指纹距离放宽到 14、缺失时可靠元数据硬连，
        // 结果连拍整段被串成 30 张一组。规则统一收在 SimilarPairPolicy，检测器不留第二份阈值。
        val sameResolution = (photo1.actualWidth == photo2.actualWidth &&
                              photo1.actualHeight == photo2.actualHeight)
        // 指纹算不出来时的唯一兜底：字节数 + 分辨率全等（真副本），连拍字节数不同不会混进来。
        // r242：同分辨率不再是硬门槛（压缩/转存过的副本画面一样但尺寸变了）。
        // 这里仍算 exactFingerprint 作指纹缺失时的唯一兜底，保险丝不能一起拆。
        val exactFingerprint = sameResolution && photo1.size == photo2.size
        return SimilarPairPolicy.shouldConnect(
            hashDistance, metaScore, exactFingerprint
        )
    }
    
    /**
     * 考虑组大小的连边判断
     */
    private fun shouldConnectWithGroupSize(
        photo1: ImageFile,
        photo2: ImageFile,
        metaScore: Float,
        hashDistance: Int?,
        combinedSize: Int
    ): Boolean {
        // 基础判断
        if (!shouldConnect(photo1, photo2, metaScore, hashDistance)) {
            return false
        }
        
        // r240：连边本身已只认 hashDist ≤ 6 + 同分辨率，这里只在大组时抬高元数据下限，
        // 不再出现「大组反而允许 hashDist 10」这种放宽口子。
        if (combinedSize > LARGE_GROUP_THRESHOLD && metaScore < 40f) {
            return false
        }
        // 接近单组上限时只收「几乎一模一样」的两张。
        if (combinedSize > MAX_GROUP_SIZE - 2 && hashDistance != null && hashDistance > 2) {
            return false
        }
        
        return true
    }
    
    /**
     * 代表图约束检查
     */
    private fun canJoinGroupWithRepCheck(
        newPhotoIdx: Int,
        groupReps: List<Int>,
        images: List<ImageFile>,
        hashMap: Map<String, Long?>
    ): Boolean {
        val newPhoto = images[newPhotoIdx]
        val newHash = hashMap[newPhoto.key]
        
        // r240：从「与任一代表相似」改成「与所有代表都高度相似」。
        // 旧逻辑用 any + hashDist ≤ 8，A~B、B~C 就能把 A/B/C 串成一组 —— 连拍正是这样滚成 30 张的。
        // 现在等价于星形分组：新成员必须和组内每张都像，传递闭包不再扩散。
        if (groupReps.isEmpty()) return true
        return groupReps.all { repIdx ->
            val repPhoto = images[repIdx]
            val repHash = hashMap[repPhoto.key]
            val sameRes = (newPhoto.actualWidth == repPhoto.actualWidth &&
                          newPhoto.actualHeight == repPhoto.actualHeight)
            val exactFingerprint = sameRes && newPhoto.size == repPhoto.size
            val hashDist = if (newHash != null && repHash != null) {
                PerceptualHash.hammingDistance(newHash, repHash)
            } else {
                null
            }
            SimilarPairPolicy.contentMatches(hashDist, exactFingerprint)
        }
    }
    
    /**
     * 收集聚类结果
     */
    private fun collectGroups(
        sorted: List<ImageFile>,
        unionFind: ConstrainedUnionFind
    ): List<SimilarGroup> {
        val groups = mutableMapOf<Int, MutableList<ImageFile>>()
        
        for (i in sorted.indices) {
            val root = unionFind.find(i)
            groups.getOrPut(root) { mutableListOf() }.add(sorted[i])
        }
        
        return groups.values
            .filter { it.size >= 2 }
            .map { groupImages ->
                SimilarGroup(
                    images = groupImages.sortedBy { it.dateModified },
                    startTime = groupImages.minOf { it.dateModified },
                    endTime = groupImages.maxOf { it.dateModified }
                )
            }
            .sortedByDescending { it.images.size }
    }
    
    // ========== 内部类：约束并查集 ==========
    
    /**
     * 组代表图集合
     */
    private data class GroupRepresentatives(
        val earliestIdx: Int,
        val latestIdx: Int,
        val medoidIdx: Int
    ) {
        fun toList(): List<Int> = listOf(earliestIdx, medoidIdx, latestIdx).distinct()
    }
    
    /**
     * 约束并查集
     */
    private inner class ConstrainedUnionFind(
        private val images: List<ImageFile>,
        private val hashMap: Map<String, Long?>
    ) {
        private val size = images.size
        private val parent = IntArray(size) { it }
        private val rank = IntArray(size) { 0 }
        private val groupSize = IntArray(size) { 1 }
        private val representatives = mutableMapOf<Int, GroupRepresentatives>()
        
        init {
            for (i in 0 until size) {
                representatives[i] = GroupRepresentatives(i, i, i)
            }
        }
        
        fun find(x: Int): Int {
            if (parent[x] != x) {
                parent[x] = find(parent[x])
            }
            return parent[x]
        }
        
        fun getGroupSize(x: Int): Int = groupSize[find(x)]
        
        fun getRepresentatives(x: Int): List<Int> {
            return representatives[find(x)]?.toList() ?: listOf(x)
        }
        
        fun tryUnion(x: Int, y: Int): Boolean {
            val rootX = find(x)
            val rootY = find(y)
            
            if (rootX == rootY) return true
            
            val newSize = groupSize[rootX] + groupSize[rootY]
            if (newSize > MAX_GROUP_SIZE) {
                return false
            }
            
            val (smaller, larger) = if (rank[rootX] < rank[rootY]) {
                rootX to rootY
            } else {
                rootY to rootX
            }
            
            parent[smaller] = larger
            if (rank[rootX] == rank[rootY]) {
                rank[larger]++
            }
            
            groupSize[larger] = newSize
            
            val repsX = representatives[rootX]
            val repsY = representatives[rootY]
            if (repsX != null && repsY != null) {
                representatives[larger] = selectNewRepresentatives(repsX, repsY)
            }
            representatives.remove(smaller)
            
            return true
        }
        
        private fun selectNewRepresentatives(
            repsX: GroupRepresentatives,
            repsY: GroupRepresentatives
        ): GroupRepresentatives {
            val candidates = listOf(
                repsX.earliestIdx, repsX.latestIdx, repsX.medoidIdx,
                repsY.earliestIdx, repsY.latestIdx, repsY.medoidIdx
            ).distinct()
            
            val earliest = candidates.minByOrNull { images[it].dateModified }!!
            val latest = candidates.maxByOrNull { images[it].dateModified }!!
            val medoid = selectMedoid(candidates)
            
            return GroupRepresentatives(earliest, latest, medoid)
        }
        
        private fun selectMedoid(candidates: List<Int>): Int {
            if (candidates.size <= 1) return candidates.first()
            
            return candidates.minByOrNull { candidate ->
                val hash = hashMap[images[candidate].key]
                if (hash == null) {
                    Int.MAX_VALUE.toDouble()
                } else {
                    val distances = candidates
                        .filter { it != candidate }
                        .mapNotNull { other ->
                            val otherHash = hashMap[images[other].key]
                            otherHash?.let { PerceptualHash.hammingDistance(hash, it) }
                        }
                    
                    if (distances.isEmpty()) {
                        Int.MAX_VALUE.toDouble()
                    } else {
                        distances.average()
                    }
                }
            } ?: candidates.first()
        }
    }
}
