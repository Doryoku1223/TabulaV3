package com.liangqing.photos.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest

/**
 * r614（用户报障②）：NAS 缩略图**磁盘**二级缓存。
 *
 * 内存 ThumbCache 上限 32MB、按字节计费，220dp RGB_565 缩略图一张就是 0.3-0.9MB——
 * 只装得下几十张，清单滑远一段再滑回来必然被逐出，只能重新走网络（用户实锤
 * 「上下滑动后会重新刷新，缩略图出来的比较滞后」）。这里把降采样后的缩略图压成
 * JPEG 落在 cacheDir（系统空间吃紧时可整目录回收，不占用户数据区），回滚直接解码本地文件。
 *
 * 用法：进程早期 [install] 一次（NasSyncViewModel init），[get]/[put] 由
 * loadImageThumbnail / loadVideoFrame 在 IO 线程调用，键与内存缓存同构（targetPx|url）。
 */
object NasThumbDiskCache {

    /** 64MB：约 100-200 张缩略图，一张局域网清单的常用区间基本全被覆盖。 */
    private const val MAX_BYTES = 64L * 1024 * 1024

    /**
     * r748：缓存格式版本。**必须**在「解码口径变更」时 +1 —— 现在键里带版本，
     * 旧版缓存的横图（EXIF orientation 修正前落盘的）自然失效，不需要用户清 App 数据。
     */
    private const val CACHE_V = 2

    /**
     * r618（对标 immich）：缩略图落盘格式 JPEG 72 → WebP 有损 75——同观感体积省 ~25-35%，
     * 64MB 预算多装 ~30% 条目=回滚命中率更高（报障②的后续强化）。
     * Android 原生解码 WebP（BitmapFactory 按内容嗅探，与扩展名无关，旧 .jpg 文件零迁移；
     * 下方 .jpg 后缀只是 evict 过滤器用的约定）。WEBP_LOSSY 需 API 30+，minSdk 31 覆盖。
     */
    private val THUMB_FORMAT = Bitmap.CompressFormat.WEBP_LOSSY
    private const val THUMB_QUALITY = 75

    @Volatile
    private var dir: File? = null

    private val lock = Any()

    /** 进程内装一次；重复调用无害（幂等 mkdirs）。 */
    fun install(context: Context) {
        val want = File(context.cacheDir, "nas_thumbs")
        if (dir?.absolutePath != want.absolutePath) {
            synchronized(lock) {
                if (dir?.absolutePath != want.absolutePath) {
                    dir = want.apply { mkdirs() }
                }
            }
        }
    }

    private fun fileFor(key: String): File? {
        val d = dir ?: return null
        return File(d, sha1(key) + ".jpg")
    }

    /** 命中返回解码好的位图；未装目录/文件缺失/解码失败一律返回 null（回退网络）。 */
    fun get(url: String, targetPx: Int): Bitmap? {
        val f = fileFor("v$CACHE_V|$targetPx|$url") ?: return null
        if (!f.isFile) return null
        // r617：解码放锁外——全局锁内做重 IO 会把 8 个取图线程串在磁盘缓存上
        // （fetchGate 8 并发的意义就被吃掉）。decodeFile 读的是 rename 原子落地的完整文件；
        // 极端并发下文件恰好被逐出删除，解码返回 null 走下面的回退分支，安全。
        val bmp = try {
            BitmapFactory.decodeFile(f.absolutePath)
        } catch (t: Throwable) {
            null
        }
        if (bmp == null) {
            // 解码失败说明文件坏了，删掉别占位。
            f.delete()
        }
        return bmp
    }

    /** 写入失败静默（磁盘满/IO 异常都不该影响取图主链路）。写入走 temp+rename 防半截文件。 */
    fun put(url: String, targetPx: Int, bitmap: Bitmap) {
        val f = fileFor("v$CACHE_V|$targetPx|$url") ?: return
        try {
            // r617：压缩+写盘放锁外；tmp 名带线程标识——同 key 并发 put 的两个线程
            // 不再互覆同一个 .tmp。rename 原子落地，读者要么看不到要么看到完整文件。
            // r636：写前确保父目录存在（install 后系统清理 cacheDir 不会让 put 静默失败）。
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp-" + Thread.currentThread().id)
            tmp.outputStream().use { out ->
                bitmap.compress(THUMB_FORMAT, THUMB_QUALITY, out)
            }
            if (!tmp.renameTo(f)) tmp.delete()
            synchronized(lock) { evictIfNeeded() }
        } catch (t: Throwable) {
            // 缓存写失败不影响功能。
        }
    }

    /** 超 64MB 按 lastModified 从旧到新逐个删，删到限额以内为止。 */
    private fun evictIfNeeded() {
        val d = dir ?: return
        val files = d.listFiles { file -> file.isFile && file.name.endsWith(".jpg") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= MAX_BYTES) return
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
