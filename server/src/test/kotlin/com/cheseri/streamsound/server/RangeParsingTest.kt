package com.cheseri.streamsound.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RangeParsingTest {
    @Test
    fun noHeaderIsFull() {
        assertIs<RangeResult.Full>(parseRange(null, 100))
    }

    @Test
    fun closedRange() {
        val result = parseRange("bytes=0-9", 100)
        assertIs<RangeResult.Partial>(result)
        assertEquals(0, result.start)
        assertEquals(9, result.endInclusive)
    }

    @Test
    fun openEndedRange() {
        val result = parseRange("bytes=90-", 100)
        assertIs<RangeResult.Partial>(result)
        assertEquals(90, result.start)
        assertEquals(99, result.endInclusive)
    }

    @Test
    fun endIsClampedToSize() {
        val result = parseRange("bytes=50-500", 100)
        assertIs<RangeResult.Partial>(result)
        assertEquals(50, result.start)
        assertEquals(99, result.endInclusive)
    }

    @Test
    fun suffixRange() {
        val result = parseRange("bytes=-10", 100)
        assertIs<RangeResult.Partial>(result)
        assertEquals(90, result.start)
        assertEquals(99, result.endInclusive)
    }

    @Test
    fun startBeyondSizeIsUnsatisfiable() {
        assertIs<RangeResult.Unsatisfiable>(parseRange("bytes=100-200", 100))
    }

    @Test
    fun malformedHeaderFallsBackToFull() {
        assertIs<RangeResult.Full>(parseRange("items=0-9", 100))
    }
}
