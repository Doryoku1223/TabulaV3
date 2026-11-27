package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮「零决策修复」护栏：浏览页排序要跟视图三态一起记忆（r506 漏了第四键），
 * 从未读写的 sortOrder 死设置不许复活；无障碍占位串与按钮角色不许回退。
 */
class BrowseStateMemoryTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun collection() = source("com/liangqing/photos/ui/CollectionScreen.kt")
    private fun prefs() = source("com/tabula/v3/data/preferences/AppPreferences.kt")
    private fun albums() = source("com/tabula/v3/ui/components/CategorizedAlbumsView.kt")
    private fun browser() = source("com/liangqing/photos/ui/MediaBrowser.kt")

    /** 资源目录（`src/main/res`）下的文件：与 [sourceRoot] 同源定位（java 目录的兄弟目录）。 */
    private fun resource(path: String): String {
        val f = File(sourceRoot().parentFile, "res/$path")
        assertTrue("找不到资源文件 $path", f.isFile)
        return f.readText()
    }

    /** 某个字面量在源码里出现的次数（整体字面量匹配，不受正则元字符影响）。 */
    private fun countOf(src: String, literal: String): Int =
        Regex(Regex.escape(literal)).findAll(src).count()

    /**
     * 从锚点切到**下一个空行**（取这一小段属性/函数体）。
     * 找不到锚点直接红 —— 反过来就是 `substringAfter` 的静默退化（见 SourceAnchorSanityTest）。
     */
    private fun blockAfter(src: String, anchor: String): String {
        val start = src.indexOf(anchor)
        assertTrue(
            "找不到锚点 '$anchor'（改名/搬走了？护栏要跟着改，别让它悄悄失效）",
            start >= 0
        )
        val rest = src.substring(start)
        val end = rest.indexOf("\n\n")
        return if (end < 0) rest.take(800) else rest.substring(0, end)
    }

    @Test
    fun `sort is remembered with the other three view states`() {
        val c = collection()
        assertTrue("进页要读上次排序",
            c.contains("CollectionSort.entries.firstOrNull { it.name == browsePrefs.browseSort }"))
        // r610：四态收进 CollectionLocalState 后写作 local.xxx；两种写法都认，判据不变。
        assertTrue("写回的 LaunchedEffect 键必须含 sort",
            c.contains("LaunchedEffect(mode, columns, groupPeriod, sort)") ||
                c.contains("LaunchedEffect(local.mode, local.columns, local.groupPeriod, local.sort)"))
        assertTrue("写回时要落 browseSort",
            c.contains("browsePrefs.browseSort = sort.name") ||
                c.contains("browsePrefs.browseSort = local.sort.name"))
        // r610：四个状态必须真的落在容器里，不能只改文本。
        val state = source("com/liangqing/photos/ui/CollectionLocalState.kt")
        listOf("mode", "columns", "groupPeriod", "sort").forEach { name ->
            assertTrue("CollectionLocalState 必须真的记住 $name",
                state.contains("var $name by "))
        }
    }

    @Test
    fun `dead sortOrder preference stays removed`() {
        val p = prefs()
        // task: guardrail3
        // 不变量：KEY_BROWSE_SORT 必须"声明 1 + 读 1 + 写 1"，且读写都走常量。
        // r506 的病根是这键**根本不存在**（只记了三态）；旧判据只问"字符串出现过"，
        // 拦不住另两种复发形态：①只声明不读不写；②别处写死 "browse_sort" 绕过常量。
        assertEquals(
            "KEY_BROWSE_SORT 应恰好 3 处（1 声明 + 1 读 + 1 写），实际 ${countOf(p, "KEY_BROWSE_SORT")} 处",
            3,
            countOf(p, "KEY_BROWSE_SORT")
        )
        assertEquals(
            "键常量只许声明一次（companion 里 = \"browse_sort\"）",
            1,
            countOf(p, "private const val KEY_BROWSE_SORT = \"browse_sort\"")
        )
        assertEquals(
            "browseSort 的 getter 必须用常量读",
            1,
            countOf(p, "getString(KEY_BROWSE_SORT,")
        )
        assertEquals(
            "browseSort 的 setter 必须用常量写",
            1,
            countOf(p, "putString(KEY_BROWSE_SORT,")
        )
        assertEquals(
            "字面量 \"browse_sort\" 只许出现在常量声明里 —— 别处写死就等于绕过同一个键",
            1,
            countOf(p, "\"browse_sort\"")
        )
        // 读与写必须在**同一个属性块**里：只接一半（读没接上 / 写没接上）就是 r506 的半个 bug。
        val block = blockAfter(p, "var browseSort: String")
        assertTrue("browseSort 属性块必须在同一处读", block.contains("getString(KEY_BROWSE_SORT"))
        assertTrue("browseSort 属性块必须在同一处写", block.contains("putString(KEY_BROWSE_SORT"))
        assertFalse("死设置 sortOrder 不许复活（LocalImageRepository.SortOrder 仍归仓库查询用）",
            p.contains("var sortOrder:"))
        assertFalse("死枚举 SortOrderValue 不许复活", p.contains("SortOrderValue"))
    }

    @Test
    fun `accessibility placeholders stay fixed`() {
        val a = albums()
        assertFalse("勾选图标不许再是问号占位", a.contains("contentDescription = \"?????\""))
        // task: i18n-albums-view —— 文案已迁进资源池，锚点从 Kotlin 字面量下沉到
        // 资源键 + values/strings_albums_view.xml 的**值**：语义不变，仍是
        // "勾选图标的无障碍说明还是「已选中」"。
        assertTrue(
            "勾选图标要说「已选中」（走资源键）",
            a.contains("contentDescription = stringResource(R.string.albums_view_selected)")
        )
        assertTrue(
            "资源值仍须是「已选中」",
            resource("values/strings_albums_view.xml")
                .contains("name=\"albums_view_selected\">已选中<")
        )
        val b = browser()
        assertTrue("视图切换按钮要声明 Role.Button", b.contains("role = Role.Button"))
    }
}
