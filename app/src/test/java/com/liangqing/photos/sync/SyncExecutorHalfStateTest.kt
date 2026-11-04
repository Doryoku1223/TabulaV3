package com.liangqing.photos.sync

import com.liangqing.photos.nas.DirListing
import com.liangqing.photos.nas.NasCapabilities
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasOutcome
import com.liangqing.photos.nas.NasPath
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 一轮里只有一部分 NAS 副本搬成功时的后果。
 *
 * 隔离区的绝对路径被扫描器排除（`NasSyncViewModel` 的 `excludedPrefixes`），所以"已经搬进隔离区"
 * 在下一轮读起来就是"NAS 上消失了"。基线如果因为别处失败而整轮不提交，就会继续声称那个副本还在
 * NAS 原位 —— 差集于是凭空造出一条"NAS 删除"，而手机侧只要这时还读得到原件（用户从回收站还原、
 * MediaStore 上一轮没索引到），就会被扔进回收站。
 */
class SyncExecutorHalfStateTest {

    private val photosRoot = NasPath.of("/sata11-acct/网盘备份/手机/diting/diting相册备份")
    private val quarantineRoot = photosRoot.child("_liangqing_quarantine")

    private class RecordingNas : NasClient {
        val moves = mutableListOf<String>()
        val failFor = mutableSetOf<String>()

        override suspend fun listDirectory(path: NasPath) = DirListing.NotFound
        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success

        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome {
            if (source.value in failFor) return NasOutcome.Failed(1, "MOVE 500")
            moves += source.value
            return NasOutcome.Success
        }

        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath): NasOutcome = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private class NoopPhone : PhoneMediaDeleter {
        override suspend fun moveToTrash(uris: List<String>): PhoneDeletion = PhoneDeletion.Done
    }

    private class CapturingLedger : ExecutionLedger {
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

    private fun path(name: String) = "${photosRoot.value}/Camera/$name"

    private val mirrorBoth = Fixtures.noGalleryGates(
        Fixtures.noScaleBreaker(
            SyncPolicy.default().copy(
                phoneDelete = PhoneDeletePolicy.MIRROR,
                nasDelete = NasDeletePolicy.MIRROR
            )
        )
    )

    @Test
    fun copiesThatReallyMovedAreRecordedEvenWhenOtherCopiesFail() = runBlocking {
        val nas = RecordingNas()
        val ledger = CapturingLedger()
        val ok = Fixtures.identity("IMG_ok.jpg")
        val flaky = Fixtures.identity("IMG_flaky.jpg")
        val okPath = path("IMG_ok.jpg")
        val flakyPath = path("IMG_flaky.jpg")
        nas.failFor += flakyPath

        val observed = Fixtures.observed(nasPathsByIdentity = mapOf(ok to setOf(okPath), flaky to setOf(flakyPath)))
        val plan = SyncPlan(
            listOf(
                SyncAction.MirrorPhoneDeletionToNas(ok, listOf(okPath), DeletionSource.GALLERY_OR_OTHER),
                SyncAction.MirrorPhoneDeletionToNas(flaky, listOf(flakyPath), DeletionSource.GALLERY_OR_OTHER)
            ),
            PlanCounts.ZERO, ConfirmationTier.SINGLE, null
        )

        val report = SyncExecutor(nas, NoopPhone(), ledger, photosRoot, quarantineRoot)
            .execute(plan, observed)

        assertEquals(1, report.nasPathsMoved)
        assertEquals(1, report.nasFailures.size)
        assertEquals("一处失败不能把另一处已经发生的事实也扣掉", 1, ledger.commitCalls)
        val committed = ledger.committed!!
        assertTrue(
            "已经搬进隔离区的副本必须从基线里去掉，否则下轮读成「NAS 消失」",
            ok !in committed.nasPathsByIdentity
        )
        assertEquals(
            "搬失败的那处仍在原位，基线要保留它，下轮才会重试",
            setOf(flakyPath),
            committed.nasPathsByIdentity[flaky]
        )
    }

