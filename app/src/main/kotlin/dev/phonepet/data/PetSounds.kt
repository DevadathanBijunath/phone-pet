package dev.phonepet.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import dev.phonepet.bunny.Sound
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The pet's little noises. They are worked out here, so there are no sound files in the app. */
class PetSounds(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val tracks = HashMap<Sound, AudioTrack>()

    fun play(sound: Sound) {
        // A phone on silent stays silent.
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        try {
            val track = tracks.getOrPut(sound) { track(notes(sound)) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: RuntimeException) {
            // No free sound channel. The pet is quiet this time.
            Log.w("PhonePet", "No sound", e)
        }
    }

    fun close() {
        tracks.values.forEach(AudioTrack::release)
        tracks.clear()
    }

    private fun track(samples: ShortArray) = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply { write(samples, 0, samples.size) }
}

internal const val RATE = 22_050

/** Every noise as a list of samples. */
internal fun notes(sound: Sound): ShortArray = when (sound) {
    Sound.SQUEAK -> Notes(.16).apply { tone(.0, .13, 820.0, 1450.0, .5) }
    Sound.GIGGLE -> Notes(.75).apply { for (i in 0..5) tone(i * .115, .085, 1250.0 - i * 45, 1020.0 - i * 45, .42) }
    Sound.BOING -> Notes(.3).apply { tone(.0, .28, 210.0, 560.0, .6, wobble = 24.0) }
    Sound.SNEEZE -> Notes(.34).apply { hiss(.0, .2, .5, .55); tone(.02, .2, 1300.0, 500.0, .35) }
    Sound.MUNCH -> Notes(1.5).apply { for (i in 0..4) { hiss(.08 + i * .3, .07, .45, .35); hiss(.17 + i * .3, .05, .3, .25) } }
    Sound.WHEE -> Notes(.75).apply { tone(.0, .32, 650.0, 1650.0, .42); tone(.31, .4, 1650.0, 800.0, .42, wobble = 9.0) }
    Sound.BUMP -> Notes(.18).apply { tone(.0, .16, 190.0, 70.0, .85) }
    Sound.HUFF -> Notes(.42).apply { hiss(.0, .36, .3, .12); tone(.02, .3, 330.0, 210.0, .4) }
    Sound.PURR -> Notes(1.1).apply { for (i in 0..23) tone(i * .044, .04, 118.0, 92.0, .5) }
}.samples()

private class Notes(seconds: Double) {
    private val sum = DoubleArray((seconds * RATE).toInt())
    private val random = Random(4)

    /** A soft note that slides from one pitch to another. */
    fun tone(start: Double, seconds: Double, from: Double, to: Double, loud: Double, wobble: Double = 0.0) {
        var turn = 0.0
        each(start, seconds) { q, t ->
            val pitch = from * (to / from).pow(q) * (1 + if (wobble > 0) sin(t * wobble * 2 * PI) * .06 else .0)
            turn += 2 * PI * pitch / RATE
            (sin(turn) + .28 * sin(turn * 2) + .1 * sin(turn * 3)) * loud * swell(q, t, seconds)
        }
    }

    /** A breath or a crunch. The higher [bright], the sharper. */
    fun hiss(start: Double, seconds: Double, loud: Double, bright: Double) {
        var soft = 0.0
        each(start, seconds) { q, t ->
            soft += (random.nextDouble(-1.0, 1.0) - soft) * bright
            soft * loud * 1.6 * swell(q, t, seconds) * exp(-q * 2.2)
        }
    }

    /** No clicks at the start and the end. */
    private fun swell(q: Double, t: Double, seconds: Double) = min(1.0, min(t / .008, (seconds - t) / (seconds * .35))) * (1 - q * .25)

    private inline fun each(start: Double, seconds: Double, sample: (q: Double, t: Double) -> Double) {
        val first = (start * RATE).toInt()
        val n = (seconds * RATE).toInt()
        for (i in 0 until n) if (first + i < sum.size) sum[first + i] += sample(i / n.toDouble(), i / RATE.toDouble())
    }

    fun samples() = ShortArray(sum.size) { (sum[it].coerceIn(-1.0, 1.0) * 22_000).toInt().toShort() }
}
