package com.liangqing.photos.app

import com.liangqing.photos.nas.nasFeatureKey
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.NasOnlyItem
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
 * task: p1-7-tail-probe —— [NasTailProbeActions] 的直接构造单测。
 *
 * 抽类的意义就在这里：这一块以前绑在 `AndroidViewModel` 上，
 * `MediaFeatureRepository`（Room + Context）和 `NasTailProbe`（真网络）都是直接拿的，
 * 所以 **零单测**。现在探针走 `probe` 注入、落库走 [TailProbeFeatureStore]：
 *
 * ① 谁还要测 —— 命名已认出实况的、体积不够 / 不是 jpg 的、已经测过的都不占名额，全部不占时给一句提示；
 * ② 三条结论 —— 命中 / 不是 / 拉不到，分别进 hits / 结论表 / failed，且**拉不到不写「不是」**；
 * ③ 落库 —— 键必须是 `nasurl|` 前缀（裸 URL 会让读侧永远查不到，r196 实测 147 条全对不上），
 *    回执念的是库里条数，少写了要如实报「部分」。
 */
class NasTailProbeActionsTest {

    /** 内存版宿主：清单与状态在字段里，每次回写都留一条（用来断言 running 的起落）。 */
    private class FakeHost : TailProbeHost {
        override var nasOnly: List<NasOnlyItem> = emptyList()

        private var stateValue = TailProbeState()
        override val state: TailProbeState get() = stateValue

        /** 每次写状态都留一条：首条是「开跑」、末条是「收尾」。 */
        val states = mutableListOf<TailProbeState>()

        override fun urlFor(path: String): String = "http://nas$path"

        override fun authHeader(): String = "Basic bHF0ZXN0OmxxdGVzdA=="

        override fun string(id: Int, vararg args: Any): String = "res:$id"

        override fun setState(next: TailProbeState) {
            stateValue = next
            states += next
        }
    }

    /** 结论缓存的替身。[storedCount] 非空时模拟「库里实际只写进去这么多行」。 */
    private class FakeStore(
        override val knownVerdicts: Map<String, Boolean> = emptyMap(),
        private val storedCount: Int? = null
    ) : TailProbeFeatureStore {
        val written = mutableListOf<Map<String, Boolean>>()

        override suspend fun record(results: Map<String, Boolean>): Int {
            written += results
            return storedCount ?: results.size
        }

        override val storePath: String = "/data/user/0/com.liangqing.photos/databases/feature.db"
    }

    /** 一次探针调用的入参留底（断言 URL / 认证头 / 大小确实传下去了）。 */
    private data class Probed(val url: String, val authHeader: String, val sizeBytes: Long?)

