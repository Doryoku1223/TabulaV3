package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuarantinePathsTest {

    private val photosRoot = NasPath.of("/sata11-acct/网盘备份/手机/diting/diting相册备份")
    private val quarantineRoot = photosRoot.child("_liangqing_quarantine")

    private fun originalOf(quarantineRelative: String) =
        QuarantinePaths.originalOf(quarantineRoot.child(quarantineRelative), photosRoot, quarantineRoot)

    @Test
    fun restoresUnderASubDirectory() {
        assertEquals(
            "${photosRoot.value}/Camera/IMG_1.jpg",
            originalOf("2026-10/Camera/IMG_1.jpg")?.value
        )
    }

    /** 备份根下直接散落的文件，隔离路径里只有一层月份，还原也必须落在根下。 */
    @Test
    fun restoresFileSittingDirectlyUnderThePhotosRoot() {
        assertEquals(
            "${photosRoot.value}/IMG_2.jpg",
            originalOf("2026-10/IMG_2.jpg")?.value
        )
    }

    @Test
    fun preservesDirectoryCaseBecauseTheShareIsCaseSensitive() {
        assertEquals("${photosRoot.value}/camera/x.jpg", originalOf("2026-10/camera/x.jpg")?.value)
        assertEquals("${photosRoot.value}/Camera/x.jpg", originalOf("2026-10/Camera/x.jpg")?.value)
    }

    @Test
    fun restoresDeeplyNestedRelativePath() {
        assertEquals(
            "${photosRoot.value}/DCIM/2023-04/a b.jpg",
            originalOf("2026-10/DCIM/2023-04/a b.jpg")?.value
        )
    }

    @Test
    fun rejectsPathOutsideTheQuarantine() {
        assertNull(
            QuarantinePaths.originalOf(photosRoot.child("Camera/IMG_1.jpg"), photosRoot, quarantineRoot)
        )
    }

    @Test
    fun rejectsMissingOrMalformedMonthSegment() {
        assertNull(originalOf("Camera/IMG_1.jpg"))
        assertNull(originalOf("2026-1/Camera/IMG_1.jpg"))
        assertNull(originalOf("202610/Camera/IMG_1.jpg"))
        assertNull(originalOf("october-2026/Camera/IMG_1.jpg"))
    }

    /** 只有月份、没有文件名：还原目标会是目录本身，必须拒绝。 */
    @Test
    fun rejectsMonthOnlyPath() {
        assertNull(originalOf("2026-10"))
    }

    @Test
    fun rejectsTraversalAndEmptySegments() {
        assertNull(originalOf("2026-10/../Camera/IMG_1.jpg"))
        assertNull(originalOf("2026-10/./Camera/IMG_1.jpg"))
        assertNull(originalOf("2026-10//Camera/IMG_1.jpg"))
    }

    @Test
    fun monthOfReportsTheProcessingBatch() {
        assertEquals(
            "2026-10",
            QuarantinePaths.monthOf(quarantineRoot.child("2026-10/Camera/IMG_1.jpg"), quarantineRoot)
        )
        assertNull(QuarantinePaths.monthOf(photosRoot.child("Camera/IMG_1.jpg"), quarantineRoot))
    }
}
