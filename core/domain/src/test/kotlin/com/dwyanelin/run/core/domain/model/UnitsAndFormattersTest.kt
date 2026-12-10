package com.dwyanelin.run.core.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UnitsAndFormattersTest {
    @Test
    fun `distance enforces invariants and computes haversine accurately`() {
        assertThrows(IllegalArgumentException::class.java) { Distance(-0.1) }
        assertThrows(IllegalArgumentException::class.java) { Distance(Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { Distance(Double.POSITIVE_INFINITY) }

        val d1 = Distance.ofMeters(1500.0)
        val d2 = Distance.ofKilometers(1.5)
        val d3 = Distance.ofMeters(500.0)

        assertEquals(d1, d1)
        assertEquals(d1, d2)
        assertNotEquals(d1, d3)
        assertFalse(d1.equals("1.50 km"))
        assertEquals(d1.hashCode(), d2.hashCode())
        assertEquals("1.50 km", d1.toString())
        assertEquals("2.00", (d1 + d3).formatKilometers())
        assertEquals("1.00", (d1 - d3).formatKilometers())
        assertEquals(Distance.ZERO, d3 - d1)

        val oneDegreeLat = Distance.haversineBetween(0.0, 0.0, 1.0, 0.0)
        assertTrue(oneDegreeLat.meters in 111_000.0..111_400.0)
    }

    @Test
    fun `pace formats minutes and padded seconds and guards zero or extreme inputs`() {
        assertThrows(IllegalArgumentException::class.java) { Pace(0) }
        assertThrows(IllegalArgumentException::class.java) { Pace(3600) }

        val pace = Pace(390)
        val paddedPace = Pace(365)
        assertEquals("6'30\"", pace.format())
        assertEquals("6'05\"/km", paddedPace.formatWithUnit())
        assertEquals(pace, pace)
        assertEquals(pace, Pace(390))
        assertNotEquals(pace, paddedPace)
        assertFalse(pace.equals(390))
        assertEquals(390, pace.hashCode())
        assertEquals("6'30\"/km", pace.toString())
        assertEquals("--'--\"", Pace.PLACEHOLDER)
        assertEquals("--'--\"/km", Pace.PLACEHOLDER_WITH_UNIT)

        assertNull(
            Pace.fromDistanceAndDuration(
                distance = Distance.ofMeters(15.0),
                durationMillis = 10_000L,
                minDistanceMeters = 20.0,
                minDurationMillis = 5_000L
            )
        )
        assertNull(
            Pace.fromDistanceAndDuration(
                distance = Distance.ofMeters(30.0),
                durationMillis = 4_000L,
                minDistanceMeters = 20.0,
                minDurationMillis = 5_000L
            )
        )
        assertNull(
            Pace.fromDistanceAndDuration(
                distance = Distance.ofMeters(1.0),
                durationMillis = 10_000L,
                minDistanceMeters = 1.0,
                minDurationMillis = 1_000L
            )
        )
        assertNull(
            Pace.fromDistanceAndDuration(
                distance = Distance.ofKilometers(100.0),
                durationMillis = 1_000L,
                minDistanceMeters = 1.0,
                minDurationMillis = 1_000L
            )
        )
        assertEquals(
            Pace(390),
            Pace.fromDistanceAndDuration(
                distance = Distance.ofKilometers(1.0),
                durationMillis = 390_000L,
                minDistanceMeters = 20.0,
                minDurationMillis = 5_000L
            )
        )
    }

    @Test
    fun `speed converts between mps kmh and pace safely`() {
        assertThrows(IllegalArgumentException::class.java) { Speed(-1.0) }
        assertThrows(IllegalArgumentException::class.java) { Speed(Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { Speed(Double.POSITIVE_INFINITY) }

        assertNull(Speed.ZERO.toPaceOrNull())
        assertNull(Speed.ofMetersPerSecond(0.1).toPaceOrNull())
        assertNull(Speed.ofMetersPerSecond(5000.0).toPaceOrNull())

        val s1 = Speed.ofKilometersPerHour(8.0)
        val s2 = Speed.ofMetersPerSecond(8.0 / 3.6)
        val s3 = Speed.ofKilometersPerHour(7.0)

        assertEquals(8.0, s1.kilometersPerHour, 1e-6)
        assertEquals(Pace(450), s1.toPaceOrNull())
        assertEquals(Pace(514), s3.toPaceOrNull())
        assertEquals(s1, s1)
        assertEquals(s1, s2)
        assertNotEquals(s1, s3)
        assertFalse(s1.equals("8.0 km/h"))
        assertEquals(s1.hashCode(), s2.hashCode())
        assertTrue(s1.toString().contains("km/h"))
    }

    @Test
    fun `duration formatter switches from MM_SS to H_MM_SS at one hour`() {
        assertEquals("00:00", DurationFormatter.formatElapsed(-500L))
        assertEquals("00:00", DurationFormatter.formatElapsed(0L))
        assertEquals("05:09", DurationFormatter.formatElapsed(309_400L))
        assertEquals("59:59", DurationFormatter.formatElapsed(3_599_000L))
        assertEquals("1:00:00", DurationFormatter.formatElapsed(3_600_000L))
        assertEquals("1:02:05", DurationFormatter.formatElapsed(3_725_000L))
    }

    @Test
    fun `geopoint validates coordinates accuracy speed and timestamp`() {
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(Double.NaN, 121.5, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(-91.0, 121.5, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(91.0, 121.5, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, Double.NaN, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, -181.0, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 181.0, 5f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, Float.NaN, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, Float.POSITIVE_INFINITY, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, -1f, 2f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, 5f, Float.NaN, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, 5f, Float.POSITIVE_INFINITY, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, 5f, -0.5f, 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeoPoint(25.0, 121.5, 5f, 2f, 0L)
        }

        val p1 = GeoPoint(25.0330, 121.5654, 4.5f, 2.8f, 1_000L)
        val p1Copy = GeoPoint(25.0330, 121.5654, 4.5f, 2.8f, 1_000L)
        val pNoSpeed = GeoPoint(25.0330, 121.5654, 4.5f, null, 1_000L)
        val pDiffLat = GeoPoint(25.0340, 121.5654, 4.5f, 2.8f, 1_000L)
        val pDiffLon = GeoPoint(25.0330, 121.5664, 4.5f, 2.8f, 1_000L)
        val pDiffAcc = GeoPoint(25.0330, 121.5654, 8.0f, 2.8f, 1_000L)
        val pDiffTime = GeoPoint(25.0330, 121.5654, 4.5f, 2.8f, 2_000L)

        assertEquals(p1, p1)
        assertEquals(p1, p1Copy)
        assertNotEquals(p1, pNoSpeed)
        assertNotEquals(p1, pDiffLat)
        assertNotEquals(p1, pDiffLon)
        assertNotEquals(p1, pDiffAcc)
        assertNotEquals(p1, pDiffTime)
        assertFalse(p1.equals("point"))
        assertEquals(p1.hashCode(), p1Copy.hashCode())
        assertNotEquals(p1.hashCode(), pNoSpeed.hashCode())
        assertTrue(p1.toString().contains("GeoPoint"))
        assertTrue(p1.distanceTo(pDiffLat).meters > 100.0)
    }

    @Test
    fun `detection config enforces minimum hysteresis gap and threshold bounds`() {
        val def = DetectionConfig.default()
        assertEquals(7.0, def.runToWalkThresholdKmh)
        assertEquals(8.0, def.walkToRunThresholdKmh)
        assertEquals(5, def.debounceSeconds)
        assertEquals(5_000L, def.debounceMillis)
        assertEquals("8'34\"", def.runToWalkPacePreview().format())
        assertEquals("7'30\"", def.walkToRunPacePreview().format())

        assertEquals(def, def)
        assertEquals(def, DetectionConfig(7.0, 8.0, 5))
        assertNotEquals(def, DetectionConfig(6.5, 8.0, 5))
        assertNotEquals(def, DetectionConfig(7.0, 8.5, 5))
        assertNotEquals(def, DetectionConfig(7.0, 8.0, 6))
        assertFalse(def.equals("config"))
        assertEquals(def.hashCode(), DetectionConfig(7.0, 8.0, 5).hashCode())
        assertTrue(def.toString().contains("DetectionConfig"))

        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(Double.NaN, 8.0, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(1.5, 8.0, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(21.0, 22.0, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(7.0, Double.NaN, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(2.0, 2.2, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(7.0, 26.0, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(7.0, 7.4, 5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(7.0, 8.0, 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetectionConfig(7.0, 8.0, 16)
        }
    }
}
