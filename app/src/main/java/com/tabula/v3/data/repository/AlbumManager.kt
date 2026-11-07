package com.tabula.v3.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.AlbumMapping
import com.tabula.v3.data.model.SyncMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 批量复制/移动的结果。以前这两个方法只打 Log、什么都不返回，
 * 界面选完目标图集后既不知道成功几张也不知道失败几张 —— 这就是「点了没反应」的观感来源。
 */
data class AlbumBatchResult(
    val requested: Int,
    val succeeded: Int,
    val failed: Int,
    val skipped: Int
) {
    /** 给用户看的一句话：只报真实兑现的份数，不把请求数当成功数。 */
    fun message(isCopy: Boolean, targetName: String): String {
        val verb = if (isCopy) "复制" else "移动"
        return when {
            requested == 0 -> "没有选中照片"
            succeeded == 0 && skipped > 0 && failed == 0 -> "找不到选中的照片，未$verb"
            succeeded == 0 -> "${verb}失败，请检查系统相册权限后重试"
            failed == 0 -> "已$verb $succeeded 张到「$targetName」"
            else -> "已$verb $succeeded 张到「$targetName」，$failed 张失败"
        }
    }
}

/**
 * 相册管理器（系统相册集成版）
 *
 * 直接与系统相册集成，不再维护独立的图片映射关系。
 * 
 * ## 核心逻辑
 * - 图集列表 = 系统相册 (bucket) 列表
 * - 创建图集 = 在系统中创建文件夹
 * - 归类图片 = 移动图片到目标 bucket
 * - 图片所属图集 = 图片的 BUCKET_DISPLAY_NAME
 * 
 * ## 数据存储
 * - albums_metadata.json: 仅存储元数据（颜色、排序），不是图集的真相来源
 * - 图集真相来源 = 系统相册
 */
class AlbumManager(private val context: Context) {

