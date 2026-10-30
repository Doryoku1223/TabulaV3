package com.liangqing.photos.nas

import kotlinx.coroutines.runBlocking
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 打真实极空间的集成测试。凭证只从环境变量读取，绝不写进仓库。
 *
 *   LIANGQING_DAV_URL=http://192.168.6.110:5005
 *   LIANGQING_DAV_USER / LIANGQING_DAV_PASS
 *   LIANGQING_DAV_SHARE=sata11-...                            共享根路径名
 *   LIANGQING_DAV_PHOTOS=网盘备份/手机/diting/diting相册备份        相册备份相对路径
 *   LIANGQING_DAV_ALLOW_WRITE=1                               只有设了才执行写测试
 *
 * 未设置相应变量时用例自动跳过，因此不会混进常规单测。
 */
@RunWith(RobolectricTestRunner::class)
class WebDavNasClientLiveTest {

    private val baseUrl = System.getenv("LIANGQING_DAV_URL")
    private val user = System.getenv("LIANGQING_DAV_USER")
    private val pass = System.getenv("LIANGQING_DAV_PASS")
    private val share = System.getenv("LIANGQING_DAV_SHARE")
    private val photos = System.getenv("LIANGQING_DAV_PHOTOS")

    private fun client(): WebDavNasClient {
        assumeTrue("未配置 LIANGQING_DAV_URL，跳过实机测试", !baseUrl.isNullOrBlank())
        return WebDavNasClient(WebDavConfig(baseUrl!!, user!!, pass!!))
    }

    private fun shareRoot() = NasPath.of("/$share")

    private fun photosRoot() = NasPath.of("/$share/$photos")

    /** 只为测试服务：生产接口刻意不提供上传，避免为验证 MOVE 而给 App 加一条它永远用不到的通道。 */
    private fun rawCall(method: String, path: NasPath): Int {
        val builder = Request.Builder()
            .url("$baseUrl${NasEncoding.encode(path.value)}")
            .header("Authorization", Credentials.basic(user!!, pass!!))
        val body = if (method == "PUT") "probe".toRequestBody(null) else null

        return OkHttpClient().newCall(builder.method(method, body).build()).execute().use { it.code }
    }

    @Test
    fun readsRealPhotoDirectoryAndEveryMediaEntryHasSize() = runBlocking {
        val found = client().listDirectory(photosRoot().child("Camera")) as? DirListing.Found

        assertNotNull("Camera/ 应当可读，实际读到的是 $found", found)
        val files = found!!.entries.filterNot { it.isCollection }
        assertTrue("实测 Camera/ 顶层有上万个文件，实际只读到 ${files.size}", files.size > 10_000)
        assertEquals("文件条目必须都带 getcontentlength", 0, files.count { it.sizeBytes == null })
    }

    @Test
    fun pathsComeBackCasePreservedAndNonAsciiDecoded() = runBlocking {
        val found = client().listDirectory(photosRoot()) as? DirListing.Found

        val paths = found!!.entries.map { it.path.value }
        assertTrue("href 的百分号编码必须解码", paths.any { it.contains("相册备份") })
        assertTrue("必须保留原始大小写", paths.any { it.endsWith("/Camera") })
        assertTrue("同盘确实存在仅大小写不同的兄弟目录，故身份键不可折叠大小写", paths.any { it.endsWith("/camera") })
    }

    @Test
    fun capabilityProbeOnRealShareAdvertisesMoveAndDelete() = runBlocking {
        val capabilities = client().capabilities(shareRoot())

        assertTrue("隔离区依赖 MOVE；注意极空间根路径 `/` 不声明它，探测必须打真实共享", capabilities.supportsMove)
        assertTrue(capabilities.supportsDelete)
    }

    @Test
    fun scannerWalksMonthFoldersAndReportsCompleteness() = runBlocking {
        val scanner = NasScanner(
            client = client(),
            excludedPrefixes = setOf(photosRoot().child("_liangqing_quarantine"))
        )

        val result = scanner.scan(listOf(photosRoot().child("Camera"), photosRoot().child("DCIM")))

        assertTrue("扫描不应有失败目录：${result.incompleteBecause}", result.isComplete)
        assertTrue("Camera+DCIM 实测约两万媒体文件，实际索引 ${result.mediaFiles}", result.mediaFiles > 15_000)
        assertTrue(
            "月目录整理是复制+移动混做，理应存在多副本身份",
            result.identities.values.any { it.size > 1 }
        )
        assertEquals(
            "同一身份下的路径集合必须互不重复",
            result.identities.values.sumOf { it.size },
            result.identities.values.flatten().distinct().size
        )
    }

