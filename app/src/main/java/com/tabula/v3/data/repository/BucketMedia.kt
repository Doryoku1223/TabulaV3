package com.tabula.v3.data.repository

import android.provider.MediaStore
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.LocalImageRepository.SortOrder
import com.tabula.v3.data.repository.LocalImageRepository.SystemBucket

/**
 * 照片与视频混进同一个图集时的两条纯规则：瓦片上的「N 张」怎么算、两张表的结果怎么并成一列。
 *
 * 单独抽出来是因为这两条最容易各写一遍各错一遍 —— r193 改了池子和渲染，
 * 取条目的那条查询与首屏计数都没改，结果是「外面写 2 张、点进去还是 2 张照片、查看器翻不到视频」。
 */
internal object BucketMedia {

    /**
     * 视频补进**已经在图集列表里**的文件夹的张数。
     *
     * 刻意不新建条目：纯视频的文件夹（Download、Movies 这类）不会因为补计数就冒成图集，
     * 图集列表的成员规则和混排前一致。封面也仍是照片 —— 视频封面要解首帧，瓦片层自己处理。
     */
    fun withVideoCounts(
        buckets: List<SystemBucket>,
        videoBucketNames: List<String?>
    ): List<SystemBucket> {
        val counts = videoBucketNames.filterNotNull().groupingBy { it }.eachCount()
        if (counts.isEmpty()) return buckets
        return buckets.map { bucket ->
            val extra = counts[bucket.name] ?: 0
            if (extra == 0) bucket else bucket.copy(imageCount = bucket.imageCount + extra)
        }
    }

    /**
     * 两张表各自查回来的结果并成一个可翻页批次。
     *
     * 排序列与 [SortOrder] 一致（两张表的列名相同），同值时照片在前 —— `sortedWith` 稳定，
     * 而拼接顺序就是照片在前。时间用毫秒：两张表的 `DATE_MODIFIED` 都是秒，读出来就得乘 1000，
     * 否则视频会整批排到 1970 年那头去。
     */
    fun mergeOrdered(
        photos: List<ImageFile>,
        videos: List<ImageFile>,
        order: SortOrder
    ): List<ImageFile> {
        if (videos.isEmpty()) return photos
        if (photos.isEmpty()) return videos
        return (photos + videos).sortedWith(comparatorFor(order))
    }

    private fun comparatorFor(order: SortOrder): Comparator<ImageFile> {
        val ascending = when (order.column) {
            MediaStore.MediaColumns.SIZE -> compareBy<ImageFile> { it.size }
            MediaStore.MediaColumns.DATE_MODIFIED -> compareBy { it.dateModified }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        }
        return if (order.ascending) ascending else ascending.reversed()
    }
}
