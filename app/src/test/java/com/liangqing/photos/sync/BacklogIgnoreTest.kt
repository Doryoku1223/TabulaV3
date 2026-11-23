package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 忽略名单：历史累积里必然有一批"我就是要留着"的差异。
 * 没有它，4380 项只能一页页翻，而且每次重扫都要从头再看一遍。
 */
class BacklogIgnoreTest {

    private fun observed(nas: List<String>, phone: List<String>) = Fixtures.observed(
        nasPathsByIdentity = Fixtures.nasPaths(nas),
        phoneEntries = phone.map { Fixtures.phone(it) }
    )

    @Test
    fun ignoredNasOnlyDisappearsFromTheList() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        assertEquals(1, full.nasOnly.size)

        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )
        assertTrue("被忽略的身份不再列出", filtered.nasOnly.isEmpty())
    }

    @Test
    fun ignoredPhoneOnlyDisappearsFromTheList() {
        val observed = observed(nas = listOf("a.jpg"), phone = listOf("a.jpg", "b.jpg"))
        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )
        assertTrue(filtered.phoneOnly.isEmpty())
        assertEquals(0, filtered.phoneOnly.size)
    }

    /** 忽略只影响"要不要列出来"，不影响对齐统计 —— 匹配率不能被忽略名单美化。 */
    @Test
    fun ignoreDoesNotChangeAlignedCounts() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val filtered = BacklogPlanner.analyze(
            observed,
            Fixtures.phoneOnly(),
            ignored = setOf(Fixtures.identity("b.jpg").key)
        )

        assertEquals(full.alignedCount, filtered.alignedCount)
        assertEquals(full.nasTotal, filtered.nasTotal)
        assertEquals(full.phoneTotal, filtered.phoneTotal)
    }

    @Test
    fun emptyIgnoreListChangesNothing() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val filtered = BacklogPlanner.analyze(observed, Fixtures.phoneOnly(), ignored = emptySet())

        assertEquals(full.nasOnly.size, filtered.nasOnly.size)
    }

    /**
     * r304：缓存态（`restoreCachedBacklog` 造的 Planned，`proposed == null`）没有 `observed`，
     * 忽略只能对现有报告做过滤。这条钉住「过滤口径与 analyze 的 ignored 一致」。
     */
    @Test
    fun hidingIgnoredFiltersExistingReportWithoutReplanning() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg", "c.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        assertEquals(2, full.nasOnly.size)

        val hidden = full.hidingIgnored(setOf(Fixtures.identity("b.jpg").key))

        assertEquals(1, hidden.nasOnly.size)
        // 对齐统计不许被忽略名单美化（与 analyze 那条同口径）。
        assertEquals(full.alignedCount, hidden.alignedCount)
        assertEquals(full.nasTotal, hidden.nasTotal)
        assertEquals(full.phoneTotal, hidden.phoneTotal)
    }

    // r310：NAS 隔离成功后 currentBacklog 首读 proposed?.backlog，
    // 不就地摘除就还是老清单（与 r304 忽略同源）。
    @Test
    fun hidingQuarantinedNasRemovesOnlyNasSideEntries() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg", "c.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        assertEquals(2, full.nasOnly.size)

        val hidden = full.hidingQuarantinedNas(setOf(Fixtures.identity("b.jpg").key))

        assertEquals(1, hidden.nasOnly.size)
        // 隔离不动手机侧，也不许美化对齐统计。
        assertEquals(full.phoneOnly, hidden.phoneOnly)
        assertEquals(full.phoneOnlyCount, hidden.phoneOnlyCount)
        assertEquals(full.alignedCount, hidden.alignedCount)
        assertEquals(full.nasTotal, hidden.nasTotal)
        assertEquals(full.phoneTotal, hidden.phoneTotal)
    }

    @Test
    fun hidingQuarantinedNasKeepsReportWhenNothingMatches() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())

        assertSame(full, full.hidingQuarantinedNas(emptySet()))
        assertEquals(full, full.hidingQuarantinedNas(setOf(Fixtures.identity("zzz.jpg").key)))
    }

    /**
     * r762（用户报障「撤销后在 NAS 独有里面也没有」）：撤销隔离必须把条目并回清单。
     * 文件搬回去了、清单却停在「已经搬走」，用户看到的就是「隔离区里没了，NAS 独有里也没有」。
     */
    @Test
    fun restoringQuarantinedPutsTheEntryBack() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg", "c.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val key = Fixtures.identity("b.jpg").key

        // 与 NasSyncViewModel.rememberForUndo 同口径：只留这一批 key 对应的条目。
        val removed = full.copy(
            nasOnly = full.nasOnly.filter { it.identity.key == key },
            phoneOnly = emptyList(),
            phoneOnlyCount = 0
        )
        val hidden = full.hidingQuarantinedNas(setOf(key))
        assertEquals(1, hidden.nasOnly.size)

        val restored = hidden.restoringQuarantined(removed)
        assertEquals(2, restored.nasOnly.size)
        assertTrue("缩回来的那一条要重新出现", restored.nasOnly.any { it.identity.key == key })
        // 对齐统计与手机侧一概不动。
        assertEquals(full.phoneOnly, restored.phoneOnly)
        assertEquals(full.alignedCount, restored.alignedCount)
    }

    /** 已经在清单里的条目不能加出重影（重复点撤销 / 又扫了一轮）。 */
    @Test
    fun restoringQuarantinedKeepsReportWhenEntryAlreadyThere() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val key = Fixtures.identity("b.jpg").key
        val removed = full.copy(nasOnly = full.nasOnly.filter { it.identity.key == key })

        assertSame(full, full.restoringQuarantined(removed))
        assertSame(full, full.restoringQuarantined(full.copy(nasOnly = emptyList())))
    }

    /**
     * r763：隔离区「还原」成功后立刻并回 NAS 独有清单（以前要等下一轮自动扫描，15 分钟节流）。
     */
    @Test
    fun restoringQuarantinedNasPutsTheEntryBackImmediately() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())
        val b = full.nasOnly.first()
        val emptied = full.hidingQuarantinedNas(setOf(b.identity.key))
        assertTrue(emptied.nasOnly.isEmpty())

        val restored = emptied.restoringQuarantinedNas(listOf(b))
        assertEquals(1, restored.nasOnly.size)
        assertEquals(b.identity.key, restored.nasOnly.first().identity.key)
        // 已经在清单里 / 重复还原 / 空入参：原样返回，不能加出重影。
        assertSame(full, full.restoringQuarantinedNas(listOf(b)))
        assertSame(full, full.restoringQuarantinedNas(emptyList()))
        assertSame(restored, restored.restoringQuarantinedNas(listOf(b)))
    }

    @Test
    fun hidingIgnoredKeepsReportWhenNothingMatches() {
        val observed = observed(nas = listOf("a.jpg", "b.jpg"), phone = listOf("a.jpg"))
        val full = BacklogPlanner.analyze(observed, Fixtures.phoneOnly())

        assertEquals(full, full.hidingIgnored(setOf(Fixtures.identity("zzz.jpg").key)))
        assertEquals(full, full.hidingIgnored(emptySet()))
    }
}
