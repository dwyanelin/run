package com.dwyanelin.run.core.data.location

import com.dwyanelin.run.core.domain.port.AudioCueSpeaker
import com.dwyanelin.run.core.domain.port.RunAssistConfigRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
public class RunAssistCollaborator @Inject constructor(
    public val configRepository: RunAssistConfigRepository,
    public val audioCueSpeaker: AudioCueSpeaker
)
