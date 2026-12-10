package com.tabula.v3.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liangqing.photos.deck.DeckListKind
import com.liangqing.photos.deck.NasGalleryRow
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
/**
 * r587 护栏：图库页只许有一套栅格 —— 12dp 边距 / 8dp 列距 / 12dp 圆角。
 *
 * r586 报障「收藏瓦片孤零零占一行」，像素实测发现它不只是孤行：手机图集走
 * DraggableAlbumsGridInternal（12dp/8dp/weight），收藏与 NAS 四格走 GalleryTiles
 * （16dp/12dp/coverSize），左缘差 3.81dp、封面宽差 6.86dp、圆角差 4dp。
 * 用户拍板：收藏并入手机图集网格末尾，NAS 段同步统一到 12/8/圆角12。
 *
 * 几何断言真渲染量 bounds（Robolectric NATIVE），不靠源码猜；源码断言只钉
 * 「双分支都改 / 独立 item 已删 / 序号不再 +1 / 拖拽落点数学不变」这四件渲染量不到的事。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h2000dp-xxhdpi")
class GalleryGridUnifiedTest {

    @get:Rule
    val compose = createComposeRule()

    private fun render(albumCount: Int, withNas: Boolean) {
        val albums = (0 until albumCount).map {
            Album(id = "a$it", name = "alb$it", imageCount = it + 1, order = it)
        }
        compose.setContent {
            MaterialTheme {
                CategorizedAlbumsView(
                    appAlbums = albums.toImmutableList(),
                    systemBuckets = null,
                    allImages = persistentListOf(),
                    onAppAlbumClick = {},
                    onSystemBucketClick = {},
                    favoritesAlbum = Album(id = "fav", name = "收藏", imageCount = 0),
                    favoritesCover = null,
                    onReorderAlbums = {},
                    isSelectionMode = false,
                    selectedIds = persistentSetOf(),
                    onSelectionChange = {},
                    onEnterSelectionMode = {},
                    textColor = Color(0xFF1C1C1E),
                    secondaryTextColor = Color(0xFF6B7280),
                    isDarkTheme = false,
                    onCreateAlbumClick = {},
                    hideHeaders = true,
                    phoneSectionTitle = "手机图集",
                    disableImageLoading = true,
                    topPadding = 0.dp,
                    nasRows = if (withNas) persistentListOf(
                        NasGalleryRow(DeckListKind.NAS_ONLY, 5),
                        NasGalleryRow(DeckListKind.PHONE_ONLY, 3)
                    ) else null
                )
            }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
    }

    private fun bounds(text: String) =
        compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    /**
     * task: i18n-albums-view —— NAS 段头文案已迁进资源池，源码里不再有中文字面量。
     * 本测试的 `@Config` 没有 locale 限定（Robolectric 默认 en）⇒ 直接写 `"NAS 清单"`
     * 会找不到节点。这里按**同一个资源键**取当前 locale 下的值，判据仍是
     * "NAS 段头左缘对齐图集瓦片左缘"，与语言无关。
     */
    private fun str(id: Int): String =
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    @Test
    fun `favorites sits in the last grid row beside the last album`() {
        render(albumCount = 9, withNas = false)
        val last = bounds("alb8")
        val fav = bounds("收藏")
        assertTrue(
            "收藏必须与最后一个图集同一行（顶边对齐），不再单独占一行：last.top=${last.top} fav.top=${fav.top}",
            kotlin.math.abs(fav.top - last.top) <= 1f
        )
        assertTrue("收藏应在最后一个图集右侧", fav.left > last.left)
    }

    @Test
    fun `favorites cover width and column match the album grid`() {
        render(albumCount = 9, withNas = false)
        val col2 = bounds("alb0")   // 新建卡占第 1 格 ⇒ alb0 在第 2 列
        val fav = bounds("收藏")    // 9 图集 + 新建 + 收藏 ⇒ 收藏落末行第 2 列
        assertTrue(
            "收藏左缘必须等于图集第 2 列左缘（同套 12dp/8dp 栅格）：col2.left=${col2.left} fav.left=${fav.left}",
            kotlin.math.abs(fav.left - col2.left) <= 1f
        )
        assertTrue(
            "收藏封面宽必须等于图集瓦片宽：col2.width=${col2.width} fav.width=${fav.width}",
            kotlin.math.abs(fav.width - col2.width) <= 1f
        )
    }

    @Test
    fun `nas tiles align with the album grid left edge and width`() {
        render(albumCount = 9, withNas = true)
        val col1 = bounds("alb8")
        val nas = bounds(str(com.tabula.v3.R.string.deck_kind_nas_only))
        assertTrue(
            "NAS 瓦片左缘必须等于图集第 1 列左缘：col1.left=${col1.left} nas.left=${nas.left}",
            kotlin.math.abs(nas.left - col1.left) <= 1f
        )
        assertTrue(
            "NAS 瓦片宽必须等于图集瓦片宽：col1.width=${col1.width} nas.width=${nas.width}",
            kotlin.math.abs(nas.width - col1.width) <= 1f
        )
    }

    @Test
    fun `nas section header aligns with the album grid left edge`() {
        render(albumCount = 9, withNas = true)
        val col1 = bounds("alb8")
        val header = bounds(str(R.string.albums_view_nas_section_title))
        assertTrue(
            "NAS 段头左缘必须与图集瓦片左缘同一条线：col1.left=${col1.left} header.left=${header.left}",
            kotlin.math.abs(header.left - col1.left) <= 1f
        )
    }

    @Test
    fun `phone section header aligns with the album grid left edge`() {
        render(albumCount = 9, withNas = true)
        val col1 = bounds("alb8")
        val header = bounds("手机图集")
        assertTrue(
            "手机图集段头左缘必须与 NAS 段头、图集瓦片同一条线（全页 12dp）：col1.left=${col1.left} header.left=${header.left}",
            kotlin.math.abs(header.left - col1.left) <= 1f
        )
    }

    @Test
    fun `gallery tiles spacing is the grid spacing`() {
        assertEquals("GalleryTiles.spacing 必须与手机图集列距同为 8dp", 8.dp, GalleryTiles.spacing)
    }

    private fun source(): String {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录")
        val f = File(root, "com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
        assertTrue("找不到 CategorizedAlbumsView.kt", f.isFile)
        return f.readText()
    }

    @Test
    fun `both grid branches render the favorites cell and the lone item is gone`() {
        val s = source()
        assertTrue(
            "收藏不许再单独占一个 LazyColumn item（r586 孤行根因）",
            !s.contains("item(key = \"favorites_card\")")
        )
        // 主函数 + Draggable + Simple 三处签名都要带收藏参数：r586 就是只改了一个分支才翻车
        assertTrue(
            "Draggable 与 Simple 双分支都必须接收 favoritesAlbum（前 500ms 走 Simple）",
            s.split("favoritesAlbum: Album?").size - 1 >= 3
        )
    }

    @Test
    fun `nas header index no longer counts a separate favorites item`() {
        val s = source()
        assertTrue(
            "收藏并入网格后不再单独占 item，nasHeaderIndex 不许再 +1",
            !s.contains("if (favoritesAlbum != null) index += 1")
        )
    }

    @Test
    fun `drag target math still excludes the favorites cell`() {
        val s = source()
        assertTrue(
            "放置目标上限必须仍按 orderedAlbums 算 —— 收藏格永远不是落点",
            s.contains("val maxGridIndex = orderedAlbums.lastIndex.coerceAtLeast(0) + gridOffset")
        )
        assertTrue(
            "行数上限 likewise 不含收藏",
            s.contains("val totalGridItems = orderedAlbums.size + gridOffset")
        )
    }

    @Test
    fun `nas tile corner radius matches the grid card`() {
        val s = source()
        val body = s.substringAfter("internal fun NasGalleryTile(")
            .substringBefore("Spacer(modifier = Modifier.height(8.dp))")
        // r953：页面里的 12dp 换成同值的语义档 LqRadius.Tile（值相同、零观感）。
        // 断言钉「同一档」而不是「那个字面量」，否则每次 token 化都要改测试。
        assertTrue(
            "NAS 瓦片圆角必须与图集卡同为 12dp（LqRadius.Tile）",
            body.contains("RoundedCornerShape(12.dp)") || body.contains("RoundedCornerShape(LqRadius.Tile)")
        )
        assertTrue("NAS 瓦片不许再留 16dp 圆角", !body.contains("RoundedCornerShape(16.dp)"))
    }
}