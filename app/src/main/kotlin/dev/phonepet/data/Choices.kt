package dev.phonepet.data

import android.content.Context
import androidx.core.content.edit

/** What the person picked. This is all the app ever saves. */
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

    private companion object {
        const val DEFAULT_LIMIT = 60
    }
}
