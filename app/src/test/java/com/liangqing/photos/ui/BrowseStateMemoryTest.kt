package com.liangqing.photos.ui

import java.io.File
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
        assertTrue("browseSort 键要在 companion 里声明", p.contains("KEY_BROWSE_SORT"))
        assertTrue("browseSort 属性要存在", p.contains("var browseSort: String"))
        assertFalse("死设置 sortOrder 不许复活（LocalImageRepository.SortOrder 仍归仓库查询用）",
            p.contains("var sortOrder:"))
        assertFalse("死枚举 SortOrderValue 不许复活", p.contains("SortOrderValue"))
    }

    @Test
    fun `accessibility placeholders stay fixed`() {
        val a = albums()
        assertFalse("勾选图标不许再是问号占位", a.contains("contentDescription = \"?????\""))
        assertTrue("勾选图标要说「已选中」", a.contains("contentDescription = \"已选中\""))
        val b = browser()
        assertTrue("视图切换按钮要声明 Role.Button", b.contains("role = Role.Button"))
    }
}
