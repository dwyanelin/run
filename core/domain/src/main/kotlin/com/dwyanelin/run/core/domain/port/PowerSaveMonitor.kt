package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import kotlinx.coroutines.flow.StateFlow

/**
 * Observes whether system Battery Saver currently restricts screen-off GPS tracking.
 */
public interface PowerSaveMonitor {
    public val locationImpact: StateFlow<PowerSaveLocationImpact>

    public fun refresh()
}
