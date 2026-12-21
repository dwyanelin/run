package com.dwyanelin.run.core.domain.model

import com.dwyanelin.run.core.domain.service.StepCounterBaseline
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class StepAndCadenceModelsTest {
    @Test
    fun `cadence validates bounds formats and computes safely from steps and duration`() {
        assertThrows(IllegalArgumentException::class.java) { Cadence(0) }
        assertThrows(IllegalArgumentException::class.java) { Cadence(401) }

        val c1 = Cadence(176)
        val c2 = Cadence(176)
        val c3 = Cadence(180)
        assertEquals("176 spm", c1.format())
        assertEquals("176 spm", c1.toString())
        assertEquals("--", Cadence.PLACEHOLDER)
        assertEquals(c1, c1)
        assertEquals(c1, c2)
        assertNotEquals(c1, c3)
        assertFalse(c1.equals("176 spm"))
        assertEquals(176, c1.hashCode())

        assertNull(Cadence.fromStepsAndDuration(0, 60_000L, 5_000L))
        assertNull(Cadence.fromStepsAndDuration(-5, 60_000L, 5_000L))
        assertNull(Cadence.fromStepsAndDuration(10, 4_000L, 5_000L))
        assertNull(Cadence.fromStepsAndDuration(1, 600_000L, 5_000L))
        assertNull(Cadence.fromStepsAndDuration(500, 10_000L, 5_000L))
        assertEquals(Cadence(176), Cadence.fromStepsAndDuration(176, 60_000L, 5_000L))
    }

    @Test
    fun `step delta validates invariants and preserves equality`() {
        assertThrows(IllegalArgumentException::class.java) { StepDelta(-1, 1_000L) }
        assertThrows(IllegalArgumentException::class.java) { StepDelta(10, 0L) }

        val d1 = StepDelta(12, 5_000L)
        val d2 = StepDelta(12, 5_000L)
        val d3 = StepDelta(15, 5_000L)
        val d4 = StepDelta(12, 6_000L)

        assertEquals(d1, d1)
        assertEquals(d1, d2)
        assertNotEquals(d1, d3)
        assertNotEquals(d1, d4)
        assertFalse(d1.equals("delta"))
        assertEquals(d1.hashCode(), d2.hashCode())
        assertEquals("StepDelta(deltaSteps=12, timestampMillis=5000)", d1.toString())
    }

    @Test
    fun `step count formatter formats thousands deterministically without locale drift`() {
        assertEquals("0", StepCountFormatter.format(-10))
        assertEquals("0", StepCountFormatter.format(0))
        assertEquals("999", StepCountFormatter.format(999))
        assertEquals("1,000", StepCountFormatter.format(1_000))
        assertEquals("12,345", StepCountFormatter.format(12_345))
        assertEquals("100,000", StepCountFormatter.format(100_000))
        assertEquals("1,234,567", StepCountFormatter.format(1_234_567))
    }

    @Test
    fun `step counter baseline anchors computes positive deltas and recovers from reboot resets`() {
        val baseline = StepCounterBaseline()

        assertThrows(IllegalArgumentException::class.java) {
            baseline.onCumulativeReading(-1L, 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseline.onCumulativeReading(100L, 0L)
        }

        // First reading anchors the baseline
        assertNull(baseline.onCumulativeReading(1_000L, 1_000L))
        // Identical reading emits nothing
        assertNull(baseline.onCumulativeReading(1_000L, 2_000L))
        // Normal increment produces positive delta
        assertEquals(
            StepDelta(15, 3_000L),
            baseline.onCumulativeReading(1_015L, 3_000L)
        )
        // Counter reset after reboot re-anchors cleanly
        assertNull(baseline.onCumulativeReading(50L, 4_000L))
        assertEquals(
            StepDelta(10, 5_000L),
            baseline.onCumulativeReading(60L, 5_000L)
        )
        // Explicit reset re-anchors on next reading
        baseline.reset()
        assertNull(baseline.onCumulativeReading(500L, 6_000L))
        // Overflow above Int.MAX_VALUE clamps safely
        assertEquals(
            StepDelta(Int.MAX_VALUE, 7_000L),
            baseline.onCumulativeReading(500L + Int.MAX_VALUE.toLong() + 100L, 7_000L)
        )
    }
}
