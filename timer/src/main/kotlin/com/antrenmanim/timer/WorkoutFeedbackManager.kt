package com.antrenmanim.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

class WorkoutFeedbackManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var ttsReady = false

    private var tts: TextToSpeech? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val trLocale = Locale("tr", "TR")
                    val langResult = tts?.setLanguage(trLocale)
                    ttsReady = langResult != TextToSpeech.LANG_MISSING_DATA &&
                        langResult != TextToSpeech.LANG_NOT_SUPPORTED
                    tts?.setSpeechRate(1.02f)
                }
            }
        } catch (_: Throwable) {
            ttsReady = false
        }
    }

    fun playUrgentTick(vibrationEnabled: Boolean, soundEnabled: Boolean, remainingSeconds: Int) {
        if (vibrationEnabled) {
            vibrateOneShot(durationMs = 24L, amplitude = 140)
        }
        if (soundEnabled && remainingSeconds in 1..3) {
            playBeep(freqHz = 760.0, durationMs = 75)
        }
    }

    fun playCompletion(
        vibrationEnabled: Boolean,
        soundEnabled: Boolean,
        ttsEnabled: Boolean,
        announcementText: String
    ) {
        if (vibrationEnabled) {
            vibratePattern(longArrayOf(0, 110, 70, 180, 70, 220))
        }
        if (soundEnabled) {
            scope.launch {
                playBeepSync(freqHz = 880.0, durationMs = 110)
                Thread.sleep(70)
                playBeepSync(freqHz = 1175.0, durationMs = 180)
            }
        }
        if (ttsEnabled && ttsReady && announcementText.isNotBlank()) {
            tts?.speak(announcementText, TextToSpeech.QUEUE_FLUSH, null, "antrenmanim_timer_done")
        }
    }

    fun playSetCompleteHaptic(vibrationEnabled: Boolean, soundEnabled: Boolean) {
        if (vibrationEnabled) {
            vibrateOneShot(durationMs = 35L, amplitude = 180)
        }
        if (soundEnabled) {
            playBeep(freqHz = 660.0, durationMs = 60)
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        } catch (_: Throwable) {
        }
    }

    private fun vibratePattern(timings: LongArray) {
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(timings, -1))
        } catch (_: Throwable) {
        }
    }

    private fun playBeep(freqHz: Double, durationMs: Int) {
        scope.launch {
            playBeepSync(freqHz, durationMs)
        }
    }

    private fun playBeepSync(freqHz: Double, durationMs: Int) {
        try {
            val sampleRate = 22050
            val numSamples = (sampleRate * durationMs) / 1000
            val samples = ShortArray(numSamples)
            val fadeSamples = (numSamples * 0.15).toInt().coerceAtLeast(1)

            for (i in 0 until numSamples) {
                val angle = 2.0 * PI * i * freqHz / sampleRate
                var env = 1.0
                if (i < fadeSamples) env = i.toDouble() / fadeSamples
                if (i > numSamples - fadeSamples) env = (numSamples - i).toDouble() / fadeSamples
                samples[i] = (sin(angle) * env * 12000).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Throwable) {
        }
    }
}
