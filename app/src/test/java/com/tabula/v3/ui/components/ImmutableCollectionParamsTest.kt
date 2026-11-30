package com.tabula.v3.ui.components

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r797（性能审计 §五 持续收口）：**叶子/页面级签名**吃 `ImmutableList`，调用点 `.toImmutableList()`。
 *
 * 为什么只在这一层做（r794 实测的代价）：这些集合参数是「穿透式」的 —— 往上追一层就会牵动
 * `ImageCard` / `RecycleBinScreen` / 各类 LocalState，改一个签名要连带 3~6 个文件。
 * 只改最内层签名 + 调用点转换，上层类型一个不用动，收益（Compose 判稳定后父层重组可跳过）照样拿到。
 *
 * 本护栏只钉**已经做过的**签名，防止合并/重构时被悄悄改回 `List`。
 */
class ImmutableCollectionParamsTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()


    /** r903：拆分后代码分散在这 3 个文件，锚点跟着代码走。 */
    private fun deckSource(): String = listOf(
        source("com/tabula/v3/ui/screens/DeckScreen.kt"),
        source("com/tabula/v3/ui/screens/DeckContent.kt"),
        source("com/tabula/v3/ui/screens/DeckArgs.kt"),
    ).joinToString("\n")

    /** r903：拆分后代码分散在这 4 个文件，锚点跟着代码走。 */
    private fun albumSource(): String = listOf(
        source("com/tabula/v3/ui/screens/AlbumViewScreen.kt"),
        source("com/tabula/v3/ui/screens/PhotoGridItem.kt"),
        source("com/tabula/v3/ui/screens/AlbumTopBarArea.kt"),
        source("com/tabula/v3/ui/screens/AlbumPickerDialog.kt"),
    ).joinToString("\n")

    /** 拆分后 NAS 备份范围弹层搬到 FolderPicker.kt，锚点跟着代码走。 */
    private fun nasSource(): String = listOf(
        source("com/liangqing/photos/ui/NasSyncScreen.kt"),
        source("com/liangqing/photos/ui/FolderPicker.kt"),
    ).joinToString("\n")

    @Test
    fun `leaf signatures take immutable collections`() {
        val badges = source("com/tabula/v3/ui/components/MediaBadges.kt")
        assertTrue(
            "MediaBadgeInfo.textBadges 要用 ImmutableList",
            badges.contains("kotlinx.collections.immutable.ImmutableList<String>")
        )

        val nas = nasSource()
        assertTrue(
            "FolderPickerDialog.folders 要用 ImmutableList",
            nas.contains("ImmutableList<PhoneFolder>")
        )
        assertTrue(
            "PrunedDirectoriesNote.paths 要用 ImmutableList",
            nas.contains("ImmutableList<String>")
        )
        assertTrue(
            "「备份范围」弹层的 selected 故意保持 Set（内部当 draft 可变集合用），别顺手改成 ImmutableSet",
            nas.contains("selected: Set<String>,")
        )

        val other = source("com/tabula/v3/ui/screens/OtherAlbumsScreen.kt")
        assertTrue("OtherAlbumsScreen.albums 要用 ImmutableList", other.contains("ImmutableList<Album>"))
        assertTrue("OtherAlbumsScreen.allImages 要用 ImmutableList", other.contains("ImmutableList<ImageFile>"))
    }

    @Test
    fun `tag bar leaf takes immutable collections`() {
        // r803：FixedTagBar 是每张牌都会组合的叶子件（牌堆标签模式），父层重组时它最好能被跳过。
        val bar = source("com/tabula/v3/ui/components/FixedTagBar.kt")
        assertTrue("FixedTagBar.albums 要用 ImmutableList", bar.contains("ImmutableList<Album>"))
        assertTrue("FixedTagBar.alreadyInAlbumIds 要用 ImmutableSet", bar.contains("ImmutableSet<String>"))
        assertTrue("默认值必须是 persistentSetOf()（emptySet 不是 ImmutableSet）", bar.contains("persistentSetOf()"))

        val area = source("com/tabula/v3/ui/screens/DeckTagModeArea.kt")
        assertTrue("visibleAlbums 要 remember 后转一次", area.contains("remember(albums) { albums.filter { !it.isHidden }.toImmutableList() }"))
        assertTrue("alreadyInAlbumIds 调用点要转", area.contains("alreadyInAlbumIds.toImmutableSet()"))
    }

    @Test
    fun `drag target and classify sheet take immutable collections`() {
        // r806：两者都在牌堆里高频重组（拖动 / 每帧牌面变化），集合参数必须可判稳定。
        val drop = source("com/tabula/v3/ui/components/AlbumDropTarget.kt")
        assertTrue("AlbumDropTarget.albums 要用 ImmutableList", drop.contains("ImmutableList<Album>"))
        assertTrue("AlbumDropTarget.alreadyInAlbumIds 要用 ImmutableSet",
            drop.contains("alreadyInAlbumIds: ImmutableSet<String> = persistentSetOf()"))

        val sheet = source("com/tabula/v3/ui/components/AlbumSelectionSheet.kt")
        assertTrue("AlbumSelectionSheet.albums 要用 ImmutableList", sheet.contains("ImmutableList<Album>"))
        assertTrue("AlbumSelectionSheet.allImages 要用 ImmutableList", sheet.contains("ImmutableList<ImageFile>"))

        val area = source("com/tabula/v3/ui/screens/DeckTagModeArea.kt")
        assertTrue("拖放目标的 albums 要 remember 后转", area.contains("remember(albums) { albums.toImmutableList() }"))
        val deck = deckSource()
        assertTrue("归类弹层的实参要在调用点转", deck.contains("allImages = albumPool.toImmutableList()"))
    }

    @Test
    fun `page level entries take immutable collections`() {
        // r807：页面级入口（调用点各一个）—— 转换成本一次性，收益是整页可跳过重组。
        assertTrue(
            "RecycleBinScreen.deletedImages 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/RecycleBinScreen.kt").contains("deletedImages: ImmutableList<ImageFile>")
        )
        assertTrue(
            "OcrIndexScreen.images 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/OcrIndexScreen.kt").contains("images: ImmutableList<ImageFile>")
        )
        val dup = source("com/tabula/v3/ui/screens/DuplicateListScreen.kt")
        assertTrue("已处理记录弹窗 records 要用 ImmutableList", dup.contains("records: ImmutableList<DuplicateHandledStore.Entry>"))
        assertTrue("已处理记录弹窗 byKey 要用 ImmutableMap", dup.contains("byKey: ImmutableMap<String, ImageFile>"))
    }

    @Test
    fun `gallery entry takes immutable collections`() {
        // r808：图库主页入口 7 个集合参数 —— 它一重组就牵动整页图集/瓦片。
        val v = source("com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
        assertTrue("appAlbums 要用 ImmutableList", v.contains("appAlbums: ImmutableList<Album>?"))
        assertTrue("allImages 要用 ImmutableList", v.contains("allImages: ImmutableList<ImageFile>"))
        assertTrue("selectedIds 要用 ImmutableSet", v.contains("selectedIds: ImmutableSet<String>"))
        assertTrue("otherAlbums 默认值要 persistentListOf()", v.contains("otherAlbums: ImmutableList<Album> = persistentListOf()"))
        assertTrue("nasRows 要用 ImmutableList?", v.contains("nasRows: ImmutableList<com.liangqing.photos.deck.NasGalleryRow>? = null"))

        val grid = source("com/tabula/v3/ui/screens/DeckGalleryGrid.kt")
        assertTrue("调用点要 remember 后转换（别每帧复制）",
            grid.contains("remember(displayAlbums) { displayAlbums.toImmutableList() }"))
    }

    @Test
    fun `cleanup scope page takes immutable collections`() {
        // r809：清理范围页勾选/切范围会整页重组；图集级数量小，调用点直接转即可。
        val page = source("com/tabula/v3/ui/components/AlbumCleanupScopePage.kt")
        assertTrue("albums 要用 ImmutableList", page.contains("albums: ImmutableList<Album>"))
        assertTrue("albumCleanupInfos 要用 ImmutableList", page.contains("albumCleanupInfos: ImmutableList<AlbumCleanupInfo>"))
        assertTrue("selectedAlbumIds 要用 ImmutableSet", page.contains("selectedAlbumIds: ImmutableSet<String>"))
        assertTrue("allImages 默认值要 persistentListOf()", page.contains("allImages: ImmutableList<ImageFile> = persistentListOf()"))
        assertTrue("selectedNasKinds 默认值要 persistentSetOf()", page.contains("selectedNasKinds: ImmutableSet<com.liangqing.photos.deck.DeckListKind> = persistentSetOf()"))

        val deck = deckSource()
        assertTrue("整库级列表必须 remember 后转（DeckScreen 每张牌都重组）",
            deck.contains("remember(p.allImagesForCleanup) { p.allImagesForCleanup.toImmutableList() }"))
    }

    @Test
    fun `month drilldown takes immutable collections`() {
        // r810：三级下钻每点一次月/日都会重组整棵日历。
        val picker = source("com/tabula/v3/ui/components/MonthDrilldownPicker.kt")
        assertTrue("images 要用 ImmutableList", picker.contains("images: ImmutableList<ImageFile>"))
        assertTrue("CalendarDayGrid.days 要用 ImmutableMap", picker.contains("days: ImmutableMap<Int, DayAgg>"))
        assertTrue("CalendarDayGrid.periods 要用 ImmutableList", picker.contains("periods: ImmutableList<TimePeriod>"))
    }

    @Test
    fun `album view takes immutable page level inputs`() {
        // r811：图集页每次刷新/切图集整页重组。
        val view = albumSource()
        assertTrue("albums 要用 ImmutableList", view.contains("albums: ImmutableList<Album>"))
        assertTrue("allImages 要用 ImmutableList", view.contains("allImages: ImmutableList<ImageFile>"))
        assertTrue("recycledKeys 默认值要 persistentSetOf()", view.contains("recycledKeys: ImmutableSet<String> = persistentSetOf()"))

        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue("albums 调用点要 remember 后转", main.contains("remember(shownAlbums) { shownAlbums.toImmutableList() }"))
        assertTrue("recycledKeys 在定义处一次转好", main.contains("RecycleVisibility.keysOf(deletedImages).toImmutableSet()"))
    }

    @Test
    fun `album content and top bar take immutable collections`() {
        // r812：图集内容页 + 顶栏（页内私有）。
        val view = albumSource()
        assertTrue("AlbumContentView.images 要用 ImmutableList", view.contains("images: ImmutableList<ImageFile>"))
        assertTrue("AlbumContentView.albums 默认值要 persistentListOf()", view.contains("albums: ImmutableList<Album> = persistentListOf()"))
        assertTrue("顶栏 selectedImageIds 要用 ImmutableSet", view.contains("selectedImageIds: ImmutableSet<String>"))
        assertTrue("顶栏 timelineMonths 要用 ImmutableList", view.contains("timelineMonths: ImmutableList<Int>"))
        assertTrue("顶栏 monthPlaceCache 要用 ImmutableMap", view.contains("monthPlaceCache: ImmutableMap<Int, String>"))
    }

    @Test
    fun `album picker dialog takes immutable collections`() {
        // r813：归类/移动弹窗的封面池是图集级。
        val view = albumSource()
        assertTrue("AlbumPickerDialog.albums 要用 ImmutableList", view.contains("albums: ImmutableList<Album>"))
        assertTrue("AlbumPickerDialog.allImages 要用 ImmutableList", view.contains("allImages: ImmutableList<ImageFile>"))
        val pages = source("com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue("封面池要 remember 后转", pages.contains("remember(albumCoverPool) { albumCoverPool.toImmutableList() }"))
    }

    @Test
    fun `tag management and filter dock take immutable collections`() {
        // r814：标签管理页拖动排序 + 收藏页筛选 Dock。
        val tag = source("com/tabula/v3/ui/screens/AlbumTagManagementScreen.kt")
        assertTrue("albums 要用 ImmutableList", tag.contains("albums: ImmutableList<Album>"))
        assertTrue("excludedAlbumIds 要用 ImmutableSet", tag.contains("excludedAlbumIds: ImmutableSet<String>"))
        assertTrue("本地顺序状态赋值处要转（否则与参数类型不匹配）", tag.contains("orderedAlbums = newList.toImmutableList()"))

        val col = source("com/liangqing/photos/ui/CollectionScreen.kt")
        assertTrue("yearsSource 要用 ImmutableList", col.contains("yearsSource: ImmutableList<CollectionEntry>"))
        assertTrue("groupingPeriods 要用 ImmutableList", col.contains("groupingPeriods: ImmutableList<com.tabula.v3.ui.screens.GalleryGrouping.Period>"))
    }

    @Test
    fun `collection screen entries take immutable list`() {
        // r815：清单条目可能上千；四个调用点都在既有 remember 块内转，不新增 remember。
        val col = source("com/liangqing/photos/ui/CollectionScreen.kt")
        assertTrue("entries 要用 ImmutableList", col.contains("entries: ImmutableList<CollectionEntry>"))
        val pages = source("com/liangqing/photos/ui/CollectionPages.kt")
        val converted = Regex("\\.toImmutableList\\(\\)").findAll(pages).count()
        assertTrue("三个清单页都要在 remember 块内转（实际 $converted 处）", converted >= 3)
        val q = source("com/liangqing/photos/ui/QuarantineScreen.kt")
        assertTrue("隔离区页也要转", q.contains(".toImmutableList()"))
    }

    @Test
    fun `deck entry takes immutable pools`() {
        // r817：牌堆入口三个图池 —— 每张牌翻动都会重组这一页，收益最大也最危险，改完要真机滑。
        val deck = deckSource()
        assertTrue("allImages 要用 ImmutableList", deck.contains("allImages: ImmutableList<ImageFile>"))
        assertTrue("allImagesForCleanup 要用 ImmutableList", deck.contains("allImagesForCleanup: ImmutableList<ImageFile> = allImages"))
        assertTrue("albumCleanupInfos 默认值要 persistentListOf()", deck.contains("albumCleanupInfos: ImmutableList<AlbumCleanupInfo> = persistentListOf()"))

        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue("visibleForSorting 在既有 remember 里转", main.contains("RecycleVisibility.hide(imagesForSorting, recycledKeys).toImmutableList()"))
        assertTrue("allImagesForCleanup 复用 mediaForAlbums", main.contains("allImagesForCleanup = mediaForAlbums"))
    }

    @Test
    fun `nas duplicate and other albums card take immutable collections`() {
        // r818：NAS 重复组卡片 + 图库「其他图集」卡。
        val dup = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
        assertTrue("members 要用 ImmutableList", dup.contains("members: ImmutableList<NasDuplicatePolicy.Entry>"))
        assertTrue("dimensions 要用 ImmutableMap", dup.contains("dimensions: ImmutableMap<String, Pair<Int, Int>>"))
        assertTrue("keptPaths 要用 ImmutableSet", dup.contains("keptPaths: ImmutableSet<String>"))
        assertTrue("整库尺寸表要 remember 后转", dup.contains("remember(vm.dupImageSizes) { vm.dupImageSizes.toImmutableMap() }"))

        val cat = source("com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
        assertTrue("coverUris 默认值要 persistentListOf()", cat.contains("coverUris: ImmutableList<android.net.Uri> = persistentListOf()"))
    }

    @Test
    fun `search and large files screens take immutable pools`() {
        // r819：三个页面级/内部件入口；调用点复用已有的 mediaForAlbums，零新增。
        assertTrue(
            "PhotoSearchScreen.images 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/PhotoSearchScreen.kt").contains("images: ImmutableList<ImageFile>")
        )
        assertTrue(
            "TopLargeFilesScreen.images 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/TopLargeFilesScreen.kt").contains("images: ImmutableList<ImageFile>")
        )
        assertTrue(
            "VisionSection.images 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/OcrIndexScreen.kt").contains("images: ImmutableList<ImageFile>")
        )
    }

    @Test
    fun `filter dock takes immutable sections`() {
        // r820：筛选面板/悬浮 Dock 两个入口 —— 父页每帧重组，条目本身只有几段。
        val dock = source("com/tabula/v3/ui/components/FilterDockSheet.kt")
        assertTrue("FilterSheetPanel.sections 要用 ImmutableList", dock.contains("sections: ImmutableList<FilterSectionSpec>"))
        val album = albumSource()
        assertTrue("dockSections 要在定义处转一次", album.contains("val dockSections = listOfNotNull("))
        assertTrue("dockSections 末尾要 toImmutableList", album.contains(").toImmutableList()"))
    }

    @Test
    fun `gallery grids take immutable maps`() {
        // r821：在源头把 imageMap 转成 ImmutableMap，两个宫格组件的入参跟着对齐。
        val v = source("com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
        assertTrue("imageMap 源头要转", v.contains("allImages.associateBy { it.id }.toImmutableMap()"))
        assertTrue("DraggableAlbumsGridInternal.imageMap 要用 ImmutableMap",
            v.contains("imageMap: ImmutableMap<Long, ImageFile>"))
        assertTrue("DraggableAlbumsGridInternal.albums 要用 ImmutableList",
            v.contains("private fun DraggableAlbumsGridInternal(") && v.contains("albums: ImmutableList<Album>"))
        // r935：本地顺序不再存整份 Album 副本，只存 id 顺序（内容永远取外部 albums）——
        // 但「局部顺序状态必须是不可变」这条不变，落点仍要转一次。
        assertTrue("本地顺序落点要转 ImmutableList", v.contains("ids.toImmutableList()"))
    }

    @Test
    fun `card stack takes immutable deck items`() {
        // r822：牌堆条目每张牌翻动都会重组；本机与 NAS 两条路都要传不可变。
        assertTrue(
            "SwipeableCardStack.items 要用 ImmutableList",
            source("com/tabula/v3/ui/components/CardStack.kt").contains("items: ImmutableList<DeckItem>")
        )
        assertTrue(
            "NasDeckScreen.items 要用 ImmutableList",
            source("com/liangqing/photos/ui/NasDeckScreen.kt").contains("items: ImmutableList<DeckItem>")
        )
        val deck = deckSource()
        assertTrue("本机牌堆在既有 remember 里转", deck.contains(".Local(it) }.toImmutableList()"))
        assertTrue("NAS 牌堆 remember 后转", deck.contains("remember(local.nasDeckItems) { local.nasDeckItems.toImmutableList() }"))
    }

    @Test
    fun `badges and duplicate list take immutable collections`() {
        // r823：MediaBadges.textBadges 本来就是 ImmutableList，两处 badges 只改签名。
        assertTrue(
            "ImageCard.badges 默认值要 persistentListOf()",
            source("com/tabula/v3/ui/components/ImageCard.kt").contains("badges: ImmutableList<String> = persistentListOf()")
        )
        assertTrue(
            "RecycleBinItem.badges 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/RecycleBinScreen.kt").contains("badges: ImmutableList<String>,")
        )
        assertTrue(
            "DuplicateListScreen.images 要用 ImmutableList",
            source("com/tabula/v3/ui/screens/DuplicateListScreen.kt").contains("images: ImmutableList<ImageFile>")
        )
    }

    @Test
    fun `call sites convert instead of threading the type upward`() {
        // 关键手法：调用点转换，**不要**把 ImageCard/RecycleBin 的参数一起改成 ImmutableList ——
        // 那会把改动扩散到它们的全部调用方（十几个宫格）。这里钉住调用点确实做了转换。
        val imageCard = source("com/tabula/v3/ui/components/ImageCard.kt")
        assertTrue("ImageCard 调 MediaBadgeRow 时要转换", imageCard.contains("badges.toImmutableList()"))

        val recycle = source("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
        assertTrue("回收站调 MediaBadgeRow 时要转换", recycle.contains("badges.toImmutableList()"))

        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue("OtherAlbumsScreen 的 albums 要在调用点转换",
            main.contains("otherAlbumsForNavigation.toImmutableList()"))
        assertTrue("mediaForAlbums 要 remember 后转一次（别每帧复制）",
            main.contains("remember(visibleImages) { visibleImages.toImmutableList() }"))
    }

    /**
     * r799：图集新建/编辑弹层的重名列表。
     *
     * 这条同时钉两件事：①签名吃 ImmutableList（否则每次重组 `albums.map{}` 都是新 List，
     * 弹层白重组）；②`remember(albums)` 在调用点转换（弹层内不要自己 map）。
     */
    @Test
    fun `album edit dialog takes immutable names`() {
        val dialogs = source("com/tabula/v3/ui/components/AlbumDialogs.kt")
        assertTrue("AlbumEditDialog.existingAlbumNames 要用 ImmutableList",
            dialogs.contains("existingAlbumNames: ImmutableList<String>"))
        assertTrue("重名判定要跟着 existingAlbumNames 重算（原来只认 name，弹层开着改名会留旧快照）",
            dialogs.contains("remember(name, existingAlbumNames)"))

        val albumView = albumSource()
        assertTrue("AlbumView 编辑弹层的名字列表要 remember(albums) 后转换",
            albumView.contains("remember(albums) { albums.map { it.name }.toImmutableList() }"))

        val deckGallery = source("com/tabula/v3/ui/screens/DeckGalleryGrid.kt")
        assertTrue("DeckGalleryGrid 新建弹层同上",
            deckGallery.contains("remember(albums) { albums.map { it.name }.toImmutableList() }"))

        // DeckScreen 那处本轮只做类型转换（设备锁屏，本文件改动必须装机实测才能补 remember）。
        val deck = deckSource()
        assertTrue("DeckScreen 这处至少要转成 ImmutableList，别退回裸 List",
            deck.contains("p.albumArgs.albums.map { it.name }.toImmutableList()"))
    }
}
