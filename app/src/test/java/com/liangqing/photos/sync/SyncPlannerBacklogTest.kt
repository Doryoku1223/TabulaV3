package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** §4.8.3 的一次性积压清理计划。它与镜像删除路径必须是**不同类型**的动作，否则两边会互相串台。 */
class SyncPlannerBacklogTest {

    private fun nasOnly(vararg names: String, dirs: List<String> = listOf("Camera")) =
        names.flatMap { n -> dirs.map { d -> Identities.of(n, 100L) to "$d/$n" } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }

    private fun observedOf(nas: Map<Identity, Set<String>>, phones: List<String>) =
        Fixtures.observed(nasPathsByIdentity = nas, phoneEntries = Fixtures.phones(phones))

    private fun planFor(
        nas: Map<Identity, Set<String>>,
        phones: List<String>,
        policy: SyncPolicy = SyncPolicy.default()
    ): Pair<SyncPlan, BacklogReport> {
        val observed = observedOf(nas, phones)
        val backlog = BacklogPlanner.analyze(observed, policy)
        return SyncPlanner.planBacklog(observed, backlog, policy) to backlog
    }

    @Test
    fun oneActionPerIdentityCarryingEveryCopyPath() {
        val identity = Identities.of("MVIMG_1.jpg", 100L)
        val nas = mapOf(
            identity to setOf("Camera/MVIMG_1.jpg", "Camera/2023-04/MVIMG_1.jpg"),
            Identities.of("LONE.jpg", 100L) to setOf("Camera/LONE.jpg"),
            Identities.of("A.jpg", 100L) to setOf("Camera/A.jpg"),
            Identities.of("B.jpg", 100L) to setOf("Camera/B.jpg")
        )

        val (plan, backlog) = planFor(nas, listOf("A.jpg", "B.jpg"))

        assertTrue(backlog.canCleanUp)
        val actions = plan.actions.filterIsInstance<SyncAction.QuarantineBacklog>()
        assertEquals(2, actions.size)
        assertEquals(
            listOf("Camera/2023-04/MVIMG_1.jpg", "Camera/MVIMG_1.jpg"),
            actions.first { it.identity == identity }.nasPaths
        )
        assertEquals(
            listOf("Camera/LONE.jpg"),
            actions.first { it.identity == Identities.of("LONE.jpg", 100L) }.nasPaths
        )
    }

    /** 清理积压只动 NAS。任何指向手机的动作出现在这里都是错的。 */
    @Test
    fun backlogPlanNeverTouchesThePhone() {
        val nas = nasOnly("A.jpg", "B.jpg", "C.jpg")

        val (plan, _) = planFor(nas, listOf("A.jpg"))

        assertEquals(0, plan.actions.count { it is SyncAction.MirrorNasDeletionToPhone })
        assertEquals(0, plan.actions.count { it is SyncAction.MirrorPhoneDeletionToNas })
        assertEquals(2, plan.counts.backlog)
    }

    /** 用户明确要求"整理出来的清单要再次确认"，所以档位固定 DOUBLE，不接受 SINGLE。 */
    @Test
    fun backlogPlanAlwaysRequiresDoubleConfirmation() {
        val (plan, _) = planFor(nasOnly("A.jpg", "B.jpg"), listOf("A.jpg"))

        assertEquals(ConfirmationTier.DOUBLE, plan.tier)
    }

    @Test
    fun blockedReportProducesAnEmptyPlan() {
        val nas = nasOnly("A.jpg", "B.jpg")
        val observed = observedOf(nas, emptyList())
        val blocked = BacklogPlanner.analyze(observed, SyncPolicy.default())

        assertEquals(BacklogBlock.PHONE_SIDE_EMPTY, blocked.block)
        assertEquals(0, SyncPlanner.planBacklog(observed, blocked, SyncPolicy.default()).actions.size)
    }

    @Test
    fun directionSwitchesDoNotChangeTheBacklogPlan() {
        val nas = nasOnly("A.jpg", "B.jpg", "C.jpg")

        PhoneDeletePolicy.values().forEach { p ->
            NasDeletePolicy.values().forEach { n ->
                val policy = SyncPolicy.default().copy(phoneDelete = p, nasDelete = n)
                val (plan, _) = planFor(nas, listOf("A.jpg"), policy)
                assertEquals(
                    "积压清理独立于方向开关（§4.8.3）",
                    2,
                    plan.actions.count { it is SyncAction.QuarantineBacklog }
                )
            }
        }
    }

    /** 积压计划里不能混进镜像删除，否则一次清理会顺手把手机照片也删了。 */
    @Test
    fun backlogPlanDoesNotAbsolvePendingLedgerEntries() {
        val nas = nasOnly("A.jpg", "B.jpg")

        val (plan, _) = planFor(nas, listOf("A.jpg"), SyncPolicy.default().copy(phoneDelete = PhoneDeletePolicy.MIRROR))

        assertTrue(
            "积压清理不替用户执行手机→NAS 的镜像承诺",
            plan.actions.none { it is SyncAction.MirrorPhoneDeletionToNas }
        )
    }
}
