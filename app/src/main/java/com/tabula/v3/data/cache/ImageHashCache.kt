package com.tabula.v3.data.cache

import android.content.Context
import android.content.SharedPreferences
import com.tabula.v3.data.repository.PerceptualHash

/**
 * 图片哈希缓存管理器
 * 
 * 使用 SharedPreferences 存储图片的感知哈希值，避免重复计算。
 * 
 * 存储格式：
 * - "hash_{imageId}" -> Long (哈希值，使用 Long.MIN_VALUE 表示计算失败)
 * - "status_{imageId}" -> Int (状态：0=成功, 1=失败)
 * 
 * 注意：Long.MIN_VALUE 作为失败标记是因为它作为真实哈希值的概率极低
 */
class ImageHashCache(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "tabula_image_hash_cache"
        private const val PREFIX_HASH = "hash_"
        private const val PREFIX_STATUS = "status_"
        private const val PREFIX_REASON = "reason_"
        /** r242 / G18：缓存格式版本，用来让「旧版本算失败且被永久钉死」的记录整体失效。 */
        private const val KEY_VERSION = "__cache_version__"
        private const val VERSION_INITIAL = 1
        
        // 状态常量
        const val STATUS_SUCCESS = 0
        const val STATUS_FAILED = 1
        
        // 使用 Long.MIN_VALUE 作为"无哈希"的标记值
        // 这个值作为真实哈希的概率极低（1/2^64）
        private const val NO_HASH_MARKER = Long.MIN_VALUE
        
        @Volatile
        private var instance: ImageHashCache? = null
        
        fun getInstance(context: Context): ImageHashCache {
            return instance ?: synchronized(this) {
                instance ?: ImageHashCache(context.applicationContext).also { 
                    instance = it 
                }
            }
        }
    }
    
    /**
     * 缓存的哈希数据
     * 
     * @param hash 哈希值，null 表示计算失败或未计算
     * @param status 状态（STATUS_SUCCESS 或 STATUS_FAILED）
     */
    data class CachedHash(
        val hash: Long?,
        val status: Int
    ) {
        val isSuccess: Boolean get() = status == STATUS_SUCCESS && hash != null
        val isFailed: Boolean get() = status == STATUS_FAILED
    }
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    /** 当前缓存格式版本，供 [HashCachePolicy.needsRecompute] 判定。 */
    val cacheVersion: Int
        get() = prefs.getInt(KEY_VERSION, VERSION_INITIAL)

    init {
        migrateStaleFailures()
    }

    /**
     * r242 / G18：真机 51307 条 `status=FAILED` 的旧记录被「失败不重试」永久钉死，
     * 指纹从未参与过判定。升级缓存版本时把这些旧失败整体删掉，让它们重新参与一次计算；
     * 算成功的记录一条都不动（版本升级不能误伤）。
     */
    private fun migrateStaleFailures() {
        val stored = cacheVersion
        if (stored >= HashCachePolicy.CURRENT_VERSION) return
        val cleared = clearFailures()
        prefs.edit().putInt(KEY_VERSION, HashCachePolicy.CURRENT_VERSION).apply()
        android.util.Log.d(
            "ImageHashCache",
            "r242 migrate cache v$stored -> ${HashCachePolicy.CURRENT_VERSION}, cleared $cleared stale failures"
        )
    }

    /**
     * r264：手动重试的入口——把所有「算失败」的条目删掉，让它们重新排队补算。
     *
     * r243 的编排只在**缓存版本升级**时清旧失败，同一版本内的失败仍然永久钉死：
     * 真机要是整轮全失败（G18 就是这个形状），第二遍排队时 pending 直接为空，
     * 指纹永远补不回来。这里给用户一个明确的重试，而不是让 App 每次冷启动
     * 自己重解码几万张。
     *
     * @return 清掉的条数；算成功的记录一条都不动
     */
    fun clearFailures(): Int {
        val editor = prefs.edit()
        var cleared = 0
        for ((key, value) in prefs.all) {
            if (key.startsWith(PREFIX_STATUS) && (value as? Int) == STATUS_FAILED) {
                val imageKey = key.removePrefix(PREFIX_STATUS)
                editor.remove("$PREFIX_HASH$imageKey")
                editor.remove(key)
                cleared++
            }
        }
        if (cleared > 0) {
            editor.apply()
            android.util.Log.d("ImageHashCache", "Cleared $cleared failed hash entries for retry")
        }
        return cleared
    }
    
    /**
     * 获取单个图片的缓存哈希
     * 
     * @param imageId 图片 ID
     * @return CachedHash，如果未缓存则返回 null
     */
    fun getHash(imageKey: String): CachedHash? {
        val hashKey = "$PREFIX_HASH$imageKey"
        val statusKey = "$PREFIX_STATUS$imageKey"
        
        // 检查是否存在缓存
        if (!prefs.contains(hashKey)) {
            return null
        }
        
        val hashValue = prefs.getLong(hashKey, NO_HASH_MARKER)
        val status = prefs.getInt(statusKey, STATUS_FAILED)
        
        val hash = if (hashValue == NO_HASH_MARKER) null else hashValue
        return CachedHash(hash, status)
    }
    
    /**
     * 批量获取图片的缓存哈希
     * 
     * @param imageIds 图片 ID 列表
     * @return Map<imageId, CachedHash>，未缓存的图片不包含在结果中
     */
    fun getHashesBatch(imageKeys: List<String>): Map<String, CachedHash> {
        if (imageKeys.isEmpty()) return emptyMap()
        
        val result = mutableMapOf<String, CachedHash>()
        
        // SharedPreferences 的 getAll() 比多次 get 更高效
        val allEntries = prefs.all
        
        for (imageKey in imageKeys) {
            val hashKey = "$PREFIX_HASH$imageKey"
            val statusKey = "$PREFIX_STATUS$imageKey"
            
            val hashValue = allEntries[hashKey] as? Long
            val status = allEntries[statusKey] as? Int
            
            if (hashValue != null) {
                val hash = if (hashValue == NO_HASH_MARKER) null else hashValue
                result[imageKey] = CachedHash(hash, status ?: STATUS_FAILED)
            }
        }
        
        return result
    }
    
    /**
     * 保存单个哈希计算结果
     * 
     * @param imageId 图片 ID
     * @param result 计算结果
     */
    fun saveHash(imageKey: String, result: PerceptualHash.HashResult) {
        val hashKey = "$PREFIX_HASH$imageKey"
        val statusKey = "$PREFIX_STATUS$imageKey"
        
        val editor = prefs.edit()
        
        when (result) {
            is PerceptualHash.HashResult.Success -> {
                editor.putLong(hashKey, result.hash)
                editor.putInt(statusKey, STATUS_SUCCESS)
            }
            is PerceptualHash.HashResult.Failed -> {
                editor.putLong(hashKey, NO_HASH_MARKER)
                editor.putInt(statusKey, STATUS_FAILED)
            }
        }
        
        editor.apply()
    }
    
    /**
     * 批量保存哈希计算结果
     * 
     * @param results Map<imageId, HashResult>
     */
    fun saveHashesBatch(results: Map<String, PerceptualHash.HashResult>) {
        if (results.isEmpty()) return
        
        val editor = prefs.edit()
        
        for ((imageKey, result) in results) {
            val hashKey = "$PREFIX_HASH$imageKey"
            val statusKey = "$PREFIX_STATUS$imageKey"
            
            when (result) {
                is PerceptualHash.HashResult.Success -> {
                    editor.putLong(hashKey, result.hash)
                    editor.putInt(statusKey, STATUS_SUCCESS)
                }
                is PerceptualHash.HashResult.Failed -> {
                    editor.putLong(hashKey, NO_HASH_MARKER)
                    editor.putInt(statusKey, STATUS_FAILED)
                    // r497：失败原因落盘（原来 reason 从没存过，诊断只能看到「3 张失败」
                    // 却不知道为什么——真机实锤 3 张是 MP4 伪装 jpg）。
                    editor.putString("$PREFIX_REASON$imageKey", result.reason)
                }
            }
        }
        
        editor.apply()
    }
    
    /**
     * 清理已不存在的图片的缓存
     * 
     * @param validImageIds 当前有效的图片 ID 集合
     */
    fun cleanupStaleHashes(validImageKeys: Set<String>) {
        val allEntries = prefs.all
        val editor = prefs.edit()
        var cleanupCount = 0
        
        // 找出所有缓存的 URI 键。后缀现在就是 URI 本身，不再按数字解析 ——
        // 旧的数字条目会被当成一个"已经不存在的键"清掉，正好完成一次自我清理。
        val cachedKeys = mutableSetOf<String>()
        for (key in allEntries.keys) {
            if (key.startsWith(PREFIX_HASH)) {
                cachedKeys.add(key.removePrefix(PREFIX_HASH))
            }
        }
        
        // 删除不在有效集合中的缓存
        for (cachedKey in cachedKeys) {
            if (cachedKey !in validImageKeys) {
                editor.remove("$PREFIX_HASH$cachedKey")
                editor.remove("$PREFIX_STATUS$cachedKey")
                cleanupCount++
            }
        }
        
        if (cleanupCount > 0) {
            editor.apply()
            android.util.Log.d("ImageHashCache", "Cleaned up $cleanupCount stale hash entries")
        }
    }
    
    /**
     * 获取缓存统计信息（用于调试）
     */
    fun getStats(): CacheStats {
        val allEntries = prefs.all
        var successCount = 0
        var failedCount = 0
        
        for ((key, value) in allEntries) {
            if (key.startsWith(PREFIX_STATUS)) {
                when (value as? Int) {
                    STATUS_SUCCESS -> successCount++
                    STATUS_FAILED -> failedCount++
                }
            }
        }
        
        return CacheStats(
            totalCount = successCount + failedCount,
            successCount = successCount,
            failedCount = failedCount
        )
    }
    
    /**
     * 清空所有缓存（谨慎使用）
     */
    fun clearAll() {
        prefs.edit().clear().apply()
    }
    
    /**
     * 缓存统计信息
     */
    data class CacheStats(
        val totalCount: Int,
        val successCount: Int,
        val failedCount: Int
    )
}
