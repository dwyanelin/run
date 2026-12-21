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

@Singleton
public class AndroidAudioCueSpeaker @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioCueSpeaker {
    private val lock = Any()
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var textToSpeech: TextToSpeech? = null
    private var isReady: Boolean = false
    private var isInitializing: Boolean = false
    private val pendingUtterances: MutableList<String> = mutableListOf()
    private var activeFocusRequest: AudioFocusRequest? = null

    private val speechAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    override fun speak(event: AudioCueEvent, config: AudioCueConfig) {
        val text = AudioCueSpeechFormatter.formatUtterance(event, config) ?: return
        if (config.headsetOnly && !isHeadsetConnected()) {
            return
        }
        enqueueAndSpeak(text)
    }

    override fun speakSample(config: AudioCueConfig) {
        if (config.headsetOnly && !isHeadsetConnected()) {
            return
        }
        enqueueAndSpeak(AudioCueSpeechFormatter.SAMPLE_UTTERANCE)
    }

    private fun isHeadsetConnected(): Boolean {
        val manager = audioManager ?: return false
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { device -> device.type in HEADSET_OUTPUT_TYPES }
    }

    private fun enqueueAndSpeak(text: String) {
        synchronized(lock) {
            if (isReady && textToSpeech != null) {
                speakNowLocked(text)
                return
            }
            pendingUtterances.add(text)
            if (isInitializing) {
                return
            }
            isInitializing = true
            textToSpeech = TextToSpeech(context) { status ->
                onTtsInitialized(status)
            }
        }
    }

    private fun onTtsInitialized(status: Int) {
        synchronized(lock) {
            isInitializing = false
            val engine = textToSpeech
            if (status != TextToSpeech.SUCCESS || engine == null) {
                pendingUtterances.clear()
                isReady = false
                return
            }
            configureEngine(engine)
            isReady = true
            val queued = pendingUtterances.toList()
            pendingUtterances.clear()
            for (utterance in queued) {
                speakNowLocked(utterance)
            }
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
                    abandonAudioFocus()
                }

                @Deprecated("Required override for legacy UtteranceProgressListener contract")
                override fun onError(utteranceId: String?) {
                    abandonAudioFocus()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    abandonAudioFocus()
                }
            }
        )
    }

    private fun speakNowLocked(text: String) {
        val engine = textToSpeech ?: return
        requestDuckingAudioFocus()
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
    }

    private fun requestDuckingAudioFocus() {
        val manager = audioManager ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes)
            .setOnAudioFocusChangeListener { }
            .build()
        activeFocusRequest = request
        manager.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        val request = synchronized(lock) {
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
