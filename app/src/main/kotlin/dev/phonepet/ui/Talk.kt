package dev.phonepet.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The pet repeating what it hears. The app fills this in, and the pet's ears and mouth follow it. */
@Stable
class Talk {
    enum class Mode { QUIET, LISTENING, SPEAKING }

    var mode by mutableStateOf(Mode.QUIET)

    /** How loud it is speaking now, 0 to 1. */
    @Volatile var level = 0f
}
