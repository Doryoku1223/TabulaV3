package com.liangqing.photos.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「图库 → NAS 清单」四行的构造规则。
 *
 * 两条不能错的地方：
 * 1. 总开关关掉时整段**不出现** —— 一个永远为 0 的入口只会让人以为功能坏了；
 * 2. 熔断生效时前三行仍然**能点进去看**，只是不能动手。把入口一起藏掉，
 *    用户就再也看不到"为什么这轮不能清理"。
 */
class NasGalleryRowsTest {

    @Test
    fun nothingIsShownWhenTheFeatureSwitchIsOff() {
        assertNull(NasGalleryRows.build(enabled = false, nasOnly = 5, phoneOnly = 3, sizeMismatch = 1, quarantine = 7))
    }

    @Test
    fun rowsAppearInAFixedOrderOnceEnabled() {
        val rows = NasGalleryRows.build(enabled = true, nasOnly = 5, phoneOnly = 3, sizeMismatch = 1, quarantine = 7)!!

        assertEquals(
            listOf(
                DeckListKind.NAS_ONLY,
                DeckListKind.PHONE_ONLY,
                DeckListKind.SIZE_MISMATCH,
                // r642：重复副本瓦片排在「大小不同」之后、隔离区之前。
                DeckListKind.NAS_DUPLICATE,
                DeckListKind.QUARANTINE
            ),
            rows.map { it.kind }
        )
        assertEquals(listOf(5, 3, 1, 0, 7), rows.map { it.count })
    }

    /** 熔断只关掉"动手"，不关掉"看"：用户得能点进去读那句解释。 */
    @Test
    fun circuitBreakerBlocksActionsButKeepsTheEntriesVisible() {
        val rows = NasGalleryRows.build(
            enabled = true, nasOnly = 9, phoneOnly = 2, sizeMismatch = 0, quarantine = 0, blocked = true
        )!!

        assertEquals(5, rows.size)
        assertFalse(rows.first { it.kind == DeckListKind.NAS_ONLY }.actionable)
        assertFalse(rows.first { it.kind == DeckListKind.PHONE_ONLY }.actionable)
        assertFalse(rows.first { it.kind == DeckListKind.SIZE_MISMATCH }.actionable)
    }

    /**
     * r642：重复副本与同步差异无关 —— 数据源是上次扫描的快照。熔断时仍可点进去逐项看，
     * 条数与封面各自落在自己那一行。
     */
    @Test
    fun duplicateRowCarriesItsOwnCountAndCoverAndIgnoresTheBreaker() {
        val rows = NasGalleryRows.build(
            enabled = true, nasOnly = 0, phoneOnly = 0, sizeMismatch = 0, quarantine = 0,
            blocked = true,
            duplicateRedundant = 12,
            duplicateCoverPath = "/photos/Camera/a.jpg"
        )!!

        val duplicate = rows.first { it.kind == DeckListKind.NAS_DUPLICATE }
        assertEquals(12, duplicate.count)
        assertEquals("/photos/Camera/a.jpg", duplicate.coverNasPath)
        assertTrue(duplicate.actionable)
    }

    /**
     * 隔离区与积压报告无关：里面的文件在 NAS 上真实存在，没有本轮扫描结论也照样能放回。
     */
    @Test
    fun quarantineRowIsAlwaysActionableEvenWhenBlocked() {
        val rows = NasGalleryRows.build(
            enabled = true, nasOnly = 0, phoneOnly = 0, sizeMismatch = 0, quarantine = 4, blocked = true
        )!!

        assertTrue(rows.first { it.kind == DeckListKind.QUARANTINE }.actionable)
    }

    @Test
    fun cachedCountsAreMarkedAsProvisional() {
        val rows = NasGalleryRows.build(
            enabled = true, nasOnly = 1, phoneOnly = 1, sizeMismatch = 1, quarantine = 1, fromCache = true
        )!!

        assertTrue(rows.first { it.kind == DeckListKind.NAS_ONLY }.fromCache)
    }

    /** 封面跟各自的行走：手机侧给 content://，NAS 侧给远端路径；不传就为 null（退回图标占位）。 */
    @Test
    fun coversLandOnTheirOwnRows() {
        val rows = NasGalleryRows.build(
            enabled = true, nasOnly = 1, phoneOnly = 1, sizeMismatch = 1, quarantine = 1,
            nasOnlyCoverPath = "/photos/nas1.jpg",
            phoneOnlyCoverUri = "content://media/1",
            sizeMismatchCoverUri = "content://media/2",
            quarantineCoverPath = "/photos/_q/1.jpg"
        )!!

        val nasOnly = rows.first { it.kind == DeckListKind.NAS_ONLY }
        val phoneOnly = rows.first { it.kind == DeckListKind.PHONE_ONLY }
        val mismatch = rows.first { it.kind == DeckListKind.SIZE_MISMATCH }
        val quarantine = rows.first { it.kind == DeckListKind.QUARANTINE }

        assertNull(nasOnly.coverLocalUri)
        assertEquals("/photos/nas1.jpg", nasOnly.coverNasPath)
        assertEquals("content://media/1", phoneOnly.coverLocalUri)
        assertNull(phoneOnly.coverNasPath)
        assertEquals("content://media/2", mismatch.coverLocalUri)
        assertEquals("/photos/_q/1.jpg", quarantine.coverNasPath)

        val bare = NasGalleryRows.build(enabled = true, nasOnly = 0, phoneOnly = 0, sizeMismatch = 0, quarantine = 0)!!
        assertTrue(bare.all { it.coverLocalUri == null && it.coverNasPath == null })
    }
}
