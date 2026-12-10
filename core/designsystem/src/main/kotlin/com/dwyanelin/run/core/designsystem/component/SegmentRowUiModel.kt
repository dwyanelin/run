package com.dwyanelin.run.core.designsystem.component

public data class SegmentRowUiModel(
    val id: String,
    val isRunning: Boolean,
    val label: String,
    val paceText: String,
    val distanceText: String,
    val durationText: String,
    val isActive: Boolean
)
