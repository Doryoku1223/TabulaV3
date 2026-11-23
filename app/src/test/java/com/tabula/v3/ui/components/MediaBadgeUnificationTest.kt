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
            "com/tabula/v3/ui/components/CardStack.kt",
            "com/tabula/v3/ui/screens/RecycleBinScreen.kt"
        )) {
            val text = source(path)
            assertFalse("$path 不得再自己实现角标计算", text.contains("private fun rememberImageBadges("))
            assertTrue("$path 必须调用共享件", text.contains("rememberImageBadges("))
        }
    }
}
