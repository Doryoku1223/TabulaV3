package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r751：牌堆卡片与回收站瓦片的角标计算收口到 [rememberImageBadges]。
 *
 * 两份实现此前逐字相同（HDR 文字方签 + 实况独立徽标，r277 方案 B），
 * 任何一边改口径另一边不会跟——这是最典型的「复制粘贴漂移」风险。
 */
class MediaBadgeUnificationTest {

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
    fun `badge calculation lives only in MediaBadges`() {
        val shared = source("com/tabula/v3/ui/components/MediaBadges.kt")
        assertTrue("共享件要有公开函数", shared.contains("fun rememberImageBadges("))
        assertTrue("HDR 文字方签口径", shared.contains("badges.add(\"HDR\")"))
        assertTrue("实况独立徽标口径", shared.contains("isLive = showMotion && features?.isMotionPhoto == true"))

        for (path in listOf(
            // r857：牌堆卡片绘制（DeckCardView）从 CardStack.kt 搬到 DeckCardView.kt（纯搬移），
            // 角标调用的锚点随实现一起搬 —— 判据「谁在画卡谁调共享件」不变。
            "com/tabula/v3/ui/components/DeckCardView.kt",
            "com/tabula/v3/ui/screens/RecycleBinScreen.kt",
            // r798：图集网格那份私有副本（rememberPhotoGridBadges）已删，统一走共享件。
            // r903：rememberImageBadges 的锚点随实现搬到 PhotoGridItem.kt
            "com/tabula/v3/ui/screens/PhotoGridItem.kt",
        )) {
            val text = source(path)
            assertFalse("$path 不得再自己实现角标计算", text.contains("private fun rememberImageBadges("))
            assertFalse("$path 不得再自己实现角标计算（旧名）", text.contains("fun rememberPhotoGridBadges("))
            assertTrue("$path 必须调用共享件", text.contains("rememberImageBadges("))
        }
    }

    @Test
    fun `hdr text badge has exactly one producer in the whole app`() {
        // r798：r751 只钉了「谁在调用」，没钉「谁在生产」。图集网格那份副本漂了整整一轮才发现，
        // 这条把口径钉成全库唯一：`badges.add("HDR")` 只许出现在共享件里。
        val root = sourceRoot()
        val producers = root.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".kt") }
            .filter { it.readText().contains("badges.add(\"HDR\")") }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .toList()
        org.junit.Assert.assertEquals(
            "HDR 文字方签只许有一处生产实现（其余页面一律调 rememberImageBadges）",
            listOf("com/tabula/v3/ui/components/MediaBadges.kt"),
            producers
        )
    }
}
