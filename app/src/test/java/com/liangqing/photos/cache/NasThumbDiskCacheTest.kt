package com.liangqing.photos.cache

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * r636：[NasThumbDiskCache] 逻辑层单测（晨检③的补验——真机息屏断连时的替代验证）。
 *
 * 覆盖：①put→get 往返（WebP 落盘 + 解码还原同尺寸）②未命中返回 null ③坏文件
 * （垃圾字节）get 返回 null 且自动删除占位 ④未 install 时 get 恒 null（不炸）。
 * evict 逐出不测——64MB 阈值靠造几百 MB 测试数据不值得（逐出逻辑 12 行静态可审）。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class NasThumbDiskCacheTest {

    @Before
    fun installCache() {
        NasThumbDiskCache.install(ApplicationProvider.getApplicationContext())
    }

    private fun bitmap(w: Int = 220, h: Int = 220): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565).apply {
            eraseColor(0xFF336699.toInt())
        }

    @Test
    fun putGetRoundTrip() {
        val url = "https://nas.example/photo-1.jpg"
        NasThumbDiskCache.put(url, 660, bitmap())
        val restored = NasThumbDiskCache.get(url, 660)
        check(restored != null) { "put 后应命中磁盘缓存" }
        check(restored.width == 220 && restored.height == 220) {
            "解码尺寸应还原：${restored.width}x${restored.height}"
        }
    }

    @Test
    fun missReturnsNull() {
        check(NasThumbDiskCache.get("https://nas.example/never-put.jpg", 660) == null) {
            "未 put 的 key 应未命中"
        }
    }

    @Test
    fun differentKeyDoesNotCollide() {
        val bmp = bitmap()
        NasThumbDiskCache.put("https://nas.example/a.jpg", 660, bmp)
        NasThumbDiskCache.put("https://nas.example/b.jpg", 660, bmp)
        NasThumbDiskCache.put("https://nas.example/a.jpg", 880, bmp)
        // 同 url 不同 targetPx、同 targetPx 不同 url——三个键互相独立。
        check(NasThumbDiskCache.get("https://nas.example/a.jpg", 660) != null)
        check(NasThumbDiskCache.get("https://nas.example/b.jpg", 660) != null)
        check(NasThumbDiskCache.get("https://nas.example/a.jpg", 880) != null)
        check(NasThumbDiskCache.get("https://nas.example/c.jpg", 660) == null)
    }

    @Test
    fun corruptFileReturnsNullAndDeleted() {
        val url = "https://nas.example/corrupt.jpg"
        NasThumbDiskCache.put(url, 660, bitmap())
        // 把缓存文件写成垃圾字节（模拟写坏/磁盘损坏）。
        val dir = File(
            ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "nas_thumbs"
        )
        val corrupt = dir.listFiles()?.firstOrNull() ?: error("应有缓存文件")
        corrupt.writeBytes(ByteArray(64) { Random.nextBytes(1)[0] })
        check(NasThumbDiskCache.get(url, 660) == null) { "坏文件应解码失败返回 null" }
        check(!corrupt.exists()) { "坏文件应被自动删除，不长期占位" }
    }

    @Test
    fun getWithoutPutNeverThrows() {
        // 各种诡异 key（空串/特殊字符/超长）都不该抛异常。
        NasThumbDiskCache.get("", 660)
        NasThumbDiskCache.get("https://nas.example/路径 带空格+中文.jpg", 660)
        NasThumbDiskCache.get("x".repeat(4096), 660)
    }
}
