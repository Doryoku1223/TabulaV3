package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 事故回归：用户只备份了部分手机文件夹，收窄「备份范围」之后，范围外的照片从手机快照里消失。
 * 引擎把它当成"手机上删了"，于是把 NAS 上对应的文件搬进了隔离区 —— 真机上误隔离了一大批。
 *
 * 正确语义：范围外 ≠ 已删除。这类身份必须既不产生隔离动作，也不进入"手机独有"清单。
 */
class SyncPlannerBackupScopeTest {

    private val inScope = "IMG_0001.jpg"
    private val outOfScope = "IMG_0002.jpg"

    private val nas = mapOf(
        Fixtures.identity(inScope) to setOf("Camera/$inScope"),
        Fixtures.identity(outOfScope) to setOf("Camera/$outOfScope")
    )

    @Test
    fun outOfScopeIdentityIsNotQuarantinedOnNas() {
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = nas,
            phoneEntries = listOf(Fixtures.phone(inScope), Fixtures.phone(outOfScope))
        )
        // 手机上只看到范围内的那一张；另一张"消失"了，但它其实是范围外。
        val observed = Fixtures.observed(
            nasPathsByIdentity = nas,
            phoneEntries = listOf(Fixtures.phone(inScope)),
            outOfScope = setOf(Fixtures.identity(outOfScope))
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertEquals(
            "范围外的身份一条隔离动作都不该有",
            0,
            plan.actions.count { it is SyncAction.MirrorPhoneDeletionToNas }
        )
        assertTrue(plan.actions.none { it is SyncAction.HoldForBulkGate })
    }

    /** 对照：真的在范围内删掉时，仍然必须隔离 —— 别把这条修复做成"永不同步删除"。 */
    @Test
    fun inScopeDeletionStillQuarantines() {
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = nas,
            phoneEntries = listOf(Fixtures.phone(inScope), Fixtures.phone(outOfScope))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = nas,
            phoneEntries = emptyList(),
            outOfScope = emptySet()
        )

        val plan = SyncPlanner.plan(baseline, observed, Fixtures.phoneMirroring())

        assertEquals(
            "两张都在范围内消失时都要隔离",
            2,
            plan.actions.count { it is SyncAction.MirrorPhoneDeletionToNas }
        )
    }
}
