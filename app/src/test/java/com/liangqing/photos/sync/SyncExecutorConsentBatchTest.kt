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
 * 一轮里承诺"待你确认"的手机条目，必须真的都在同一个系统弹窗里。
 *
 * `MediaStorePhoneDeleter` 只有一个 `pendingIntentSender` 字段：逐个身份调用 `moveToTrash`
 * 会把前一个覆盖掉，于是界面报"待确认 N 项"而用户点确认后只处理最后一个身份 —— 剩下的
 * 几百项既没进回收站，也没有第二个入口。
 */
class SyncExecutorConsentBatchTest {

    private class RecordingPhone : PhoneMediaDeleter {
        val requests = mutableListOf<List<String>>()
        var outcome: PhoneDeletion = PhoneDeletion.NeedsUserConsent

        override suspend fun moveToTrash(uris: List<String>): PhoneDeletion {
            requests += uris
            return outcome
        }
    }

    private class NoopNas : NasClient {
        override suspend fun listDirectory(path: NasPath) = DirListing.NotFound
        override suspend fun delete(path: NasPath): NasOutcome = NasOutcome.Success
        override suspend fun move(source: NasPath, destination: NasPath): NasOutcome = NasOutcome.Success
        override suspend fun createCollection(path: NasPath) = NasOutcome.Success
        override suspend fun ensureCollection(path: NasPath): NasOutcome = NasOutcome.Success
        override suspend fun capabilities(probePath: NasPath) = NasCapabilities(true, true, "fake")
        override fun close() = Unit
    }

    private class SilentLedger : ExecutionLedger {
        override suspend fun markPendingConfirmed(identity: Identity) = Unit
        override suspend fun commitObserved(observed: ObservedState) = true
    }

    private val root = NasPath.of("/sata11-acct/网盘备份/手机/diting/diting相册备份")

    @Test
    fun everyPhoneUriPromisedThisRoundRidesOneConsentRequest() = runBlocking {
        val phone = RecordingPhone()
        val actions = (1..3).map { index ->
            SyncAction.MirrorNasDeletionToPhone(
                Fixtures.identity("IMG_$index.jpg"),
                listOf("content://media/$index", "content://media/$index-copy")
            )
        }
        val observed = Fixtures.observed(
            nasPathsByIdentity = emptyMap(),
            phoneEntries = actions.flatMap { action -> action.phoneUris.map { Fixtures.phone("IMG_x.jpg", uri = it) } }
        )

        val report = SyncExecutor(
            NoopNas(), phone, SilentLedger(), root, root.child("_q")
        ).execute(SyncPlan(actions, PlanCounts.ZERO, ConfirmationTier.SINGLE, null), observed)

        assertEquals("整轮只能发起一个回收站请求", 1, phone.requests.size)
        assertEquals(6, phone.requests.single().size)
        assertEquals(6, report.phoneAwaitingConsent)
    }

    /** 用户直接授权（不弹窗）的路径也要按整批算，并且把扔掉的条目从基线里摘干净。 */
    @Test
    fun grantedBatchTrashesAllOfThemAndDropsEveryUriFromTheBaseline() = runBlocking {
        val phone = RecordingPhone().apply { outcome = PhoneDeletion.Done }
        val a = SyncAction.MirrorNasDeletionToPhone(Fixtures.identity("A.jpg"), listOf("content://media/a"))
        val b = SyncAction.MirrorNasDeletionToPhone(Fixtures.identity("B.jpg"), listOf("content://media/b"))
        val observed = Fixtures.observed(
            phoneEntries = listOf(Fixtures.phone("A.jpg", uri = "content://media/a"), Fixtures.phone("B.jpg", uri = "content://media/b"))
        )

        val ledger = object : ExecutionLedger {
            var committed: ObservedState? = null
            override suspend fun markPendingConfirmed(identity: Identity) = Unit
            override suspend fun commitObserved(observed: ObservedState): Boolean {
                committed = observed
                return true
            }
        }

        val report = SyncExecutor(
            NoopNas(), phone, ledger, root, root.child("_q")
        ).execute(SyncPlan(listOf(a, b), PlanCounts.ZERO, ConfirmationTier.SINGLE, null), observed)

        assertEquals(2, report.phoneEntriesTrashed)
        assertEquals(0, report.phoneAwaitingConsent)
        assertEquals(1, phone.requests.size)
        assertTrue("扔成功的要从手机侧基线里去掉", ledger.committed!!.phoneByIdentity.isEmpty())
    }

    /** 一批里有一个坏 URI 只可能整批失败，但不能谎报成功。 */
    @Test
    fun failedBatchReportsTheWholePromisedCountAsFailed() = runBlocking {
        val phone = RecordingPhone().apply { outcome = PhoneDeletion.Failed("IllegalArgumentException") }
        val actions = (1..2).map { SyncAction.MirrorNasDeletionToPhone(Fixtures.identity("IMG_$it.jpg"), listOf("content://media/$it")) }

        val report = SyncExecutor(
            NoopNas(), phone, SilentLedger(), root, root.child("_q")
        ).execute(SyncPlan(actions, PlanCounts.ZERO, ConfirmationTier.SINGLE, null), Fixtures.observed())

        assertEquals(0, report.phoneEntriesTrashed)
        assertEquals(0, report.phoneAwaitingConsent)
        assertEquals(1, report.phoneFailures.size)
    }
}