    /**
     * 单线程调度器：`mapLimited` 的 async 跑在调用方上下文里，计数是普通 Int 累加 ——
     * 用多线程默认调度器会偶发丢更新（原实现跑在 Main.immediate，天然串行）。
     */
    private class Rig(
        val host: FakeHost = FakeHost(),
        val store: FakeStore = FakeStore()
    ) {
        val probes = mutableListOf<Probed>()
        val logs = mutableListOf<String>()

        /** 按 URL 给结论；没配的当作「拉不到」（null）。 */
        var verdicts: Map<String, Boolean?> = emptyMap()

        val actions = NasTailProbeActions(
            scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1)),
            host = host,
            features = store,
            probe = { url, authHeader, sizeBytes ->
                probes += Probed(url, authHeader, sizeBytes)
                verdicts[url]
            },
            log = { logs += it }
        )

        fun run(sampleSize: Int = 200) = runBlocking { actions.run(sampleSize)?.join() }
    }

    private fun item(
        name: String,
        sizeBytes: Long = 5_000_000L,
        path: String = "/sata11/相册备份/Camera/$name"
    ) = NasOnlyItem(
        identity = Identities.of(name, sizeBytes),
        paths = listOf(path),
        sizeBytes = sizeBytes
    )

    // ===== ① 谁还要测 =====

    /**
     * 清单是空的时候不该静默什么都不做 —— 界面要有一句「没有要测的」。
     */
    @Test
    fun `没有候选时只给提示不发请求`() {
        val rig = Rig()
        rig.run()

        assertEquals("res:${R.string.nasx_probe_nothing}", rig.host.state.note)
        assertFalse(rig.host.state.running)
        assertTrue("不许发请求", rig.probes.isEmpty())
        assertTrue("不许落库", rig.store.written.isEmpty())
    }

    /**
     * 命名已认出实况的（MVIMG_*）和根本不可能是实况的（png）都不占名额 ——
     * 前者零流量就能判「是」，后者压根没有内嵌视频。
     */
    @Test
    fun `命名认出实况的与不可能内嵌视频的不占名额`() {
        val rig = Rig()
        rig.host.nasOnly = listOf(
            item("MVIMG_20250712_123456.jpg"),
            item("screenshot.png")
        )

        rig.run()

        assertTrue("这两条都不该下载尾部", rig.probes.isEmpty())
        assertEquals("res:${R.string.nasx_probe_nothing}", rig.host.state.note)
    }

    /**
     * 已经测过（结论表里有 `nasurl|<url>`）的不重复下载 ——
     * 否则每开一次 App 就把同一批 18783 张重拉一遍。
     */
    @Test
    fun `已经测过的不再重复下载`() {
        val rig = Rig(store = FakeStore(knownVerdicts = mapOf(nasFeatureKey("http://nas/x/known.jpg") to false)))
        rig.host.nasOnly = listOf(item("known.jpg", path = "/x/known.jpg"))

        rig.run()

        assertTrue("已测过的不该再探", rig.probes.isEmpty())
        assertEquals("res:${R.string.nasx_probe_nothing}", rig.host.state.note)
    }

    /** 正在跑的时候再点一次：不许起第二个 Job（两个循环会各写一遍结论与进度）。 */
    @Test
    fun `已经在跑时不再起第二个`() {
        val rig = Rig()
        rig.host.nasOnly = listOf(item("a.jpg"))
        rig.host.setState(TailProbeState(running = true, total = 10))

        assertNull(rig.actions.run())

        assertTrue(rig.probes.isEmpty())
        assertEquals("状态不该被二次点击改写", 10, rig.host.state.total)
    }

    // ===== ② 三条结论 =====

    /**
     * 命中 / 不是 / 拉不到分别计数；拉不到**不进结论表**（不知道 ≠ 不是，写了下次就再也不测了）。
     * 进度要边跑边写，收尾必须把 running 放下来。
     */
    @Test
    fun `命中不是拉不到分别计数且拉不到不写结论`() {
        val rig = Rig()
        rig.host.nasOnly = listOf(
            item("live.jpg", path = "/x/live.jpg"),
            item("plain.jpg", path = "/x/plain.jpg"),
            item("broken.jpg", path = "/x/broken.jpg")
        )
        rig.verdicts = mapOf(
            "http://nas/x/live.jpg" to true,
            "http://nas/x/plain.jpg" to false,
            "http://nas/x/broken.jpg" to null
        )

        rig.run()

        val end = rig.host.state
        assertEquals(3, end.done)
        assertEquals(1, end.hits)
        assertEquals(1, end.failed)
        assertFalse("收尾必须把 running 放下来", end.running)

        val written = rig.store.written.single()
        assertEquals("拉不到的那条不该出现", 2, written.size)
        assertEquals(true, written[nasFeatureKey("http://nas/x/live.jpg")])
        assertEquals(false, written[nasFeatureKey("http://nas/x/plain.jpg")])
        assertFalse(
            "键必须带 nasurl| 前缀，裸 URL 读侧永远查不到",
            written.keys.any { !it.startsWith("nasurl|") }
        )

        val note = end.note ?: ""
        assertTrue("回执要报命中数", note.contains("res:${R.string.nasx_probe_head}"))
        assertTrue("有失败就要报失败数", note.contains("res:${R.string.nasx_probe_failed}"))
        assertTrue(note.contains("res:${R.string.nasx_note_end}"))
    }

    /** 库里实际写进去的少于测到的：回执要如实说「部分」，不能报成全写进去了。 */
    @Test
    fun `落库不全时回执报部分`() {
        val rig = Rig(store = FakeStore(storedCount = 1))
        rig.host.nasOnly = listOf(
            item("live.jpg", path = "/x/live.jpg"),
            item("plain.jpg", path = "/x/plain.jpg")
        )
        rig.verdicts = mapOf(
            "http://nas/x/live.jpg" to true,
            "http://nas/x/plain.jpg" to false
        )

        rig.run()

        assertEquals("两条结论都要交给落库", 2, rig.store.written.single().size)
        val note = rig.host.state.note ?: ""
        assertTrue(note.contains("res:${R.string.nasx_probe_partial}"))
        assertFalse(note.contains("res:${R.string.nasx_note_end}"))
        assertTrue("诊断日志要带落库位置", rig.logs.single().contains("db="))
    }

    // ===== ③ 传下去的东西 =====

    /**
     * 探针拿到的必须是 `urlFor` 的输出（严格编码，r485 的括号路径事故）、认证头、条目大小 ——
     * 少传一个都会让尾部窗口算错或 401。
     */
    @Test
    fun `探针拿到配置的下游产物与条目大小`() {
        val rig = Rig()
        rig.host.nasOnly = listOf(item("live.jpg", sizeBytes = 7_581_110L, path = "/x/live.jpg"))
        rig.verdicts = mapOf("http://nas/x/live.jpg" to true)

        rig.run()

        val probed = rig.probes.single()
        assertEquals("http://nas/x/live.jpg", probed.url)
        assertEquals("Basic bHF0ZXN0OmxxdGVzdA==", probed.authHeader)
        assertEquals(7_581_110L, probed.sizeBytes)
    }
}
