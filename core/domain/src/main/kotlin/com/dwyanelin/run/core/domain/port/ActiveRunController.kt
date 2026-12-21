package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import kotlinx.coroutines.flow.StateFlow

public interface ActiveRunController {
    public val snapshot: StateFlow<ActiveRunSnapshot>

    public fun onPermissionsChanged(granted: Boolean)

    public suspend fun recoverActiveSessionIfAny()

    public suspend fun startRun()

    public suspend fun manualNextSegment(): Boolean

    public suspend fun stopRun(): String?
}
