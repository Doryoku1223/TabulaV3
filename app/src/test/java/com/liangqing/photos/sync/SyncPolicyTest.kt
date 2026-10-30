package com.liangqing.photos.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SyncPolicyTest {

    @Test
    fun phoneToNasMirroringIsOffByDefault() {
        assertEquals(PhoneDeletePolicy.PHONE_ONLY, SyncPolicy.default().phoneDelete)
    }

    @Test
    fun nasToPhoneMirroringIsOnByDefault() {
        assertEquals(NasDeletePolicy.MIRROR, SyncPolicy.default().nasDelete)
    }

    @Test
    fun bulkMirrorGateIsClosedByDefault() {
        assertFalse(SyncPolicy.default().allowBulkMirror)
    }

    @Test
    fun scaleCircuitBreakerMatchesSpecThresholds() {
        val policy = SyncPolicy.default()

        assertEquals(0.05f, policy.scaleRatio, 0.0001f)
        assertEquals(300, policy.scaleCap)
    }

    @Test
    fun scaleBreakerHasAnAbsoluteFloorSoTinyLibrariesStillWork() {
        assertEquals(5, SyncPolicy.default().scaleFloor)
    }

    @Test
    fun galleryConfirmationTiersMatchSpecThresholds() {
        val policy = SyncPolicy.default()

        assertEquals(30, policy.gallerySingleConfirmMax)
        assertEquals(300, policy.galleryBulkBlockedAbove)
    }
}
