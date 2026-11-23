package com.liangqing.photos.sync

import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncExecutorTest {

    private val photosRoot = NasPath.of("/sata11-acct/网盘备份/手机/diting/diting相册备份")
    private val quarantineRoot = photosRoot.child("_liangqing_quarantine")

    private class FakeNasClient : NasClient {
        val moves = mutableListOf<Pair<String, String>>()
        val ensured = mutableListOf<String>()
        val moveOutcomes = mutableMapOf<String, NasOutcome>()
        var failAllEnsures = false

        override suspend fun listDirectory(path: NasPath) = DirListing.NotFound

        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success


        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome {
            val outcome = moveOutcomes[source.value] ?: NasOutcome.Success
            if (outcome is NasOutcome.Success) moves += source.value to destination.value
            return outcome
        }

        override suspend fun createCollection(path: NasPath) = NasOutcome.Success

        override suspend fun ensureCollection(path: NasPath): NasOutcome {
            ensured += path.value
            return if (failAllEnsures) NasOutcome.Failed(1, "MKCOL 409") else NasOutcome.Success
        }

        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private class FakePhone : PhoneMediaDeleter {
        val requests = mutableListOf<List<String>>()
        var outcome: PhoneDeletion = PhoneDeletion.Done

        override suspend fun moveToTrash(uris: List<String>): PhoneDeletion {
            requests += uris
            return outcome
        }
    }

    private class FakeLedger : ExecutionLedger {
        val confirmed = mutableListOf<String>()
        var committed: ObservedState? = null
        var commitCalls = 0

        override suspend fun markPendingConfirmed(identity: Identity) {
            confirmed += identity.key
        }

        override suspend fun commitObserved(observed: ObservedState): Boolean {
            commitCalls++
            committed = observed
            return true
        }
    }

    private fun executor(nas: FakeNasClient, phone: FakePhone, ledger: FakeLedger) =
        SyncExecutor(nas, phone, ledger, photosRoot, quarantineRoot)

    private fun identity(name: String, size: Long = 100L) = Identities.of(name, size)

    private fun observedWith(
        nas: Map<Identity, Set<String>>,
        phones: List<PhoneEntry> = emptyList()
    ) = ObservedState(ScanRun(7L, complete = true), nas, phones.groupBy { it.identity })

    @Test
    fun culledPhotoIsMovedIntoDatedQuarantineMirrorOfItsOriginalPath() = runBlocking {
        val nas = FakeNasClient()
        val identity = identity("IMG_1.jpg")
        val source = "${photosRoot.value}/Camera/IMG_1.jpg"
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity, listOf(source), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        val report = executor(nas, FakePhone(), FakeLedger()).execute(plan, observedWith(mapOf(identity to setOf(source))))

        assertEquals(1, report.nasPathsMoved)
        val destination = nas.moves.single().second
        assertTrue(destination, destination.startsWith("${quarantineRoot.value}/"))
        assertTrue(destination, destination.endsWith("/Camera/IMG_1.jpg"))
        Regex(".*/_liangqing_quarantine/\\d{4}-\\d{2}/Camera/IMG_1\\.jpg").let { re ->
            assertTrue("隔离路径应形如 …/_liangqing_quarantine/YYYY-MM/Camera/IMG_1.jpg，实际 $destination", re.matches(destination))
        }
    }

    @Test
    fun everyCopyOfAnIdentityMustMoveBeforeItIsDroppedFromTheIndex() = runBlocking {
        val nas = FakeNasClient()
        val identity = identity("MVIMG_1.jpg", 7_000_000L)
        val loose = "${photosRoot.value}/Camera/MVIMG_1.jpg"
        val dated = "${photosRoot.value}/Camera/2023-04/MVIMG_1.jpg"
        val ledger = FakeLedger()
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity, listOf(loose, dated), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        val report = executor(nas, FakePhone(), ledger)
            .execute(plan, observedWith(mapOf(identity to setOf(loose, dated))))

        assertEquals(2, nas.moves.size)
        assertEquals(2, report.nasPathsMoved)
        assertEquals(1, report.identitiesQuarantinedOnNas)
        assertTrue(
            "两个副本都移走之后，该身份必须从新基线里整个摘掉",
            ledger.committed!!.nasPathsByIdentity.isEmpty()
        )
    }

    @Test
    fun partialMoveFailureKeepsTheLedgerUnconfirmedButRecordsTheCopyThatReallyMoved() = runBlocking {
        val nas = FakeNasClient()
        val identity = identity("MVIMG_1.jpg")
        val loose = "${photosRoot.value}/Camera/MVIMG_1.jpg"
        val dated = "${photosRoot.value}/Camera/2023-04/MVIMG_1.jpg"
        nas.moveOutcomes[dated] = NasOutcome.Failed(1, "MOVE 404")
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity, listOf(loose, dated), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )
        val ledger = FakeLedger()

        val report = executor(nas, FakePhone(), ledger)
            .execute(plan, observedWith(mapOf(identity to setOf(loose, dated))))

        assertEquals(1, report.nasPathsMoved)
        assertEquals(1, report.nasFailures.size)
        assertTrue("有失败就不确认账本，下次启动继续补做", ledger.confirmed.isEmpty())
        assertEquals("搬走的那处已成事实，基线要写下来", 1, ledger.commitCalls)
        assertEquals(
            "没搬走的那处仍留在原位，下轮账本会带着它继续补做",
            setOf(dated),
            ledger.committed!!.nasPathsByIdentity.getValue(identity)
        )
    }

    @Test
    fun committedBaselineDropsThePathsThatWereActuallyQuarantined() = runBlocking {
        val nas = FakeNasClient()
        val identity = identity("IMG_1.jpg")
        val source = "${photosRoot.value}/Camera/IMG_1.jpg"
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity, listOf(source), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )
        val ledger = FakeLedger()

        executor(nas, FakePhone(), ledger)
            .execute(plan, observedWith(mapOf(identity to setOf(source))))

        assertEquals(true, ledger.commitCalls == 1)
        assertTrue(
            "隔离成功的身份必须从新基线里移除，否则下轮会把它当成 NAS 新增",
            ledger.committed!!.nasPathsByIdentity.isEmpty()
        )
        assertEquals(listOf(identity.key), ledger.confirmed)
    }

    @Test
    fun selfCausedPhoneTrashIsNotPresentedAsAnUnknownDeletionNextRound() = runBlocking {
        val identity = identity("IMG_9.jpg")
        val source = "${photosRoot.value}/Camera/IMG_9.jpg"
        val phone = FakePhone()
        val ledger = FakeLedger()
        val plan = SyncPlan(
            listOf(SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://media/9"))),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        executor(FakeNasClient(), phone, ledger)
            .execute(plan, observedWith(mapOf(identity to setOf(source)), listOf(Fixtures.phone("IMG_9.jpg", uri = "content://media/9"))))

        assertEquals(listOf("content://media/9"), phone.requests.single())
        assertTrue(
            "我们自己扔进回收站的条目必须从提交的新基线里去掉，不能被下轮读成用户删的",
            ledger.committed!!.phoneByIdentity.isEmpty()
        )
    }

    @Test
    fun consentPendingKeepsEntriesInTheBaselineAndDoesNotBlockCommit() = runBlocking {
        val identity = identity("IMG_9.jpg")
        val phone = FakePhone().apply { outcome = PhoneDeletion.NeedsUserConsent }
        val ledger = FakeLedger()
        val plan = SyncPlan(
            listOf(SyncAction.MirrorNasDeletionToPhone(identity, listOf("content://media/9"))),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        val report = executor(FakeNasClient(), phone, ledger).execute(
            plan,
            observedWith(mapOf(identity to setOf("${photosRoot.value}/Camera/IMG_9.jpg")), listOf(Fixtures.phone("IMG_9.jpg", uri = "content://media/9")))
        )

        assertEquals(1, report.phoneAwaitingConsent)
        assertEquals(0, report.phoneEntriesTrashed)
        assertEquals("等授权不是失败，基线照常提交", 1, ledger.commitCalls)
        assertEquals(1, ledger.committed!!.phoneByIdentity.size)
    }

    @Test
    fun abortedPlanTouchesNothing() = runBlocking {
        val nas = FakeNasClient()
        val phone = FakePhone()
        val ledger = FakeLedger()
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity("IMG_1.jpg"), listOf("x"), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.NONE, AbortReason.INCOMPLETE_SCAN
        )

        val report = executor(nas, phone, ledger).execute(plan, observedWith(emptyMap()))

        assertTrue(nas.moves.isEmpty())
        assertTrue(phone.requests.isEmpty())
        assertEquals(0, ledger.commitCalls)
        assertEquals(false, report.baselineCommitted)
    }

    /**
     * rebase 的全部价值在于"它能提交"：熔断的普通计划提交不了，于是每一轮都重算出同一批消失、
     * 再次熔断，工具永久锁死。这条测试把出口钉住。
     */
    @Test
    fun rebaseOnlyPlanCommitsBaselineAndTouchesNothing() = runBlocking {
        val nas = FakeNasClient()
        val phone = FakePhone()
        val ledger = FakeLedger()
        val gone = identity("IMG_gone.jpg")
        val staying = identity("IMG_stay.jpg")
        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(
                gone to setOf("${photosRoot.value}/Camera/IMG_gone.jpg"),
                staying to setOf("${photosRoot.value}/Camera/IMG_stay.jpg")
            ),
            phoneEntries = Fixtures.phones(listOf("IMG_gone.jpg", "IMG_stay.jpg"))
        )
        val observed = Fixtures.observed(
            nasPathsByIdentity = mapOf(staying to setOf("${photosRoot.value}/Camera/IMG_stay.jpg")),
            phoneEntries = Fixtures.phones(listOf("IMG_stay.jpg"))
        )

        val plan = SyncPlanner.planRebase(baseline, observed)
        val report = executor(nas, phone, ledger).execute(plan, observed)

        assertTrue("rebase 不得 MOVE 任何 NAS 文件", nas.moves.isEmpty())
        assertTrue("rebase 不得碰手机", phone.requests.isEmpty())
        assertEquals(1, ledger.commitCalls)
        assertEquals(true, report.baselineCommitted)
        assertEquals(
            "被承认消失的那项要真正从基线里去掉，否则下一轮还会算出它",
            setOf(staying),
            ledger.committed!!.nasPathsByIdentity.keys
        )
    }

    /** 积压清理与镜像删除的唯一区别：账本里没有它的待确认记录，绝不能顺手 confirm 掉别的条目。 */
    @Test
    fun backlogQuarantineMovesEveryCopyAndNeverTouchesTheLedger() = runBlocking {
        val nas = FakeNasClient()
        val phone = FakePhone()
        val ledger = FakeLedger()
        val identity = identity("MVIMG_1.jpg")
        val topCopy = "${photosRoot.value}/Camera/MVIMG_1.jpg"
        val monthCopy = "${photosRoot.value}/Camera/2023-04/MVIMG_1.jpg"
        val plan = SyncPlan(
            listOf(SyncAction.QuarantineBacklog(identity, listOf(topCopy, monthCopy))),
            PlanCounts.ZERO.copy(backlog = 1), ConfirmationTier.DOUBLE, null, PlanMode.BACKLOG_CLEANUP
        )

        val report = executor(nas, phone, ledger)
            .execute(plan, observedWith(mapOf(identity to setOf(topCopy, monthCopy))))

        assertEquals(2, report.nasPathsMoved)
        assertEquals(1, report.identitiesQuarantinedOnNas)
        assertTrue("积压清理不碰手机", phone.requests.isEmpty())
        assertTrue("不该去 confirm 任何账本条目", ledger.confirmed.isEmpty())
        assertTrue(
            "两处副本都搬走后，该身份要从基线里彻底消失",
            ledger.committed!!.nasPathsByIdentity.isEmpty()
        )
        assertTrue(nas.moves.all { it.second.startsWith(quarantineRoot.value) })
        assertEquals(
            "两处副本各自镜像到隔离区下的不同路径，不能塌成一个",
            listOf("Camera/2023-04/MVIMG_1.jpg", "Camera/MVIMG_1.jpg"),
            nas.moves.map {
                it.second.removePrefix(quarantineRoot.value + "/").substringAfter("/")
            }.sorted()
        )
    }

    /**
     * r760（用户报障「NAS 独有上滑隔离后点撤销，撤销失败」）：执行器必须把真实去向报上来。
     * 以前只有「单份直搬」那条路记了最近一次的原路径，查看器走的批量路一个都没记。
     */
    @Test
    fun backlogQuarantineReportsExactMovesForUndo() = runBlocking {
        val nas = FakeNasClient()
        val identity = identity("IMG_9.jpg")
        val source = "${photosRoot.value}/Camera/IMG_9.jpg"
        val plan = SyncPlan(
            listOf(SyncAction.QuarantineBacklog(identity, listOf(source))),
            PlanCounts.ZERO.copy(backlog = 1), ConfirmationTier.DOUBLE, null, PlanMode.BACKLOG_CLEANUP
        )

        val report = executor(nas, FakePhone(), FakeLedger())
            .execute(plan, observedWith(mapOf(identity to setOf(source))))

        val move = report.nasMoves.single()
        assertEquals(identity.key, move.identityKey)
        assertEquals("撤销要搬回的就是原来那份", source, move.originPath)
        assertEquals("隔离区路径必须是真实 MOVE 的目标", nas.moves.single().second, move.quarantinePath)
        assertTrue(move.quarantinePath.startsWith(quarantineRoot.value))
    }

    @Test
    fun bulkGateHoldsAreReportedWithoutMovingAnything() = runBlocking {
        val held = SyncAction.HoldForBulkGate(identity("IMG_1.jpg"), listOf("${photosRoot.value}/Camera/IMG_1.jpg"))
        val nas = FakeNasClient()
        val ledger = FakeLedger()

        val report = executor(nas, FakePhone(), ledger)
            .execute(SyncPlan(listOf(held), PlanCounts.ZERO, ConfirmationTier.BLOCKED_BY_BULK_GATE, null), observedWith(emptyMap()))

        assertEquals(1, report.heldForBulkGate)
        assertTrue(nas.moves.isEmpty())
        assertEquals("被闸门拦下不影响基线提交，只是本轮不动 NAS", 1, ledger.commitCalls)
    }

    @Test
    fun ensureDirectoryIsCalledOncePerDistinctQuarantineDirectory() = runBlocking {
        val nas = FakeNasClient()
        val month = "${quarantineRoot.value}/"
        val plan = SyncPlan(
            listOf(
                SyncAction.MirrorPhoneDeletionToNas(identity("A.jpg"), listOf("${photosRoot.value}/Camera/A.jpg"), DeletionSource.CULL_SESSION),
                SyncAction.MirrorPhoneDeletionToNas(identity("B.jpg"), listOf("${photosRoot.value}/Camera/B.jpg"), DeletionSource.CULL_SESSION)
            ),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        executor(nas, FakePhone(), FakeLedger()).execute(plan, observedWith(emptyMap()))

        assertEquals("同一隔离目录只建一次", nas.ensured.distinct().size, nas.ensured.size)
        assertTrue(nas.ensured.all { it.startsWith(month) })
    }

    @Test
    fun failedEnsureIsReportedAsNasFailureAndLeavesTheCopyOnItsOriginalPath() = runBlocking {
        val nas = FakeNasClient().apply { failAllEnsures = true }
        val identity = identity("IMG_1.jpg")
        val source = "${photosRoot.value}/Camera/IMG_1.jpg"
        val plan = SyncPlan(
            listOf(SyncAction.MirrorPhoneDeletionToNas(identity, listOf(source), DeletionSource.CULL_SESSION)),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )
        val ledger = FakeLedger()

        val report = executor(nas, FakePhone(), ledger).execute(plan, observedWith(mapOf(identity to setOf(source))))

        assertEquals(0, report.nasPathsMoved)
        assertTrue(nas.moves.isEmpty())
        assertEquals(1, report.nasFailures.size)
        assertEquals("账本不能兑现一个没搬走的副本", 0, ledger.confirmed.size)
        assertEquals("一个文件都没搬动，基线写的就是本轮观测本身，不撒谎", 1, ledger.commitCalls)
        assertEquals(
            "没搬走的副本要留在原位，否则下一轮读成「NAS 消失」并去删手机原件",
            setOf(source),
            ledger.committed!!.nasPathsByIdentity.getValue(identity)
        )
    }
}
