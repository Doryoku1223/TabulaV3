package com.liangqing.photos.recycle

import android.content.ContentResolver
import android.provider.MediaStore
import com.tabula.v3.data.model.ImageFile

/**
 * 回收站可见性 —— 「软删」要成立，靠的就是这一层过滤。
 *
 * 牌堆上滑与相册页删除都只是把条目记进 App 回收站，**文件留在原处**（这样「恢复」才是真的）。
 * 代价是 MediaStore 仍然会把它查出来，所以所有列表都必须先减掉回收站里的项，
 * 否则用户看到的就是"删了又回来了"。
 *
 * 抽成纯函数是因为这一步做错的方向很隐蔽：漏一处过滤 = 该照片在某个页面复活，
 * 而多过滤一处 = 照片在 App 里彻底看不见了。两种都得能被测试钉住。
 */
object RecycleVisibility {

    /** `ImageFile.key` 就是 URI 字符串，MediaStore 行不重建就一直稳定，所以能跨重启比对。 */
    fun keysOf(recycled: List<ImageFile>): Set<String> = recycled.mapTo(LinkedHashSet()) { it.key }

    fun hide(images: List<ImageFile>, recycledKeys: Set<String>): List<ImageFile> {
        if (recycledKeys.isEmpty()) return images
        return images.filterNot { it.key in recycledKeys }
    }

    /** 每个相册里有多少张还在回收站中（按系统目录名归）。 */
    fun countByBucket(recycled: List<ImageFile>): Map<String, Int> =
        recycled.groupingBy { it.bucketDisplayName ?: "" }.eachCount()

    /**
     * 相册卡上的「N 张」来自 MediaStore 聚合，不会自己减掉回收站里的项 ——
     * 软删之后不扣就会出现"点进去少一张、外面数字没变"。
     *
     * 相册 ↔ 系统目录的对应沿用既有那套判断：`systemAlbumPath` 是相对路径（如 `DCIM/Camera`），
     * 末段等于照片的 `bucketDisplayName`。这条规则很脆，所以单独拿测试钉住。
     */
    fun adjustAlbumCounts(
        albums: List<com.tabula.v3.data.model.Album>,
        recycledByBucket: Map<String, Int>
    ): List<com.tabula.v3.data.model.Album> {
        if (recycledByBucket.isEmpty()) return albums
        return albums.map { album ->
            val bucket = album.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') ?: return@map album
            val recycled = recycledByBucket[bucket] ?: return@map album
            if (recycled >= album.imageCount) album.copy(imageCount = 0)
            else album.copy(imageCount = album.imageCount - recycled)
        }
    }

    fun adjustBucketCounts(
        buckets: List<com.tabula.v3.data.repository.LocalImageRepository.SystemBucket>,
        recycledByBucket: Map<String, Int>
    ): List<com.tabula.v3.data.repository.LocalImageRepository.SystemBucket> {
        if (recycledByBucket.isEmpty()) return buckets
        return buckets.map { bucket ->
            val recycled = recycledByBucket[bucket.name] ?: return@map bucket
            if (recycled >= bucket.imageCount) bucket.copy(imageCount = 0)
            else bucket.copy(imageCount = bucket.imageCount - recycled)
        }
    }

    /**
     * 这条照片现在还在手机上吗。
     *
     * 「恢复」前必须问一次：老版本是**先真删再记回收站**的，那批遗留条目文件早就不在了，
     * 直接"恢复"只会让界面上冒出一张点不开的假照片。查不到就如实告诉用户恢复不了。
     */
    fun stillOnPhone(resolver: ContentResolver, image: ImageFile): Boolean = runCatching {
        resolver.query(
            image.uri,
            arrayOf(MediaStore.MediaColumns._ID),
            null,
            null,
            null
        )?.use { it.count > 0 } ?: false
    }.getOrDefault(false)

    /**
     * 批量分出「文件还在」与「文件已不在」。
     *
     * **为什么必须分**：App 回收站里混着两类条目 —— 新版软删进来的（文件还在）和
     * 老版本「先真删再记账」留下的遗留项（文件早就没了）。清空时如果一律发
     * `createTrashRequest`，后者对应的 URI 已经不存在，MediaStore 只能把残留行抹掉，
     * 表现就是"清空后照片直接消失、系统最近删除里也没有"。
     * 按集合分批查 `_ID IN (...)`，两千条也只要两三次查询。
     */
    fun aliveSubset(
        resolver: ContentResolver,
        images: List<ImageFile>
    ): Pair<List<ImageFile>, List<ImageFile>> {
        if (images.isEmpty()) return emptyList<ImageFile>() to emptyList()
        val aliveIds = HashSet<Long>()
        images.groupBy { it.uri.toString().substringBeforeLast('/') }.forEach { (collection, group) ->
            group.chunked(400).forEach { chunk ->
                val args = chunk.map { it.id.toString() }
                val selection = MediaStore.MediaColumns._ID + " IN (" + args.joinToString(",") { "?" } + ")"
                runCatching {
                    resolver.query(
                        android.net.Uri.parse(collection),
                        arrayOf(MediaStore.MediaColumns._ID),
                        selection,
                        args.toTypedArray(),
                        null
                    )?.use { c -> while (c.moveToNext()) aliveIds += c.getLong(0) }
                }
            }
        }
        val alive = images.filter { it.id in aliveIds }
        val gone = images.filterNot { it.id in aliveIds }
        return alive to gone
    }
}
