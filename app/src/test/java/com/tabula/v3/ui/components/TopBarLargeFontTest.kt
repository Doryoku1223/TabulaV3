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
        // task: guardrail —— `if (subtitle != null) SubtitleText(` 在 LqTopBar.kt 出现 2 次
        // （CENTER / START 两个分支）。原来只断言「出现过」，两个分支挂错位置、甚至只剩一个分支
        // 都能绿。真正要保护的是「每个分支里副标题都排在标题之后」，所以按分支各切一段查顺序。
        listOf(
            "LqTopBarTitleAlignment.CENTER -> Column(",
            "LqTopBarTitleAlignment.START -> Column("
        ).forEach { branch ->
            val at = s.indexOf(branch)
            assertTrue("找不到 $branch 分支（护栏要跟着改）", at >= 0)
            val w = s.substring(at, minOf(s.length, at + 700))
            val title = w.indexOf("TitleText(title, textColor)")
            val subtitle = w.indexOf("SubtitleText(subtitle, secondaryTextColor)")
            assertTrue(
                "$branch 必须仍是「先标题、后副标题」（当前 title=$title subtitle=$subtitle）",
                title >= 0 && subtitle > title
            )
        }
    }

    @Test
    fun `album detail top bar grows with large font`() {
        // r903：相册页拆成 4 个文件后，读合集（锚点跟着代码走）。
        // r903：AlbumTopBarArea 放最后 —— 下面用 lastIndexOf 找顶栏标题，
        // 它必须在拼接串的尾部，否则会命中别的文件里的同名 text。
        val s = src("com/tabula/v3/ui/screens/AlbumViewScreen.kt") +
            src("com/tabula/v3/ui/screens/PhotoGridItem.kt") +
            src("com/tabula/v3/ui/screens/AlbumPickerDialog.kt") +
            src("com/tabula/v3/ui/screens/AlbumTopBarArea.kt")
        assertTrue("相册详情顶栏要用高度下限", s.contains(".heightIn(min = 56.dp)"))
        assertTrue("相册详情顶栏不能再写死高度", !s.contains(".height(56.dp)"))
    }

    /**
     * r859：相册详情顶栏**自写**的标题/计数行要跟共享顶栏 `LqTopBar` 同一口径——
     * 单行 + 省略号。320dp + 字体 2.0 实测标题折成「Camer / a」、计数行折成
     * 「11 张照片 / · 6 个视频」并顶到宫格；411dp + 2.0 则把「频」挤成孤字一行。
     */
    @Test
    fun `album detail top bar texts stay single line`() {
        // r903：相册页拆成 4 个文件后，读合集（锚点跟着代码走）。
        // r903：AlbumTopBarArea 放最后 —— 下面用 lastIndexOf 找顶栏标题，
        // 它必须在拼接串的尾部，否则会命中别的文件里的同名 text。
        val s = src("com/tabula/v3/ui/screens/AlbumViewScreen.kt") +
            src("com/tabula/v3/ui/screens/PhotoGridItem.kt") +
            src("com/tabula/v3/ui/screens/AlbumPickerDialog.kt") +
            src("com/tabula/v3/ui/screens/AlbumTopBarArea.kt")

        fun windowAt(index: Int): String {
            assertTrue("找不到锚点（index=$index）", index >= 0)
            return s.substring(index, minOf(s.length, index + 900))
        }

        // 文件里 `text = album.name,` 有两处：上面「其它图集」列表行、下面顶栏标题。
        // 顶栏那处在后面，取 lastIndexOf。
        val title = windowAt(s.lastIndexOf("text = album.name,"))
        assertTrue("相册详情标题要单行", title.contains("maxLines = 1"))
        assertTrue("相册详情标题要省略号", title.contains("overflow = TextOverflow.Ellipsis"))

        // 计数行（「N 张照片 · M 个视频」/ 筛选态 / 滚动态的「时间 · 地点」）同一段 Text。
        val count = windowAt(s.indexOf("AlbumCountLabel.summary(photoCount, videoCount)"))
        assertTrue("相册详情计数行要单行", count.contains("maxLines = 1"))
        assertTrue("相册详情计数行要省略号", count.contains("overflow = TextOverflow.Ellipsis"))
    }
}
