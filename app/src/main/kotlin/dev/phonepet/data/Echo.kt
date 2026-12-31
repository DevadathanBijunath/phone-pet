package dev.phonepet.data

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import dev.phonepet.ui.Talk
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

/**
 * Listens until you stop talking and says it back in a squeaky voice.
 *
 * What it hears stays in the phone's memory until it has been said back. It is never written down.
 */
class Echo(private val talk: Talk) {
    /** Goes up at every start and stop. A thread whose number is no longer the newest one ends by itself. */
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

    /** The words without the silence around them, or null when nobody said anything. */
    @SuppressLint("MissingPermission") // The caller asks first, and without it this throws and is caught.
    private fun listen(me: Int): ShortArray? {
        val mono = AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.ENCODING_PCM_16BIT
        val least = AudioRecord.getMinBufferSize(HZ, mono, format)
        val microphone = AudioRecord(
            MediaRecorder.AudioSource.MIC, HZ, mono, format, max(least, PIECE * 8),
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
        // Played faster than it was recorded, so it is higher.
        val speaker = playerFor(words, (HZ * SQUEAKY).toInt(), AudioAttributes.CONTENT_TYPE_SPEECH)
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
        /** Samples a second. */
        const val HZ = 16_000

        /** How much faster it is said back. */
        const val SQUEAKY = 1.55

        /** A fiftieth of a second, in samples. */
        const val PIECE = 320
        const val MOST_SECONDS = 10
    }
}
