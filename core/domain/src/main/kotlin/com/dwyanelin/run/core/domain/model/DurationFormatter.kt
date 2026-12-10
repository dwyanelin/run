package com.dwyanelin.run.core.domain.model

import java.util.Locale
import kotlin.math.max

public object DurationFormatter {
    private const val MILLIS_PER_SECOND: Long = 1000L
    private const val SECONDS_PER_MINUTE: Long = 60L
    private const val SECONDS_PER_HOUR: Long = 3600L

    public fun formatElapsed(durationMillis: Long): String {
        val totalSeconds = max(0L, durationMillis) / MILLIS_PER_SECOND
        val hours = totalSeconds / SECONDS_PER_HOUR
        val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
