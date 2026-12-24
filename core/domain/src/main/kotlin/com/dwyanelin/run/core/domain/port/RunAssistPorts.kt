package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import kotlinx.coroutines.flow.Flow

public interface RunAssistConfigRepository {
    public fun observeConfig(): Flow<RunAssistConfig>

    public suspend fun getConfig(): RunAssistConfig

    public suspend fun updateConfig(config: RunAssistConfig)
}

public interface AudioCueSpeaker {
    public val isSamplePlaying: Flow<Boolean>

    public fun speak(event: AudioCueEvent, config: AudioCueConfig)

    public fun speakSample(config: AudioCueConfig)
}
