package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class IdentityTest {

    @Test
    fun sameNameAndSameSizeYieldsSameIdentity() {
        val fromNasHref = Identities.of("IMG_20230410_090611.jpg", 7_581_110L)
        val fromMediaStore = Identities.of("IMG_20230410_090611.jpg", 7_581_110L)

        assertEquals(fromNasHref, fromMediaStore)
    }

    @Test
    fun sameNameDifferentSizeYieldsDifferentIdentity() {
        val a = Identities.of("IMG_0001.jpg", 1_000L)
        val b = Identities.of("IMG_0001.jpg", 2_000L)

        assertNotEquals(a, b)
    }

    @Test
    fun nameCaseIsSignificantBecauseTheShareIsCaseSensitive() {
        val upper = Identities.of("IMG_0001.JPG", 1_000L)
        val lower = Identities.of("img_0001.jpg", 1_000L)

        assertNotEquals(upper, lower)
    }

    @Test
    fun directoryIsNotPartOfTheIdentitySoMovesPreserveIdentity() {
        val inMonthFolder = Identities.of("IMG_0001.jpg", 500L)
        val afterFlattening = Identities.of("IMG_0001.jpg", 500L)

        assertEquals(inMonthFolder, afterFlattening)
    }

    @Test
    fun parenthesizedCopySuffixIsADifferentIdentity() {
        val original = Identities.of("20230110161658.JPEG", 3_000L)
        val duplicate = Identities.of("20230110161658 (1).JPEG", 3_000L)

        assertNotEquals(original, duplicate)
    }

    @Test
    fun nonAsciiNamesAreStableAcrossCalls() {
        val a = Identities.of("布丁扫描 页面 1.jpg", 42L)
        val b = Identities.of("布丁扫描 页面 1.jpg", 42L)

        assertEquals(a, b)
    }

    @Test
    fun keyPreservesTheNameVerbatimForDiagnostics() {
        val identity = Identities.of("VID_20241205_130205.mp4", 33_155_713L)

        assertEquals("VID_20241205_130205.mp4@33155713", identity.key)
    }
}
