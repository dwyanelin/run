package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.StepDelta
import kotlinx.coroutines.flow.Flow

public interface StepStream {
    public fun hasStepPermission(): Boolean

    public fun isStepSensorAvailable(): Boolean

    public fun observeStepDeltas(): Flow<StepDelta>
}
