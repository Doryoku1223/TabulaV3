package com.liangqing.photos.app

import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.WebDavConfig
import com.tabula.v3.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: p1-7-connection —— [NasConnectionActions] 的直接构造单测。
 *
 * 抽类的意义就在这里：这一整块以前绑在 `AndroidViewModel` 上，`testConnection()` 里直接
 * `new WebDavNasClient(...)`，探针根本不能在纯 JVM 里跑（要 Context / Keystore / 网络）。
 * 现在客户端走 `clientFactory` 注入、宿主状态走 [ConnectionConfigHost]，三条分支都能被钉住：
 *
 * ① 配置不全 —— 全新安装（一个字段都没填）标 Unknown，填了一部分才报「没填全」，两者都不发请求；
 * ② 探针通过 —— 落到 `Ok(照片根)`，客户端必须被关掉；
 * ③ 探针抛异常 —— 落到 `Failed(原因, 连不上的提示)`，**不碰**宿主的清单状态
 *    （`state` 不该被一次自检清掉，这是刻意不复用 `withClient` 的原因）。
 *
 * 另外钉住 urlFor / authHeader 这两条「配置的下游产物」：它们以前只能靠读源码文本的护栏看着，
 * 现在可以直接断言 URL 逐段编码、认证头逐字节正确。
 */
class NasConnectionActionsTest {

    /** 内存版宿主：配置在字段里，状态写回记在 [statuses] 里，落盘的六件套也留底。 */
    private class FakeHost : ConnectionConfigHost {
        override var endpoint = ""
        override var username = ""
        override var password = ""
        override var shareName = ""
        override var photosRoot: NasPath? = null
        override var nasEnabled = true

        // 必须「私有后备字段 + 只读 getter」：写成 `override var status` 会生成 JVM 方法
        // `setStatus(ConnectionStatus)`，与接口里显式的 `fun setStatus` 签名撞车
        // （Platform declaration clash，同 NasCleanCancelStateTest.FakeHost 的坑）。
        private var statusValue: ConnectionStatus = ConnectionStatus.Unknown
        override val status: ConnectionStatus get() = statusValue

        /** 预置一个「已经测过」的横幅，且**不计入** [statuses]（那是本块自己写的痕迹）。 */
        fun seed(next: ConnectionStatus) {
            statusValue = next
        }

        /** 每次写横幅都留一条，用来断言「Checking 一定在结果之前」。 */
        val statuses = mutableListOf<ConnectionStatus>()
        var applied: NasConnectionDraft? = null
        var applyCalls = 0

        override fun applyConnection(draft: NasConnectionDraft) {
            applied = draft
            applyCalls += 1
            // 真宿主写完偏好后 configuredPhotosRoot 就变了；这里照同一口径同步。
            endpoint = draft.endpoint
            username = draft.username
            password = draft.password
            shareName = draft.shareName
            photosRoot = if (draft.shareName.isBlank()) {
                null
            } else {
                NasPath.of("/${draft.shareName}/${draft.photosBackupPath}")
            }
        }

        override fun string(id: Int): String = "res:$id"

        override fun setStatus(next: ConnectionStatus) {
            statusValue = next
            statuses += next
        }
    }

    /**
     * 只实现探测会碰的那一条：`listDirectory`。
     * [failWith] 非空就抛（模拟网络/认证异常），否则一律回「目录存在」。
     */
    private class FakeClient(private val failWith: Exception? = null) : NasClient {
        var closed = false
        val listedPaths = mutableListOf<String>()

