package com.tabula.v3.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r965：把新增的四个圆角档位钉死在测试里。
 *
 * 和 [LqColorTokenTest] 一个道理：这些值被页面拿来当「角色」用（徽标、图标底、预览小卡、分组卡），
 * 手滑改动会同时改动好几个页面，而且只有翻遍全 App 才发现。改这里就必须同时改测试，
 * 等于强制过一遍「你是故意的吗」。
 *
 * 兼容门面 [LqRadius] 的四个 getter 也一并钉住 —— 页面用的是它，若转发写错档位，
 * 单测里的 spec 值再对也没用。
 */
class LqShapeTokenTest {

    @Test
    fun `徽标圆角是 6dp`() {
        assertEquals(6.dp, LqShapes().badge)
        assertEquals(6.dp, LqRadius.Badge)
    }

    @Test
    fun `卡片内小块圆角是 8dp`() {
        assertEquals(8.dp, LqShapes().inset)
        assertEquals(8.dp, LqRadius.Inset)
    }

    @Test
    fun `预览小卡圆角是 16dp`() {
        assertEquals(16.dp, LqShapes().frame)
        assertEquals(16.dp, LqRadius.Frame)
    }

    @Test
    fun `设置分组卡圆角是 20dp`() {
        assertEquals(20.dp, LqShapes().group)
        assertEquals(20.dp, LqRadius.Group)
    }
}
