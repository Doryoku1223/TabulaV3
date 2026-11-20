package com.liangqing.photos.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r671 源码守卫：四清单 + 隔离区共用外壳的「详情」入口从说明行行尾挪到顶栏
 * （搜索图标左边），样式统一走共享 `InfoDetailTrigger`。
 */
class CollectionTopBarDetailTest {

    private fun page(): String {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")
        return File(root, "com/liangqing/photos/ui/CollectionScreen.kt").readText()
    }

    @Test
    fun `detail entry is an icon-only button left of search`() {
        val src = page()
        assertTrue(
            "r671：顶栏用 ⓘ 图标作为详情入口（与搜索同 Rounded 风格、22dp）",
            src.contains("Icons.Rounded.Info,") && src.contains("modifier = Modifier.size(22.dp)")
        )
        assertFalse(
            "r671（用户）：这几页不要「详情 / 收起详情」文字",
            src.contains("\"ⓘ 详情\"") || src.contains("\"ⓘ 收起详情\"")
        )
        val triggerAt = src.indexOf("Icons.Rounded.Info,")
        val searchAt = src.indexOf("Icons.Rounded.Search,")
        assertTrue(
            "r671：详情图标必须在搜索图标之前（搜索图标左边）",
            triggerAt in 1 until searchAt
        )
        assertTrue(
            "r671：说明行为空时不给入口",
            src.contains("detailAvailable = subtitle.isNotBlank()")
        )
    }

    @Test
    fun `old inline detail link is gone and state is hoisted`() {
        val src = page()
        assertFalse(
            "r671：说明行行尾的「详情 ▾ / 收起 ▴」必须删除（入口已进顶栏）",
            src.contains("\"详情 ▾\"") || src.contains("\"收起 ▴\"")
        )
        assertTrue(
            "r671：展开态必须提升到页面级记住（跨重组/旋转不丢）",
            src.contains("var headerExpanded by androidx.compose.runtime.saveable.rememberSaveable")
        )
        assertTrue(
            "r671：说明区只负责按 expanded 渲染，不再自己持状态",
            src.contains("private fun CollapsibleCollectionHeader(") &&
                src.contains("expanded: Boolean = false")
        )
        assertTrue(
            "r672（用户）：收起态整块说明连一行预览都不许留，全部收起来",
            src.contains("if (expanded) {\n        Row(") ||
                src.contains("if (expanded) {")
        )
        assertFalse(
            "r672：收起态不得再渲染单行截断预览",
            src.contains("maxLines = 1,\n                    overflow = TextOverflow.Ellipsis,\n                    modifier = Modifier.fillMaxWidth()")
        )
    }
}
