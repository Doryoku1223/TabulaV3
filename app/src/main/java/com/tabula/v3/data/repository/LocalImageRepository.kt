package com.tabula.v3.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * `DATE_TAKEN` 官方是**毫秒**（2026-11-20 用户报障「NAS 牌堆左上角显示 58297 Sep」的根因：
 * 这里曾无条件 ×1000 当成秒，2026 年的时间戳暴涨到微秒级）。历史数据与个别机型也会存成
 * 秒或微秒，按量级归一 —— 与 `GalleryGrouping.normalizeMillis` 同一口径。
 * 截图与转存文件常为 NULL，返回 null 让卡片退回用 `DATE_MODIFIED`。
 * 列不在本次投影里时 getColumnIndex 给 -1，同样返回 null，所以调用方不必各自判分支。
 */
internal fun normalizeTakenMillis(raw: Long?): Long? {
    if (raw == null || raw <= 0L) return null
    return when {
        raw < 31_536_000_000L -> raw * 1000        // 秒 → 毫秒（1971 之前）
        raw > 4_134_912_000_000L -> raw / 1000     // 微秒 → 毫秒（2101 之后）
        else -> raw
    }
}

private fun Cursor.millisOrNull(column: Int): Long? =
    if (column < 0 || isNull(column)) null else normalizeTakenMillis(getLong(column))

/**
 * 本地图片仓库
 *
 * 从 MediaStore 获取设备图片，返回稳定的领域模型列表
 *
 * 性能优化策略：
 * 1. 使用 Bundle 查询以支持分页
 * 2. 只查询必要的列
 * 3. 在 IO 调度器执行
 */
class LocalImageRepository(private val context: Context) {

    private val contentResolver: ContentResolver = context.contentResolver

