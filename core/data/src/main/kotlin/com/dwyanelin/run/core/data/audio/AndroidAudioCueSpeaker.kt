package com.dwyanelin.run.core.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.port.AudioCueSpeaker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
public class AndroidAudioCueSpeaker @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioCueSpeaker {
    private val engineLock = Any()
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var textToSpeech: TextToSpeech? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private val tracker = UtterancePlaybackTracker { UUID.randomUUID().toString() }

    public override val isSamplePlaying: Flow<Boolean> = tracker.isSamplePlaying

    private val speechAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    override fun speak(event: AudioCueEvent, config: AudioCueConfig) {
        val text = AudioCueSpeechFormatter.formatUtterance(event, config) ?: return
        if (config.headsetOnly && !isHeadsetConnected()) {
            return
        }
        handleEnqueueResult(tracker.enqueueRegular(text))
    }

    override fun speakSample(config: AudioCueConfig) {
        if (config.headsetOnly && !isHeadsetConnected()) {
            return
        }
        handleEnqueueResult(tracker.enqueueSample(AudioCueSpeechFormatter.SAMPLE_UTTERANCE))
    }

    private fun handleEnqueueResult(result: EnqueueResult) {
        when (result) {
            EnqueueResult.Ignored,
            EnqueueResult.WaitForInit -> Unit

            EnqueueResult.StartInit -> startTtsInitialization()
            is EnqueueResult.SpeakNow -> speakQueued(result.speech)
        }
    }

    private fun startTtsInitialization() {
        synchronized(engineLock) {
            textToSpeech = TextToSpeech(context) { status ->
                onTtsInitialized(status)
            }
        }
    }

    private fun isHeadsetConnected(): Boolean {
        val manager = audioManager ?: return false
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { device -> device.type in HEADSET_OUTPUT_TYPES }
    }

    private fun onTtsInitialized(status: Int) {
        val queued = synchronized(engineLock) {
            val engine = textToSpeech
            if (status != TextToSpeech.SUCCESS || engine == null) {
                tracker.onInitFailed()
                return
            }
            configureEngine(engine)
            tracker.onInitSucceeded(AudioCueSpeechFormatter.SAMPLE_UTTERANCE)
        }
        for (speech in queued) {
            speakQueued(speech)
        }
    }

    private fun configureEngine(engine: TextToSpeech) {
        engine.setAudioAttributes(speechAttributes)
        val preferredResult = engine.setLanguage(Locale.TRADITIONAL_CHINESE)
        if (
            preferredResult == TextToSpeech.LANG_MISSING_DATA ||
            preferredResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(Locale.getDefault())
        }
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    handleUtteranceFinished(utteranceId)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    handleUtteranceFinished(utteranceId)
                }

                @Deprecated("Required override for legacy UtteranceProgressListener contract")
                override fun onError(utteranceId: String?) {
                    handleUtteranceFinished(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    handleUtteranceFinished(utteranceId)
                }
            }
        )
    }

    private fun speakQueued(speech: QueuedSpeech) {
        val dispatchSucceeded = synchronized(engineLock) {
            val engine = textToSpeech ?: return@synchronized false
            requestDuckingAudioFocusLocked()
            val result = engine.speak(
                speech.text,
                TextToSpeech.QUEUE_ADD,
                null,
                speech.utteranceId
            )
            result == TextToSpeech.SUCCESS
        }
        if (!dispatchSucceeded) {
            handleUtteranceFinished(speech.utteranceId)
        }
    }

    private fun handleUtteranceFinished(utteranceId: String?) {
        if (tracker.onUtteranceFinished(utteranceId)) {
            abandonAudioFocus()
        }
    }

    private fun requestDuckingAudioFocusLocked() {
        val manager = audioManager ?: return
        if (activeFocusRequest != null) {
            return
        }
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes)
            .setOnAudioFocusChangeListener { }
            .build()
        activeFocusRequest = request
        manager.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        val request = synchronized(engineLock) {
            val current = activeFocusRequest
            activeFocusRequest = null
            current
        }
        if (request != null) {
            manager.abandonAudioFocusRequest(request)
        }
    }

    private companion object {
        private val HEADSET_OUTPUT_TYPES: Set<Int> = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET
        )
    }
}