    @Test
    fun wholeLibraryScanMeasuresFirstRunCostAndCollisionRate() = runBlocking {
        val prefixes = listOf(
            "Camera", "camera", "DCIM", "Pictures", "Screenshots", "WeiXin", "WeixinWork",
            "QQ", "QQImage", "QuarkScan", "Twitter", "weibo", "布丁扫描", "知乎"
        ).map { photosRoot().child(it) }
        val scanner = NasScanner(
            client = client(),
            excludedPrefixes = setOf(photosRoot().child("_liangqing_quarantine"))
        )

        val startedAt = System.currentTimeMillis()
        val result = scanner.scan(prefixes)
        val elapsedMillis = System.currentTimeMillis() - startedAt

        val multiCopyIdentities = result.identities.count { it.value.size > 1 }
        println(
            "LiangQing 全库实测 媒体=${result.mediaFiles} 身份=${result.identities.size} " +
                "多副本身份=$multiCopyIdentities 目录=${result.directoriesVisited} " +
                "耗时=${elapsedMillis}ms 失败=${result.incompleteBecause}"
        )

        assertTrue("全库扫描不应有失败目录：${result.incompleteBecause}", result.isComplete)
        assertTrue("SMB 侧实测全库 46588 个文件，媒体子集应远超三万，实际 ${result.mediaFiles}", result.mediaFiles > 30_000)
    }

    @Test
    fun quarantineStyleMoveAndHierarchicalMkcolRoundTrip() = runBlocking {
        assumeTrue("未开启 LIANGQING_DAV_ALLOW_WRITE，跳过写测试", System.getenv("LIANGQING_DAV_ALLOW_WRITE") == "1")
        val dav = client()
        val probe = shareRoot().child("_liangqing_probe")
        val source = probe.child("src")
        val target = probe.child("dst")
        val file = source.child("mv_probe.jpg")
        val moved = target.child("mv_probe.jpg")

        try {
            assertEquals("父集合不存在时 MKCOL 必须 409，逼实现逐级建目录", 409, rawCall("MKCOL", source))
            assertEquals("隔离区根可建", 201, rawCall("MKCOL", probe))
            assertEquals(201, rawCall("MKCOL", source))
            assertEquals(201, rawCall("MKCOL", target))
            assertTrue("已存在的目录重复建应幂等成功", dav.createCollection(source) is NasOutcome.Success)

            assertEquals("放待移动的文件", 201, rawCall("PUT", file))

            val moveResult = dav.move(file, moved)
            assertTrue("跨目录 MOVE 是隔离区核心动作，应成功：$moveResult", moveResult is NasOutcome.Success)

            assertEquals("源端应已消失", DirListing.NotFound, dav.listDirectory(file))
            val after = dav.listDirectory(target) as DirListing.Found
            assertEquals(listOf(moved.value), after.entries.filterNot { it.isCollection }.map { it.path.value })
        } finally {
            rawCall("DELETE", probe)
            assertTrue("测试用完必须把探针目录从 NAS 上清掉", dav.listDirectory(probe) is DirListing.NotFound)
        }
    }

    @Test
    fun ensureCollectionBuildsDeepQuarantinePathAndIsIdempotent() = runBlocking {
        assumeTrue("未开启 LIANGQING_DAV_ALLOW_WRITE，跳过写测试", System.getenv("LIANGQING_DAV_ALLOW_WRITE") == "1")
        val dav = client()
        val probe = shareRoot().child("_liangqing_probe")
        val deep = probe.child("2026-10").child("Camera").child("2023-04")

        try {
            assertTrue("一次调用要建出三层目录", dav.ensureCollection(deep) is NasOutcome.Success)

            val listing = dav.listDirectory(probe) as DirListing.Found
            assertEquals(
                "Depth:1 含目录自身，需排除后才是真正的子级",
                listOf("${probe.value}/2026-10"),
                listing.entries.filter { it.isCollection && it.path != probe }.map { it.path.value }
            )

            assertTrue("已存在的深层路径重复建必须幂等", dav.ensureCollection(deep) is NasOutcome.Success)
        } finally {
            rawCall("DELETE", probe)
            assertTrue(dav.listDirectory(probe) is DirListing.NotFound)
        }
    }

    @Test
    fun unreachableHostIsFailedNotNotFound() = runBlocking {
        assumeTrue("未配置实机环境，跳过", !baseUrl.isNullOrBlank())
        val dead = WebDavNasClient(
            WebDavConfig(
                baseUrl = "http://192.0.2.1:5005",
                username = "x",
                password = "y",
                maxAttempts = 1,
                connectTimeoutMillis = 1_500
            )
        )

        val listing = dead.listDirectory(NasPath.of("/whatever"))

        assertTrue("连不上必须是 Failed（会让扫描不完整），不能读成 NotFound 或空目录", listing is DirListing.Failed)
    }
}
