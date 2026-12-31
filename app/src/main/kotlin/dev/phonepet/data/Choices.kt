package dev.phonepet.data

import android.content.Context
import androidx.core.content.edit
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Wear
import dev.phonepet.pets.petCalled
import java.time.LocalDate

/** What the person picked, the last mood they saw and the diary. This is all the app ever saves. */
class Choices(context: Context) {
    private val store = context.applicationContext.getSharedPreferences("choices", Context.MODE_PRIVATE)

    var apps: Set<String>
        get() = store.getStringSet("apps", null)?.toSet() ?: emptySet()
        set(value) = store.edit { putStringSet("apps", value) }

    var limitMinutes: Int
        get() = store.getInt("limit_minutes", DEFAULT_LIMIT)
        set(value) = store.edit { putInt("limit_minutes", value) }

    var setUp: Boolean
        get() = store.getBoolean("set_up", false)
        set(value) = store.edit { putBoolean("set_up", value) }

    /** So that the pet starts from it next time and shows the change. Its health is never worked out from it. */
    var lastMood: Mood?
        get() = store.getString("last_mood", null)?.let { name -> Mood.entries.find { it.name == name } }
        set(value) = store.edit { putString("last_mood", value?.name) }

    var outfit: Outfit
        get() {
            val species = petCalled(store.getString("pet", null))
            val coatName = store.getString("coat", null)
            val coat = species.coats.find { it.name == coatName } ?: species.coats.first()
            return Outfit(species, coat, Wear.called(store.getString("wear", null)))
        }
        set(value) = store.edit {
            putString("pet", value.species.id)
            putString("coat", value.coat.name)
            putString("wear", value.wear?.name)
        }

    /** How many presents the person has already looked at. */
    var presentsSeen: Int
        get() = store.getInt("presents_seen", 0)
        set(value) = store.edit { putInt("presents_seen", value) }

    /** Peek in over the picked apps. */
    var peek: Boolean
        get() = store.getBoolean("peek", false)
        set(value) = store.edit { putBoolean("peek", value) }

    /** They said no to the pet coming out over other apps, so do not ask on the home screen again. */
    var noPeek: Boolean
        get() = store.getBoolean("no_peek", false)
        set(value) = store.edit { putBoolean("no_peek", value) }

    /** Where the timer pet sits, in dp from the bottom left corner. Null until the person moves it. */
    var petX: Int?
        get() = store.getInt("pet_x", -1).takeIf { it >= 0 }
        set(value) = store.edit { putInt("pet_x", value ?: -1) }

    var petY: Int?
        get() = store.getInt("pet_y", -1).takeIf { it >= 0 }
        set(value) = store.edit { putInt("pet_y", value ?: -1) }

    var sounds: Boolean
        get() = store.getBoolean("sounds", true)
        set(value) = store.edit { putBoolean("sounds", value) }

    /** Which day and limit the pet last called "time is up" for, and how often. See LimitCall. */
    var lastCall: String
        get() = store.getString("last_call", null).orEmpty()
        set(value) = store.edit { putString("last_call", value) }

    var diary: String
        get() = store.getString("diary", null).orEmpty()
        set(value) = store.edit { putString("diary", value) }

    /** The diary starts here. Days before the app was set up do not count. */
    var firstDay: LocalDate?
        get() = store.getString("first_day", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        set(value) = store.edit { putString("first_day", value?.toString()) }

    private companion object {
        const val DEFAULT_LIMIT = 60
    }
}