    /**
     * MediaStore 查询投影 - 仅查询必要列
     */
    private val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.SIZE,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Images.Media.ORIENTATION,
        // 图集名在 BUCKET_DISPLAY_NAME 为 NULL 时要退回路径末段（BucketMedia.bucketNameOf），
        // 所以基础投影必须带路径，缺了它这条规则在 queryImages 出来的条目上就失效。
        MediaStore.Images.Media.RELATIVE_PATH
    )

    /**
     * 获取所有图片
     *
     * @param sortOrder 排序方式，默认按修改时间倒序
     * @param excludeTabulaAlbums 是否排除 Tabula 图集内的照片（默认 false，保持兼容）
     * @return 图片列表
     */
    suspend fun getAllImages(
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC,
        excludeTabulaAlbums: Boolean = false
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        val images = queryImages(sortOrder = sortOrder)
        
        if (excludeTabulaAlbums) {
            // 排除 Pictures/Tabula/ 路径下的图片
            // 这些是用户已经归类到 Tabula 图集的照片，不应再次出现在待整理列表中
            images.filter { image ->
                // 获取图片的相对路径前缀
                // bucketDisplayName 是最后一级目录名，无法直接判断完整路径
                // 需要通过查询 RELATIVE_PATH 来判断
                // 但 queryImages 没有查询 RELATIVE_PATH，这里用 bucketDisplayName 近似判断
                // Tabula 图集的 bucket 名称来自用户创建，可能与系统相册重名
                // 更安全的方式是：只排除 "Tabula" 这个特定的 bucket
                // 因为 Tabula 图集都在 Pictures/Tabula/{name}/ 下，父目录也叫 Tabula
                // 但实际上每个图集的 bucketDisplayName 是图集名称，不是 "Tabula"
                // 
                // 正确的逻辑：查询时通过 RELATIVE_PATH 过滤
                true  // 暂时返回 true，下面用单独的方法实现
            }
        } else {
            images
        }
    }
    
    /**
     * 获取所有图片（排除 Tabula 图集内的照片）
     * 
     * 这是推荐用于主界面的方法，会排除已经归类到 Tabula 图集的照片，
     * 避免用户重复整理。
     *
     * @param sortOrder 排序方式，默认按修改时间倒序
     * @return 图片列表（不包含 Pictures/Tabula/ 路径下的照片）
     */
    suspend fun getAllImagesExcludingTabulaAlbums(
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        queryImagesExcludingTabulaAlbums(sortOrder = sortOrder)
    }
    
    /**
     * 查询图片（排除 Tabula 图集）
     */
    private fun queryImagesExcludingTabulaAlbums(
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> {
        val images = mutableListOf<ImageFile>()
        
        // 添加 RELATIVE_PATH 到查询列
        val projectionWithPath = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.ORIENTATION,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.MIME_TYPE
        )

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projectionWithPath,
            null,
            null,
            sortOrder.toSqlString()
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val orientationColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            val dateTakenColumn = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)

            while (cursor.moveToNext()) {
                // 检查是否在 Tabula 图集路径下
                val relativePath = if (relativePathColumn >= 0) {
                    cursor.getString(relativePathColumn) ?: ""
                } else {
                    ""
                }
                
                // 排除 Pictures/Tabula/ 路径下的图片
                // 这些是用户已经归类到 Tabula 图集的照片
                if (relativePath.startsWith("Pictures/Tabula/", ignoreCase = true)) {
                    continue
                }
                
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                images.add(
                    ImageFile(
                        id = id,
                        uri = uri,
                        displayName = cursor.getString(nameColumn) ?: "unknown",
                        dateModified = cursor.getLong(dateColumn) * 1000, // 转换为毫秒
                        size = cursor.getLong(sizeColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketDisplayName = cursor.getString(bucketColumn),
                        orientation = cursor.getInt(orientationColumn),
                        dateTaken = cursor.millisOrNull(dateTakenColumn),
                        // 图集按完整路径认人，这里必须带上，否则同名文件夹会被算成同一个相册。
                        relativePath = relativePath
                    )
                )
            }
        }

        return images
    }

    /**
     * 获取指定相册的图片
     *
     * @param bucketName 相册名称
     * @param sortOrder 排序方式
     * @return 图片列表
     */
    suspend fun getImagesByBucket(
        bucketName: String,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        queryImages(
            selection = "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?",
            selectionArgs = arrayOf(bucketName),
            sortOrder = sortOrder
        )
    }
    
    /**
     * 指定文件夹里的**照片 + 视频**，按同一列排好序 —— 图集详情页与系统相册页的条目来源。
     *
     * 这里是「混排」唯一真正的闸门：只查图片表时，外面瓦片写着几张、点进去就是几张照片，
     * 查看器永远翻不到视频。渲染层（首帧、播放角标、可播放页）早就备好了。
     */
    suspend fun getMediaByBucket(
        bucketName: String,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        val selection = "${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} = ?"
        val args = arrayOf(bucketName)
        val photos = queryImages(selection = selection, selectionArgs = args, sortOrder = sortOrder)
        val videos = queryVideos(selection = selection, selectionArgs = args, sortOrder = sortOrder)
        // `= ?` 匹配不到 BUCKET_DISPLAY_NAME 为 NULL 的行，可它们的 RELATIVE_PATH 就在某个相册里。
        // 这类行很少（根目录探针、旧库遗留），单捞 NULL 那一小撮、按同一条规则过滤后并进来，
        // 让瓦片上的「N 张」和这里点进去的条目数永远是同一个数。
        val orphanSelection = "${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} IS NULL"
        val orphanPhotos = queryImages(selection = orphanSelection, selectionArgs = null, sortOrder = sortOrder)
            .filter { BucketMedia.bucketNameOf(it.bucketDisplayName, it.relativePath) == bucketName }
        val orphanVideos = queryVideos(selection = orphanSelection, selectionArgs = null, sortOrder = sortOrder)
            .filter { BucketMedia.bucketNameOf(it.bucketDisplayName, it.relativePath) == bucketName }
        BucketMedia.mergeOrdered(
            photos = photos + orphanPhotos,
            videos = videos + orphanVideos,
            order = sortOrder
        )
    }

    /** 全库照片 + 视频：批量归类/移动按 key 认人时要用它，否则视频一律「找不到」。 */
    suspend fun getAllMedia(sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC): List<ImageFile> =
        withContext(Dispatchers.IO) {
            queryImages(sortOrder = sortOrder) + queryVideos(sortOrder = sortOrder)
        }

    /**
     * 视频表查询：列名与图片表同名，所以 [SortOrder] 直接复用。
     * 时间一律换算成毫秒 —— 漏乘 1000 会让整批视频排到 1970 那头。
     */
    private fun queryVideos(
        selection: String? = null,
        selectionArgs: Array<String>? = null,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> {
        val videos = mutableListOf<ImageFile>()
        val videoProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.MIME_TYPE,
            // r234：按时长筛要用。MediaStore 的 DURATION 单位本身就是毫秒。
            MediaStore.Video.Media.DURATION
        )
        contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            videoProjection,
            selection,
            selectionArgs,
            sortOrder.toSqlString()
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val dateTakenColumn = cursor.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                videos.add(
                    ImageFile(
                        id = id,
                        uri = ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            id
                        ),
                        displayName = cursor.getString(nameColumn) ?: "unknown",
                        dateModified = cursor.getLong(dateColumn) * 1000,
                        size = cursor.getLong(sizeColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketDisplayName = cursor.getString(bucketColumn),
                        dateTaken = cursor.millisOrNull(dateTakenColumn),
                        isVideo = true,
                        mimeType = if (mimeTypeColumn >= 0) cursor.getString(mimeTypeColumn) else null,
                        relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) ?: "" else "",
                        durationMillis = if (durationColumn >= 0) cursor.getLong(durationColumn) else null
                    )
                )
            }
        }
        return videos
    }

    /**
     * 获取指定相对路径下的图片
     * 
     * 用于图集清理功能，通过图集的 systemAlbumPath 获取图片。
     *
     * @param relativePath 相对路径（如 "Pictures/Tabula/风景"）
     * @param sortOrder 排序方式
     * @return 图片列表
     */
    suspend fun getImagesByRelativePath(
        relativePath: String,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        // 确保路径以 / 结尾（MediaStore 的 RELATIVE_PATH 格式）
        val normalizedPath = if (relativePath.endsWith("/")) relativePath else "$relativePath/"
        
        queryImages(
            selection = "${MediaStore.Images.Media.RELATIVE_PATH} = ?",
            selectionArgs = arrayOf(normalizedPath),
            sortOrder = sortOrder
        )
    }
    
    /**
     * 从已加载的图片列表中筛选指定图集的图片
     * 
     * 这是一个更高效的方法，避免重复查询 MediaStore。
     * 适用于已经加载了全部图片的场景。
     *
     * @param allImages 已加载的全部图片列表
     * @param albumPath 图集的系统路径（如 "Pictures/Tabula/风景"）
     * @return 属于该图集的图片列表
     */
    fun filterImagesByAlbumPath(
        allImages: List<ImageFile>,
        albumPath: String
    ): List<ImageFile> {
        // 从路径中提取 bucket 名称（最后一个目录名）
        val bucketName = albumPath.trimEnd('/').substringAfterLast('/')
        return allImages.filter { it.bucketDisplayName == bucketName }
    }

    /**
     * 分页获取图片
     *
     * @param limit 每页数量
     * @param offset 偏移量
     * @param sortOrder 排序方式
     * @return 图片列表
     */
    suspend fun getImagesPaged(
        limit: Int,
        offset: Int,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> = withContext(Dispatchers.IO) {
        queryImagesWithBundle(limit, offset, sortOrder)
    }

    /**
     * 获取所有相册名称
     *
     * @return 相册名称列表（去重）
     */
    suspend fun getAllBuckets(): List<String> = withContext(Dispatchers.IO) {
        val buckets = mutableSetOf<String>()

        val projection = arrayOf(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val bucketColumn = cursor.getColumnIndexOrThrow(
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            )

            while (cursor.moveToNext()) {
                cursor.getString(bucketColumn)?.let { buckets.add(it) }
            }
        }

        buckets.toList().sorted()
    }

    /**
     * 系统相册信息
     * 
     * @param name 相册名称（BUCKET_DISPLAY_NAME）
     * @param imageCount 图片数量
     * @param coverImageId 封面图片 ID（最新的一张）
     * @param relativePath 相对路径（如 "DCIM/Camera"），用于创建同名文件夹
     */
    data class SystemBucket(
        val name: String,
        val imageCount: Int,
        val coverImageId: Long? = null,
        val relativePath: String? = null
    )

    /**
     * 获取所有系统相册及其图片数量
     *
     * @return 系统相册列表（包含名称、数量、封面、路径）
     */
    suspend fun getAllBucketsWithInfo(): List<SystemBucket> = withContext(Dispatchers.IO) {
        // 存储 bucket 信息：名称 -> (图片ID列表, 相对路径)
        val bucketMap = mutableMapOf<String, Pair<MutableList<Long>, String?>>()

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH
        )

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketColumn = cursor.getColumnIndexOrThrow(
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            )
            val pathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val relativePath = if (pathColumn >= 0) cursor.getString(pathColumn) else null
                // 与视频补张数同一条规则：NULL 退回 RELATIVE_PATH 末段，根目录仍算「不属于任何图集」。
                val bucketName = BucketMedia.bucketNameOf(cursor.getString(bucketColumn), relativePath)
                    ?: continue
                val imageId = cursor.getLong(idColumn)

                val existing = bucketMap[bucketName]
                if (existing != null) {
                    existing.first.add(imageId)
                } else {
                    bucketMap[bucketName] = Pair(mutableListOf(imageId), relativePath)
                }
            }
        }

        // r193 想把视频计入张数，但计法是「再建一批条目」：纯视频的文件夹（Download、Movies）
        // 会因此冒成图集，而首屏那条路径（loadAllData）又不这么做 —— 同一个列表两套规则，
        // 数字随「刚做过什么操作」变。现在两条路径共用 BucketMedia.withVideoCounts 这一条规则：
        // 只给已经在列表里的图集补张数，封面仍是照片（视频封面要解首帧，瓦片层自己处理）。
        // 这里原来手写一遍「只读名字 + 丢掉 NULL」，首屏（MainActivity）另写一遍 —— 两个补数
        // 调用点各错各的。现在两边都走 queryVideos + BucketMedia.bucketNamesOf 这一条解析规则。
        val videoBucketNames = BucketMedia.bucketNamesOf(queryVideos())

        BucketMedia.withVideoCounts(
            bucketMap.map { (name, data) ->
                val (ids, path) = data
                SystemBucket(
                    name = name,
                    imageCount = ids.size,
                    coverImageId = ids.firstOrNull(), // 最新的一张作为封面
                    relativePath = path?.trimEnd('/') // 移除末尾斜杠
                )
            },
            videoBucketNames
        ).sortedByDescending { it.imageCount }
    }

    /**
     * 基础查询方法
     */
    private fun queryImages(
        selection: String? = null,
        selectionArgs: Array<String>? = null,
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): List<ImageFile> {
        val images = mutableListOf<ImageFile>()

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder.toSqlString()
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val orientationColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                images.add(
                    ImageFile(
                        id = id,
                        uri = uri,
                        displayName = cursor.getString(nameColumn) ?: "unknown",
                        dateModified = cursor.getLong(dateColumn) * 1000, // 转换为毫秒
                        size = cursor.getLong(sizeColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketDisplayName = cursor.getString(bucketColumn),
                        orientation = cursor.getInt(orientationColumn),
                        relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) ?: "" else ""
                    )
                )
            }
        }

        return images
    }

    /**
     * 使用 Bundle 进行分页查询（Android 10+）
     */
    private fun queryImagesWithBundle(
        limit: Int,
        offset: Int,
        sortOrder: SortOrder
    ): List<ImageFile> {
        val images = mutableListOf<ImageFile>()

        val queryArgs = Bundle().apply {
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(sortOrder.column)
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                if (sortOrder.ascending) {
                    ContentResolver.QUERY_SORT_DIRECTION_ASCENDING
                } else {
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                }
            )
        }

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            queryArgs,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val orientationColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                images.add(
                    ImageFile(
                        id = id,
                        uri = uri,
                        displayName = cursor.getString(nameColumn) ?: "unknown",
                        dateModified = cursor.getLong(dateColumn) * 1000,
                        size = cursor.getLong(sizeColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketDisplayName = cursor.getString(bucketColumn),
                        orientation = cursor.getInt(orientationColumn),
                        relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) ?: "" else ""
                    )
                )
            }
        }

        return images
    }

    /**
     * 一次查询加载所有数据的返回结果
     */
    data class LoadResult(
        val allImages: List<ImageFile>,
        val imagesExcludingTabula: List<ImageFile>,
        val systemBuckets: List<SystemBucket>
    )

    /**
     * 一次查询加载所有数据
     *
     * 通过单次 MediaStore 查询获取所有图片数据，然后在内存中派生出：
     * 1. 全部图片列表
     * 2. 排除 Tabula 图集的图片列表（用于主界面卡片整理）
     * 3. 系统相册信息（名称、数量、封面、路径）
     *
     * 性能优化：从原来的 3 次 MediaStore 查询减少到 1 次
     */
    suspend fun loadAllData(
        sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC
    ): LoadResult = withContext(Dispatchers.IO) {
        val allImages = mutableListOf<ImageFile>()
        val imagesExcludingTabula = mutableListOf<ImageFile>()
        // bucket name -> (image IDs ordered by date desc, relativePath)
        val bucketMap = mutableMapOf<String, Pair<MutableList<Long>, String?>>()

        val projectionWithPath = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.ORIENTATION,
            MediaStore.Images.Media.RELATIVE_PATH
        )

        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projectionWithPath,
            null,
            null,
            sortOrder.toSqlString()
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val orientationColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
            val dateTakenColumn = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val bucketDisplayName = cursor.getString(bucketColumn)
                val relativePath = if (relativePathColumn >= 0) {
                    cursor.getString(relativePathColumn) ?: ""
                } else ""

                val imageFile = ImageFile(
                    id = id,
                    uri = uri,
                    displayName = cursor.getString(nameColumn) ?: "unknown",
                    dateModified = cursor.getLong(dateColumn) * 1000,
                    size = cursor.getLong(sizeColumn),
                    width = cursor.getInt(widthColumn),
                    height = cursor.getInt(heightColumn),
                    bucketDisplayName = bucketDisplayName,
                    orientation = cursor.getInt(orientationColumn),
                    dateTaken = cursor.millisOrNull(dateTakenColumn),
                    mimeType = if (mimeTypeColumn >= 0) cursor.getString(mimeTypeColumn) else null,
                    relativePath = relativePath
                )

                allImages.add(imageFile)

                // 排除 Tabula 图集的照片
                if (!relativePath.startsWith("Pictures/Tabula/", ignoreCase = true)) {
                    imagesExcludingTabula.add(imageFile)
                }

                // 构建 bucket 信息（已按 date desc 排序，首个 ID 即为封面）
                // 图集名与视频补张数同一条规则：NULL 退回 RELATIVE_PATH 末段，根目录仍不计。
                val bucketKey = BucketMedia.bucketNameOf(bucketDisplayName, relativePath)
                if (bucketKey != null) {
                    val existing = bucketMap[bucketKey]
                    if (existing != null) {
                        existing.first.add(id)
                    } else {
                        bucketMap[bucketKey] = Pair(
                            mutableListOf(id),
                            relativePath.trimEnd('/')
                        )
                    }
                }
            }
        }

        val systemBuckets = bucketMap.map { (name, data) ->
            val (ids, path) = data
            SystemBucket(
                name = name,
                imageCount = ids.size,
                coverImageId = ids.firstOrNull(),
                relativePath = path
            )
        }.sortedByDescending { it.imageCount }

        LoadResult(allImages, imagesExcludingTabula, systemBuckets)
    }

    /**
     * 视频池：与 [loadAllData] 同构，但只查 `MediaStore.Video`，且**不**参与图集/封面统计。
     *
     * 刻意不与照片合成一个池子：两张表的 `_ID` 各自自增、必然重号，而冷却期、已删过滤、
     * 图集标签这些机制全都以裸 `id` 为键 —— 混在一起会让"删掉视频 42"顺带把照片 42 也过滤掉。
     * 所以整理对象二选一，同一轮池子里只可能是一种媒体。
     */
    suspend fun loadVideos(sortOrder: SortOrder = SortOrder.DATE_MODIFIED_DESC): List<ImageFile> =
        withContext(Dispatchers.IO) {
            val videos = mutableListOf<ImageFile>()
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.RELATIVE_PATH,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DURATION
            )
            contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder.toSqlString()
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relativePathColumn = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                val mimeTypeColumn = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    videos += ImageFile(
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                        displayName = cursor.getString(nameColumn) ?: "unknown",
                        // DATE_MODIFIED 是秒，全应用的日期一律毫秒，不乘 1000 会让卡片显示 1970
                        dateModified = cursor.getLong(dateColumn) * 1000,
                        size = cursor.getLong(sizeColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketDisplayName = cursor.getString(bucketColumn),
                        isVideo = true,
                        mimeType = if (mimeTypeColumn >= 0) cursor.getString(mimeTypeColumn) else null,
                        relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) ?: "" else "",
                        durationMillis = if (durationColumn >= 0) cursor.getLong(durationColumn) else null
                    )
                }
            }
            videos
        }

    /**
     * 排序方式枚举
     */
    enum class SortOrder(val column: String, val ascending: Boolean) {
        DATE_MODIFIED_DESC(MediaStore.Images.Media.DATE_MODIFIED, false),
        DATE_MODIFIED_ASC(MediaStore.Images.Media.DATE_MODIFIED, true),
        NAME_ASC(MediaStore.Images.Media.DISPLAY_NAME, true),
        NAME_DESC(MediaStore.Images.Media.DISPLAY_NAME, false),
        SIZE_DESC(MediaStore.Images.Media.SIZE, false),
        SIZE_ASC(MediaStore.Images.Media.SIZE, true);

        fun toSqlString(): String {
            return "$column ${if (ascending) "ASC" else "DESC"}"
        }
    }
}