    /** 端到端：半提交的那轮之后，用户还原了手机原件，它不该再被当成 NAS 删除而扔掉。 */
    @Test
    fun restoredPhoneOriginalSurvivesAPartiallyCommittedRound() = runBlocking {
        val ok = Fixtures.identity("IMG_ok.jpg")
        val flaky = Fixtures.identity("IMG_flaky.jpg")
        val okPath = path("IMG_ok.jpg")
        val flakyPath = path("IMG_flaky.jpg")

        val baseline = Fixtures.baseline(
            nasPathsByIdentity = mapOf(ok to setOf(okPath), flaky to setOf(flakyPath)),
            phoneEntries = Fixtures.phones(listOf("IMG_ok.jpg", "IMG_flaky.jpg"))
        )
        // 第一轮：用户在相册里删了这两张，NAS 副本还在 → 该隔离。
        val roundOne = Fixtures.observed(
            nasPathsByIdentity = mapOf(ok to setOf(okPath), flaky to setOf(flakyPath)),
            phoneEntries = emptyList(),
            scanId = 1L
        )

        val nas = RecordingNas().apply { failFor += flakyPath }
        val ledger = CapturingLedger()
        val plan = SyncPlanner.plan(baseline, roundOne, mirrorBoth)

        SyncExecutor(nas, NoopPhone(), ledger, photosRoot, quarantineRoot)
            .execute(plan, roundOne)

        // 基线 = 执行器提交的那份；没提交就还是上一轮的旧基线（真实数据库语义）。
        val persisted = ledger.committed
        val baselineAfterRound = persisted?.let {
            Fixtures.baseline(nasPathsByIdentity = it.nasPathsByIdentity, phoneEntries = it.phoneByIdentity.values.flatten())
        } ?: baseline

        // 第二轮：隔离区被扫描器排除 → IMG_ok 在 NAS 上"消失"；用户此时把手机原件还原了。
        val roundTwo = Fixtures.observed(
            nasPathsByIdentity = mapOf(flaky to setOf(flakyPath)),
            phoneEntries = listOf(Fixtures.phone("IMG_ok.jpg", uri = "content://media/restored/IMG_ok.jpg")),
            scanId = 2L
        )

        val next = SyncPlanner.plan(baselineAfterRound, roundTwo, mirrorBoth)

        assertTrue(
            "不该出现「NAS 删了 → 手机也扔」的动作，实际计划 ${next.actions}",
            next.actions.filterIsInstance<SyncAction.MirrorNasDeletionToPhone>().isEmpty()
        )
    }

    /** 全失败的一轮没有副作用：基线写回同一份观测，等于什么都没发生，不必锁死。 */
    @Test
    fun roundWhereNothingMovedStillCommitsTruthfully() = runBlocking {
        val flaky = Fixtures.identity("IMG_flaky.jpg")
        val flakyPath = path("IMG_flaky.jpg")
        val nas = RecordingNas().apply { failFor += flakyPath }
        val ledger = CapturingLedger()
        val observed = Fixtures.observed(nasPathsByIdentity = mapOf(flaky to setOf(flakyPath)))

        val report = SyncExecutor(nas, NoopPhone(), ledger, photosRoot, quarantineRoot).execute(
            SyncPlan(
                listOf(SyncAction.MirrorPhoneDeletionToNas(flaky, listOf(flakyPath), DeletionSource.GALLERY_OR_OTHER)),
                PlanCounts.ZERO, ConfirmationTier.SINGLE, null
            ),
            observed
        )

        assertEquals(1, report.nasFailures.size)
        assertEquals(0, report.nasPathsMoved)
        assertEquals(1, ledger.commitCalls)
        assertEquals("什么都没搬走时，提交的就是本轮观测本身，不撒谎", setOf(flakyPath), ledger.committed!!.nasPathsByIdentity[flaky])
        assertTrue("失败的副本不能被记成已确认", ledger.confirmed.isEmpty())
    }
}
