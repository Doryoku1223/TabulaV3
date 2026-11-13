package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r485 护栏：WebDAV 路径必须**严格**百分号编码。
 *
 * 背景：缩略图 URL 以前用 `android.net.Uri.encode` 逐段拼，而它**不编码** `( ) ! * '` 这些
 * 子分隔符。真机实证 `QuarkScan/2026-10/夸克扫描王_…统计表_001(1).jpg` 取图失败
 * ——缩略图空白格，日志随后落到 `loadVideoFrame` 的 MediaMetadataRetriever（拿图片当视频试）。
 * 同一个文件用 `NasEncoding.encode` 拼出来的 URL 是能取的（扫描/搬运一直走这条）。
 *
 * 这里钉死：非 unreserved 字符一律编码，unreserved 与 `/` 保持原样（`/` 由调用方逐段拼接）。
 */
class NasEncodingTest {

    @Test
    fun `括号等子分隔符必须编码`() {
        // 极空间对未编码括号取图失败：这是 r485 真机空白封面的直接原因。
        assertEquals("001%281%29.jpg", NasEncoding.encode("001(1).jpg"))
        assertEquals("a%21b%2Ac%27d.jpg", NasEncoding.encode("a!b*c'd.jpg"))
        assertEquals("a%2Cb%3Bc%3Dd.jpg", NasEncoding.encode("a,b;c=d.jpg"))
    }

    @Test
    fun `中文按 UTF-8 逐字节编码`() {
        // 「夸」= E5 A4 B8
        assertEquals("%E5%A4%B8.jpg", NasEncoding.encode("夸.jpg"))
    }

    @Test
    fun `unreserved 与斜杠保持原样`() {
        assertEquals("/sata11/a-b_c.d~e/f.jpg", NasEncoding.encode("/sata11/a-b_c.d~e/f.jpg"))
        assertEquals("ABCxyz019", NasEncoding.encode("ABCxyz019"))
    }

    @Test
    fun `已经编码过的百分号会被再编码一次`() {
        // 传进来的应该是**原始路径**；如果有人先 Uri.encode 再送进来，% 会变成 %25。
        // 记录下来，避免以后为了「省一次编码」把两条路径混用。
        assertEquals("%25E5%25A4%25B8.jpg", NasEncoding.encode("%E5%A4%B8.jpg"))
    }
}
