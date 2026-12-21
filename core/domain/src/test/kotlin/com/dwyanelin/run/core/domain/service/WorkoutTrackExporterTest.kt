package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutTrackExporterTest {
    private val exporter = WorkoutTrackExporter()

    @Test
    fun `exports valid GPX 1_1 XML with segments coordinates timestamps and XML escaping`() {
        val p1 = GeoPoint(25.033000, 121.565400, 4.0f, 3.0f, 1_700_000_000_000L)
        val p2 = GeoPoint(25.034000, 121.565400, 4.0f, 3.0f, 1_700_000_030_000L)
        val session = WorkoutSession(
            id = "run&<1>\"'a",
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_060_000L,
            segments = listOf(
                WorkoutSegment(
                    id = "s1",
                    orderIndex = 0,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = 1,
                    startTimeMillis = 1_700_000_000_000L,
                    endTimeMillis = 1_700_000_030_000L,
                    points = listOf(p1, p2),
                    distance = WorkoutSegment.calculatePolylineDistance(listOf(p1, p2))
                ),
                WorkoutSegment(
                    id = "s2",
                    orderIndex = 1,
                    type = SegmentType.WALKING,
                    sequenceNumberForType = 1,
                    startTimeMillis = 1_700_000_030_000L,
                    endTimeMillis = 1_700_000_060_000L,
                    points = emptyList(),
                    distance = Distance.ZERO
                )
            )
        )

        val gpx = exporter.export(session, TrackExportFormat.GPX)
        assertTrue(gpx.contains("""<gpx version="1.1" creator="PureRun""""))
        assertTrue(gpx.contains("<name>PureRun run&amp;&lt;1&gt;&quot;&apos;a</name>"))
        assertTrue(gpx.contains("""<trkpt lat="25.033000" lon="121.565400">"""))
        assertTrue(gpx.contains("""<trkpt lat="25.034000" lon="121.565400">"""))
        assertTrue(gpx.contains("<time>2023-11-14T22:13:20Z</time>"))
        assertTrue(gpx.endsWith("</gpx>"))
        assertEquals(
            "purerun-run__1___a.gpx",
            exporter.suggestedFileName(session, TrackExportFormat.GPX)
        )
        assertEquals("application/gpx+xml", TrackExportFormat.GPX.mimeType)
        assertTrue(
            exporter.exportTcx(session).contains("<TotalTimeSeconds>30.00</TotalTimeSeconds>")
        )
    }

    @Test
    fun `exports valid TCX v2 XML with Active and Resting laps and cumulative distance`() {
        val p1 = GeoPoint(25.033000, 121.565400, 4.0f, 3.0f, 1_700_000_000_000L)
        val p2 = GeoPoint(25.034000, 121.565400, 4.0f, 3.0f, 1_700_000_030_000L)
        val session = WorkoutSession(
            id = "workout-42",
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = null,
            segments = listOf(
                WorkoutSegment(
                    id = "s1",
                    orderIndex = 0,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = 1,
                    startTimeMillis = 1_700_000_000_000L,
                    endTimeMillis = 1_700_000_030_000L,
                    points = listOf(p1, p2),
                    distance = WorkoutSegment.calculatePolylineDistance(listOf(p1, p2))
                ),
                WorkoutSegment(
                    id = "s2",
                    orderIndex = 1,
                    type = SegmentType.WALKING,
                    sequenceNumberForType = 1,
                    startTimeMillis = 1_700_000_030_000L,
                    endTimeMillis = null,
                    points = emptyList(),
                    distance = Distance.ZERO
                )
            )
        )

        val tcx = exporter.export(session, TrackExportFormat.TCX)
        assertTrue(tcx.contains("""<Activity Sport="Running">"""))
        assertTrue(tcx.contains("<Intensity>Active</Intensity>"))
        assertTrue(tcx.contains("<Intensity>Resting</Intensity>"))
        assertTrue(tcx.contains("<TotalTimeSeconds>30.00</TotalTimeSeconds>"))
        assertTrue(tcx.contains("<LatitudeDegrees>25.034000</LatitudeDegrees>"))
        assertTrue(tcx.contains("<DistanceMeters>111.19</DistanceMeters>"))
        assertFalse(tcx.contains("<Track>\n        </Track>"))
        assertTrue(tcx.endsWith("</TrainingCenterDatabase>"))
        assertEquals(
            "purerun-workout-42.tcx",
            exporter.suggestedFileName(session, TrackExportFormat.TCX)
        )
        assertEquals("application/vnd.garmin.tcx+xml", TrackExportFormat.TCX.mimeType)
    }
}
