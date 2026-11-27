package com.liangqing.photos.index

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r924（P0-2 的 OCR 复验撞出来的）：**索引池必须跟着 MediaStore 变化刷新**。
 *
 * r922 的 release 实测里「推图后搜索无命中、`/proc/<pid>/maps` 里 mlkit `.so` 计数为 0」，
 * 根因不是 R8，而是：`allImages` 只在「权限变化 / 显式刷新 / resume 时列表为空」三条路上重载，
 * 相册新增一张照片**不会**让它重载 ⇒ Activity 推给 `LocalIndexRunner.pool` 的列表里没有新图；
 * 循环里的 ContentObserver 只负责 `wake`，不换池子 ⇒ 新图永远不进索引队列。
 * 而 `OcrIndexer` 在没有待索引项时会在 `TextRecognition.getClient(...)` **之前** return，
 * 所以推理链根本不会加载 —— 表现为 release 下「OCR 没走」。
 *
 * 这三条钉的是**函数体**（[SourceScan.funBodyOf]），函数搬家不会误报；用 `contains` 钉文件会随重构失效。
 */
class LocalIndexPoolRefreshTest {

    @Test
    fun `每轮开跑前都先刷新池子，且发生在 runBackgroundRound 之前`() {
        val body = SourceScan.funBodyOf("fun ensureBackgroundLoop(")
        val calls = body.split("refreshPoolIfDirty(app)").size - 1
        assertTrue(
            "ensureBackgroundLoop 里至少要调用两次 refreshPoolIfDirty(app)（首帧等待 + 每轮开跑前），实际 $calls 次",
            calls >= 2
        )
        assertTrue(
            "刷新必须发生在跑这一轮之前，否则这一轮里仍然没有新照片",
            body.indexOf("refreshPoolIfDirty(app)") < body.indexOf("runBackgroundRound(")
        )
    }

    @Test
    fun `刷新用轻查询取新池子，失败不清脏标志`() {
        val body = SourceScan.funBodyOf("private suspend fun refreshPoolIfDirty(")
        assertTrue("要用 getAllImages() 取一份新图库", body.contains("getAllImages()"))
        assertTrue("取到之后必须换掉 pool", body.contains("pool = fresh"))
        val failReturn = body.indexOf("?: return")
        val clearDirty = body.indexOf("mediaDirty = false")
        assertTrue("取数失败必须直接 return（静默失败比『以为刷新过』安全）", failReturn >= 0)
        assertTrue(
            "mediaDirty 只能在取数成功之后清；清在 return 之前就会永久漏刷",
            failReturn < clearDirty
        )
    }

    @Test
    fun `相册变化的观察者必须把池子标脏`() {
        val body = SourceScan.funBodyOf("override fun onChange(")
        assertTrue("onChange 里要置 mediaDirty", body.contains("mediaDirty = true"))
        assertTrue("onChange 仍要投唤醒信号", body.contains("wake.tryEmit"))
    }
}
