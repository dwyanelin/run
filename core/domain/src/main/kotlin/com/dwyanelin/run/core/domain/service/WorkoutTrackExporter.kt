package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import java.time.Instant
import java.util.Locale

public enum class TrackExportFormat(public val extension: String, public val mimeType: String) {
    GPX("gpx", "application/gpx+xml"),
    TCX("tcx", "application/vnd.garmin.tcx+xml")
}

public class WorkoutTrackExporter {
    public fun export(session: WorkoutSession, format: TrackExportFormat): String = when (format) {
        TrackExportFormat.GPX -> exportGpx(session)
        TrackExportFormat.TCX -> exportTcx(session)
    }

    public fun suggestedFileName(session: WorkoutSession, format: TrackExportFormat): String {
        val safeId = session.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "purerun-$safeId.${format.extension}"
    }

    public fun exportGpx(session: WorkoutSession): String = buildString {
        val startIso = formatUtcIso(session.startTimeMillis)
        val escapedId = escapeXml(session.id)
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine(
            """<gpx version="1.1" creator="PureRun" """ +
                """xmlns="http://www.topografix.com/GPX/1/1">"""
        )
        appendLine("  <metadata>")
        appendLine("    <time>$startIso</time>")
        appendLine("  </metadata>")
        appendLine("  <trk>")
        appendLine("    <name>PureRun $escapedId</name>")
        appendLine("    <type>running</type>")
        for (segment in session.segments) {
            appendLine("    <trkseg>")
            for (point in segment.points) {
                val lat = formatCoordinate(point.latitude)
                val lon = formatCoordinate(point.longitude)
                val time = formatUtcIso(point.timestampMillis)
                appendLine("""      <trkpt lat="$lat" lon="$lon">""")
                appendLine("        <time>$time</time>")
                appendLine("      </trkpt>")
            }
            appendLine("    </trkseg>")
        }
        appendLine("  </trk>")
        append("</gpx>")
    }

    public fun exportTcx(session: WorkoutSession): String = buildString {
        val startIso = formatUtcIso(session.startTimeMillis)
        val effectiveEndMillis = session.endTimeMillis ?: session.startTimeMillis
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine(
            """<TrainingCenterDatabase """ +
                """xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">"""
        )
        appendLine("  <Activities>")
        appendLine("""    <Activity Sport="Running">""")
        appendLine("      <Id>$startIso</Id>")
        var cumulativeMeters = 0.0
        for (segment in session.segments) {
            cumulativeMeters = appendTcxLap(
                builder = this,
                segment = segment,
                effectiveEndMillis = effectiveEndMillis,
                initialCumulativeMeters = cumulativeMeters
            )
        }
        appendLine("    </Activity>")
        appendLine("  </Activities>")
        append("</TrainingCenterDatabase>")
    }

    private fun appendTcxLap(
        builder: StringBuilder,
        segment: WorkoutSegment,
        effectiveEndMillis: Long,
        initialCumulativeMeters: Double
    ): Double {
        val lapStartIso = formatUtcIso(segment.startTimeMillis)
        val totalSeconds = formatMetric(segment.durationMillis(effectiveEndMillis) / MILLIS_PER_SEC)
        val distanceMeters = formatMetric(segment.distance.meters)
        val intensity = when (segment.type) {
            SegmentType.RUNNING -> "Active"
            SegmentType.WALKING -> "Resting"
        }
        builder.appendLine("""      <Lap StartTime="$lapStartIso">""")
        builder.appendLine("        <TotalTimeSeconds>$totalSeconds</TotalTimeSeconds>")
        builder.appendLine("        <DistanceMeters>$distanceMeters</DistanceMeters>")
        builder.appendLine("        <Intensity>$intensity</Intensity>")
        builder.appendLine("        <TriggerMethod>Manual</TriggerMethod>")

        var runningMeters = initialCumulativeMeters
        if (segment.points.isNotEmpty()) {
            builder.appendLine("        <Track>")
            var previousPoint: GeoPoint? = null
            for (point in segment.points) {
                if (previousPoint != null) {
                    runningMeters += previousPoint.distanceTo(point).meters
                }
                previousPoint = point
                appendTcxTrackpoint(builder, point, runningMeters)
            }
            builder.appendLine("        </Track>")
        }
        builder.appendLine("      </Lap>")
        return runningMeters
    }

    private fun appendTcxTrackpoint(
        builder: StringBuilder,
        point: GeoPoint,
        cumulativeMeters: Double
    ) {
        builder.appendLine("          <Trackpoint>")
        builder.appendLine("            <Time>${formatUtcIso(point.timestampMillis)}</Time>")
        builder.appendLine("            <Position>")
        builder.appendLine(
            "              <LatitudeDegrees>${formatCoordinate(point.latitude)}</LatitudeDegrees>"
        )
        builder.appendLine(
            "              <LongitudeDegrees>${formatCoordinate(
                point.longitude
            )}</LongitudeDegrees>"
        )
        builder.appendLine("            </Position>")
        builder.appendLine(
            "            <DistanceMeters>${formatMetric(cumulativeMeters)}</DistanceMeters>"
        )
        builder.appendLine("          </Trackpoint>")
    }

    private fun formatUtcIso(timestampMillis: Long): String =
        Instant.ofEpochMilli(timestampMillis).toString()

    private fun formatCoordinate(value: Double): String = String.format(Locale.US, "%.6f", value)

    private fun formatMetric(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private companion object {
        private const val MILLIS_PER_SEC: Double = 1_000.0
    }
}
