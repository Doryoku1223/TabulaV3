package com.tabula.v3.ui.screens

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r947（用户报）：「图库搜索后点开图片，顶部有白色的识别文字内容卡片遮挡图片，
 * 和长按图片出现的『图里的文字』冲突了」。
 *
 * 那张白卡是 r690 的「命中片段条」：挂在查看器之上、`TopCenter` + 56dp 常显，
 * 没有关闭入口，而且和查看器自带的长按 OCR 浮层是**同一份文字的第二个入口**。
 * r947 删掉了它（连同只为它服务的 `ocrTextByKey` 批量查询），只保留长按那一条。
 */
class SearchViewerOcrCardTest {

    private val src = SourceScan.sourceOf("com/tabula/v3/ui/screens/PhotoSearchScreen.kt")

    @Test
    fun `查看器里不再叠命中片段白卡`() {
        assertFalse("白卡用的片段截取已经被删，这里不该再出现", src.contains("highlightFragment"))
        assertFalse("白卡的数据链要一起删，否则每次搜索都白查一遍全库 OCR 全文", src.contains("ocrTextByKey"))
        assertFalse("顶部悬浮卡片的定位不该再出现在搜索页", src.contains("Alignment.TopCenter"))
    }

    @Test
    fun `查看器仍是同一个 SwipeableViewerOverlay`() {
        assertTrue(
            "搜索页必须继续复用统一查看器（长按看文字、缩放、页码条都在里面）",
            src.contains("SwipeableViewerOverlay(")
        )
    }
}
