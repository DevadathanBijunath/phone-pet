package dev.phonepet.data

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import dev.phonepet.ui.Talk
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Listens until you stop talking and says it back in a squeaky voice.
 *
 * What it hears stays in the phone's memory until it has been said back. It is never written down.
 */
class Echo(private val talk: Talk) {
    @Volatile private var running = 0

    /** Needs the microphone permission. Asking again while it listens or talks stops it. */
    fun toggle() = if (talk.mode == Talk.Mode.QUIET) start() else stop()

    fun stop() {
        running++
        talk.mode = Talk.Mode.QUIET
    }

    private fun start() {
        val me = ++running
        talk.level = 0f
        talk.mode = Talk.Mode.LISTENING
        thread(name = "echo") {
            try {
                val heard = listen(me)
                if (heard != null && running == me) say(heard, me)
            } catch (e: RuntimeException) {
                // Another app is using the microphone, for example during a call.
                Log.w("PhonePet", "Could not listen", e)
            } finally {
                if (running == me) talk.mode = Talk.Mode.QUIET
            }
        }
    }

    @SuppressLint("MissingPermission") // The caller asks first, and without it this throws and is caught.
    private fun listen(me: Int): ShortArray? {
        val least = AudioRecord.getMinBufferSize(HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val microphone = AudioRecord(
            MediaRecorder.AudioSource.MIC, HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(least, PIECE * 8),
        )
        try {
            microphone.startRecording()
            val all = ShortArray(HZ * MOST_SECONDS)
            val hearing = Hearing()
            var n = 0
            while (running == me && n + PIECE <= all.size) {
                val got = microphone.read(all, n, PIECE)
                if (got <= 0) break
                hearing.add(loudness(all, n, got))
                n += got
                if (hearing.done) break
            }
            if (!hearing.heard) return null
            // Without the wait before the first word and after the last one.
            val from = max(0, hearing.first - 5) * PIECE
            val to = min(n, (hearing.last + 7) * PIECE)
            return tidy(all.copyOfRange(from, to))
        } finally {
            microphone.release()
        }
    }

    private fun say(words: ShortArray, me: Int) {
        val speaker = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            // Played faster than it was recorded, so it is higher.
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate((HZ * SQUEAKY).toInt()).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(words.size * 2)
            .build()
        try {
            speaker.write(words, 0, words.size)
            speaker.play()
            talk.mode = Talk.Mode.SPEAKING
            val until = System.nanoTime() + (words.size / (HZ * SQUEAKY) * 1e9).toLong() + 300_000_000L
            while (running == me && System.nanoTime() < until) {
                val at = speaker.playbackHeadPosition
                if (at >= words.size) break
                talk.level = min(1f, loudness(words, at, min(PIECE, words.size - at)) / 5500f)
                Thread.sleep(16)
            }
        } finally {
            speaker.release()
        }
    }

    private companion object {
        const val HZ = 16_000
        const val SQUEAKY = 1.55
        /** A fiftieth of a second. */
        const val PIECE = 320
        const val MOST_SECONDS = 10
    }
}

internal fun loudness(samples: ShortArray, from: Int, count: Int): Float {
    if (count <= 0) return 0f
    var sum = 0.0
    for (i in from until from + count) sum += samples[i].toDouble() * samples[i]
    return sqrt(sum / count).toFloat()
}

/** Quiet voices are made louder. */
internal fun tidy(words: ShortArray): ShortArray {
    val most = words.maxOf { kotlin.math.abs(it.toInt()) }.coerceAtLeast(1)
    val more = (26_000f / most).coerceIn(1f, 8f)
    return ShortArray(words.size) { (words[it] * more).toInt().coerceIn(-32_767, 32_767).toShort() }
}

/** Finds where the words start and stop, one piece of a fiftieth of a second at a time. */
internal class Hearing {
    var first = -1
        private set
    var last = -1
        private set
    private var n = 0
    private var room = Float.MAX_VALUE
    private var loudInARow = 0

    val heard get() = first >= 0

    /** Quiet for a while after some words, or nobody said anything. */
    val done get() = if (heard) n - last > QUIET_AFTER else n > NOBODY

    fun add(loudness: Float) {
        // The first pieces can be empty while the microphone wakes up.
        if (loudness > 1f) room = min(room, loudness) * 1.002f
        val loud = loudness > max(LEAST, room * 3.2f)
        loudInARow = if (loud) loudInARow + 1 else 0
        if (loudInARow >= 3) {
            if (first < 0) first = n - 2
            last = n
        }
        n++
    }

    private companion object {
        const val LEAST = 260f
        const val QUIET_AFTER = 38
        const val NOBODY = 250
    }
}
