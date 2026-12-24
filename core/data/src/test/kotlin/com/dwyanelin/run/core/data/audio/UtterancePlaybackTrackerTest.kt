package com.dwyanelin.run.core.data.audio

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UtterancePlaybackTrackerTest {
    @Test
    fun `ignores rapid sample taps during initialization and while sample is playing`() {
        var nextId = 1
        val tracker = UtterancePlaybackTracker { "u-${nextId++}" }
        assertFalse(tracker.isSamplePlaying.value)

        // First tap starts TTS initialization and locks sample state
        assertEquals(EnqueueResult.StartInit, tracker.enqueueSample("sample"))
        assertTrue(tracker.isSamplePlaying.value)

        // Repeated taps while initializing are completely ignored
        assertEquals(EnqueueResult.Ignored, tracker.enqueueSample("sample"))
        assertEquals(EnqueueResult.Ignored, tracker.enqueueSample("sample"))

        // Initialization completes -> emits only ONE sample utterance
        val queued = tracker.onInitSucceeded("sample")
        assertEquals(listOf(QueuedSpeech("sample", "u-1")), queued)
        assertTrue(tracker.isSamplePlaying.value)

        // Repeated taps while speaking are ignored
        assertEquals(EnqueueResult.Ignored, tracker.enqueueSample("sample"))
        assertEquals(EnqueueResult.Ignored, tracker.enqueueSample("sample"))

        // Completion unlocks sample playback and releases audio focus
        assertTrue(tracker.onUtteranceFinished("u-1"))
        assertFalse(tracker.isSamplePlaying.value)

        // Next tap speaks immediately since engine is ready
        assertEquals(
            EnqueueResult.SpeakNow(QueuedSpeech("sample", "u-2")),
            tracker.enqueueSample("sample")
        )
        assertTrue(tracker.isSamplePlaying.value)
        assertTrue(tracker.onUtteranceFinished("u-2"))
        assertFalse(tracker.isSamplePlaying.value)
    }

    @Test
    fun `resets sample state when TTS initialization fails`() {
        val tracker = UtterancePlaybackTracker { "u-1" }
        assertEquals(EnqueueResult.StartInit, tracker.enqueueSample("sample"))
        assertTrue(tracker.isSamplePlaying.value)

        tracker.onInitFailed()
        assertFalse(tracker.isSamplePlaying.value)

        // Subsequent tap retries initialization cleanly
        assertEquals(EnqueueResult.StartInit, tracker.enqueueSample("sample"))
        assertTrue(tracker.isSamplePlaying.value)
    }

    @Test
    fun `keeps audio focus active until all overlapping utterances complete`() {
        var nextId = 1
        val tracker = UtterancePlaybackTracker { "u-${nextId++}" }

        assertEquals(EnqueueResult.StartInit, tracker.enqueueRegular("split-1"))
        assertEquals(EnqueueResult.WaitForInit, tracker.enqueueRegular("split-2"))
        val queued = tracker.onInitSucceeded("sample")
        assertEquals(
            listOf(QueuedSpeech("split-1", "u-1"), QueuedSpeech("split-2", "u-2")),
            queued
        )

        // Finishing first utterance must NOT abandon focus while second is still in flight
        assertFalse(tracker.onUtteranceFinished("u-1"))
        assertTrue(tracker.onUtteranceFinished("u-2"))
    }
}
