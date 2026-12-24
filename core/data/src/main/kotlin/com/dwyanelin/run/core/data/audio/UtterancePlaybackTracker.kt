package com.dwyanelin.run.core.data.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class QueuedSpeech(val text: String, val utteranceId: String)

internal sealed interface EnqueueResult {
    data object Ignored : EnqueueResult

    data object WaitForInit : EnqueueResult

    data object StartInit : EnqueueResult

    data class SpeakNow(val speech: QueuedSpeech) : EnqueueResult
}

internal class UtterancePlaybackTracker(private val idProvider: () -> String) {
    private val lock = Any()
    private var isReady: Boolean = false
    private var isInitializing: Boolean = false
    private var isSamplePendingInit: Boolean = false
    private var activeSampleUtteranceId: String? = null
    private val pendingRegularTexts: MutableList<String> = mutableListOf()
    private val inFlightUtteranceIds: MutableSet<String> = mutableSetOf()

    private val mutableSamplePlaying = MutableStateFlow(false)
    val isSamplePlaying: StateFlow<Boolean> = mutableSamplePlaying.asStateFlow()

    fun enqueueRegular(text: String): EnqueueResult = synchronized(lock) {
        if (isReady) {
            val id = idProvider()
            inFlightUtteranceIds.add(id)
            return@synchronized EnqueueResult.SpeakNow(QueuedSpeech(text, id))
        }
        pendingRegularTexts.add(text)
        startOrWaitInitLocked()
    }

    fun enqueueSample(sampleText: String): EnqueueResult = synchronized(lock) {
        if (isSamplePendingInit || activeSampleUtteranceId != null) {
            return@synchronized EnqueueResult.Ignored
        }
        mutableSamplePlaying.value = true
        if (isReady) {
            val id = idProvider()
            activeSampleUtteranceId = id
            inFlightUtteranceIds.add(id)
            return@synchronized EnqueueResult.SpeakNow(QueuedSpeech(sampleText, id))
        }
        isSamplePendingInit = true
        startOrWaitInitLocked()
    }

    fun onInitSucceeded(sampleText: String): List<QueuedSpeech> = synchronized(lock) {
        isInitializing = false
        isReady = true
        val queued = mutableListOf<QueuedSpeech>()
        for (text in pendingRegularTexts) {
            val id = idProvider()
            inFlightUtteranceIds.add(id)
            queued.add(QueuedSpeech(text, id))
        }
        pendingRegularTexts.clear()
        if (isSamplePendingInit) {
            isSamplePendingInit = false
            val sampleId = idProvider()
            activeSampleUtteranceId = sampleId
            inFlightUtteranceIds.add(sampleId)
            queued.add(QueuedSpeech(sampleText, sampleId))
        }
        queued
    }

    fun onInitFailed() {
        synchronized(lock) {
            isInitializing = false
            isReady = false
            pendingRegularTexts.clear()
            isSamplePendingInit = false
            activeSampleUtteranceId = null
            inFlightUtteranceIds.clear()
            mutableSamplePlaying.value = false
        }
    }

    /**
     * Marks an utterance finished (done, stopped, or errored).
     * Returns true when no utterances remain in flight and audio focus should be abandoned.
     */
    fun onUtteranceFinished(utteranceId: String?): Boolean = synchronized(lock) {
        if (utteranceId != null) {
            inFlightUtteranceIds.remove(utteranceId)
            if (utteranceId == activeSampleUtteranceId) {
                activeSampleUtteranceId = null
                mutableSamplePlaying.value = false
            }
        }
        inFlightUtteranceIds.isEmpty()
    }

    private fun startOrWaitInitLocked(): EnqueueResult = if (isInitializing) {
        EnqueueResult.WaitForInit
    } else {
        isInitializing = true
        EnqueueResult.StartInit
    }
}
