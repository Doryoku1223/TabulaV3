package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §4.8 历史积压。NAS 侧一直是纯增量备份、两侧从未对齐，所以首次运行时面对的不是"本轮删了什么"
 * 而是一坨既成分歧 —— 它必须用两侧快照对照，绝不能走 vs 基线的差集（基线此时为空，差集即全集）。
 */
class BacklogPlannerTest {

    /**
     * 小样本必然把匹配率打到 0.8 以下（手机侧 2 项只对齐 1 项），所以凡以手机独有清单为被测对象的
     * 用例都把该闸门的阈值调成 0f，让唯一生效的闸门是被测的那一个。闸门本身另有专门用例覆盖。
     */
    private val unblocked = SyncPolicy.default().copy(backlogMinPhoneMatchRate = 0f)

    private fun reportOf(
        nasNames: List<String>,
        phoneNames: List<String>,
        size: Long = 100L,
        complete: Boolean = true,
        policy: SyncPolicy = SyncPolicy.default()
    ): BacklogReport = BacklogPlanner.analyze(
        Fixtures.observed(
            nasPathsByIdentity = nasNames.associate { n -> Identities.of(n, size) to setOf("Camera/$n") },
            phoneEntries = phoneNames.map { Fixtures.phone(it, size = size) },
            complete = complete
        ),
        policy
    )

    @Test
    fun firstRunWithEmptyBaselineStillReportsTheBacklog() {
        val report = reportOf(nasNames = listOf("A.jpg", "B.jpg", "C.jpg"), phoneNames = listOf("A.jpg"))

        assertEquals(2, report.nasOnly.size)
        assertEquals("B.jpg", report.nasOnly[0].identity.key.substringBefore('@'))
        assertEquals(1, report.alignedCount)
        assertEquals(0, report.phoneOnlyCount)
    }

    @Test
    fun multiCopyIdentityListsEveryNasPathSoNoneIsLeftBehind() {
        val nas = mapOf(
            Identities.of("MVIMG_1.jpg", 100L) to setOf("Camera/MVIMG_1.jpg", "Camera/2023-04/MVIMG_1.jpg")
        )

        val report = BacklogPlanner.analyze(
            Fixtures.observed(nasPathsByIdentity = nas, phoneEntries = emptyList()),
            SyncPolicy.default()
        )

        assertEquals(
            "48 组多副本身份必须整体处理，只搬一处等于没搬",
            listOf("Camera/2023-04/MVIMG_1.jpg", "Camera/MVIMG_1.jpg"),
            report.nasOnly.single().paths.sorted()
        )
    }

    @Test
    fun incompleteScanProducesNoCleanableList() {
        val report = reportOf(nasNames = listOf("A.jpg", "B.jpg"), phoneNames = listOf("A.jpg"), complete = false)

        assertEquals(BacklogBlock.SCAN_INCOMPLETE, report.block)
        assertTrue("扫描残缺时凭空造出的'独有'绝不能进可清理清单", report.nasOnly.isEmpty())
        assertFalse(report.canCleanUp)
    }

    /** 最坏的失败模式：没授到照片权限 → 手机侧为空 → 整个 NAS 库看起来都是"手机删掉了"。 */
    @Test
    fun emptyPhoneSideBlocksCleanup() {
        val report = reportOf(nasNames = (1..50).map { "IMG_$it.jpg" }, phoneNames = emptyList())

        assertEquals(BacklogBlock.PHONE_SIDE_EMPTY, report.block)
        assertFalse(report.canCleanUp)
    }

    /** 备份工具若改过文件名，两侧匹配数会塌到 0，此时"NAS 独有"≈ 整个库。 */
    @Test
    fun lowMatchRateBlocksCleanup() {
        val report = reportOf(
            nasNames = (1..100).map { "NAS_$it.jpg" },
            phoneNames = (1..100).map { "PHONE_$it.jpg" }
        )

        assertEquals(0f, report.phoneMatchRate, 0.0001f)
        assertEquals(BacklogBlock.MATCH_RATE_TOO_LOW, report.block)
        assertFalse(report.canCleanUp)
    }

    @Test
    fun healthyMatchRateAllowsCleanup() {
        val nas = (1..100).map { "IMG_$it.jpg" }
        val phone = (1..95).map { "IMG_$it.jpg" } + (1..5).map { "LOST_$it.jpg" }

        val report = reportOf(nasNames = nas, phoneNames = phone)

        assertEquals(0.95f, report.phoneMatchRate, 0.0001f)
        assertNull(report.block)
        assertTrue(report.canCleanUp)
        assertEquals(5, report.nasOnly.size)
    }

    /** 增量备份前提下：手机上有的几乎都该在 NAS 上，所以分母用手机侧而不是 NAS 侧。 */
    @Test
    fun matchRateIsMeasuredAgainstThePhoneSideNotTheNasSide() {
        val report = reportOf(
            nasNames = (1..1000).map { "IMG_$it.jpg" },
            phoneNames = (1..100).map { "IMG_$it.jpg" }
        )

        assertEquals(1.0f, report.phoneMatchRate, 0.0001f)
        assertNull("NAS 比手机多是增量备份的正常形态，不该拦", report.block)
        assertEquals(900, report.nasOnly.size)
    }

    @Test
    fun thresholdIsConfigurableAndBlocksBelowIt() {
        val nas = (1..100).map { "IMG_$it.jpg" }
        val phone = (1..85).map { "IMG_$it.jpg" } + (1..15).map { "NEW_$it.jpg" }

        assertNull(reportOf(nas, phone).block)
        assertEquals(
            BacklogBlock.MATCH_RATE_TOO_LOW,
            reportOf(nas, phone, policy = SyncPolicy.default().copy(backlogMinPhoneMatchRate = 0.9f)).block
        )
    }

