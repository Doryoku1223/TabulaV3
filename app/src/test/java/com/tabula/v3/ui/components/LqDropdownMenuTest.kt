package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r759（用户报障）：
 * 1. 「图库-手机图集 浏览器，顶部右上角三个点的图标打开，卡片是切了圆角的，但是底下还有一层
 *    没有切圆角」—— 圆角写在 `modifier.background(shape)` 上，M3 `DropdownMenu` 内部那层
 *    `Surface`（默认 4dp 圆角 + 自己的容器色）盖在前面，四角就露出直角那一层。
 * 2. 「回收站右上角三个点弹出的卡片 样式没有和手机图集里面的统一」—— 一处自制、一处裸组件。
 *
 * 现在只有一个实现：`components/LqDropdownMenu.kt`，圆角与底色走 M3 的 `shape`/`containerColor`。
 */
class LqDropdownMenuTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }


    /** r903：拆分后代码分散在这 4 个文件，锚点跟着代码走。 */
    private fun albumSource(): String = listOf(
        source("com/tabula/v3/ui/screens/AlbumViewScreen.kt"),
        source("com/tabula/v3/ui/screens/PhotoGridItem.kt"),
        source("com/tabula/v3/ui/screens/AlbumTopBarArea.kt"),
        source("com/tabula/v3/ui/screens/AlbumPickerDialog.kt"),
    ).joinToString("\n")

    private fun countOf(s: String, needle: String): Int {
        var i = 0
        var n = 0
        while (true) {
            val k = s.indexOf(needle, i)
            if (k < 0) return n
            n++
            i = k + needle.length
        }
    }

    @Test
    fun `shared menu gives the shape to material instead of a background layer`() {
        val comp = source("com/tabula/v3/ui/components/LqDropdownMenu.kt")
        assertTrue("组件本体必须在", comp.contains("fun LqDropdownMenu("))
        assertTrue(
            "圆角必须交给 M3 的 shape 参数（写 modifier.background 就会多出一层没切圆角的底）",
            comp.contains("shape = RoundedCornerShape(cornerRadius)")
        )
        assertTrue(
            "底色必须交给 M3 的 containerColor",
            comp.contains("containerColor = containerColor ?: LqColor.cardElevated(isDark)")
        )
    }

    @Test
    fun `album page menus both use the shared component`() {
        val album = albumSource()
        assertEquals(
            "相册页两枚菜单（顶栏「⋮」+ 照片长按「设为相册封面」）都要走 LqDropdownMenu",
            2,
            countOf(album, "LqDropdownMenu(")
        )
        assertFalse(
            "不许再出现「modifier.background + width」那套叠层写法",
            album.contains(".background(\n                color = LqColor.cardElevated")
        )
    }

    @Test
    fun `recycle bin menu matches the album page`() {
        val recycle = source("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
        assertEquals(
            "回收站顶栏「⋮」必须走同一个 LqDropdownMenu（与手机图集同观感）",
            1,
            countOf(recycle, "LqDropdownMenu(")
        )
    }
}
