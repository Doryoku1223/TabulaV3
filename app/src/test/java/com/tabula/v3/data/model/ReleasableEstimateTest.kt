package com.tabula.v3.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleasableEstimateTest {

    @Test
    fun onlyRecycleBinIsCountedByDefault() {
        assertEquals(12_345L, ReleasableEstimate.of(12_345L))
    }

    @Test
    fun duplicateWastedBytesAreAddedWhenProvided() {
        assertEquals(1_500L, ReleasableEstimate.of(1_000L, 500L))
    }

    @Test
    fun negativeDirtyValuesAreClampedToZero() {
        assertEquals(0L, ReleasableEstimate.of(-1L, -99L))
        assertEquals(50L, ReleasableEstimate.of(-1L, 50L))
        assertEquals(80L, ReleasableEstimate.of(80L, -5L))
    }

    @Test
    fun emptyStateIsZero() {
        assertEquals(0L, ReleasableEstimate.of(0L))
    }
}
