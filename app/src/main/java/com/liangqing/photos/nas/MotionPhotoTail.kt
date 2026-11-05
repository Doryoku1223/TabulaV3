package com.liangqing.photos.nas

/**
 * 「尾部探针」的判定部分：给一段文件尾部的字节，回答"这张 JPEG 里是不是嵌着一段视频"。
 *
 * 为什么要它：命名规则认不出"名字被改过但仍是实况"的那批（微信/小红书转发、
 * 或厂商不用 `MVIMG_` 前缀的机型）。这类文件的本体是 **JPEG + 尾部追加一个 MP4**，
 * 所以只要读尾部若干 KB 找 MP4 的 `ftyp` 头，就能定案，不必整份下载。
 * 极空间支持 Range（实测 `bytes=0-1023` 回 206），拉尾部同理。
 *
 * 纯函数、不碰网络：单测里喂合成字节就能钉住行为。
 */
object MotionPhotoTail {

    /** 一次拉多少尾部。Google 的 motion video 头 + `ftyp` box 远小于这个数，留足余量。 */
    const val TAIL_BYTES = 64 * 1024

    /** 认这些 major brand 为"这是个视频容器"，避免把别的 ftyp 当实况。 */
    private val VIDEO_BRANDS = setOf(
        "mp41", "mp42", "isom", "iso2", "iso4", "m4v ", "m4a ", "3gp4", "3gp5", "3g2a",
        "qt  ", "avc1", "dash", "MSV1", "XAVC"
    )

    /** XMP/EXIF 里各家写"这是动态照片"的键名，出现即定案（比找 box 更直接）。 */
    private val MARKERS = listOf(
        "MicroVideo", "MotionPhoto_1", "motionphoto", "Container: Top:Item:description:MicroVideo"
    )

    fun hasEmbeddedVideo(tail: ByteArray): Boolean {
        if (tail.isEmpty()) return false
        if (MARKERS.any { indexOf(tail, it.toByteArray(), from = 0) >= 0 }) return true

        var at = indexOf(tail, FTYP, from = 0)
        while (at >= 0) {
            val brandStart = at + FTYP.size
            if (brandStart + 4 <= tail.size) {
                val brand = String(tail, brandStart, 4, Charsets.ISO_8859_1)
                if (VIDEO_BRANDS.contains(brand)) return true
            }
            at = indexOf(tail, FTYP, from = at + FTYP.size)
        }
        return false
    }

    /**
     * 该拉哪一段尾部：已知文件大小时只要末尾 [TAIL_BYTES]，小文件就整份读。
     * 返回 (起始偏移, 长度)；大小未知时返回 null，让调用方自己决定（别盲拉整份大文件）。
     */
    fun tailWindow(sizeBytes: Long?, tailBytes: Int = TAIL_BYTES): Pair<Long, Long>? {
        if (sizeBytes == null || sizeBytes <= 0L) return null
        val take = minOf(sizeBytes, tailBytes.toLong())
        return (sizeBytes - take) to take
    }

    private val FTYP = byteArrayOf('f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())

    private fun indexOf(haystack: ByteArray, needle: ByteArray, from: Int): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        var i = from
        while (i <= haystack.size - needle.size) {
            var j = 0
            while (j < needle.size && haystack[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return -1
    }
}
