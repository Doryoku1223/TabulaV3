package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r782（用户报障「备用机屏幕小，界面打挤，尤其牌堆顶部」）。
 *
 * 现场：S10e 逻辑宽约 411dp，顶栏是「日期 + 4 枚 44dp 图标」的 SpaceBetween 布局 ——
 * 图标本身就占 `44×4 + 8×3 = 200dp`，加上 20dp 左边距，日期只剩 ~190dp 且**没有 weight、
 * 没有单行省略**（只有图集清理那一支在 r711 补过），于是日期顶到图标上。360dp 的机器直接挤爆。
 */
class DeckTopBarCompactTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun read(vararg candidates: String): String {
        val f = candidates.map { File(sourceRoot(), it) }.firstOrNull { it.isFile }
            ?: throw AssertionError("找不到源文件 ${candidates.joinToString()}")
        return f.readText()
    }

    @Test
    fun `deck top bar has a compact branch for narrow screens`() {
        val bar = read("com/tabula/v3/ui/components/TopBar.kt")
        assertTrue("断点要收敛到全 App 唯一来源", bar.contains("LqResponsive.isCompact()"))
        assertTrue("图标尺寸要走令牌", bar.contains("val actionSize = LqResponsive.actionSize()"))
        assertTrue("图标间距要走令牌", bar.contains("val actionGap = LqResponsive.actionGap()"))
        // 四枚图标（图集/重复/回收站/设置）都必须传 size，少一个就还是 44dp。
        val passed = Regex("size = actionSize").findAll(bar).count()
        assertTrue("四个 ActionIconButton 都要传 size=actionSize，实际 $passed 处", passed >= 4)
    }

    @Test
    fun `left side of the top bar can never squeeze the icon group out`() {
        val bar = read("com/tabula/v3/ui/components/TopBar.kt")
        // 索引与日期两支都要：占剩余宽度 + 单行 + 省略号。
        assertTrue("索引分支要有 weight", bar.contains("text = if (totalCount <= 0) \"--\" else \"\${currentIndex + 1}/\$totalCount\""))
        assertTrue("日期分支要降一级字号", bar.contains("if (compactTopBar) LqFont.Headline else LqFont.Display"))
        assertTrue("索引分支也要降一级字号", bar.contains("if (compactTopBar) LqFont.Display else LqFont.Hero"))
        val weights = Regex("\\.weight\\(1f\\)").findAll(bar).count()
        assertTrue("清理模式 + 索引 + 日期三支都要 weight(1f)，实际 $weights 处", weights >= 3)
        val ellipsis = Regex("overflow = androidx\\.compose\\.ui\\.text\\.style\\.TextOverflow\\.Ellipsis").findAll(bar).count()
        assertTrue("索引与日期两支都要省略号，实际 $ellipsis 处", ellipsis >= 2)
    }

    @Test
    fun `shared icon button keeps 44dp for every other caller`() {
        val bar = read("com/tabula/v3/ui/components/TopBar.kt")
        assertTrue(
            "ActionIconButton 的默认尺寸必须是 44dp（图库顶栏等既有调用点不受影响）",
            bar.contains("size: androidx.compose.ui.unit.Dp = 44.dp")
        )
        assertTrue("三处绘制分支都要用参数尺寸，不许再写死 44", !bar.contains(".size(44.dp)"))
    }

    /**
     * r782：手机侧读数的三条出口要一直有日志 —— 「NAS 独有 28455 项 · 已熔断」那次排查里，
     * 正是靠这一行才证实「不是读不到、是匹配率熔断」（rows=11 / inScope=11 / unreadable=0）。
     */
    @Test
    fun `phone snapshot keeps its three-exit diagnostic log`() {
        val coordinator = read("com/liangqing/photos/app/SyncCoordinator.kt")
        assertTrue("要有 LqPhone 诊断日志", coordinator.contains("\"LqPhone\""))
        assertTrue("要打 rowsRead", coordinator.contains("rows=\${phoneSnapshot.rowsRead}"))
        assertTrue("要打 inScope", coordinator.contains("inScopeEntries=\${phoneSnapshot.totalEntries}"))
        assertTrue("要打 unreadable", coordinator.contains("unreadable=\${phoneSnapshot.unreadableRows.size}"))
    }
}
