package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardConfig
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.model.ShareCardMetrics
import com.dwyanelin.run.core.domain.model.ShareCardSplitItem
import com.dwyanelin.run.core.domain.model.StepCountFormatter
import com.dwyanelin.run.core.domain.model.WorkoutSession
import kotlin.math.max

public class ShareCardContentBuilder(
    private val routeNormalizer: RouteNormalizer
) {
    public constructor() : this(RouteNormalizer())

    public fun build(
        session: WorkoutSession,
        config: ShareCardConfig,
        currentTimeMillis: Long
    ): ShareCardContent {
        val pureRunningPaceText = formatPaceOrPlaceholder(
            session.overallRunningAveragePace(currentTimeMillis)
        )
        val totalDistanceKmText = session.totalDistance.formatKilometers()
        val totalDurationText =
            DurationFormatter.formatElapsed(session.totalDurationMillis(currentTimeMillis))
        val totalStepsText =
            if (session.totalSteps > 0) StepCountFormatter.format(session.totalSteps) else null
        val runningCadenceText = session.overallRunningCadence(currentTimeMillis)?.format()

        val metrics = ShareCardMetrics(
            pureRunningPaceText = pureRunningPaceText,
            totalDistanceKmText = totalDistanceKmText,
            totalDurationText = totalDurationText,
            totalStepsText = totalStepsText,
            runningCadenceText = runningCadenceText
        )

        val polylines = routeNormalizer.normalize(session.segments)

        val visibleSplits: List<ShareCardSplitItem>
        val overflowCount: Int
        if (config.showRunningSplits) {
            val runningSegments = session.segments.filter { it.type == SegmentType.RUNNING }
            visibleSplits = runningSegments.take(MAX_VISIBLE_RUNNING_SPLITS).map { seg ->
                ShareCardSplitItem(
                    runningSequenceNumber = seg.sequenceNumberForType,
                    paceText = formatPaceOrPlaceholder(seg.averagePace(currentTimeMillis)),
                    distanceKmText = seg.distance.formatKilometers(),
                    durationText = DurationFormatter.formatElapsed(
                        seg.durationMillis(currentTimeMillis)
                    )
                )
            }
            overflowCount = max(0, runningSegments.size - MAX_VISIBLE_RUNNING_SPLITS)
        } else {
            visibleSplits = emptyList()
            overflowCount = 0
        }

        return ShareCardContent(
            aspectRatio = config.aspectRatio,
            style = config.style,
            metrics = metrics,
            polylines = polylines,
            visibleRunningSplits = visibleSplits,
            overflowRunningSplitCount = overflowCount
        )
    }

    private fun formatPaceOrPlaceholder(pace: Pace?): String =
        if (pace != null) pace.format() else Pace.PLACEHOLDER

    public companion object {
        public const val MAX_VISIBLE_RUNNING_SPLITS: Int = 6
    }
}