    @Test
    fun backlogIsIndependentOfTheDirectionSwitches() {
        val nas = listOf("A.jpg", "B.jpg")
        val phone = listOf("A.jpg")

        val allCombos = PhoneDeletePolicy.values().flatMap { p ->
            NasDeletePolicy.values().map { n -> SyncPolicy.default().copy(phoneDelete = p, nasDelete = n) }
        }

        allCombos.forEach { policy ->
            val report = reportOf(nas, phone, policy = policy)
            assertEquals("积压清单不受方向开关影响：它不是镜像删除，是承认历史", 1, report.nasOnly.size)
        }
    }

    @Test
    fun nasOnlyBytesAreSummedForTheQuarantineSpaceWarning() {
        val report = BacklogPlanner.analyze(
            Fixtures.observed(
                nasPathsByIdentity = mapOf(
                    Identities.of("A.jpg", 5_000L) to setOf("Camera/A.jpg"),
                    Identities.of("B.jpg", 250_000L) to setOf("Camera/B.jpg")
                ),
                phoneEntries = emptyList()
            ),
            SyncPolicy.default()
        )

        assertEquals(255_000L, report.nasOnlyBytes)
    }

    @Test
    fun unparseableIdentitySizeIsNotCountedRatherThanCountedAsZeroNoise() {
        val report = BacklogPlanner.analyze(
            Fixtures.observed(
                nasPathsByIdentity = mapOf(
                    Identity("weird-no-size") to setOf("Camera/x.jpg"),
                    Identities.of("B.jpg", 250L) to setOf("Camera/B.jpg")
                ),
                phoneEntries = emptyList()
            ),
            SyncPolicy.default()
        )

        assertEquals(250L, report.nasOnlyBytes)
        assertEquals(2, report.nasOnly.size)
    }

    /**
     * 手机独有**绝不自动删**，但必须可查看、可勾选手删 —— 用户实测"NAS 里删过的照片手机没跟上"
     * 就落在这堆里，只报一个数字他既没法核对也没法清。
     */
    @Test
    fun phoneOnlyItemsAreListedWithTheirUrisSoTheyCanBePicked() {
        val report = reportOf(
            nasNames = listOf("A.jpg"),
            phoneNames = listOf("A.jpg", "NeverBackedUp.jpg"),
            policy = unblocked
        )

        assertEquals(1, report.phoneOnlyCount)
        val item = report.phoneOnly.single()
        assertEquals("NeverBackedUp.jpg@100", item.identity.key)
        assertTrue(item.uris.single().startsWith("content://"))
        assertEquals(listOf("DCIM/Camera/"), item.relativePaths)
    }

    /** 残缺扫描会把 NAS 侧读少，手机侧因此大面积"看起来独有"。这份清单此刻是可勾选删除的，必须扣住。 */
    @Test
    fun phoneOnlyListIsWithheldWhileTheScanIsIncomplete() {
        val report = reportOf(
            nasNames = listOf("A.jpg"),
            phoneNames = listOf("A.jpg", "B.jpg", "C.jpg"),
            complete = false,
            policy = unblocked
        )

        assertEquals(BacklogBlock.SCAN_INCOMPLETE, report.block)
        assertEquals(2, report.phoneOnlyCount)
        assertTrue("不完整扫描不给可删清单", report.phoneOnly.isEmpty())
    }

    /** 匹配率过低说明身份键大面积失效（备份工具改过名），此时"独有"多半是"其实有，只是认不出"。 */
    @Test
    fun phoneOnlyListIsWithheldWhenTheMatchRateFuseTrips() {
        val report = BacklogPlanner.analyze(
            Fixtures.observed(
                nasPathsByIdentity = Fixtures.nasPaths(listOf("A.jpg")),
                phoneEntries = (1..10).map { Fixtures.phone("P$it.jpg") }
            ),
            SyncPolicy.default()
        )

        assertEquals(BacklogBlock.MATCH_RATE_TOO_LOW, report.block)
        assertTrue(report.phoneOnly.isEmpty())
    }

    /** 回收站里的那份再删一次没有意义；云占位符本机没有文件，删它只会拿不到 URI。 */
    @Test
    fun trashedAndCloudPlaceholderRowsAreNotOfferedForDeletion() {
        val report = BacklogPlanner.analyze(
            Fixtures.observed(
                nasPathsByIdentity = emptyMap(),
                phoneEntries = listOf(
                    Fixtures.phone("InTrash.jpg", isTrashed = true),
                    Fixtures.phone("CloudOnly.jpg", isLocalEntity = false),
                    Fixtures.phone("OnDisk.jpg")
                )
            ),
            unblocked
        )

        assertEquals(3, report.phoneOnlyCount)
        assertEquals(listOf("OnDisk.jpg@100"), report.phoneOnly.map { it.identity.key })
    }

    /** 同一身份在手机上有两行（两处目录各一份）时必须全给，勾一项删一份等于没删干净。 */
    @Test
    fun everyRowOfAPhoneOnlyIdentityIsCollected() {
        val report = BacklogPlanner.analyze(
            Fixtures.observed(
                nasPathsByIdentity = emptyMap(),
                phoneEntries = listOf(
                    Fixtures.phone("TWIN.jpg", uri = "content://media/1", relativePath = "DCIM/Camera/"),
                    Fixtures.phone("TWIN.jpg", uri = "content://media/2", relativePath = "Pictures/Backup/")
                )
            ),
            unblocked
        )

        val item = report.phoneOnly.single()
        assertEquals(listOf("content://media/1", "content://media/2"), item.uris.sorted())
        assertEquals(listOf("DCIM/Camera/", "Pictures/Backup/"), item.relativePaths)
    }
}
