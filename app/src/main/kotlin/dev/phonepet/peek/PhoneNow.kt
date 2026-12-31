package dev.phonepet.peek

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.provider.Settings
import dev.phonepet.health.Busy

/** What is going on that is more important than a pet. None of this needs a permission. */
internal fun busyNow(context: Context): Busy {
    val audio = context.getSystemService(AudioManager::class.java)
    val playing = audio.activePlaybackConfigurations.map { it.audioAttributes.usage }
    val ringing = AudioAttributes.USAGE_NOTIFICATION_RINGTONE in playing
    val talking = AudioAttributes.USAGE_VOICE_COMMUNICATION in playing
    return Busy(
        locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked,
        call = audio.mode != AudioManager.MODE_NORMAL || ringing || talking,
        alarm = AudioAttributes.USAGE_ALARM in playing,
    )
}

/** The person turned animations off in the phone's settings. */
internal fun animationsOff(context: Context) =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