        override suspend fun listDirectory(path: NasPath): DirListing {
            listedPaths += path.value
            failWith?.let { throw it }
            return DirListing.Found(emptyList())
        }

        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome =
            NasOutcome.Success

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun createCollection(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun ensureCollection(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun capabilities(probePath: NasPath): NasCapabilities =
            NasCapabilities(true, true, null)

        override fun close() {
            closed = true
        }
    }

    /** 建一套 actions；[client] 为空就不该有客户端被创建（断言见 created）。 */
    private class Rig(
        val host: FakeHost = FakeHost(),
        val client: FakeClient? = null
    ) {
        var created = 0
        val configs = mutableListOf<WebDavConfig>()
        val actions = NasConnectionActions(
            scope = CoroutineScope(Dispatchers.Default),
            host = host,
            clientFactory = { config ->
                created += 1
                configs += config
                client ?: error("这条分支不该建客户端")
            }
        )

        /** 配一套填全的配置（共享名 + 照片路径都非空，才能拼出根路径）。 */
        fun configured(): Rig {
            host.endpoint = "http://192.168.6.110:5005"
            host.username = "lqtest"
            host.password = "lqtest"
            host.shareName = "sata11"
            host.photosRoot = NasPath.of("/sata11/相册备份")
            return this
        }
    }

    // ===== ① 配置不全 =====

    /**
     * 全新安装：四个字段全空 ⇒ Unknown。标成红色的「连接失败」是在吓人。
     */
    @Test
    fun `一个字段都没填时保持 Unknown 且不发请求`() {
        val rig = Rig()
        runBlocking { rig.actions.testConnection()?.join() }

        assertEquals(ConnectionStatus.Unknown, rig.host.status)
        assertEquals("没填全时不许建客户端", 0, rig.created)
    }

    /**
     * 只填了地址（典型的中途放弃）⇒ 明确报「没填全」，Hint 留空（不是网络问题）。
     */
    @Test
    fun `填了一部分时报没填全且不发请求`() {
        val rig = Rig()
        rig.host.endpoint = "http://192.168.6.110:5005"
        runBlocking { rig.actions.testConnection()?.join() }

        val failed = rig.host.status as? ConnectionStatus.Failed
            ?: throw AssertionError("填了一部分应报错，实际=${rig.host.status}")
        assertEquals("res:${R.string.nasx_err_conn_missing_fields}", failed.reason)
        assertNull("「没填全」不是网络问题，不该给连不上的提示", failed.hint)
        assertEquals(0, rig.created)
    }

    /**
     * 共享名有、照片路径拼不出根 ⇒ 同样按「配置不全」处理（`photosRoot == null`）。
     * 这条以前是 `root == null || !isConfigured` 的短路，容易在搬移时漏掉。
     */
    @Test
    fun `拼不出照片根时按配置不全处理`() {
        val rig = Rig()
        rig.host.endpoint = "http://192.168.6.110:5005"
        rig.host.username = "lqtest"
        rig.host.password = "lqtest"
        rig.host.shareName = "sata11"
        rig.host.photosRoot = null

        runBlocking { rig.actions.testConnection()?.join() }

        assertTrue(rig.host.status is ConnectionStatus.Failed)
        assertEquals(0, rig.created)
    }

    // ===== ② 探针通过 =====

    /**
     * 探针全通过 ⇒ `Ok(照片根)`；横幅必须先过 Checking；客户端必须被关掉。
     */
    @Test
    fun `探测通过时落到 Ok 并关掉客户端`() {
        val client = FakeClient()
        val rig = Rig(client = client).configured()

        runBlocking { rig.actions.testConnection()?.join() }

        assertEquals(ConnectionStatus.Ok("/sata11/相册备份"), rig.host.status)
        assertEquals(
            "横幅要先显示「检测中」再落到结论",
            listOf(ConnectionStatus.Checking, ConnectionStatus.Ok("/sata11/相册备份")),
            rig.host.statuses
        )
        assertTrue("客户端必须关掉（不关就是连接泄漏）", client.closed)
        assertEquals("探针要从共享根逐级问到照片根", listOf("/sata11", "/sata11/相册备份"), client.listedPaths)
    }

    // ===== ③ 探针抛异常 =====

    /**
     * 网络/认证异常 ⇒ `Failed(异常消息, 连不上的提示)`，且**不碰**宿主的清单状态。
     */
    @Test
    fun `探测抛异常时落到连不上的错误页并关掉客户端`() {
        val boom = IllegalStateException("握手失败")
        val client = FakeClient(failWith = boom)
        val rig = Rig(client = client).configured()

        runBlocking { rig.actions.testConnection()?.join() }

        val failed = rig.host.status as? ConnectionStatus.Failed
            ?: throw AssertionError("探针抛异常应报错，实际=${rig.host.status}")
        assertEquals("握手失败", failed.reason)
        assertEquals("res:${R.string.nasx_err_conn_unreachable}", failed.hint)
        assertTrue("抛异常也必须关掉客户端", client.closed)
    }

    // ===== 进页面补检：只测一次 =====

    /**
     * 已经测过（Ok）就不该再打一串 PROPFIND —— 否则每次返回同步页都白探一轮。
     */
    @Test
    fun `已经测过时进页面不再探`() {
        val rig = Rig(client = FakeClient()).configured()
        rig.host.seed(ConnectionStatus.Ok("/sata11/相册备份"))

        val job = rig.actions.ensureConnectionChecked()

        assertNull("已测过不该再起一次自检", job)
        assertEquals(0, rig.created)
        assertEquals(ConnectionStatus.Ok("/sata11/相册备份"), rig.host.status)
    }

    /** 没测过且配置齐全 ⇒ 补跑一次；开关关着就一次都不跑。 */
    @Test
    fun `没测过时补跑一次但开关关着不跑`() {
        val rig = Rig(client = FakeClient()).configured()
        rig.host.nasEnabled = false
        assertNull(rig.actions.ensureConnectionChecked())
        assertEquals(0, rig.created)

        rig.host.nasEnabled = true
        runBlocking { rig.actions.ensureConnectionChecked()?.join() }
        assertEquals(1, rig.created)
        assertTrue(rig.host.status is ConnectionStatus.Ok)
    }

    // ===== 保存配置 =====

    /**
     * 保存 = 六件套原样交给宿主 + 立刻自检。
     * 顺序错了（先自检后落盘）探的就是旧配置，用户会看到「刚填好就报连不上」。
     */
    @Test
    fun `保存配置后立刻用新配置自检`() {
        val client = FakeClient()
        val rig = Rig(client = client)

        runBlocking {
            rig.actions.saveConnection(
                NasConnectionDraft(
                    endpoint = "http://192.168.6.110:5005/",
                    username = "lqtest",
                    password = "lqtest",
                    shareName = "sata11",
                    photosBackupPath = "相册备份",
                    quarantinePath = "临时备份/图片暂存"
                )
            )?.join()
        }

        val draft = rig.host.applied ?: throw AssertionError("六件套必须原样交给宿主落盘")
        assertEquals("http://192.168.6.110:5005/", draft.endpoint)
        assertEquals("lqtest", draft.username)
        assertEquals("lqtest", draft.password)
        assertEquals("sata11", draft.shareName)
        assertEquals("相册备份", draft.photosBackupPath)
        assertEquals("临时备份/图片暂存", draft.quarantinePath)
        assertEquals(1, rig.host.applyCalls)
        assertEquals(1, rig.created)
        assertEquals("用的必须是刚落盘的新配置", "http://192.168.6.110:5005/", rig.configs.single().baseUrl)
        assertEquals("lqtest", rig.configs.single().username)
        assertTrue(rig.host.status is ConnectionStatus.Ok)
    }

    /** 关掉 NAS 总开关：横幅回到「没测过」，不留下上一轮的「已连接」。 */
    @Test
    fun `关掉开关时横幅回到 Unknown`() {
        val rig = Rig().configured()
        rig.host.seed(ConnectionStatus.Ok("/sata11/相册备份"))

        rig.actions.resetStatus()

        assertEquals(ConnectionStatus.Unknown, rig.host.status)
    }

    // ===== 配置的下游产物：URL 与认证头 =====

    /**
     * r485 的真机事故：`Uri.encode` 不编码 `( ) ! * '`，极空间取不到图 ⇒ 缩略图空白格。
     * 缩略图 URL 必须逐段严格编码；前缀只去掉尾部的 `/`（不能把 `http://` 弄坏）。
     */
    @Test
    fun `缩略图 URL 逐段严格编码且前缀只去尾部斜杠`() {
        val rig = Rig()
        rig.host.endpoint = "http://192.168.6.110:5005/"

        assertEquals(
            "http://192.168.6.110:5005/sata11/%E7%9B%B8%E5%86%8C%E5%A4%87%E4%BB%BD/QuarkScan/001%281%29.jpg",
            rig.actions.urlFor("/sata11/相册备份/QuarkScan/001(1).jpg")
        )
    }

    /** 认证头逐字节正确：Basic + base64("用户名:密码")，不折行、不带结尾换行。 */
    @Test
    fun `认证头是 Basic 加用户名密码的 base64`() {
        val rig = Rig()
        rig.host.username = "lqtest"
        rig.host.password = "lqtest"

        // "lqtest:lqtest" → bHF0ZXN0OmxxdGVzdA==
        assertEquals("Basic bHF0ZXN0OmxxdGVzdA==", rig.actions.authHeader())
        assertFalse(rig.actions.authHeader().contains("\n"))
    }
}
