package com.dwyanelin.run.core.domain.model

/**
 * Impact of the device's system Power Save (Battery Saver) mode on screen-off GPS tracking.
 */
public enum class PowerSaveLocationImpact {
    NONE,
    SCREEN_OFF_RESTRICTED;

    public val requiresWarning: Boolean
        get() = this == SCREEN_OFF_RESTRICTED
}
