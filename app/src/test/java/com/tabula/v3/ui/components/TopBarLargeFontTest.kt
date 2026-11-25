package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r856 护栏：**双行顶栏**（主标题 + 副标题）在大字号下不许被死高压扁。
 *
 * 背景：`font_scale 2.0` 时，`height(56.dp)` 会把两行文字裁成一条缝 ——
 * 回收站实测副标题 bounds 只剩 17px（≈6.5dp），相册详情「Camera / 6 张照片 · 6 个视频」
 * 副标题只剩 39px 且与宫格贴在一起。改成 `heightIn(min = 56.dp)`：常规字号高度不变
 * （内容 < 56dp 时 min 生效），字号放大时自己长高。
 *
 * 只钉**双行**的两处：`LqSelectionTopBar`（「已选 N 项」单行）在 2.0 下实测 130px 仍在
 * 56dp 内，不需要改，别顺手改出观感差异。
 */
class TopBarLargeFontTest {

    private fun src(path: String) = File("src/main/java/$path").readText()

    @Test
    fun `shared top bar grows with large font`() {
        val s = src("com/tabula/v3/ui/components/LqTopBar.kt")
        assertTrue("双行顶栏要用高度下限", s.contains(".heightIn(min = 56.dp)"))
        assertTrue("双行顶栏不能再写死高度", !s.contains(".height(56.dp)"))
        assertTrue("副标题仍然在标题下面渲染", s.contains("if (subtitle != null) SubtitleText("))
    }

    @Test
    fun `album detail top bar grows with large font`() {
        val s = src("com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        assertTrue("相册详情顶栏要用高度下限", s.contains(".heightIn(min = 56.dp)"))
        assertTrue("相册详情顶栏不能再写死高度", !s.contains(".height(56.dp)"))
    }
}
