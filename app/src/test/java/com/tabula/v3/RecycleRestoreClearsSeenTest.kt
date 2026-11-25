package com.tabula.v3

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r844 护栏：回收站**还原**要一起清掉「已看过」标记（用户拍板 A）。
 *
 * 不清的后果（r842 实测）：图库 11 张齐全，但牌堆只显示 2 张待整理 ——
 * 还原回来的照片被 r454 的"永久排除"挡住，用户以为"还原没生效"。
 */
class RecycleRestoreClearsSeenTest {

    private val src = File("src/main/java/com/tabula/v3/MainActivity.kt").readText()

    @Test
    fun `restore clears seen mark`() {
        val fn = src.substringAfter("fun restoreSoftDeleted(images: List<ImageFile>)")
            .substringBefore("fun performDeleteBatch")
        assertTrue("还原必须调 unmarkSeen", fn.contains("preferences.unmarkSeen(image.key)"))
        assertTrue("只对真正放回的那批清标记", fn.contains("for (image in stillThere)"))
    }

    @Test
    fun `markSeen still exists for the normal keep path`() {
        // 反向保护：别为了修还原，把「翻过去就不再出现」的核心行为删了。
        assertTrue("onKeep 仍要写已看过", src.contains("preferences.markSeen(key)"))
    }
}
