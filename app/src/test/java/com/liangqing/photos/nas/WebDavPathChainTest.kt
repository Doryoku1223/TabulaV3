package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Test

class WebDavPathChainTest {

    @Test
    fun shareRootAloneNeedsNoAncestors() {
        assertEquals(emptyList<String>(), WebDavNasClient.creatableAncestors(NasPath.of("/sata11-acct")).map { it.value })
    }

    @Test
    fun shareSegmentIsNeverAttemptedBecauseMkcolOnItReturns400() {
        val ancestors = WebDavNasClient.creatableAncestors(NasPath.of("/sata11-acct/_quarantine/2026-10"))
            .map { it.value }

        assertEquals(listOf("/sata11-acct/_quarantine", "/sata11-acct/_quarantine/2026-10"), ancestors)
    }

    @Test
    fun deepestPathIsTheLastAncestorSoCreationOrderIsTopDown() {
        val target = NasPath.of("/sata11-acct/网盘备份/手机/diting/diting相册备份/_liangqing_quarantine/2026-10/Camera")
        val ancestors = WebDavNasClient.creatableAncestors(target).map { it.value }

        assertEquals(7, ancestors.size)
        assertEquals("/sata11-acct/网盘备份", ancestors.first())
        assertEquals(target.value, ancestors.last())
    }

    @Test
    fun relativePathWithSubdirectoriesStillEndsAtTheTarget() {
        val target = NasPath.of("/share/a/b/c")

        assertEquals(listOf("/share/a", "/share/a/b", "/share/a/b/c"), WebDavNasClient.creatableAncestors(target).map { it.value })
    }
}
