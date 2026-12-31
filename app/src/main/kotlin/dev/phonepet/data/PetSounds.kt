package dev.phonepet.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import dev.phonepet.bunny.Sound

/** Plays the pet's little noises. They are worked out in Notes.kt, so there are no sound files in the app. */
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

    private fun track(samples: ShortArray) =
        playerFor(samples, RATE, AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .apply { write(samples, 0, samples.size) }
}

/** A player with room for exactly these samples. [kind] tells Android if they are words or noises. */
internal fun playerFor(samples: ShortArray, rate: Int, kind: Int): AudioTrack = AudioTrack.Builder()
    .setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(kind)
            .build(),
    )
    .setAudioFormat(
        AudioFormat.Builder()
            .setSampleRate(rate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build(),
    )
    .setTransferMode(AudioTrack.MODE_STATIC)
    .setBufferSizeInBytes(samples.size * 2) // Each sample is two bytes.
    .build()
