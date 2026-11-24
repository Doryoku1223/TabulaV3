package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r783（用户追加要求「其他页面也要做窄屏自适应，要适应多种屏幕比例和大小」）。
 *
 * 这一轮把散落的写死 dp 收进 [LqResponsive]，五个共用容器改读它（覆盖 20+ 页面）。
 * 这里钉两件事：断点口径不许漂、容器不许再写回固定数字。
 */
class LqResponsiveTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun read(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `breakpoints cover the real device widths`() {
        // 真机实测：S10e 系统密度被覆盖成 540dpi ⇒ 1080/3.375 = 320dp，是挤到爆的那台。
        assertEquals(LqWidthClass.COMPACT, LqResponsive.of(320))
        assertEquals(LqWidthClass.COMPACT, LqResponsive.of(360))
        assertEquals(LqWidthClass.COMPACT, LqResponsive.of(393))
        assertEquals(LqWidthClass.COMPACT, LqResponsive.of(399))
        assertEquals(LqWidthClass.REGULAR, LqResponsive.of(400))
        assertEquals(LqWidthClass.REGULAR, LqResponsive.of(411))
        assertEquals(LqWidthClass.REGULAR, LqResponsive.of(430))
        assertEquals(LqWidthClass.REGULAR, LqResponsive.of(599))
        // 平板 / 折叠展开 / 横屏 / 分屏
        assertEquals(LqWidthClass.EXPANDED, LqResponsive.of(600))
        assertEquals(LqWidthClass.EXPANDED, LqResponsive.of(1024))
    }

    private fun deckBarGutter(): Boolean =
        read("com/tabula/v3/ui/components/TopBar.kt")
            .contains("PageInsets.CONTENT_HORIZONTAL + LqResponsive.deckSideGutter()")

    @Test
    fun `five shared containers read the tokens instead of hardcoded dp`() {
        val topBar = read("com/tabula/v3/ui/components/LqTopBar.kt")
        assertTrue("LqTopBar（16 个二级页）的标题安全边距要响应式",
            topBar.contains("padding(horizontal = LqResponsive.topBarSideGutter())"))
        assertTrue("LqTopBar 宽屏要限宽", topBar.contains(".then(Modifier.lqContentWidth())"))

        val gallery = read("com/tabula/v3/ui/screens/DeckGalleryGrid.kt")
        val passed = Regex("LqResponsive\\.actionSize\\(\\)").findAll(gallery).count()
        assertTrue("图库顶栏四枚图标都要走令牌，实际 $passed 处", passed >= 4)
        assertTrue("图库顶栏间距要响应式", gallery.contains("LqResponsive.actionGap()"))

        val settings = read("com/tabula/v3/ui/screens/SettingsScreen.kt")
        assertTrue("设置行右值上限要响应式（320dp 屏上原来会把标题挤没）",
            settings.contains("widthIn(max = com.tabula.v3.ui.components.LqResponsive.rowValueMax())"))

        val dialog = read("com/tabula/v3/ui/components/LqConfirmDialog.kt")
        assertTrue("确认框宽度要响应式（原来写死 320dp，在 320dp 屏上顶满整屏）",
            dialog.contains(".width(LqResponsive.dialogWidth())"))

        // r784：宽屏上卡片/瓦片不许再铺满（720dp 时一张竖图卡片会被拉到 720dp 宽）。
        val deck = read("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue("牌堆卡片在宽屏要限宽", deck.contains("LqResponsive.deckCardMaxWidth()"))
        val albums = read("com/tabula/v3/ui/components/DraggableAlbumsGrid.kt")
        assertTrue("图集网格列数要走令牌", albums.contains("LqResponsive.albumGridColumns()"))
        val albumView = read("com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        assertTrue("相册内网格列数要按宽屏 +1", albumView.contains("LqResponsive.photoGridColumns(local.gridColumns)"))

        // r786（用户：牌堆顶部两边对齐）：宽屏左右对称补白，日期与图标不再各贴一边。
        assertTrue("牌堆顶栏要加宽屏补白", deckBarGutter())
        assertTrue("统计页要加宽屏补白", read("com/tabula/v3/ui/screens/StatisticsScreen.kt")
            .contains("LqResponsive.wideSideGutter()"))
        assertTrue("设置页要加宽屏补白", read("com/tabula/v3/ui/screens/SettingsScreen.kt")
            .contains("LqResponsive.wideSideGutter()"))
        assertTrue("整理范围的内容区（全局/图集/NAS）要加宽屏补白",
            read("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt")
                .contains("horizontal = 24.dp + LqResponsive.wideSideGutter()"))
        assertTrue("图集标签管理页要加宽屏补白",
            read("com/tabula/v3/ui/screens/AlbumTagManagementScreen.kt")
                .contains("LqResponsive.wideSideGutter()"))
        assertTrue("整理范围的时间页（月份网格）要加宽屏补白",
            read("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt")
                .contains("horizontal = 24.dp + LqResponsive.wideSideGutter()"))

        val deckBar = read("com/tabula/v3/ui/components/TopBar.kt")
        assertTrue("牌堆顶栏也必须用同一套断点，不许再自写 screenWidthDp 判断",
            deckBar.contains("LqResponsive.isCompact()") && !deckBar.contains("screenWidthDp < 400"))
    }

    /**
     * r793：宽屏漏页普查（grep 整页容器 + 真机 720dp 目视）。
     *
     * 判据不是「有 padding」而是「padding 里有 wideSideGutter()」——文案/列表这类纯文本列
     * 在 720dp 上贴着屏幕两边、一行横跨 680dp，与设置页 640dp 上限不是一套东西。
     * 网格页（四清单/回收站/图库）故意不在名单里：它们靠列数自适应铺满，不是漏页。
     */
    @Test
    fun `wide screens - secondary text and list pages are capped like settings`() {
        fun gutterIn(path: String): Boolean =
            read(path).contains("LqResponsive.wideSideGutter()")

        assertTrue("NAS 同步页要加宽屏补白（720dp 上原来卡片横跨 688dp）",
            gutterIn("com/liangqing/photos/ui/NasSyncScreen.kt"))
        assertTrue("本地索引页要加宽屏补白", gutterIn("com/tabula/v3/ui/screens/OcrIndexScreen.kt"))
        assertTrue("最大 20 张照片页要加宽屏补白", gutterIn("com/tabula/v3/ui/screens/TopLargeFilesScreen.kt"))
        assertTrue("其他图集页要加宽屏补白", gutterIn("com/tabula/v3/ui/screens/OtherAlbumsScreen.kt"))
    }

    /**
     * r795：宽屏收尾第三批（720dp 真机目视 + 代码普查各半）。
     *
     * - 重复对比页是**卡片列表**不是网格：720dp 实测卡片横跨 680dp、文件路径单行 605dp，
     *   与设置页 640dp 上限不是一套东西 ⇒ 补 wideSideGutter。
     * - 回收站 / 搜索页是**照片宫格**：列数与相册宫格同一口径（宽屏 +1 列），原来都写死 3。
     *   （这条只钉列数令牌，不钉像素；真机 720dp 已目视。）
     */
    @Test
    fun `wide screens - duplicate card list is capped and photo grids add a lane`() {
        assertTrue("重复对比页要加宽屏补白（原来 20dp 死值，720dp 上卡片横跨 680dp）",
            read("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
                .contains("LqResponsive.wideSideGutter()"))
        assertTrue("回收站宫格列数要按宽屏 +1（原来写死 3）",
            read("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
                .contains("LqResponsive.photoGridColumns(3)"))
        assertTrue("搜索页宫格列数要按宽屏 +1（原来写死 3）",
            read("com/tabula/v3/ui/screens/PhotoSearchScreen.kt")
                .contains("LqResponsive.photoGridColumns(3)"))
    }
}
