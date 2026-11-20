package com.liangqing.photos.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PinyinTextTest {

    @Test
    fun convertsChineseToPinyinAndInitials() {
        val (pinyin, initials) = PinyinText.of("你好 nihao")
        assertTrue("全拼应包含 nihao，实际 $pinyin", pinyin.contains("nihao"))
        assertEquals("nhn", initials)
    }

    @Test
    fun emptyTextGivesEmpty() {
        assertEquals("" to "", PinyinText.of(""))
    }
}
