package com.tabula.v3.ui.util

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r753：本地视频首帧收编到共享 [VideoPoster]。
 *
 * 收口前回收站牌堆与 NAS 卡片各自 new 一个 MediaMetadataRetriever：
 * - 没有按字节计量的缓存（来回滑同一张视频反复解码）；
 * - `frameAtTime` 解出 4K 原帧 ≈ 33MB，堆上限 256MB 时翻几张就打穿
 *   （VideoPoster 的 KDoc 记过那次「崩溃栈落在无障碍遍历的 80 字节分配」）。
 */
class VideoPosterAdoptionTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `recycle bin and nas card use the shared poster`() {
        val bin = source("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
        assertTrue("回收站必须调 VideoPoster.load", bin.contains("VideoPoster.load("))
        assertFalse("不许再自己 new retriever 取首帧",
            bin.contains("retriever.frameAtTime"))

        val nasCard = source("com/liangqing/photos/ui/NasDeckCard.kt")
        assertTrue("NAS 卡片必须调 VideoPoster.load", nasCard.contains("VideoPoster.load("))
        assertFalse("不许再自己 getFrameAtTime",
            nasCard.contains("getFrameAtTime("))
        assertFalse("IO 协程里不许再嵌 runBlocking",
            nasCard.contains("runBlocking"))
    }
}
