package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class MultiStatusParserTest {

    private fun parse(xml: String) =
        MultiStatusParser.parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))

    private fun realShapedFixture() = """
        <?xml version="1.0" encoding="utf-8"?><D:multistatus xmlns:D="DAV:">
        <D:response><D:href>/sata11-13689098019/%E7%BD%91%E7%9B%98%E5%A4%87%E4%BB%BD/DCIM/2026-10/</D:href>
        <D:propstat><D:prop>
        <D:creationdate>2026-10-25T07:04:34Z</D:creationdate>
        <D:getetag>5ad0599e9dded24a-65ea4d369a662</D:getetag>
        <D:getlastmodified>Sun, 25 Oct 2026 07:04:34 GMT</D:getlastmodified>
        <D:resourcetype><D:collection></D:collection></D:resourcetype>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
        <D:response><D:href>/sata11-13689098019/%E7%BD%91%E7%9B%98%E5%A4%87%E4%BB%BD/DCIM/2026-10/Camera_XHS_1792582158927.jpg</D:href>
        <D:propstat><D:prop>
        <D:getcontentlength>443362</D:getcontentlength>
        <D:getcontenttype>image/jpeg</D:getcontenttype>
        <D:getetag>86858ac7831c0cc7-6c3e2-65e580ed161c0</D:getetag>
        <D:getlastmodified>Wed, 21 Oct 2026 11:29:19 GMT</D:getlastmodified>
        <D:resourcetype></D:resourcetype>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
        <D:response><D:href>/sata11-13689098019/%E7%BD%91%E7%9B%98%E5%A4%87%E4%BB%BD/DCIM/2026-10/171d3ed0 马赛克 &amp; 100%+.jpg</D:href>
        <D:propstat><D:prop>
        <D:getcontentlength>100</D:getcontentlength>
        <D:resourcetype></D:resourcetype>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>
        </D:multistatus>
    """.trimIndent()

    @Test
    fun readsDirectorySelfEntryAsCollection() {
        val items = parse(realShapedFixture())

        val self = items.first()
        assertEquals("/sata11-13689098019/网盘备份/DCIM/2026-10", self.path.value)
        assertTrue("目录条目标为 collection", self.isCollection)
        assertEquals("2026-10", self.displayName)
        assertEquals(null, self.sizeBytes)
    }

    @Test
    fun readsFileEntryWithSizeAndTimestamp() {
        val file = parse(realShapedFixture())[1]

        assertEquals(false, file.isCollection)
        assertEquals(443_362L, file.sizeBytes)
        assertEquals("Camera_XHS_1792582158927.jpg", file.displayName)
        assertEquals("Wed, 21 Oct 2026 11:29:19 GMT", file.lastModified)
    }

    @Test
    fun decodesPercentEscapedNonAsciiNames() {
        val file = parse(realShapedFixture())[1]

        assertTrue(file.path.value.startsWith("/sata11-13689098019/网盘备份/"))
    }

    @Test
    fun keepsPlusLiteralAndResolvesEntitiesAndStrayPercent() {
        val tricky = parse(realShapedFixture())[2]

        assertEquals("171d3ed0 马赛克 & 100%+.jpg", tricky.displayName)
    }

    @Test
    fun propertiesOnlyPresentInNon200PropstatDoNotClobberValues() {
        val xml = """
            <D:multistatus xmlns:D="DAV:"><D:response>
            <D:href>/Camera/x.jpg</D:href>
            <D:propstat><D:prop><D:getcontentlength>777</D:getcontentlength></D:prop>
            <D:status>HTTP/1.1 200 OK</D:status></D:propstat>
            <D:propstat><D:prop><D:getcontenttype/></D:prop>
            <D:status>HTTP/1.1 404 Not Found</D:status></D:propstat>
            </D:response></D:multistatus>
        """.trimIndent()

        val item = parse(xml).single()

        assertEquals(777L, item.sizeBytes)
        assertEquals(false, item.isCollection)
    }

    @Test
    fun a404PropstatAloneLeavesSizeUnknownRatherThanZero() {
        val xml = """
            <D:multistatus xmlns:D="DAV:"><D:response>
            <D:href>/Camera/y.jpg</D:href>
            <D:propstat><D:prop><D:getcontentlength/></D:prop>
            <D:status>HTTP/1.1 404 Not Found</D:status></D:propstat>
            </D:response></D:multistatus>
        """.trimIndent()

        assertEquals(null, parse(xml).single().sizeBytes)
    }

    @Test
    fun emptyMultistatusParsesToEmptyListWithoutThrowing() {
        assertEquals(emptyList<NasItem>(), parse("<D:multistatus xmlns:D=\"DAV:\"></D:multistatus>"))
    }

    @Test
    fun truncatedResponseThrowsSoCallerCanMarkScanIncomplete() {
        val truncated = realShapedFixture().substringBefore("</D:multistatus>")

        val threw = try {
            parse(truncated)
            false
        } catch (e: Exception) {
            true
        }
        assertTrue("截断的 XML 必须抛错，否则会被当成空目录从而伪装成删除", threw)
    }

    @Test
    fun normalizesTrailingSlashesInPaths() {
        assertEquals("/a/b", NasPath.of("/a/b/").value)
        assertEquals("/", NasPath.of("/").value)
        assertEquals("b", NasPath.of("/a/b/").name)
        assertEquals("/a/b/c", NasPath.of("/a/b").child("c").value)
    }

    @Test
    fun encodingRoundTripsNastyNames() {
        val raw = "/网盘备份/100%+ & 中文#2.jpg"
        val encoded = NasEncoding.encode(raw)

        assertTrue("空格必须被编码", encoded.contains("%20"))
        assertEquals(raw, NasEncoding.decode(encoded))
    }

    @Test
    fun decodingLeavesInvalidPercentSequencesLiteral() {
        assertEquals("100%zz", NasEncoding.decode("100%zz"))
        assertEquals("trailing%", NasEncoding.decode("trailing%"))
    }
}
