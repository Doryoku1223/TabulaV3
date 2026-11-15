package com.tabula.v3.data.repository

import android.content.Context
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.RecommendMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 照片推荐引擎
 * 
 * 支持两种推荐模式：
 * 1. 随机漫步模式：真正随机抽取照片，抽取过的照片会进入冷却期，短期内不会再被抽中
 * 2. 相似推荐模式：使用多维度聚类算法检测相似照片组，整组呈现给用户
 * 
 * 两种模式使用独立的冷却机制：
 * - 随机漫步：以单张照片为单位冷却
 * - 相似推荐：以相似组为单位冷却
 * 
 * 屏蔽图集功能：
 * - 用户可标记某些图集为"已整理/屏蔽"，这些图集中的照片不会出现在推荐流中
 * - 通过 AlbumManager.getExcludedAlbumIds() 获取被屏蔽的图集列表
 */
class RecommendationEngine(
    private val context: Context
) {
    private val preferences = AppPreferences(context)
    private val hashCache = ImageHashCache.getInstance(context)
    private val similarGroupDetector = SimilarGroupDetector(hashCache)
    private val albumManager = AlbumManager.getInstance(context)
    
    // 缓存检测到的相似组（避免重复检测）
    private var cachedSimilarGroups: List<SimilarGroup>? = null
    private var cacheTimestamp: Long = 0L
    private val CACHE_VALIDITY_MS = 5 * 60 * 1000L  // 缓存有效期 5 分钟
    
    /**
     * 根据当前推荐模式获取一批照片
     * 
     * @param allImages 所有可用照片
     * @param batchSize 批次大小（仅随机模式使用，相似模式返回动态大小）
     * @param anchorImage 锚点照片（已废弃，保留参数兼容性）
     * @return 推荐的照片列表
     */
    suspend fun getRecommendedBatch(
        allImages: List<ImageFile>,
        batchSize: Int,
        @Suppress("UnusedParameter")
        anchorImage: ImageFile? = null
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        if (allImages.isEmpty()) return@withContext emptyList()
        
        // 过滤掉被屏蔽图集的照片
        val excludedAlbums = filterExcludedAlbums(allImages)
        // r454：左滑 / 下一张翻过去的照片永久排除，直到设置页重置；所有推荐模式同一口径。
        // 已在入池处剔除，r452 的「抽干清冷却重开一轮」只会在未看过的照片里轮转。
        val filteredImages = SeenKeysFilter.withoutSeen(
            excludedAlbums, preferences.getSeenKeys(), keyOf = { it.key }
        )
        if (filteredImages.isEmpty()) {
            android.util.Log.d(TAG, "No images available after filtering excluded albums")
            return@withContext emptyList()
        }
        
        when (preferences.recommendMode) {
            RecommendMode.RANDOM_WALK -> {
                // 清理过期的抽取记录
                preferences.cleanupExpiredPickRecords()
                getRandomWalkBatch(filteredImages, batchSize)
            }
            RecommendMode.SIMILAR -> {
                // 清理过期的相似组记录
                preferences.cleanupExpiredSimilarGroupRecords()
                getSimilarBatch(filteredImages)
            }
            RecommendMode.DATE_DESC -> getSweepBatch(filteredImages, batchSize, ascending = false, keyOf = OrderedSweep.BY_DATE)
            RecommendMode.DATE_ASC -> getSweepBatch(filteredImages, batchSize, ascending = true, keyOf = OrderedSweep.BY_DATE)
            RecommendMode.SIZE_DESC -> getSweepBatch(filteredImages, batchSize, ascending = false, keyOf = OrderedSweep.BY_SIZE)
            RecommendMode.SIZE_ASC -> getSweepBatch(filteredImages, batchSize, ascending = true, keyOf = OrderedSweep.BY_SIZE)
        }
    }

    /**
     * 顺序扫库模式：按游标键（照片时间或文件大小）顺序把整个库过一遍。
     *
     * 游标用 (键值, URI) 复合全序 —— 日期只到秒、连拍常落在同一秒，而文件大小更容易整批相同；
     * 只比键值会让并列那一组要么被跳过要么被重复。
     * 扫到末尾时返回空批次让界面出一次完成页，用户点「继续」再从头开始。
     */
    private fun getSweepBatch(
        allImages: List<ImageFile>,
        batchSize: Int,
        ascending: Boolean,
        keyOf: (ImageFile) -> Long
    ): List<ImageFile> {
        if (preferences.sweepDone) {
            // 完成页已经给过一次，用户点「继续」= 从头重开一轮
            preferences.sweepDone = false
            preferences.sweepCursorKey = OrderedSweep.NO_CURSOR
            preferences.sweepCursorUri = ""
        }

        val result = OrderedSweep.next(
            images = allImages,
            cursorKey = preferences.sweepCursorKey,
            cursorUri = preferences.sweepCursorUri,
            batchSize = batchSize,
            ascending = ascending,
            keyOf = keyOf
        )

        if (result.exhausted) {
            preferences.sweepDone = true
            return emptyList()
        }

        val (key, uri) = OrderedSweep.cursorOf(result.batch.last(), keyOf)
        preferences.sweepCursorKey = key
        preferences.sweepCursorUri = uri
        return result.batch
    }
    
    /**
     * 换整理范围（时间/相册/类型）等于换池子：游标记的是旧池子里的位置，
     * 不清零就会在新池子的中途继续，用户看到的就是"少了一批"。
     */
    fun resetSweepCursor() {
        preferences.sweepCursorKey = OrderedSweep.NO_CURSOR
        preferences.sweepCursorUri = ""
        preferences.sweepDone = false
    }

    /**
     * 过滤掉被屏蔽图集的照片
     * 
     * @param allImages 所有照片
     * @return 过滤后的照片列表（不包含被屏蔽图集中的照片）
     */
    private fun filterExcludedAlbums(allImages: List<ImageFile>): List<ImageFile> {
        val excludedAlbumIds = albumManager.getExcludedAlbumIds()
        if (excludedAlbumIds.isEmpty()) {
            return allImages
        }
        
        val filtered = allImages.filter { image ->
            image.bucketDisplayName !in excludedAlbumIds
        }
        
        android.util.Log.d(TAG, "Filtered ${allImages.size - filtered.size} images from ${excludedAlbumIds.size} excluded albums")
        return filtered
    }
    
    /**
     * 获取下一个相似组
     * 
     * 相似推荐模式专用方法，返回完整的相似组对象。
     * 
     * @param allImages 所有可用照片
     * @return 下一个待处理的相似组，如果没有则返回 null
     */
    suspend fun getNextSimilarGroup(allImages: List<ImageFile>): SimilarGroup? = 
        withContext(Dispatchers.IO) {
            if (allImages.isEmpty()) return@withContext null
            
            // 过滤掉被屏蔽图集的照片
            val filteredImages = filterExcludedAlbums(allImages)
            if (filteredImages.isEmpty()) return@withContext null
            
            // 清理过期记录
            preferences.cleanupExpiredSimilarGroupRecords()
            
            // 获取相似组（使用缓存）
            val groups = getOrDetectSimilarGroups(filteredImages)
            
            // 获取冷却中的组ID
            val cooldownGroupIds = preferences.getSimilarGroupCooldownIds()
            
            // 过滤掉冷却中的组
            val availableGroups = groups.filter { it.id !in cooldownGroupIds }
            
            // 返回优先级最高的组（按大小降序已排好）
            availableGroups.firstOrNull()
        }
    
    /**
     * 标记相似组已处理完成
     * 
     * 处理完一个相似组后调用此方法，使该组进入冷却期。
     * 
     * @param group 已处理的相似组
     */
    fun markSimilarGroupProcessed(group: SimilarGroup) {
        preferences.recordSimilarGroupProcessed(group.id)
    }
    
    /**
     * 清除相似组缓存
     * 
     * 当图片列表发生变化时调用（如删除图片后）
     */
    fun invalidateSimilarGroupCache() {
        cachedSimilarGroups = null
        cacheTimestamp = 0L
    }
    
    /**
     * 从冷却池中移除指定的照片
     * 
     * 用于切换推荐算法时，将当前批次中未浏览的照片从冷却池中移除，
     * 确保这些照片不会因为算法切换而被"浪费"进入冷却期。
     * 
     * 注意：此方法只影响随机漫步模式的单张照片冷却池。
     * 相似推荐模式使用的是组冷却池（以组ID为单位），不受此方法影响。
     * 这是预期的行为：
     * - 从随机漫步切换走时：未浏览的单张照片被移除冷却，可被新算法重新推荐
     * - 从相似推荐切换走时：当前组已部分浏览，保留在组冷却池中是合理的
     * 
     * @param imageIds 要移除的照片ID列表
     */
    fun removeFromCooldown(imageKeys: List<String>) {
        preferences.removeImagesFromCooldown(imageKeys)
    }
    
    /**
     * 随机漫步模式
     * 
     * 真正随机抽取照片，但排除在冷却期内的照片。
     * r452：可用照片不足时从冷却池按打戳时间升序补充，且补回的会重新打戳（下一批轮转）；
     * 可用彻底为空时清空冷却池重开一轮。策略本身在 RandomWalkPick（纯函数，有单测）。
     */
    private fun getRandomWalkBatch(
        allImages: List<ImageFile>,
        batchSize: Int
    ): List<ImageFile> {
        val cooldownKeys = preferences.getCooldownImageKeys()
        val pickedAt = allImages
            .filter { it.key in cooldownKeys }
            .distinctBy { it.key }
            .associate { it.key to preferences.getImagePickedTimestamp(it.key) }

        // r452：挑选策略抽成纯函数（RandomWalkPick），见该文件注释里的真机证据。
        val outcome = RandomWalkPick.pick(
            allKeys = allImages.map { it.key },
            cooldownKeys = cooldownKeys,
            pickedAt = pickedAt,
            batchSize = batchSize
        )

        if (outcome.resetCooldown) {
            android.util.Log.d(
                TAG,
                "Pool exhausted (${allImages.size} images all in cooldown), restarting a round"
            )
            preferences.clearAllPickRecords()
        }

        // r501（P1-5 用户拍板 A）：批次生成改打**在场短戳（72 分钟）**——
        // 原来生成时打 7/12/24 天长冷却，用户没翻到的照片也会不明不白消失 7-24 天。
        // 短戳只保证「再来一组」短时间内不重复；翻过的照片由 seen keys（r454）
        // 永久排除，比冷却戳更强。72 分钟后未翻的照片自动回池。
        preferences.recordImagesPickedBrief(outcome.recordKeys)

        val byKey = LinkedHashMap<String, ImageFile>()
        for (img in allImages) {
            if (!byKey.containsKey(img.key)) byKey[img.key] = img
        }
        // r504（A3 用户拍板 B「时间聚拢」）：批次内翻卡顺序 = 拍摄时间新→旧，
        // 同一次活动/同一天不被拆散；选哪一批仍由随机漫步决定（上一行 pick）。
        // r504b（用户真机反馈「新一批日期不是一路往回走」）：**排序键必须与卡片显示
        // 同一口径**——卡上时间走 CardMetadata.captureMillis（dateTaken ?: dateModified
        // + 微秒纠偏），只按原始 dateTaken 排会让 DATE_TAKEN 为 NULL 的截图/转存整批沉尾、
        // 微秒时间戳整批冒顶，段间日期乱跳；排序用同一个函数后翻卡所见即所排。
        return RandomWalkPick.sortByNewestFirst(outcome.batchKeys.mapNotNull { byKey[it] }) {
            com.tabula.v3.ui.util.CardMetadata.captureMillis(it)
        }
    }
    
    /**
     * 相似推荐模式（新算法）
     * 
     * 使用多维度聚类算法检测相似照片组：
     * 1. dHash 感知哈希 - 内容相似性
     * 2. 时间相近 - 连拍/多角度拍摄
     * 3. 尺寸/文件大小 - 同设备/同模式
     * 4. 同一相册
     * 
     * 返回完整的一组相似照片（动态大小），按时间顺序排列。
     */
    private suspend fun getSimilarBatch(allImages: List<ImageFile>): List<ImageFile> {
        return try {
            // 获取下一个相似组
            val group = getNextSimilarGroup(allImages)
            
            if (group != null) {
                // 标记该组已处理（进入冷却）
                markSimilarGroupProcessed(group)
                android.util.Log.d(TAG, "Returning similar group: ${group.size} images, id=${group.id}")
                group.images
            } else {
                // 如果没有可用的相似组，回退到随机模式
                android.util.Log.d(TAG, "No similar groups available, falling back to random")
                getRandomWalkBatch(allImages, preferences.batchSize)
            }
        } catch (e: CancellationException) {
            // 协程取消异常必须重新抛出
            throw e
        } catch (e: Exception) {
            // 相似推荐出错时回退到随机模式，保证用户体验
            android.util.Log.e(TAG, "Similar batch error, falling back to random: ${e.message}", e)
            getRandomWalkBatch(allImages, preferences.batchSize)
        }
    }
    
    /**
     * 获取或检测相似组（带缓存）
     */
    private suspend fun getOrDetectSimilarGroups(allImages: List<ImageFile>): List<SimilarGroup> {
        val now = System.currentTimeMillis()
        
        // 检查缓存是否有效
        val cached = cachedSimilarGroups
        if (cached != null && now - cacheTimestamp < CACHE_VALIDITY_MS) {
            return cached
        }
        
        // 重新检测
        android.util.Log.d(TAG, "Detecting similar groups...")
        val groups = similarGroupDetector.detectSimilarGroups(allImages)
        
        // 更新缓存
        cachedSimilarGroups = groups
        cacheTimestamp = now
        
        android.util.Log.d(TAG, "Detected ${groups.size} similar groups")
        return groups
    }
    
    companion object {
        private const val TAG = "RecommendationEngine"
        
        @Volatile
        private var instance: RecommendationEngine? = null
        
        fun getInstance(context: Context): RecommendationEngine {
            return instance ?: synchronized(this) {
                instance ?: RecommendationEngine(context.applicationContext).also { 
                    instance = it 
                }
            }
        }
    }
}