    companion object {
        private const val TAG = "AlbumManager"
        private const val ALBUMS_METADATA_FILE = "albums_metadata.json"  // 仅元数据
        private const val SOURCE_IMAGES_FILE = "source_images.json"  // 原图追踪（用于清理）

        /**
         * 图集默认排序（r163 拍板）：按张数倒序，照片多的排前面。
         * order 与 name 只在张数并列时兜底，保证多次刷新结果稳定。
         * 「无手动锁」和「手动锁到期」两条路都走这里，重置也是回到这里。
         */
        internal val defaultOrderComparator: Comparator<Album> =
            compareByDescending<Album> { it.imageCount }
                .thenBy { it.order }
                .thenBy { it.name }

        /**
         * 手动锁内的顺序 = 用户拖出来的那份 `order`（`reorderAlbums` 逐位写进元数据的就是它）。
         *
         * r163 这里一度改成按使用得分排，但得分只对"有归类记录"的图集产值：纯拖动、没归类过的
         * 用户 records 是空的，全员并列 0 分，稳定排序于是退化成 bucket 查询顺序 ——
         * 表现为"拖完一刷新就弹回原样"（r169 报障，模拟器播种 manualLocks + order 复现）。
         */
        internal val manualOrderComparator: Comparator<Album> =
            compareBy<Album> { it.order }.thenBy { it.name }

        /**
         * 图集在界面上的最终排列：被锁住的排在前面并保持用户拖出来的顺序，
         * 其余（锁之后新建的、没被这次拖动覆盖的）按默认排序跟在后面。
         */
        internal fun albumsForDisplay(
            allAlbums: List<Album>,
            lockedIds: Set<String>
        ): List<Album> {
            if (lockedIds.isEmpty()) return allAlbums.sortedWith(defaultOrderComparator)

            val (locked, unlocked) = allAlbums.partition { it.id in lockedIds }
            return locked.sortedWith(manualOrderComparator) + unlocked.sortedWith(defaultOrderComparator)
        }

        @Volatile
        private var instance: AlbumManager? = null

        fun getInstance(context: Context): AlbumManager {
            return instance ?: synchronized(this) {
                instance ?: AlbumManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    private val metadataFile: File
        get() = File(context.filesDir, ALBUMS_METADATA_FILE)
    
    private val sourceImagesFile: File
        get() = File(context.filesDir, SOURCE_IMAGES_FILE)

    // 内存缓存 - 图集列表（合并系统相册数据 + 元数据）
    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    // 元数据缓存（颜色、排序等）- 按图集名称索引
    private val _metadata = MutableStateFlow<Map<String, AlbumMetadata>>(emptyMap())
    
    // ========== 隐藏/屏蔽图集数量（响应式） ==========
    // 供外部订阅，用于设置页面显示
    private val _excludedAlbumCount = MutableStateFlow(0)
    val excludedAlbumCount: StateFlow<Int> = _excludedAlbumCount.asStateFlow()
    
    private val _hiddenAlbumCount = MutableStateFlow(0)
    val hiddenAlbumCount: StateFlow<Int> = _hiddenAlbumCount.asStateFlow()
    
    // 隐藏+屏蔽总数
    private val _hiddenAndExcludedCount = MutableStateFlow(0)
    val hiddenAndExcludedCount: StateFlow<Int> = _hiddenAndExcludedCount.asStateFlow()
    
    // 兼容性：保留 mappings StateFlow（但不再使用）
    @Deprecated("不再使用，图片归属由系统相册决定")
    private val _mappings = MutableStateFlow<List<AlbumMapping>>(emptyList())
    @Deprecated("不再使用，图片归属由系统相册决定")
    val mappings: StateFlow<List<AlbumMapping>> = _mappings.asStateFlow()

    // ========== 延迟执行队列（撤销功能核心） ==========
    // 
    // 设计思路：
    // - 归档操作不立即执行复制，而是加入待执行队列
    // - 用户点击撤销 → 从队列移除，无任何文件操作
    // - Snackbar 超时消失 → 执行真正的复制
    // 
    // 这样撤销就是"真正的撤销"，不会产生孤儿文件
    
    /**
     * 待执行的归档操作
     */
    data class PendingArchive(
        val id: String,
        val imageId: Long,
        val imageUri: String,
        val albumId: String,
        val albumName: String,
        val timestamp: Long = System.currentTimeMillis()
    )
    
    // 待执行队列（栈结构，后进先撤销）
    // 使用 synchronizedList 保证线程安全，因为 queueImageToAlbum、cancelLastPendingArchive、commitPendingArchive 可能并发调用
    private val pendingArchiveQueue = java.util.Collections.synchronizedList(mutableListOf<PendingArchive>())
    
    // 协程作用域
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    /**
     * 图集元数据（仅存储自定义信息，不含图片列表）
     */
    data class AlbumMetadata(
        val name: String,          // 图集名称（与系统 bucket 名称对应）
        val color: Long? = null,
        val textColor: Long? = null,
        val order: Int = 0,
        val createdAt: Long = System.currentTimeMillis(),
        val isHidden: Boolean = false,  // 是否隐藏此图集
        val isExcludedFromRecommend: Boolean = false,  // 是否从推荐中排除（屏蔽图集）
        // r258：这条名字是不是用户亲手建的图集。拖动排序等会把系统 bucket 的名字也写进元数据，
        // 所以「在元数据里」不等于「自建」——恢复空图集时必须靠这个字段区分，否则消失的系统
        // 文件夹会被伪装成用户的空图集永久留在图库里（真机实测的 `camera · 0 张` 僵尸瓦片）。
        val isUserCreated: Boolean = false
    )

    // ========== 系统相册同步管理器 ==========
    
    private val syncManager: SystemAlbumSyncManager by lazy {
        SystemAlbumSyncManager.getInstance(context)
    }
    
    private val imageRepository: LocalImageRepository by lazy {
        LocalImageRepository(context)
    }
    
    // ========== 智能排序：使用频率追踪 ==========
    
    private val usageTracker: AlbumUsageTracker by lazy {
        AlbumUsageTracker.getInstance(context)
    }

    // ========== 相册 CRUD ==========

    /**
     * 创建新相册（在系统中创建文件夹）
     * 
     * 图集直接在系统相册中创建，不存储到 App 私有数据。
     */
    suspend fun createAlbum(
        name: String,
        color: Long? = null,
        emoji: String? = null
    ): Album = withContext(Dispatchers.IO) {
        // 1. 在系统中创建文件夹
        val relativePath = syncManager.createBucket(name)
        if (relativePath == null) {
            // 系统文件夹创建失败，不保存元数据，避免数据不一致
            Log.e(TAG, "Failed to create system bucket for $name, aborting album creation")
            throw IllegalStateException("无法创建图集文件夹，请检查存储权限")
        }

        // 2. 保存元数据（颜色、排序）- 只有系统文件夹创建成功才保存
        val currentMetadata = loadMetadata()
        val maxOrder = currentMetadata.values.maxOfOrNull { it.order } ?: _albums.value.size
        
        val metadata = AlbumMetadata(
            name = name,
            color = color,
            order = maxOrder + 1,
            isUserCreated = true
        )
        val updatedMetadata = currentMetadata + (name to metadata)
        saveMetadata(updatedMetadata)
        _metadata.value = updatedMetadata

        // 3. 构建 Album 对象返回
        val newAlbum = Album(
            id = name,  // 使用名称作为 ID（与系统 bucket 对应）
            name = name,
            color = color,
            emoji = emoji,
            order = maxOrder + 1,
            isSyncEnabled = true,
            systemAlbumPath = relativePath,
            imageCount = 0
        )

        // 4. 刷新图集列表
        refreshAlbumsFromSystem()

        Log.d(TAG, "Created album '$name' with path: $relativePath")
        newAlbum
    }

    /**
     * 更新相册元数据（颜色等）
     */
    suspend fun updateAlbum(album: Album) = withContext(Dispatchers.IO) {
        // 更新元数据
        val currentMetadata = loadMetadata()
        val metadata = AlbumMetadata(
            name = album.name,
            color = album.color,
            textColor = album.textColor,
            order = album.order,
            createdAt = album.createdAt,
            // 改颜色不能把「用户自建」这个来源抹掉，否则图集一旦删空就再也恢复不回来
            isUserCreated = currentMetadata[album.name]?.isUserCreated ?: false
        )
        val updatedMetadata = currentMetadata + (album.name to metadata)
        saveMetadata(updatedMetadata)
        _metadata.value = updatedMetadata
        
        // 刷新图集列表
        refreshAlbumsFromSystem()
    }

    /**
     * 删除相册元数据（注意：不删除系统文件夹和图片）
     */
    suspend fun deleteAlbum(albumId: String) = withContext(Dispatchers.IO) {
        // 只删除元数据，不删除系统文件夹
        val currentMetadata = loadMetadata()
        val updatedMetadata = currentMetadata - albumId
        saveMetadata(updatedMetadata)
        _metadata.value = updatedMetadata
        
        // 刷新图集列表
        refreshAlbumsFromSystem()
        
        Log.d(TAG, "Removed album metadata: $albumId")
    }

    /**
     * 隐藏图集（不删除系统文件夹和图片，只是不显示在列表中）
     */
    suspend fun hideAlbum(albumId: String) = withContext(Dispatchers.IO) {
        val currentMetadata = loadMetadata().toMutableMap()
        val existing = currentMetadata[albumId]
        if (existing != null) {
            currentMetadata[albumId] = existing.copy(isHidden = true)
        } else {
            // 创建新的元数据
            currentMetadata[albumId] = AlbumMetadata(name = albumId, isHidden = true)
        }
        saveMetadata(currentMetadata)
        _metadata.value = currentMetadata
        
        // 更新隐藏/屏蔽图集数量
        updateHiddenAndExcludedCounts(currentMetadata)
        
        // 刷新图集列表
        refreshAlbumsFromSystem()
        
        Log.d(TAG, "Hidden album: $albumId")
    }

    /**
     * 取消隐藏图集
     */
    suspend fun unhideAlbum(albumId: String) = withContext(Dispatchers.IO) {
        val currentMetadata = loadMetadata().toMutableMap()
        val existing = currentMetadata[albumId]
        if (existing != null) {
            currentMetadata[albumId] = existing.copy(isHidden = false)
            saveMetadata(currentMetadata)
            _metadata.value = currentMetadata
            
            // 更新隐藏/屏蔽图集数量
            updateHiddenAndExcludedCounts(currentMetadata)
            
            // 刷新图集列表
            refreshAlbumsFromSystem()
            
            Log.d(TAG, "Unhidden album: $albumId")
        }
    }

    // ========== 屏蔽图集（从推荐中排除） ==========

    /**
     * 设置图集是否从推荐中排除
     * 
     * 被屏蔽的图集中的照片不会出现在推荐流中。
     * 适用于用户已经整理好、不希望再次推荐的图集。
     * 
     * @param albumId 图集ID（bucket 名称）
     * @param excluded true 表示屏蔽，false 表示取消屏蔽
     */
    suspend fun setAlbumExcludedFromRecommend(albumId: String, excluded: Boolean) = withContext(Dispatchers.IO) {
        val currentMetadata = loadMetadata().toMutableMap()
        val existing = currentMetadata[albumId]
        if (existing != null) {
            currentMetadata[albumId] = existing.copy(isExcludedFromRecommend = excluded)
        } else {
            // 创建新的元数据
            currentMetadata[albumId] = AlbumMetadata(name = albumId, isExcludedFromRecommend = excluded)
        }
        saveMetadata(currentMetadata)
        _metadata.value = currentMetadata
        
        // 更新隐藏/屏蔽图集数量
        updateHiddenAndExcludedCounts(currentMetadata)
        
        Log.d(TAG, "Set album '$albumId' excludedFromRecommend=$excluded")
    }

    /**
     * 检查图集是否被屏蔽（从推荐中排除）
     * 
     * @param albumId 图集ID（bucket 名称）
     * @return true 如果被屏蔽
     */
    fun isAlbumExcludedFromRecommend(albumId: String): Boolean {
        return _metadata.value[albumId]?.isExcludedFromRecommend ?: false
    }

    /**
     * 获取所有被屏蔽的图集ID
     * 
     * @return 被屏蔽的图集ID集合
     */
    fun getExcludedAlbumIds(): Set<String> {
        return _metadata.value
            .filter { it.value.isExcludedFromRecommend }
            .keys
    }
    
    /**
     * 更新隐藏/屏蔽图集数量（内部方法）
     */
    private fun updateHiddenAndExcludedCounts(metadata: Map<String, AlbumMetadata>) {
        val hiddenCount = metadata.count { it.value.isHidden }
        val excludedCount = metadata.count { it.value.isExcludedFromRecommend }
        _hiddenAlbumCount.value = hiddenCount
        _excludedAlbumCount.value = excludedCount
        _hiddenAndExcludedCount.value = hiddenCount + excludedCount
    }
    
    /**
     * 获取所有隐藏的图集列表
     * 
     * @return 隐藏的图集列表
     */
    fun getHiddenAlbums(): List<Album> {
        val hiddenIds = _metadata.value
            .filter { it.value.isHidden }
            .keys
        return _albums.value.filter { it.id in hiddenIds }
    }

    /**
     * 获取所有被屏蔽的图集列表
     * 
     * @return 被屏蔽的图集列表
     */
    fun getExcludedAlbums(): List<Album> {
        val excludedIds = getExcludedAlbumIds()
        return _albums.value.filter { it.id in excludedIds }
    }

    /**
     * 删除空图集（删除系统文件夹，仅当图集内没有图片时允许）
     * 
     * @return true 删除成功，false 删除失败（图集不为空或系统限制）
     */
    suspend fun deleteEmptyAlbum(albumId: String): Boolean = withContext(Dispatchers.IO) {
        // 1. 检查图集是否为空
        val album = _albums.value.find { it.id == albumId }
        if (album == null) {
            Log.w(TAG, "Album not found: $albumId")
            return@withContext false
        }
        
        if (album.imageCount > 0) {
            Log.w(TAG, "Cannot delete non-empty album: $albumId (${album.imageCount} images)")
            return@withContext false
        }
        
        // 2. 尝试删除系统文件夹
        val deleted = album.systemAlbumPath?.let { path ->
            syncManager.deleteBucket(path)
        } ?: false
        
        if (deleted) {
            // 3. 删除元数据
            val currentMetadata = loadMetadata()
            val updatedMetadata = currentMetadata - albumId
            saveMetadata(updatedMetadata)
            _metadata.value = updatedMetadata
            
            // 4. 刷新图集列表
            refreshAlbumsFromSystem()
            
            Log.d(TAG, "Deleted empty album: $albumId")
        } else {
            Log.e(TAG, "Failed to delete album folder: $albumId")
        }
        
        return@withContext deleted
    }

    /**
     * 获取所有相册（从系统相册读取，合并元数据）
     */
    suspend fun getAllAlbums(): List<Album> = withContext(Dispatchers.IO) {
        refreshAlbumsFromSystem()
        _albums.value
    }

    /**
     * 重新排序相册
     *
     * 当用户手动拖拽排序时调用。默认会设置手动排序锁定，
     * 在锁定期内保持用户设定的顺序，不受智能排序影响。
     *
     * @param lockManualOrder 「重置」走的是"恢复默认"而不是"用户主动排序"，
     *   传 false —— 否则刚设的锁马上又要清，还留下一次异步写盘竞态。
     */
    suspend fun reorderAlbums(albumIds: List<String>, lockManualOrder: Boolean = true) {
        // 1. 更新元数据中的排序
        val currentMetadata = _metadata.value.toMutableMap()
        albumIds.forEachIndexed { index, albumName ->
            val existing = currentMetadata[albumName]
            if (existing != null) {
                currentMetadata[albumName] = existing.copy(order = index)
            } else {
                // 新图集，创建元数据
                currentMetadata[albumName] = AlbumMetadata(name = albumName, order = index)
            }
        }
        
        // 2. 保存元数据
        withContext(Dispatchers.IO) {
            saveMetadata(currentMetadata)
        }
        _metadata.value = currentMetadata
        
        // 3. 更新内存中的图集列表排序
        val sortedAlbums = _albums.value.map { album ->
            val newOrder = albumIds.indexOf(album.name)
            if (newOrder >= 0) album.copy(order = newOrder) else album
        }.sortedBy { it.order }
        _albums.value = sortedAlbums
        
        // 4. 设置手动排序锁定（尊重用户的主动排序意愿）
        if (lockManualOrder) {
            usageTracker.setManualOrderLock(albumIds)
            Log.d(TAG, "Reordered ${albumIds.size} albums and set manual order lock")
        } else {
            Log.d(TAG, "Reordered ${albumIds.size} albums without manual order lock")
        }
    }

    /**
     * 清除手动排序，恢复默认顺序。
     *
     * 默认排序 = 按图集张数倒序（r163），所以这里只需要把手动锁与使用记录清掉；
     * order 仍按名称重写一遍，作为「张数相同」时的稳定兜底，
     * 不能把 order 全设成同一个值 —— 那样并列时的顺序会随刷新抖动。
     *
     * 只清锁不清使用记录是不行的：无锁但有记录时排序按频率得分走，
     * order 只是并列兜底，重置会在下一次刷新/重启后失效（r151 实测）。
     */
    suspend fun resetAlbumOrder() {
        val names = _albums.value.map { it.name }.sorted()
        reorderAlbums(names, lockManualOrder = false)
        usageTracker.clearAllUsageRecords()
        Log.d(TAG, "Album order reset to default photo-count-descending (${names.size} albums)")
    }

    // ========== 图片归类（直接操作系统相册） ==========

    /**
     * 将图片添加到相册（复制图片到目标 bucket）
     * 
     * 注意：此方法会立即执行复制，用于批量操作等场景。
     * 对于用户交互式归档，应使用 queueImageToAlbum() + commitPendingArchive() 组合，
     * 以支持撤销功能。
     * 
     * 为什么用复制而不是移动？
     * - Android 10+ 对非本应用创建的文件有写入限制
     * - 移动操作需要用户每次授权，体验差
     * - 复制操作（创建新文件）不需要额外授权
     * - 原图通过"清理原图"功能批量删除，一次授权即可
     */
    suspend fun addImageToAlbum(
        imageId: Long,
        imageUri: String,
        albumId: String  // albumId 就是 bucket 名称
    ) = withContext(Dispatchers.IO) {
        val uri = Uri.parse(imageUri)
        
        Log.d(TAG, "Copying image $imageId to bucket: $albumId")
        
        // 复制图片到目标 bucket（不是移动）
        val newUri = syncManager.addImageToSystemAlbum(uri, albumId)
        
        if (newUri != null) {
            Log.d(TAG, "Successfully copied image to $albumId, newUri: $newUri")
            
            // 记录原图位置，用于后续清理
            addSourceImageRecord(albumId, imageUri)
            
            // 记录使用频率（用于智能排序）
            usageTracker.recordUsage(albumId)
            
            // 刷新图集列表以更新图片数量
            refreshAlbumsFromSystem()
        } else {
            Log.e(TAG, "Failed to copy image to $albumId")
        }
    }

    /**
     * 从相册移除图片（系统相册集成版：暂不支持，需要决定移动到哪里）
     */
    @Deprecated("系统相册集成后，移除图片需要指定目标位置")
    suspend fun removeImageFromAlbum(
        imageId: Long,
        albumId: String,
        recordUndo: Boolean = true
    ) = withContext(Dispatchers.IO) {
        // 系统相册集成后，移除图片 = 移动到其他位置
        // 暂时不实现，等待产品决策
        Log.w(TAG, "removeImageFromAlbum is deprecated in system album integration mode")
    }

    /**
     * 获取图片所属的相册（通过 BUCKET_DISPLAY_NAME）
     */
    suspend fun getAlbumsForImage(imageId: Long): List<Album> = withContext(Dispatchers.IO) {
        // 从系统相册查询图片的 bucket
        val images = imageRepository.getAllImages()
        val image = images.find { it.id == imageId }
        val bucketName = image?.bucketDisplayName ?: return@withContext emptyList()
        
        _albums.value.filter { it.name == bucketName }
    }

    /**
     * 获取相册内的所有图片 ID（从系统相册读取）
     *
     * 只回照片：这条是早期按裸 `id` 认人的通路，视频进来就会和照片撞号。
     * 图集详情页现在走下面带 URI 的那条。
     */
    suspend fun getImageIdsForAlbum(albumId: String): List<Long> = withContext(Dispatchers.IO) {
        val images = imageRepository.getImagesByBucket(albumId)
        images.map { it.id }
    }

    /**
     * 获取相册内的所有条目映射（从系统相册读取）：照片 + 视频同列，
     * 图集详情页的宫格与查看器翻页范围都由它决定。
     */
    suspend fun getImageMappingsForAlbum(albumId: String): List<Pair<Long, String>> = withContext(Dispatchers.IO) {
        val images = imageRepository.getMediaByBucket(albumId)
        images.map { Pair(it.id, it.uri.toString()) }
    }

    /**
     * 获取图片所属的相册名称
     */
    suspend fun getAlbumIdsForImage(imageId: Long): Set<String> = withContext(Dispatchers.IO) {
        val images = imageRepository.getAllImages()
        val image = images.find { it.id == imageId }
        val bucketName = image?.bucketDisplayName
        if (bucketName != null) setOf(bucketName) else emptySet()
    }

    /**
     * 根据图片 ID 列表获取对应的 URI 列表
     */
    suspend fun getImageUrisForKeys(imageKeys: List<String>): List<Uri> = withContext(Dispatchers.IO) {
        val images = imageRepository.getAllImages()
        val imageMap = images.associateBy { it.key }
        imageKeys.mapNotNull { imageMap[it]?.uri }
    }

    /**
     * 检查 URI 是否仍然有效
     */
    private fun isUriValid(uri: Uri, contentResolver: android.content.ContentResolver): Boolean {
        return try {
            contentResolver.query(
                uri,
                arrayOf(android.provider.MediaStore.Images.Media._ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    // ========== 移动/复制图片到其他图集（系统相册集成版） ==========

    /**
     * 批量将图片移动到另一个图集
     */
    suspend fun moveImagesToAlbum(
        imageKeys: List<String>,
        fromAlbumId: String,
        toAlbumId: String
    ): AlbumBatchResult = withContext(Dispatchers.IO) {
        if (imageKeys.isEmpty()) return@withContext AlbumBatchResult(0, 0, 0, 0)

        val targetBucket = _albums.value.find { it.name == toAlbumId }
        val targetPath = targetBucket?.systemAlbumPath

        Log.d(TAG, "Moving ${imageKeys.size} images from $fromAlbumId to $toAlbumId")

        val byKey = imageRepository.getAllMedia().associateBy { it.key }
        var succeeded = 0
        var failed = 0
        var skipped = 0
        for (imageKey in imageKeys) {
            val image = byKey[imageKey]
            if (image == null) {
                skipped++
                Log.w(TAG, "Move skipped, image key not found: $imageKey")
                continue
            }
            if (syncManager.moveImageToBucket(image.uri, toAlbumId, targetPath) != null) succeeded++ else failed++
        }

        refreshAlbumsFromSystem()
        Log.d(TAG, "Moved $succeeded/${imageKeys.size} images to $toAlbumId (failed=$failed, skipped=$skipped)")
        AlbumBatchResult(imageKeys.size, succeeded, failed, skipped)
    }

    /**
     * 批量将图片复制到另一个图集
     */
    suspend fun copyImagesToAlbum(
        imageKeys: List<String>,
        toAlbumId: String
    ): AlbumBatchResult = withContext(Dispatchers.IO) {
        if (imageKeys.isEmpty()) return@withContext AlbumBatchResult(0, 0, 0, 0)

        Log.d(TAG, "Copying ${imageKeys.size} images to $toAlbumId")

        val byKey = imageRepository.getAllMedia().associateBy { it.key }
        var succeeded = 0
        var failed = 0
        var skipped = 0
        for (imageKey in imageKeys) {
            val image = byKey[imageKey]
            if (image == null) {
                skipped++
                Log.w(TAG, "Copy skipped, image key not found: $imageKey")
                continue
            }
            if (syncManager.addImageToSystemAlbum(image.uri, toAlbumId) != null) succeeded++ else failed++
        }

        refreshAlbumsFromSystem()
        Log.d(TAG, "Copied $succeeded/${imageKeys.size} images to $toAlbumId (failed=$failed, skipped=$skipped)")
        AlbumBatchResult(imageKeys.size, succeeded, failed, skipped)
    }

    /** 批量动作前先解析出真实 URI，供 MainActivity 一次性申请整批写授权。
     *  查的是照片 + 视频：漏了视频那一半，授权框里就没有它，随后那一项必然失败。 */
    suspend fun urisForKeys(keys: List<String>): List<android.net.Uri> = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) return@withContext emptyList()
        val byKey = imageRepository.getAllMedia().associateBy { it.key }
        keys.mapNotNull { byKey[it]?.uri }
    }

    // ========== 核心方法：从系统相册刷新图集列表 ==========

    /**
     * 从系统相册刷新图集列表
     * 
     * 这是核心方法：图集列表 = 系统相册 bucket 列表 + 元数据中的空图集
     * 
     * 重要：MediaStore 只返回包含图片的 bucket，所以空图集需要从元数据中恢复。
     */
    suspend fun refreshAlbumsFromSystem(
        preloadedBuckets: List<LocalImageRepository.SystemBucket>? = null
    ) = withContext(Dispatchers.IO) {
        try {
            // 1. 从系统相册获取所有 bucket（优先使用预加载数据，避免重复查询）
            val systemBuckets = preloadedBuckets ?: imageRepository.getAllBucketsWithInfo()
            val systemBucketNames = systemBuckets.map { it.name }.toSet()
            
            // 2. 加载本地元数据
            val metadata = loadMetadata()
            
            // 3. 从系统 bucket 创建 Album 列表
            val albumsFromSystem = systemBuckets.map { bucket ->
                val meta = metadata[bucket.name]
                Album(
                    id = bucket.name,  // 使用 bucket 名称作为 ID
                    name = bucket.name,
                    coverImageId = bucket.coverImageId,
                    color = meta?.color,
                    textColor = meta?.textColor,
                    order = meta?.order ?: Int.MAX_VALUE,  // 无元数据的排在最后
                    createdAt = meta?.createdAt ?: System.currentTimeMillis(),
                    imageCount = bucket.imageCount,
                    systemAlbumPath = bucket.relativePath,
                    isSyncEnabled = true,  // 系统相册集成后，所有都是"已同步"状态
                    syncMode = SyncMode.MOVE,
                    isHidden = meta?.isHidden ?: false
                )
            }
            
            // 4. 从元数据中恢复空图集（在系统 bucket 中不存在的图集）
            // 这解决了新建空图集不显示的问题；r258 起只恢复用户亲手建的，
            // 消失的系统文件夹不再被伪装成空图集（判定在 AlbumEmptyRecoveryPolicy）
            val emptyAlbumsFromMetadata = AlbumEmptyRecoveryPolicy
                .recoverable(metadata.values, systemBucketNames)
                .map { meta ->
                    // 构建相对路径（与 createBucket 保持一致）
                    val safeName = meta.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    val relativePath = "${android.os.Environment.DIRECTORY_PICTURES}/Tabula/$safeName"
                    
                    Album(
                        id = meta.name,
                        name = meta.name,
                        coverImageId = null,  // 空图集没有封面
                        color = meta.color,
                        textColor = meta.textColor,
                        order = meta.order,
                        createdAt = meta.createdAt,
                        imageCount = 0,  // 空图集
                        systemAlbumPath = relativePath,
                        isSyncEnabled = true,
                        syncMode = SyncMode.MOVE,
                        isHidden = meta.isHidden
                    )
                }
            
            // 5. 合并两个来源的图集列表
            val allAlbums = albumsFromSystem + emptyAlbumsFromMetadata
            
            // 6. 排序：被手动锁住的排在前面并保持拖出来的顺序，其余按张数倒序
            val lockedIds = usageTracker.lockedAlbumIds()
            val albums = albumsForDisplay(allAlbums, lockedIds)

            _albums.value = albums
            Log.d(TAG, "Refreshed ${albums.size} albums from system (${albumsFromSystem.size} with images, ${emptyAlbumsFromMetadata.size} empty), locked=${lockedIds.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing albums from system", e)
        }
    }

    /**
     * 初始化（从系统相册加载图集）
     */
    suspend fun initialize(
        preloadedBuckets: List<LocalImageRepository.SystemBucket>? = null
    ) = withContext(Dispatchers.IO) {
        val loadedMetadata = loadMetadata()
        _metadata.value = loadedMetadata
        _sourceImages.value = loadSourceImages()
        
        // 初始化隐藏/屏蔽图集数量
        updateHiddenAndExcludedCounts(loadedMetadata)
        
        // 初始化使用频率追踪器（用于智能排序）
        usageTracker.initialize()
        
        refreshAlbumsFromSystem(preloadedBuckets)
        Log.d(TAG, "AlbumManager initialized with system album integration, sourceImages=${_sourceImages.value.size} albums, excludedAlbums=${_excludedAlbumCount.value}")
    }

    /**
     * 验证并修复图集（系统相册集成版：直接刷新即可）
     */
    suspend fun validateAndFixCoverImages(validImageIds: Set<Long>) = withContext(Dispatchers.IO) {
        // 系统相册集成后，只需要刷新即可，封面和数量都来自系统
        refreshAlbumsFromSystem()
    }

    // ========== 原图追踪（用于清理功能） ==========
    
    // 内存缓存：albumId -> 原图 URI 列表
    private val _sourceImages = MutableStateFlow<Map<String, MutableSet<String>>>(emptyMap())
    
    /**
     * 记录原图位置（归类时调用）
     * 
     * 注意：如果图片已经在 Tabula 图集路径下（Pictures/Tabula/），则不记录。
     * 这是为了防止用户将已归类的照片再次归类到同一/其他图集时，
     * 导致清理功能误删图集内的照片。
     */
    private fun addSourceImageRecord(albumId: String, sourceUri: String) {
        // 检查是否是 Tabula 图集内的照片
        // Tabula 图集的 URI 通常包含 Pictures/Tabula/ 路径
        // 通过查询 MediaStore 获取图片的相对路径来判断
        val uri = try {
            Uri.parse(sourceUri)
        } catch (e: Exception) {
            Log.e(TAG, "Invalid source URI: $sourceUri", e)
            return
        }
        
        // 查询图片的相对路径
        val relativePath = try {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.MediaStore.Images.Media.RELATIVE_PATH),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val pathIndex = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.RELATIVE_PATH)
                    if (pathIndex >= 0) cursor.getString(pathIndex) else null
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying relative path for $sourceUri", e)
            null
        }
        
        // 如果图片已经在 Tabula 图集路径下，不记录为待清理原图
        if (relativePath?.startsWith("Pictures/Tabula/", ignoreCase = true) == true) {
            Log.d(TAG, "Skipping source image record for '$albumId': image is already in Tabula album path ($relativePath)")
            return
        }
        
        // 使用 update 保证原子性更新，避免并发写入时数据丢失
        _sourceImages.update { current ->
            val newMap = current.toMutableMap()
            val uris = newMap.getOrPut(albumId) { mutableSetOf() }
            uris.add(sourceUri)
            newMap[albumId] = uris
            // 持久化
            saveSourceImages(newMap)
            Log.d(TAG, "Recorded source image for album '$albumId': $sourceUri")
            newMap
        }
    }
    
    /**
     * 获取指定图集的待清理原图 URI 列表
     */
    fun getSourceImagesForAlbum(albumId: String): List<Uri> {
        return _sourceImages.value[albumId]?.mapNotNull { 
            try { Uri.parse(it) } catch (e: Exception) { null }
        } ?: emptyList()
    }
    
    /**
     * 获取所有待清理的原图 URI
     */
    fun getAllSourceImages(): List<Uri> {
        return _sourceImages.value.values.flatten().mapNotNull {
            try { Uri.parse(it) } catch (e: Exception) { null }
        }
    }
    
    /**
     * 清除已删除的原图记录
     */
    fun clearSourceImageRecords(albumId: String? = null, deletedUris: Set<String> = emptySet()) {
        // 使用 update 保证原子性更新，避免并发写入时数据丢失
        _sourceImages.update { current ->
            val newMap = current.toMutableMap()
            
            if (albumId != null && deletedUris.isEmpty()) {
                // 清除指定图集的所有记录
                newMap.remove(albumId)
            } else if (deletedUris.isNotEmpty()) {
                // 清除指定的 URI
                newMap.forEach { (_, uris) ->
                    uris.removeAll(deletedUris)
                }
                // 移除空的图集
                newMap.entries.removeIf { it.value.isEmpty() }
            }
            
            saveSourceImages(newMap)
            Log.d(TAG, "Cleared source image records: albumId=$albumId, deletedCount=${deletedUris.size}")
            newMap
        }
    }
    
    /**
     * 加载原图追踪数据
     */
    private fun loadSourceImages(): Map<String, MutableSet<String>> {
        try {
            if (!sourceImagesFile.exists()) return emptyMap()
            
            val jsonString = sourceImagesFile.readText()
            if (jsonString.isBlank()) return emptyMap()
            
            val jsonObject = JSONObject(jsonString)
            val result = mutableMapOf<String, MutableSet<String>>()
            
            jsonObject.keys().forEach { albumId ->
                val urisArray = jsonObject.getJSONArray(albumId)
                val uris = mutableSetOf<String>()
                for (i in 0 until urisArray.length()) {
                    uris.add(urisArray.getString(i))
                }
                result[albumId] = uris
            }
            
            return result
        } catch (e: Exception) {
            Log.e(TAG, "Error loading source images", e)
            return emptyMap()
        }
    }
    
    /**
     * 保存原图追踪数据
     */
    private fun saveSourceImages(data: Map<String, MutableSet<String>>) {
        try {
            val jsonObject = JSONObject()
            data.forEach { (albumId, uris) ->
                val urisArray = JSONArray()
                uris.forEach { urisArray.put(it) }
                jsonObject.put(albumId, urisArray)
            }
            sourceImagesFile.writeText(jsonObject.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Error saving source images", e)
        }
    }

    // ========== 元数据持久化（仅颜色、排序等自定义信息） ==========

    private fun loadMetadata(): Map<String, AlbumMetadata> {
        try {
            if (!metadataFile.exists()) return emptyMap()

            val jsonString = metadataFile.readText()
            if (jsonString.isBlank()) return emptyMap()

            val jsonArray = JSONArray(jsonString)
            val metadata = mutableMapOf<String, AlbumMetadata>()

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val name = obj.getString("name")
                metadata[name] = AlbumMetadata(
                    name = name,
                    color = obj.optLong("color", -1).takeIf { it != -1L },
                    textColor = obj.optLong("textColor", -1).takeIf { it != -1L },
                    order = obj.optInt("order", Int.MAX_VALUE),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    isHidden = obj.optBoolean("isHidden", false),
                    isExcludedFromRecommend = obj.optBoolean("isExcludedFromRecommend", false),
                    isUserCreated = obj.optBoolean("isUserCreated", false)
                )
            }

            return metadata
        } catch (e: Exception) {
            Log.e(TAG, "Error loading metadata", e)
            return emptyMap()
        }
    }

    private fun saveMetadata(metadata: Map<String, AlbumMetadata>) {
        try {
            val jsonArray = JSONArray()
            metadata.values.forEach { meta ->
                val obj = JSONObject().apply {
                    put("name", meta.name)
                    put("color", meta.color ?: -1)
                    put("textColor", meta.textColor ?: -1)
                    put("order", meta.order)
                    put("createdAt", meta.createdAt)
                    put("isHidden", meta.isHidden)
                    put("isExcludedFromRecommend", meta.isExcludedFromRecommend)
                    put("isUserCreated", meta.isUserCreated)
                }
                jsonArray.put(obj)
            }
            metadataFile.writeText(jsonArray.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Error saving metadata", e)
        }
    }

    // ========== 兼容性方法（标记为废弃，保持编译通过） ==========

    @Deprecated("系统相册集成后不再需要同步")
    suspend fun syncAllEnabledAlbumsToSystem(
        onProgress: ((albumIndex: Int, totalAlbums: Int, currentImages: Int, totalImages: Int) -> Unit)? = null
    ): SyncResult = withContext(Dispatchers.IO) {
        // 系统相册集成后，不需要同步，直接返回成功
        Log.d(TAG, "syncAllEnabledAlbumsToSystem is deprecated - albums are already in system")
        SyncResult(
            successCount = _albums.value.size,
            totalAlbums = _albums.value.size,
            newlySyncedImages = 0,
            skippedImages = 0,
            albumResults = emptyList()
        )
    }

    /**
     * 获取所有图集的待清理原图
     * 
     * 原图是指归类时被复制的源文件，清理后可释放空间
     */
    suspend fun getCleanableUrisForAllAlbums(): CleanableUrisResult = withContext(Dispatchers.IO) {
        val sourceUris = getAllSourceImages()
        // 验证 URI 是否仍然有效（文件是否存在）
        val validUris = sourceUris.filter { isUriValid(it, context.contentResolver) }
        
        CleanableUrisResult(
            sourceUris = validUris,
            orphanUris = emptyList(),
            sourceTotalCount = sourceUris.size,
            orphanTotalCount = 0
        )
    }

    /**
     * 获取指定图集的待清理原图
     */
    suspend fun getCleanableUrisForAlbum(albumId: String): CleanableUrisResult = withContext(Dispatchers.IO) {
        val sourceUris = getSourceImagesForAlbum(albumId)
        // 验证 URI 是否仍然有效
        val validUris = sourceUris.filter { isUriValid(it, context.contentResolver) }
        
        CleanableUrisResult(
            sourceUris = validUris,
            orphanUris = emptyList(),
            sourceTotalCount = sourceUris.size,
            orphanTotalCount = 0
        )
    }

    /**
     * 清除已删除的原图记录
     * 
     * 当用户清理原图后调用，从追踪列表中移除已删除的 URI
     */
    suspend fun clearDeletedUris(deletedUris: Set<String>) = withContext(Dispatchers.IO) {
        clearSourceImageRecords(deletedUris = deletedUris)
    }

    // ========== 数据类（保持兼容性） ==========

    data class SyncResult(
        val successCount: Int,
        val totalAlbums: Int,
        val newlySyncedImages: Int,
        val skippedImages: Int,
        val albumResults: List<AlbumSyncResult>
    ) {
        val syncedImages get() = newlySyncedImages
    }

    data class AlbumSyncResult(
        val albumName: String,
        val newlySynced: Int,
        val skipped: Int,
        val success: Boolean
    ) {
        val imagesSynced get() = newlySynced
    }

    data class CleanableUrisResult(
        val sourceUris: List<Uri>,
        val orphanUris: List<Uri>,
        val sourceTotalCount: Int,
        val orphanTotalCount: Int
    ) {
        val allUris: List<Uri> get() = sourceUris + orphanUris
        val isEmpty: Boolean get() = sourceUris.isEmpty() && orphanUris.isEmpty()
        val totalValidCount: Int get() = sourceUris.size + orphanUris.size
    }

    // ========== 延迟执行归档功能（撤销核心） ==========

    /**
     * 将图片加入待归档队列（不立即复制）
     * 
     * 用户归档图片时调用此方法，图片不会立即复制到目标相册。
     * 需要等待 commitPendingArchive() 被调用后才会真正执行复制。
     * 
     * @return 返回待执行操作的信息，用于 UI 显示和后续提交/撤销
     */
    fun queueImageToAlbum(
        imageId: Long,
        imageUri: String,
        albumId: String,
        albumName: String
    ): PendingArchive {
        val action = PendingArchive(
            id = UUID.randomUUID().toString(),
            imageId = imageId,
            imageUri = imageUri,
            albumId = albumId,
            albumName = albumName
        )
        pendingArchiveQueue.add(action)
        Log.d(TAG, "Queued image for archive: imageId=$imageId -> album='$albumName' (pending, not copied yet)")
        return action
    }

    /**
     * 撤销最后一个待归档操作
     * 
     * 用户点击撤销按钮时调用。由于图片还没有被复制，
     * 只需要从队列中移除即可，无需删除任何文件。
     * 
     * @return 被撤销的操作信息，如果队列为空返回 null
     */
    fun cancelLastPendingArchive(): PendingArchive? {
        // 使用 synchronized 保证 isEmpty 检查和 removeAt 操作的原子性
        synchronized(pendingArchiveQueue) {
            if (pendingArchiveQueue.isEmpty()) {
                Log.d(TAG, "No pending archive to cancel")
                return null
            }
            val cancelled = pendingArchiveQueue.removeAt(pendingArchiveQueue.lastIndex)
            Log.d(TAG, "Cancelled pending archive: imageId=${cancelled.imageId} -> album='${cancelled.albumName}'")
            return cancelled
        }
    }

    /**
     * 提交待归档操作，执行真正的复制
     * 
     * Snackbar 超时消失时调用，表示用户确认了归档操作。
     * 此时才执行真正的图片复制。
     * 
     * @param actionId 要提交的操作 ID
     * @return 是否成功执行
     */
    suspend fun commitPendingArchive(actionId: String): Boolean = withContext(Dispatchers.IO) {
        val action = pendingArchiveQueue.find { it.id == actionId }
        if (action == null) {
            Log.w(TAG, "Pending archive not found: $actionId (might have been cancelled)")
            return@withContext false
        }
        
        // 从队列中移除
        pendingArchiveQueue.remove(action)
        
        // 执行真正的复制
        Log.d(TAG, "Committing archive: imageId=${action.imageId} -> album='${action.albumName}'")
        
        val uri = Uri.parse(action.imageUri)
        val newUri = syncManager.addImageToSystemAlbum(uri, action.albumId)
        
        if (newUri != null) {
            Log.d(TAG, "Successfully copied image to ${action.albumName}, newUri: $newUri")
            
            // 记录原图位置，用于后续清理
            addSourceImageRecord(action.albumId, action.imageUri)
            
            // 记录使用频率（用于智能排序）
            usageTracker.recordUsage(action.albumId)
            
            // 刷新图集列表以更新图片数量
            refreshAlbumsFromSystem()
            return@withContext true
        } else {
            Log.e(TAG, "Failed to copy image to ${action.albumName}")
            return@withContext false
        }
    }

    /**
     * 获取最后一个待归档操作（用于 UI 显示）
     */
    fun getLastPendingArchive(): PendingArchive? = pendingArchiveQueue.lastOrNull()

}
