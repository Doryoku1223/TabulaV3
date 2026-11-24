package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r787（用户拍板「用 NAS 侧字节数」）：隔离区**还原**这条路径要把条目并回「NAS 独有」和
 * 「大小不同」两份清单 —— 撤销路径（`restoringQuarantined`）本来两份都回，两条路不一致。
 *
 * 真机场景：隔离区里放回一张 `IMG_1.jpg`（NAS 侧 500 字节），而手机上有同名 600 字节的版本，
 * 它属于「大小不同」。原来还原后只并进 NAS 独有 ⇒ 用户去大小不同页找不到那条。
 */
class RestoreMismatchMergeTest {

    private fun nasOnly(name: String, size: Long, path: String = "/nas/$name") = NasOnlyItem(
        identity = Identities.of(name, size),
        paths = listOf(path),
        sizeBytes = size,
        lastModifiedMillis = 1_000L
    )

    private fun phoneOnly(name: String, size: Long) = PhoneOnlyItem(
        identity = Identities.of(name, size),
        uris = listOf("content://media/external/images/media/1"),
        relativePaths = listOf("DCIM/Camera/"),
        mediaType = MediaType.IMAGE,
        takenAtMillis = 2_000L
    )

    private fun report(
        nas: List<NasOnlyItem> = emptyList(),
        phone: List<PhoneOnlyItem> = emptyList(),
        mismatch: List<SizeMismatchItem> = emptyList()
    ) = BacklogReport(
        nasOnly = nas,
        phoneOnlyCount = phone.size,
        phoneOnly = phone,
        sizeMismatch = mismatch,
        alignedCount = 0,
        phoneTotal = phone.size,
        nasTotal = nas.size,
        block = null
    )

    @Test
    fun `restore also merges into size mismatch when the phone has a same-name copy`() {
        val restored = nasOnly("IMG_1.jpg", 500)
        val phoneCopy = phoneOnly("IMG_1.jpg", 600)

        val merged = report(phone = listOf(phoneCopy)).restoringQuarantinedNas(listOf(restored))

        assertEquals("NAS 独有要并回", 1, merged.nasOnly.size)
        assertEquals("同名不同大小要并回大小不同", 1, merged.sizeMismatch.size)
        val item = merged.sizeMismatch.single()
        assertEquals("IMG_1.jpg", item.displayName)
        assertEquals("身份键用的是 NAS 侧字节数", 500L, item.nasSizeBytes)
        assertEquals("手机侧字节数来自手机那份", 600L, item.phoneSizeBytes)
    }

    @Test
    fun `restore does not invent a mismatch when the phone has no same-name copy`() {
        val merged = report(phone = listOf(phoneOnly("OTHER.jpg", 600)))
            .restoringQuarantinedNas(listOf(nasOnly("IMG_1.jpg", 500)))

        assertEquals(1, merged.nasOnly.size)
        assertTrue("没有同名副本就不该造出大小不同", merged.sizeMismatch.isEmpty())
    }

    @Test
    fun `restore does not duplicate an existing mismatch entry`() {
        val restored = nasOnly("IMG_1.jpg", 500)
        val phoneCopy = phoneOnly("IMG_1.jpg", 600)
        val existing = SizeMismatchDetector.detect(listOf(restored), listOf(phoneCopy))
        assertEquals(1, existing.size)

        // NAS 独有清单里没有它（刚被隔离），但大小不同清单里已经有这一条
        val merged = report(phone = listOf(phoneCopy), mismatch = existing)
            .restoringQuarantinedNas(listOf(restored))

        assertEquals(1, merged.nasOnly.size)
        assertEquals("不许重复添加同一条", 1, merged.sizeMismatch.size)
    }
}
