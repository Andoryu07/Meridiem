package io.github.andoryu07.meridiem.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import io.github.andoryu07.meridiem.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** What finishing a task sounds and feels like. */
class Feedback(private val view: View, private val scope: CoroutineScope, private val prefs: () -> Prefs) {
    private val audio = view.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun press() = buzz(HapticFeedbackConstants.VIRTUAL_KEY)
    fun tick() = buzz(HapticFeedbackConstants.CLOCK_TICK)
    fun land() = buzz(HapticFeedbackConstants.CLOCK_TICK)

    /** Each task finished today rings one note higher on a pentatonic scale, so any run of them is a tune. */
    fun confirm(finishedToday: Int) {
        buzz(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
        play(listOf(SCALE[finishedToday.coerceIn(0, SCALE.lastIndex)]))
    }

    fun allClear() = play(listOf(0, 4, 7, 12, 16), gapMs = 85)

    private fun buzz(kind: Int) {
        if (prefs().haptics) view.performHapticFeedback(kind)
    }

    private fun play(semitones: List<Int>, gapMs: Int = 0) {
        if (!prefs().sound || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        scope.launch(Dispatchers.Default) {
            runCatching {
                val samples = bell(semitones, gapMs)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                try {
                    track.write(samples, 0, samples.size)
                    track.play()
                    delay(samples.size * 1000L / RATE + 100)
                } finally {
                    track.release()
                }
            }
        }
    }

    private fun bell(semitones: List<Int>, gapMs: Int): ShortArray {
        val gap = RATE * gapMs / 1000
        val note = (RATE * 0.9).toInt()
        val mix = FloatArray(note + gap * (semitones.size - 1))
        semitones.forEachIndexed { n, semitone ->
            val f = 523.25 * 2.0.pow(semitone / 12.0)
            for (i in 0 until note) {
                val t = i.toDouble() / RATE
                val attack = (t / 0.004).coerceAtMost(1.0)
                val fade = ((note - i) / (RATE * 0.05)).coerceAtMost(1.0)
                val v = sin(2 * PI * f * t) * exp(-5.5 * t) +
                    0.35 * sin(2 * PI * f * 2.0 * t) * exp(-9.0 * t) +
                    0.12 * sin(2 * PI * f * 4.2 * t) * exp(-20.0 * t)
                mix[i + n * gap] += (v * attack * fade).toFloat()
            }
        }
        val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(0.001f)
        return ShortArray(mix.size) { (mix[it] / peak * 0.32f * Short.MAX_VALUE).toInt().toShort() }
    }

    private companion object {
        const val RATE = 44_100
        val SCALE = listOf(0, 2, 4, 7, 9, 12, 14, 16, 19, 21)
    }
}
