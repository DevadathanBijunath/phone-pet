package dev.phonepet.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.health.PetHealth
import dev.phonepet.health.PetState
import dev.phonepet.health.Reading
import dev.phonepet.health.Unknown

fun mood(reading: Reading): Mood = when (reading) {
    is Reading.Known -> when (reading.state) {
        PetState.HEALTHY -> Mood.HEALTHY
        PetState.TIRED -> Mood.TIRED
        PetState.SICK -> Mood.SICK
        PetState.VERY_SICK -> Mood.VERY_SICK
        PetState.SLEEPING -> Mood.SLEEPING
    }
    // Napping: we have nothing to say about its health.
    is Reading.NotSure -> Mood.SLEEPING
}

/** A sentence from strings.xml, not yet turned into text. The app and the widget both use these. */
class Words(@param:StringRes val id: Int, vararg val parts: Any)

/** Whole minutes, rounded up, so "1 min left" is true until the very end. */
fun roundedUp(millis: Long): Long = (millis + PetHealth.MINUTE - 1) / PetHealth.MINUTE

fun duration(minutes: Long): Words {
    val hours = (minutes / 60).toInt()
    val rest = (minutes % 60).toInt()
    return when {
        hours == 0 -> Words(R.string.minutes, rest)
        rest == 0 -> Words(R.string.hours, hours)
        else -> Words(R.string.hours_minutes, hours, rest)
    }
}

/** A still picture, for the widget. */
@DrawableRes
fun petPicture(mood: Mood): Int = when (mood) {
    Mood.HEALTHY -> R.drawable.pet_healthy
    Mood.TIRED -> R.drawable.pet_tired
    Mood.SICK -> R.drawable.pet_sick
    Mood.VERY_SICK -> R.drawable.pet_very_sick
    Mood.SLEEPING -> R.drawable.pet_sleeping
}

fun feeling(reading: Reading): Words = Words(
    when (reading) {
        is Reading.NotSure -> when (reading.why) {
            Unknown.NO_ACCESS -> R.string.unsure_access_title
            Unknown.NO_APPS_CHOSEN -> R.string.unsure_apps_title
            Unknown.NO_DATA -> R.string.unsure_data_title
        }
        is Reading.Known -> when (reading.state) {
            PetState.HEALTHY -> R.string.state_healthy
            PetState.TIRED -> if (reading.timeLeft == 0L) R.string.state_rested else R.string.state_tired
            PetState.SICK -> R.string.state_sick
            PetState.VERY_SICK -> R.string.state_very_sick
            PetState.SLEEPING -> R.string.state_sleeping
        }
    },
)

fun whatHelps(reading: Reading): Words = when (reading) {
    is Reading.NotSure -> Words(
        when (reading.why) {
            Unknown.NO_ACCESS -> R.string.unsure_access
            Unknown.NO_APPS_CHOSEN -> R.string.unsure_apps
            Unknown.NO_DATA -> R.string.unsure_data
        },
    )
    is Reading.Known -> {
        val rest = reading.restNeeded
        when {
            reading.state == PetState.SLEEPING -> Words(R.string.help_sleeping)
            reading.state == PetState.HEALTHY -> Words(R.string.help_healthy)
            rest == null -> Words(R.string.help_night)
            reading.leftOverFromYesterday -> Words(R.string.help_yesterday, duration(roundedUp(rest)))
            else -> Words(R.string.help_rest, duration(roundedUp(rest)))
        }
    }
}
