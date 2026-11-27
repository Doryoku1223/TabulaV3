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

    /**
     * r851（P1-02 大文件拆分）：设置页的共享构件搬到了同包的 `SettingsComponents.kt`。
     * 拼接后再断言，语义仍是「这段内容必须存在」，不再绑定具体文件；组件文件尚未拆出时自动跳过。
     */
    private fun mergedRead(vararg paths: String): String {
        val parts = paths.mapNotNull { path ->
            File(sourceRoot(), path).takeIf { it.isFile }?.readText()
        }
        if (parts.isEmpty()) throw AssertionError("找不到 ${paths.joinToString()}")
        return parts.joinToString("\n")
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

        val settings = mergedRead("com/tabula/v3/ui/screens/SettingsScreen.kt",
            "com/tabula/v3/ui/screens/SettingsComponents.kt",
            "com/tabula/v3/ui/screens/VibrationSoundScreen.kt",
            "com/tabula/v3/ui/screens/DisplaySettingsScreen.kt",
            "com/tabula/v3/ui/screens/TagOrganizeScreen.kt", // r854：标签收纳独立成文件
            "com/tabula/v3/ui/screens/ReminderSettingsScreen.kt")
        assertTrue("设置行右值上限要响应式（320dp 屏上原来会把标题挤没）",
            settings.contains("widthIn(max = com.tabula.v3.ui.components.LqResponsive.rowValueMax())"))

        val dialog = read("com/tabula/v3/ui/components/LqConfirmDialog.kt")
        assertTrue("确认框宽度要响应式（原来写死 320dp，在 320dp 屏上顶满整屏）",
            dialog.contains(".width(LqResponsive.dialogWidth())"))

        // r784：宽屏上卡片/瓦片不许再铺满（720dp 时一张竖图卡片会被拉到 720dp 宽）。
        val deck = read("com/tabula/v3/ui/screens/DeckScreen.kt") + read("com/tabula/v3/ui/screens/DeckContent.kt")
        assertTrue("牌堆卡片在宽屏要限宽", deck.contains("LqResponsive.deckCardMaxWidth()"))
        // r799（宽屏复查抓到的护栏洞）：上一版这行钉的是 `DraggableAlbumsGrid.kt`。
        // 那份文件从 2026-11-06（r162 复盘）起就是**零引用死件**，真在渲染的是
        // `CategorizedAlbumsView.kt` 里的 `DraggableAlbumsGridInternal`。
        // 所以 r784 那句「图集网格宽屏改 3 列」实际落在死文件里 —— 视觉上从来没有变过。
        // 现在钉真文件，并把「3 列固定」写成事实（窄屏也是 3 列；要改列数是用户可见变更，须先拍板）。
        val albums = read("com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
        assertTrue("图库图集网格是这里的 DraggableAlbumsGridInternal",
            albums.contains("private fun DraggableAlbumsGridInternal("))
        // r884（用户拍板）：不再是固定 3 —— 320dp + 大字号（≥1.5）时降 2 列，否则仍 3 列。
        // 两处栅格（DraggableAlbumsGridInternal 与 Simple 分支）必须同时遵守，
        // 否则前 500ms 走 Simple 时会闪一下 3 列。
        val columnRule = "fontScale >= 1.5f) 2 else 3"
        assertEquals("列数规则要出现两次（Draggable + Simple）", 2,
            Regex(Regex.escape(columnRule)).findAll(albums).count())
        assertTrue("默认仍是 3 列（规则写成 2 else 3）", albums.contains(columnRule))
        assertTrue("NAS 瓦片区与图集共用同一栅格常量", albums.contains("const val COLUMNS = 3"))
        // r903：相册页拆成 4 个文件后，读合集（锚点跟着代码走）。
        val albumView = read("com/tabula/v3/ui/screens/AlbumViewScreen.kt") +
            read("com/tabula/v3/ui/screens/PhotoGridItem.kt") +
            read("com/tabula/v3/ui/screens/AlbumTopBarArea.kt") +
            read("com/tabula/v3/ui/screens/AlbumPickerDialog.kt")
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
    /**
     * r796：把「宽屏漏页普查」从人肉 grep 变成**清单式护栏**。
     *
     * 上一版（r793/r795）是手写白名单：只钉住当时发现的那几个文件，**新增整页不会被发现**。
     * 现在反向做——枚举磁盘上所有 `*Screen.kt`，每个都必须落进下面四类之一，
     * 没登记的新页面会让这个测试直接红，逼着作者做一次归类决定（补白 / 靠列数 / 靠卡片限宽 / 居中页）。
     *
     * 分类口径（与 HANDOFF §0.54 一致）：
     * - [GUTTER_SCREENS]：文案页 / 卡片列表页 —— 720dp 上一行会横跨 680dp+，必须加 `wideSideGutter()`。
     * - [COLUMN_TOKEN_SCREENS]：照片宫格 / 四清单 —— 靠列数令牌铺满，**加补白反而会缩瓦片**，不补。
     * - [DECK_SCREENS]：牌堆 —— 靠 `deckCardMaxWidth()` / `deckSideGutter()`（跟卡片上限走，不是 640）。
     * - [CENTERED_SCREENS]：居中单卡页 / 引导页 / 文档页（`LqDocPage` 自带版心）。
     * - [NON_PAGE_FILES]：不是页面（导航枚举）。
     */
    @Test
    fun `every screen file is classified for wide screens`() {
        val gutter = setOf(
            "com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt",
            "com/liangqing/photos/ui/NasHistoryScreen.kt",
            "com/liangqing/photos/ui/NasSyncScreen.kt",
            "com/tabula/v3/ui/screens/AlbumTagManagementScreen.kt",
            "com/tabula/v3/ui/screens/DuplicateListScreen.kt",
            "com/tabula/v3/ui/screens/OcrIndexScreen.kt",
            "com/tabula/v3/ui/screens/OtherAlbumsScreen.kt",
            "com/tabula/v3/ui/screens/SettingsScreen.kt",
            // r852（P1-02 第二块）：设置页的两个二级页搬成独立文件，仍属「文案/卡片列表页」⇒ 补白类。
            "com/tabula/v3/ui/screens/VibrationSoundScreen.kt",
            "com/tabula/v3/ui/screens/DisplaySettingsScreen.kt",
            // r854（P1-02 第四块）：标签收纳同一族的二级页，同样归补白类。
            "com/tabula/v3/ui/screens/TagOrganizeScreen.kt",
            "com/tabula/v3/ui/screens/ReminderSettingsScreen.kt", // r854：提醒设置同族
            "com/tabula/v3/ui/screens/StatisticsScreen.kt",
            "com/tabula/v3/ui/screens/TopLargeFilesScreen.kt",
        )
        val columnToken = setOf(
            "com/liangqing/photos/ui/CollectionScreen.kt",
            "com/liangqing/photos/ui/QuarantineScreen.kt",
            "com/tabula/v3/ui/screens/AlbumViewScreen.kt",
            "com/tabula/v3/ui/screens/PhotoSearchScreen.kt",
            "com/tabula/v3/ui/screens/RecycleBinScreen.kt",
        )
        val deck = setOf(
            "com/tabula/v3/ui/screens/DeckScreen.kt",
            "com/liangqing/photos/ui/NasDeckScreen.kt",
        )
        val centered = setOf(
            "com/tabula/v3/ui/components/BatchCompletionScreen.kt",
            "com/tabula/v3/ui/screens/AboutScreen.kt",
            "com/tabula/v3/ui/screens/DisclaimerScreen.kt",
            "com/tabula/v3/ui/screens/OnboardingScreen.kt",
            "com/tabula/v3/ui/screens/PersonalizationScreen.kt",
            "com/tabula/v3/ui/screens/PrivacyPolicyScreen.kt",
            "com/tabula/v3/ui/screens/SupportScreen.kt",
            "com/tabula/v3/ui/screens/TutorialScreen.kt",
        )
        val nonPage = setOf("com/tabula/v3/ui/navigation/AppScreen.kt")

        val onDisk = sourceRoot().walkTopDown()
            .filter { it.isFile && it.name.endsWith("Screen.kt") }
            .map { it.relativeTo(sourceRoot()).invariantSeparatorsPath }
            .toSet()

        val classified = gutter + columnToken + deck + centered + nonPage
        // 文件被删/改名后清单要跟着掉，否则清单本身开始撒谎。
        assertEquals("清单里有源文件已不存在", emptySet<String>(), classified - onDisk)
        // 新增整页没登记 ⇒ 红（就是这条在防「又悄悄漏一个 720dp 贴边的页面」）。
        assertEquals("新增的整页要在这里归类（GUTTER/列数令牌/牌堆/居中页）", emptySet<String>(), onDisk - classified)

        gutter.forEach { path ->
            assertTrue("$path 归为补白类，但没调 wideSideGutter()",
                read(path).contains("LqResponsive.wideSideGutter()"))
        }
        deck.forEach { path ->
            // NAS 牌堆自己不算宽度，卡片几何在 SwipeableCardStack 里（两页共用同一套）。
            // r903：DeckScreen 拆分后，卡片几何搬到了 DeckContent，锚点跟着读合集。
            val src = read(path) +
                if (path.endsWith("DeckScreen.kt")) read("com/tabula/v3/ui/screens/DeckContent.kt") else ""
            assertTrue("$path 归为牌堆类，但既没调 deckCardMaxWidth() 也没走 SwipeableCardStack",
                src.contains("LqResponsive.deckCardMaxWidth()") || src.contains("SwipeableCardStack("))
        }
        centered.filter { it.endsWith("AboutScreen.kt") || it.endsWith("PrivacyPolicyScreen.kt") ||
            it.endsWith("SupportScreen.kt") }.forEach { path ->
            assertTrue("$path 归为文档页，但没走 LqDocPage（版心由它自己管）",
                read(path).contains("LqDocPage("))
        }
    }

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
