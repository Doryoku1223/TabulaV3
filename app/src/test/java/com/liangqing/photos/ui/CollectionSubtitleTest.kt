package com.liangqing.photos.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 清单行副标题拼装（task: P1-4 副标题优先级）。
 *
 * 回归钉：旧写法 `a + " · " + b + if (多路径) " · N 处" else "" + " · " + 时间`
 * 会把 `"" + " · " + 时间` 整串卷进 else 分支 —— 多路径时时间戳消失（同屏 3 段/4 段混杂），
 * 单路径时多出一段空段。所以下面每种输入都**显式检查没有连续分隔符**。
 */
class CollectionSubtitleTest {

    // 真机同屏看到的两种（应得的样子）
    @Test fun `单路径为 目录 大小 时间 三段`() {
        val out = collectionSubtitle(
            folder = "DCIM/Camera",
            sizeText = "2.4 MB",
            pathCountText = null,
            stampText = "2026-11-26"
        )
        assertEquals("DCIM/Camera · 2.4 MB · 2026-11-26", out)
        assertEquals(3, out.split(" · ").size)
        assertTrue("时间戳必须在末尾", out.endsWith(" · 2026-11-26"))
        assertFalse(out.contains(" ·  · "))
    }

    @Test fun `多路径处数在大小之后且时间戳仍在`() {
        val out = collectionSubtitle(
            folder = "DCIM/Camera",
            sizeText = "2.4 MB",
            pathCountText = "NAS 3 处",
            stampText = "2026-11-26"
        )
        assertEquals("DCIM/Camera · 2.4 MB · NAS 3 处 · 2026-11-26", out)
        assertEquals(4, out.split(" · ").size)
        assertTrue("N 处 段要在", out.contains("NAS 3 处"))
        assertTrue("回归钉：多路径时时间戳不能丢", out.endsWith("2026-11-26"))
        assertFalse(out.contains(" ·  · "))
    }

    // ---- 边界 ----

    @Test fun `目录尾为空时不留前导分隔符`() {
        val out = collectionSubtitle(
            folder = "",
            sizeText = "0 B",
            pathCountText = null,
            stampText = "未知日期"
        )
        assertEquals("0 B · 未知日期", out)
        assertFalse("不能以分隔符开头", out.startsWith(" ·"))
        assertFalse(out.contains(" ·  · "))
    }

    @Test fun `大小为零仍占一段`() {
        val out = collectionSubtitle(
            folder = "DCIM",
            sizeText = "0 B",
            pathCountText = null,
            stampText = "2026-11-26"
        )
        assertEquals("DCIM · 0 B · 2026-11-26", out)
        assertTrue(out.contains("0 B"))
    }

    @Test fun `处数只有一处时不出现处数段`() {
        // 调用方用 `paths.size > 1` 决定传不传（恰好 1 处传 null），这里钉住 null 的效果
        val out = collectionSubtitle(
            folder = "DCIM/Camera",
            sizeText = "1 MB",
            pathCountText = null,
            stampText = "2026-11-26"
        )
        assertFalse("恰好 1 处不该出现处数段", out.contains("处"))
        assertEquals(3, out.split(" · ").size)
        assertFalse(out.contains(" ·  · "))
    }

    @Test fun `处数传空串也不留空段`() {
        val out = collectionSubtitle(
            folder = "DCIM/Camera",
            sizeText = "1 MB",
            pathCountText = "",
            stampText = "2026-11-26"
        )
        assertEquals("DCIM/Camera · 1 MB · 2026-11-26", out)
        assertEquals(3, out.split(" · ").size)
        assertFalse(out.contains(" ·  · "))
    }

    @Test fun `时间戳缺失时不留尾随分隔符`() {
        val out = collectionSubtitle(
            folder = "DCIM/Camera",
            sizeText = "1 MB",
            stampText = null
        )
        assertEquals("DCIM/Camera · 1 MB", out)
        assertFalse("不能以分隔符结尾", out.endsWith(" ·"))
        assertFalse(out.contains(" ·  · "))
    }

    @Test fun `手机侧多目录拼接仍按 目录 大小 时间 排列`() {
        // 手机独有页把多条 relativePaths 用 " · " 拼成一个目录段后再传进来
        val out = collectionSubtitle(
            folder = "DCIM/Camera · Pictures/Screenshots",
            sizeText = "1 MB",
            stampText = "2026-11-26"
        )
        assertEquals("DCIM/Camera · Pictures/Screenshots · 1 MB · 2026-11-26", out)
        assertFalse(out.contains(" ·  · "))
    }
}
