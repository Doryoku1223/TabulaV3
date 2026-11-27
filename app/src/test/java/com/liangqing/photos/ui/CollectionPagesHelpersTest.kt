package com.liangqing.photos.ui

import com.liangqing.photos.sync.BacklogBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 四清单页的纯展示函数（夜间主题 1，r131 补覆盖）。
 * folderTail 决定清单里每一行"来自哪个目录"的显示；mimeFromName 决定动图/RAW 能否
 * 被类型筛选匹配上 —— 推错一个后缀，用户的照片就"筛不出来"。
 */
class CollectionPagesHelpersTest {

    // ---- folderTail：取路径最后两段，null/空白返回空串 ----

    @Test fun `null路径返回空串`() {
        assertEquals("", folderTail(null))
    }

    @Test fun `空白路径返回空串`() {
        assertEquals("", folderTail(""))
        assertEquals("", folderTail("   "))
    }

    @Test fun `单段路径原样返回`() {
        assertEquals("Pictures", folderTail("Pictures/"))
        assertEquals("DCIM", folderTail("DCIM"))
    }

    @Test fun `两段路径全保留`() {
        assertEquals("DCIM/Camera", folderTail("DCIM/Camera/"))
    }

    @Test fun `深层路径只留最后两段`() {
        assertEquals("b/c", folderTail("a/b/c/"))
        assertEquals("2026-07/Camera", folderTail("备份/手机/2026-07/Camera/"))
    }

    // ---- r541：NAS 侧给的是**文件全路径**，必须先去掉文件名 ----

    @Test fun `文件路径按目录切不吃文件名`() {
        assertEquals("DCIM/Camera", folderTail("/photos/DCIM/Camera/IMG_0001.jpg", isFilePath = true))
        assertEquals("2026-07/Camera", folderTail("备份/手机/2026-07/Camera/IMG.jpg", isFilePath = true))
    }

    @Test fun `隔离区物理路径取原目录`() {
        assertEquals(
            "DCIM/Camera",
            folderTail("_liangqing_quarantine/2026-11/DCIM/Camera/IMG_0001.jpg", isFilePath = true)
        )
    }

    @Test fun `根目录里的文件不返回空串`() {
        assertEquals("根目录", folderTail("IMG_0001.jpg", isFilePath = true))
        assertEquals("根目录", folderTail("/IMG_0001.jpg", isFilePath = true))
    }

    @Test fun `手机侧目录路径不受isFilePath影响`() {
        assertEquals("DCIM/Camera", folderTail("DCIM/Camera/"))
        assertEquals("DCIM/Camera", folderTail("DCIM/Camera", isFilePath = false))
    }

    /**
     * r541 用户报障的回归钉：NAS 独有 / 隔离区「按文件夹」曾把**每个文件当成一个文件夹**
     * （分组键用了文件全路径）。同目录的多个文件必须并成一组。
     */
    @Test fun `按文件夹分组同目录多文件只出一组`() {
        fun entry(id: String, path: String) = CollectionEntry(
            id = id,
            title = "$id.jpg",
            subtitle = "",
            isVideo = false,
            sizeBytes = 1L,
            timeMillis = 0L,
            relativePath = path,
            folderLabel = folderTail(path, isFilePath = true)
        )
        val entries = listOf(
            entry("a", "/nas/DCIM/Camera/a.jpg"),
            entry("b", "/nas/DCIM/Camera/b.jpg"),
            entry("c", "/nas/DCIM/Screenshots/c.jpg")
        )
        val groups = com.tabula.v3.ui.screens.GalleryGrouping.groupByTime(
            entries.sortedBy { it.folderGroupLabel() },
            com.tabula.v3.ui.screens.GalleryGrouping.Period.FOLDER,
            millisOf = { it.timeMillis },
            labelOverride = { it.folderGroupLabel() }
        )
        assertEquals("同目录两个文件应并成一组", 2, groups.size)
        assertEquals("DCIM/Camera", groups[0].label)
        assertEquals(2, groups[0].count)
        assertEquals("DCIM/Screenshots", groups[1].label)
    }

    @Test fun `没给folderLabel时回退手机侧目录`() {
        val entry = CollectionEntry(
            id = "x", title = "x.jpg", subtitle = "", isVideo = false,
            sizeBytes = 1L, timeMillis = 0L, relativePath = "DCIM/Camera/"
        )
        assertEquals("DCIM/Camera", entry.folderGroupLabel())
    }

    // ---- mimeFromName：只推分类器真正用到的两类，推不出绝不猜 ----

    @Test fun `动图后缀`() {
        assertEquals("image/gif", mimeFromName("a.gif"))
    }

    @Test fun `RAW全系后缀`() {
        assertEquals("image/dng", mimeFromName("a.dng"))
        assertEquals("image/arw", mimeFromName("a.arw"))
        assertEquals("image/cr2", mimeFromName("a.cr2"))
        assertEquals("image/nef", mimeFromName("a.nef"))
        assertEquals("image/raf", mimeFromName("a.raf"))
        assertEquals("image/orf", mimeFromName("a.orf"))
        assertEquals("image/pef", mimeFromName("a.pef"))
    }

    @Test fun `后缀大小写不敏感`() {
        assertEquals("image/gif", mimeFromName("A.GIF"))
        assertEquals("image/dng", mimeFromName("B.DNG"))
    }

    @Test fun `推不出的后缀返回null而不是猜`() {
        assertNull(mimeFromName("a.jpg"))
        assertNull(mimeFromName("a.mp4"))
        assertNull(mimeFromName("a.png"))
    }

    @Test fun `无后缀返回null`() {
        assertNull(mimeFromName("noext"))
    }

    /**
     * 熔断时清单是**被扣住的而不是空的**（Backlog 在 block 非空时强制给 emptyList）。
     * 文案必须点破这一点 —— 写"没有多余项"会让人以为已经对齐干净了，然后去做别的判断。
     *
     * task: i18n-batch2 —— 文案已进资源（cp_blocked_*）；这里钉「三种熔断各选哪条键、未熔断为 null」。
     */
    @Test fun `三种熔断各给一句说明，未熔断不给`() {
        val expected = mapOf(
            BacklogBlock.SCAN_INCOMPLETE to com.tabula.v3.R.string.cp_blocked_scan_incomplete,
            BacklogBlock.PHONE_SIDE_EMPTY to com.tabula.v3.R.string.cp_blocked_phone_side_empty,
            BacklogBlock.MATCH_RATE_TOO_LOW to com.tabula.v3.R.string.cp_blocked_match_rate_low
        )
        assertEquals(BacklogBlock.entries.toSet(), expected.keys)
        expected.forEach { (block, resId) ->
            assertEquals("熔断 $block 必须有对应说明键", resId, blockedListNoticeRes(block))
        }
        assertNull(blockedListNoticeRes(null))
    }
}
