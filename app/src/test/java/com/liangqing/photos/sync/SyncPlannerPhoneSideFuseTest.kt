package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * r168：手机侧也要有规模熔断（§4.5 的镜像方向）。
 *
 * 手机这一轮读到空表（相册权限被撤 / MediaStore 抽风 / query 返回 null 游标）时，
 * 引擎原来把它当成"手机上把这一千张都删了"，于是给 NAS 上每一份还存在的副本
 * 生成一次镜像删除（搬进隔离区）。NAS 侧的规模熔断早就有，手机侧一直没有 ——
 * 而手机侧读空的概率远高于 NAS 侧（权限、后台限制、provider 重启都会造成）。
 */
class SyncPlannerPhoneSideFuseTest {

    /**
     * 手机→NAS 镜像、批量闸门全开（好让"唯一能挡住它的东西"就是这道新熔断），阈值用真实的 5%。
     *
     * ⚠️ 不能直接用 `Fixtures.phoneMirroring()`：那个 helper 里带 `noScaleBreaker`（ratio 2f），
     * 会把这道闸一起关掉，测试就成了自证。
     */
    private val mirrorPolicy = SyncPolicy.default().copy(
        phoneDelete = PhoneDeletePolicy.MIRROR,
        nasDelete = NasDeletePolicy.NAS_ONLY,
        gallerySingleConfirmMax = Int.MAX_VALUE,
        galleryBulkBlockedAbove = Int.MAX_VALUE,
        scaleRatio = 0.05f,
        scaleCap = Int.MAX_VALUE
    )

    private fun phoneCollapse(
        baselineCount: Int,
        observedCount: Int,
        outOfScopeCount: Int = 0
    ): Pair<SyncBaseline, ObservedState> {
        val all = (1..baselineCount).map { String.format("IMG_%04d.jpg", it) }
        val stillThere = all.take(observedCount)
        val outOfScope = all.drop(observedCount).take(outOfScopeCount)
        val nasPaths = Fixtures.nasPaths(all)

        return Fixtures.baseline(nasPathsByIdentity = nasPaths, phoneEntries = Fixtures.phones(all)) to
            Fixtures.observed(
                nasPathsByIdentity = nasPaths,
                phoneEntries = Fixtures.phones(stillThere),
                outOfScope = outOfScope.map { Fixtures.identity(it) }.toSet()
            )
    }

    @Test
    fun `手机侧读空时绝不产出任何镜像删除`() {
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 0)

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy)

        assertEquals("手机侧从 100 掉到 0 必须熔断，实际 abort=${plan.abort}",
            AbortReason.PHONE_SCALE_CIRCUIT_BREAKER, plan.abort)
        assertEquals(0, plan.actions.size)
    }

    @Test
    fun `掉到只剩一小截同样熔断`() {
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 10)

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy)

        assertEquals(AbortReason.PHONE_SCALE_CIRCUIT_BREAKER, plan.abort)
    }

    @Test
    fun `阈值以下照常镜像`() {
        // 基线 100、阈值 5%（下限 5）：掉 4 张属于正常清理，不该被闸拦住
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 96)

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy)

        assertEquals(null, plan.abort)
        assertEquals(4, plan.counts.phoneDeletedGallery)
    }

    @Test
    fun `首轮没有基线时不算消失`() {
        val observed = Fixtures.observed(
            nasPathsByIdentity = Fixtures.nasPaths(listOf("A.jpg")),
            phoneEntries = Fixtures.phones(listOf("A.jpg"))
        )

        val plan = SyncPlanner.plan(SyncBaseline.EMPTY, observed, mirrorPolicy)

        assertEquals(null, plan.abort)
    }

    @Test
    fun `收窄备份范围不该误触发熔断`() {
        // 基线 100 张，本轮只把 10 张纳入范围，另外 90 张是"范围外"而不是"手机上删了"
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 10, outOfScopeCount = 90)

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy)

        assertEquals("范围外的身份不该算消失", null, plan.abort)
        assertEquals(0, plan.counts.phoneDeletedGallery)
    }

    @Test
    fun `手机侧不镜像时不需要这道闸`() {
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 0)

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy.copy(phoneDelete = PhoneDeletePolicy.PHONE_ONLY))

        assertEquals(null, plan.abort)
    }

    @Test
    fun `扫描不完整优先于手机侧熔断`() {
        val (baseline, observed) = phoneCollapse(baselineCount = 100, observedCount = 0)
        val incomplete = observed.copy(scanRun = ScanRun(id = 7L, complete = false))

        val plan = SyncPlanner.plan(baseline, incomplete, mirrorPolicy)

        assertEquals(AbortReason.INCOMPLETE_SCAN, plan.abort)
    }

    @Test
    fun `用户自己声明的待删项不受手机侧熔断影响`() {
        // 账本里声明了 30 项要镜像删除：那是用户点出来的意图，不该被"读空"熔断误伤
        val all = (1..100).map { String.format("IMG_%04d.jpg", it) }
        val nasPaths = Fixtures.nasPaths(all)
        val declared = all.take(30)
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = nasPaths,
            phoneEntries = Fixtures.phones(all),
            pending = declared.map {
                PendingDelete(Fixtures.identity(it), DeletionSource.CULL_SESSION, confirmed = false)
            }
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = nasPaths,
            phoneEntries = Fixtures.phones(all.drop(30)),
            outOfScope = declared.map { Fixtures.identity(it) }.toSet()
        )

        val plan = SyncPlanner.plan(baseline, observed, mirrorPolicy)

        assertEquals(null, plan.abort)
        assertEquals(30, plan.counts.phoneDeletedCullSession)
    }
}
