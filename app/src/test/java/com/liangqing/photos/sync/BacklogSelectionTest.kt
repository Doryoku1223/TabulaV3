package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 界面勾选后只搬勾中的那些。空集合沿用旧行为（搬全部），保持向后兼容。
 */
class BacklogSelectionTest {

    // 必须有一张两侧都有的照片：手机侧为空会触发 PHONE_SIDE_EMPTY 熔断，清单根本不给。
    private fun observed() = Fixtures.observed(
        nasPathsByIdentity = Fixtures.nasPaths(listOf("a.jpg", "b.jpg", "c.jpg", "d.jpg")),
        phoneEntries = listOf(Fixtures.phone("d.jpg"))
    )

    private fun backlog(observed: ObservedState) = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())

    @Test
    fun emptySelectionQuarantinesEverything() {
        val observed = observed()
        val plan = SyncPlanner.planBacklog(observed, backlog(observed), Fixtures.phoneOnly())

        assertEquals(3, plan.actions.count { it is SyncAction.QuarantineBacklog })
    }

    @Test
    fun selectionLimitsToChosenIdentities() {
        val observed = observed()
        val plan = SyncPlanner.planBacklog(
            observed,
            backlog(observed),
            Fixtures.phoneOnly(),
            selectedNasIdentities = setOf(Fixtures.identity("b.jpg").key)
        )

        val quarantined = plan.actions.filterIsInstance<SyncAction.QuarantineBacklog>()
        assertEquals(1, quarantined.size)
        assertEquals(Fixtures.identity("b.jpg"), quarantined.single().identity)
    }

    /** 勾了不存在的键 → 零动作，绝不能退化成"搬全部"。 */
    @Test
    fun unknownSelectionProducesNoActions() {
        val observed = observed()
        val plan = SyncPlanner.planBacklog(
            observed,
            backlog(observed),
            Fixtures.phoneOnly(),
            selectedNasIdentities = setOf("no-such-key")
        )

        assertTrue(plan.actions.isEmpty())
    }
}
