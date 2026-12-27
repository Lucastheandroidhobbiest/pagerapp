package com.lucastestlab.pagerapp.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.lucastestlab.pagerapp.model.PagerAlertSettings
import com.lucastestlab.pagerapp.model.TaskPriority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Styrer pager-lyd og vibration på Telefonen.
 *
 * UDVIKLINGSUNDTAGELSE:
 * Når [PagerAlertSettings.soundEnabled] er false (standard under udvikling), afspilles INGEN lyd,
 * så omgivelserne ikke bliver forstyrret. Når brugeren slår lyd til, afspilles en klassisk
 * syntetiseret pager-bip-sekvens (2400 Hz) uden brug af eksterne lydfiler.
 */
class PagerAlertEngine(private val context: Context) {

    private var alertJob: Job? = null
    private val sampleRate = 44100
    private val beepFrequencyHz = 2400.0

    fun triggerAlert(
        priority: TaskPriority,
        settings: PagerAlertSettings,
        scope: CoroutineScope
    ) {
        stopAlert()

        if (settings.vibrationEnabled) {
            vibratePattern(priority)
        }

        // Udviklingsundtagelse: Spil KUN lyd hvis brugeren eksplicit har slået pager-lyd TIL
        if (!settings.soundEnabled) return

        alertJob = scope.launch(Dispatchers.Default) {
            val repeats = if (priority == TaskPriority.URGENT) 3 else 2
            repeat(repeats) {
                if (!isActive) return@launch
                playSinglePagerBurst(priority)
                delay(if (priority == TaskPriority.URGENT) 350L else 550L)
            }
        }
    }

    fun stopAlert() {
        alertJob?.cancel()
        alertJob = null
        getVibrator()?.cancel()
    }

    private fun playSinglePagerBurst(priority: TaskPriority) {
        val beepMs = if (priority == TaskPriority.URGENT) 90 else 110
        val gapMs = if (priority == TaskPriority.URGENT) 70 else 90
        val beepsInBurst = if (priority == TaskPriority.URGENT) 3 else 2

        val pcm = buildBeepBurstPcm(beepsInBurst, beepMs, gapMs)
        val bufferSizeBytes = pcm.size * 2

        val track = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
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
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                AudioTrack(
                    android.media.AudioManager.STREAM_NOTIFICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes,
                    AudioTrack.MODE_STATIC
                )
            }
        }.getOrNull() ?: return

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val totalDurationMs = (beepsInBurst * (beepMs + gapMs)).toLong() + 40L
            Thread.sleep(totalDurationMs)
        } catch (_: Exception) {
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun buildBeepBurstPcm(beeps: Int, beepMs: Int, gapMs: Int): ShortArray {
        val beepSamples = (sampleRate * beepMs) / 1000
        val gapSamples = (sampleRate * gapMs) / 1000
        val totalSamples = beeps * (beepSamples + gapSamples)
        val data = ShortArray(totalSamples)
        val fadeSamples = (sampleRate * 5) / 1000 // 5 ms blød ind-/udtoning mod kliklyde
        val amplitude = 0.45 * Short.MAX_VALUE

        var offset = 0
        for (b in 0 until beeps) {
            for (i in 0 until beepSamples) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > beepSamples - fadeSamples -> (beepSamples - i).toDouble() / fadeSamples
                    else -> 1.0
                }
                val angle = 2.0 * PI * i * beepFrequencyHz / sampleRate
                data[offset + i] = (sin(angle) * amplitude * env).toInt().toShort()
            }
            offset += beepSamples + gapSamples
        }
        return data
    }

    @Suppress("DEPRECATION")
    private fun vibratePattern(priority: TaskPriority) {
        val vibrator = getVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val pattern = if (priority == TaskPriority.URGENT) {
            longArrayOf(0, 150, 80, 150, 80, 220)
        } else {
            longArrayOf(0, 120, 100, 120)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            vibrator.vibrate(pattern, -1)
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
