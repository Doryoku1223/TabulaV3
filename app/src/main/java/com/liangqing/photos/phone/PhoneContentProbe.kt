package com.liangqing.photos.phone

import android.content.ContentResolver
import androidx.core.net.toUri
import android.system.Os
import android.system.OsConstants
import com.liangqing.photos.nas.NasContentProbe
import com.tabula.v3.data.repository.NasContentCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileDescriptor

/**
 * r647：手机侧的首尾抽样（与 [NasContentProbe] 同一口径：头 256 KB + 尾 256 KB 的 SHA-256）。
 *
 * 为什么用 `Os.lseek` + `Os.read` 而不是流：一个文件要读两段不相邻的区间，`skip()` 在
 * MediaStore 提供的 fd 上不保证真的跳到底（也可能整段读过去），而 lseek 是文件描述符语义，
 * 对普通文件（手机上都是）可靠。读不满预期长度就返回 null —— 半份样本算出来的摘要没有意义，
 * 宁可让它记「未知」。
 *
 * 红线：只读，打开就用 `use` 关掉；不解码、不落盘。
 */
object PhoneContentProbe {

    suspend fun digest(resolver: ContentResolver, uri: String, sizeBytes: Long): String? =
        withContext(Dispatchers.IO) {
            if (sizeBytes <= 0L) return@withContext null
            val ranges = NasContentCheck.ranges(sizeBytes)
            val descriptor = runCatching { resolver.openFileDescriptor(uri.toUri(), "r") }
                .onFailure {
                    // r648 临时诊断（拿到根因后与下面两处 Log 一起删）。
                    android.util.Log.w("LqPhoneProbe", "openFileDescriptor failed uri=$uri", it)
                }
                .getOrNull() ?: return@withContext null
            try {
                descriptor.use { pfd ->
                    val head = readAt(pfd.fileDescriptor, ranges.head) ?: return@use null
                    val tail = ranges.tail?.let { readAt(pfd.fileDescriptor, it) } ?: return@use null
                    // tail 为 null 只在「整份已在 head 里」时成立；上面 `?:` 已经排掉了读失败。
                    NasContentCheck.digest(head, if (ranges.tail == null) null else tail)
                }
            } catch (t: Throwable) {
                android.util.Log.w("LqPhoneProbe", "digest failed uri=$uri size=$sizeBytes", t)
                null
            }
        }

    /** 从 [range] 读满一段；读不满、fd 不可寻址、越界一律 null。 */
    private fun readAt(fd: FileDescriptor, range: LongRange): ByteArray? = try {
        Os.lseek(fd, range.first, OsConstants.SEEK_SET)
        val wanted = (range.last - range.first + 1L).toInt()
        val buffer = ByteArray(wanted)
        var read = 0
        while (read < wanted) {
            val n = Os.read(fd, buffer, read, wanted - read)
            if (n <= 0) break
            read += n
        }
        if (read == wanted) buffer else {
            android.util.Log.w("LqPhoneProbe", "short read ${read}/${wanted} range=$range")
            null
        }
    } catch (t: Throwable) {
        android.util.Log.w("LqPhoneProbe", "readAt failed range=$range", t)
        null
    }
}
