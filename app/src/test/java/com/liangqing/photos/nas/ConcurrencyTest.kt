package com.liangqing.photos.nas

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ConcurrencyTest {

    @Test
    fun mapLimitedNeverExceedsThePermitCountAndKeepsInputOrder() = runBlocking {
        val inFlight = AtomicInteger(0)
        val peak = AtomicInteger(0)

        val result = mapLimited((1..12).toList(), limit = 4) { value ->
            val now = inFlight.incrementAndGet()
            peak.updateAndGet { maxOf(it, now) }
            delay(20)
            inFlight.decrementAndGet()
            value * 2
        }

        assertEquals((1..12).map { it * 2 }, result)
        assertTrue("峰值在途数 ${peak.get()} 不该超过 4", peak.get() <= 4)
        assertTrue("确实并发跑过，而不是被串行化", peak.get() > 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveLimitIsRejected() {
        runBlocking { mapLimited(listOf(1), limit = 0) { it } }
    }
}
