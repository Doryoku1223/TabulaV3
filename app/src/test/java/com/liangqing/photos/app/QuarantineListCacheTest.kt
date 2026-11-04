package com.liangqing.photos.app

import com.liangqing.photos.nas.QuarantineListing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuarantineListCacheTest {

    private fun listing() = QuarantineListing(emptyList(), emptyList())

    @Test
    fun sameKeyWithinTtlIsReusedAndInvalidationDropsIt() {
        QuarantineListCache.invalidate()
        assertNull(QuarantineListCache.get("root"))

        val value = listing()
        QuarantineListCache.put("root", value)
        assertEquals(value, QuarantineListCache.get("root"))

        QuarantineListCache.invalidate()
        assertNull("搬入/还原/删除后必须作废，否则会数着旧条目", QuarantineListCache.get("root"))
    }

    @Test
    fun aDifferentRootNeverReusesAnotherRootsListing() {
        QuarantineListCache.invalidate()
        val value = listing()
        QuarantineListCache.put("root-A", value)

        assertEquals(value, QuarantineListCache.get("root-A"))
        assertNull(QuarantineListCache.get("root-B"))
        QuarantineListCache.invalidate()
    }
}
