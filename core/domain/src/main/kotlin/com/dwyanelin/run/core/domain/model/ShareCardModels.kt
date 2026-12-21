package com.dwyanelin.run.core.domain.model

public enum class ShareCardAspectRatio {
    POST_4_5,
    STORY_9_16
}

public enum class ShareCardStyle {
    PURE_ROUTE,
    DARK_MAP,
    TRANSPARENT_STICKER
}

public class ShareCardConfig(
    public val aspectRatio: ShareCardAspectRatio,
    public val style: ShareCardStyle,
    public val showRunningSplits: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShareCardConfig) return false
        return aspectRatio == other.aspectRatio &&
            style == other.style &&
            showRunningSplits == other.showRunningSplits
    }

    override fun hashCode(): Int {
        var result = aspectRatio.hashCode()
        result = HASH_MULTIPLIER * result + style.hashCode()
        result = HASH_MULTIPLIER * result + showRunningSplits.hashCode()
        return result
    }

    public companion object {
        private const val HASH_MULTIPLIER: Int = 31
        private const val MIN_SPLITS_FOR_DEFAULT_DISPLAY: Int = 2

        public fun defaultFor(runningSegmentCount: Int): ShareCardConfig = ShareCardConfig(
            aspectRatio = ShareCardAspectRatio.POST_4_5,
            style = ShareCardStyle.PURE_ROUTE,
            showRunningSplits = runningSegmentCount >= MIN_SPLITS_FOR_DEFAULT_DISPLAY
        )
    }
}

public class NormalizedPoint(
    public val x: Float,
    public val y: Float
) {
    init {
        require(x in 0.0f..1.0f) { "NormalizedPoint x must be in [0, 1]." }
        require(y in 0.0f..1.0f) { "NormalizedPoint y must be in [0, 1]." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NormalizedPoint) return false
        return x == other.x && y == other.y
    }

    override fun hashCode(): Int = HASH_MULTIPLIER * x.hashCode() + y.hashCode()

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class NormalizedPolyline(
    public val segmentId: String,
    public val type: SegmentType,
    points: List<NormalizedPoint>
) {
    public val points: List<NormalizedPoint> = points.toList()

    init {
        require(segmentId.isNotBlank()) { "NormalizedPolyline segmentId must not be blank." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NormalizedPolyline) return false
        return segmentId == other.segmentId && type == other.type && points == other.points
    }

    override fun hashCode(): Int {
        var result = segmentId.hashCode()
        result = HASH_MULTIPLIER * result + type.hashCode()
        result = HASH_MULTIPLIER * result + points.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class ShareCardMetrics(
    public val pureRunningPaceText: String,
    public val totalDistanceKmText: String,
    public val totalDurationText: String,
    public val totalStepsText: String?,
    public val runningCadenceText: String?
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShareCardMetrics) return false
        return pureRunningPaceText == other.pureRunningPaceText &&
            totalDistanceKmText == other.totalDistanceKmText &&
            totalDurationText == other.totalDurationText &&
            totalStepsText == other.totalStepsText &&
            runningCadenceText == other.runningCadenceText
    }

    override fun hashCode(): Int {
        var result = pureRunningPaceText.hashCode()
        result = HASH_MULTIPLIER * result + totalDistanceKmText.hashCode()
        result = HASH_MULTIPLIER * result + totalDurationText.hashCode()
        result = HASH_MULTIPLIER * result + (totalStepsText?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + (runningCadenceText?.hashCode() ?: 0)
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class ShareCardSplitItem(
    public val runningSequenceNumber: Int,
    public val paceText: String,
    public val distanceKmText: String,
    public val durationText: String
) {
    init {
        require(runningSequenceNumber >= 1) {
            "ShareCardSplitItem runningSequenceNumber must be at least 1."
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShareCardSplitItem) return false
        return runningSequenceNumber == other.runningSequenceNumber &&
            paceText == other.paceText &&
            distanceKmText == other.distanceKmText &&
            durationText == other.durationText
    }

    override fun hashCode(): Int {
        var result = runningSequenceNumber
        result = HASH_MULTIPLIER * result + paceText.hashCode()
        result = HASH_MULTIPLIER * result + distanceKmText.hashCode()
        result = HASH_MULTIPLIER * result + durationText.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class ShareCardContent(
    public val aspectRatio: ShareCardAspectRatio,
    public val style: ShareCardStyle,
    public val metrics: ShareCardMetrics,
    polylines: List<NormalizedPolyline>,
    visibleRunningSplits: List<ShareCardSplitItem>,
    public val overflowRunningSplitCount: Int
) {
    public val polylines: List<NormalizedPolyline> = polylines.toList()
    public val visibleRunningSplits: List<ShareCardSplitItem> = visibleRunningSplits.toList()

    init {
        require(overflowRunningSplitCount >= 0) {
            "overflowRunningSplitCount must be non-negative."
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShareCardContent) return false
        return aspectRatio == other.aspectRatio &&
            style == other.style &&
            metrics == other.metrics &&
            polylines == other.polylines &&
            visibleRunningSplits == other.visibleRunningSplits &&
            overflowRunningSplitCount == other.overflowRunningSplitCount
    }

    override fun hashCode(): Int {
        var result = aspectRatio.hashCode()
        result = HASH_MULTIPLIER * result + style.hashCode()
        result = HASH_MULTIPLIER * result + metrics.hashCode()
        result = HASH_MULTIPLIER * result + polylines.hashCode()
        result = HASH_MULTIPLIER * result + visibleRunningSplits.hashCode()
        result = HASH_MULTIPLIER * result + overflowRunningSplitCount
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}
