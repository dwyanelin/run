package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.DetectionConfig
import kotlinx.coroutines.flow.Flow

public interface DetectionConfigRepository {
    public fun observeConfig(): Flow<DetectionConfig>

    public suspend fun getConfig(): DetectionConfig

    public suspend fun updateConfig(config: DetectionConfig)

    public suspend fun resetToDefault()
}
