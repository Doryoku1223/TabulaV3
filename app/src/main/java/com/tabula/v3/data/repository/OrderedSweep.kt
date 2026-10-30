package com.tabula.v3.data.repository

import com.tabula.v3.data.model.ImageFile

/**
 * 顺序扫库的全序游标：按一个数值键（照片时间或文件大小）把整个库过一遍，是"扫完"而不是无限流。
 *
 * 做成纯函数是为了能直接断言"并列那一组不重不漏"这类边界，而不必把整个
 * `RecommendationEngine`（连同 MediaStore 与 SharedPreferences）拉起来。
 *
 * 游标必须带第二关键字：日期只到秒、连拍常落在同一秒；文件大小则更容易整批相同
 * （同一批截图、同一机位的动图缩略）。只比键值的话，并列那一组要么被整组跳过、要么被整组重复。
 *
 * 第二关键字用 URI 而不是 id：照片表与视频表的 _ID 各自自增，混池后 (键值, id)
 * 不再唯一（同一秒的 IMG_42.jpg 与 VID_42.mp4 会撞成同一个游标），整轮扫库会漏掉其中一条。
 */
object OrderedSweep {

    /** 游标的"还没开始"哨兵值。日期与大小的真实值都不可能为负。 */
    const val NO_CURSOR = -1L

    val BY_DATE: (ImageFile) -> Long = { it.dateModified }
    val BY_SIZE: (ImageFile) -> Long = { it.size }

    data class Result(val batch: List<ImageFile>, val exhausted: Boolean)

    fun nextByDate(
        images: List<ImageFile>,
        cursorDate: Long,
        cursorUri: String,
        batchSize: Int,
        ascending: Boolean
    ): Result = next(images, cursorDate, cursorUri, batchSize, ascending, BY_DATE)

    fun nextBySize(
        images: List<ImageFile>,
        cursorSize: Long,
        cursorUri: String,
        batchSize: Int,
        ascending: Boolean
    ): Result = next(images, cursorSize, cursorUri, batchSize, ascending, BY_SIZE)

    /** 调用方自己决定按哪个键排；两个具名入口只是给测试和读代码的人少一层绕。 */
    fun next(
        images: List<ImageFile>,
        cursorKey: Long,
        cursorUri: String,
        batchSize: Int,
        ascending: Boolean,
        keyOf: (ImageFile) -> Long
    ): Result {
        val sorted = order(images, ascending, keyOf)
        val remaining = if (cursorKey == NO_CURSOR) {
            sorted
        } else {
            sorted.filter { isAfterCursor(it, cursorKey, cursorUri, ascending, keyOf) }
        }

        return if (remaining.isEmpty()) {
            Result(emptyList(), exhausted = true)
        } else {
            Result(remaining.take(batchSize), exhausted = false)
        }
    }

    /** 本批最后一张即下一轮的游标。 */
    fun cursorOf(image: ImageFile, keyOf: (ImageFile) -> Long): Pair<Long, String> = keyOf(image) to image.key

    private fun order(
        images: List<ImageFile>,
        ascending: Boolean,
        keyOf: (ImageFile) -> Long
    ): List<ImageFile> = if (ascending) {
        images.sortedWith(compareBy<ImageFile> { keyOf(it) }.thenBy { it.key })
    } else {
        images.sortedWith(compareByDescending<ImageFile> { keyOf(it) }.thenByDescending { it.key })
    }

    private fun isAfterCursor(
        image: ImageFile,
        cursorKey: Long,
        cursorUri: String,
        ascending: Boolean,
        keyOf: (ImageFile) -> Long
    ): Boolean {
        val key = keyOf(image)
        return if (ascending) {
            key > cursorKey || (key == cursorKey && image.key > cursorUri)
        } else {
            key < cursorKey || (key == cursorKey && image.key < cursorUri)
        }
    }
}
