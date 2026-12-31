package dev.phonepet.week

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.phonepet.R
import dev.phonepet.health.DayNote
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.WeekPage
import dev.phonepet.ui.duration
import dev.phonepet.ui.mood
import dev.phonepet.ui.text
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The last seven days, today included, as a picture on [WeekPage]. */
@Composable
internal fun Week(outfit: Outfit, notes: List<DayNote>?, reading: Reading?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    val dates = (6L downTo 0L).map(today::minusDays)
    val byDate = notes.orEmpty().associateBy { it.date }
    val known = reading as? Reading.Known
    val days = dates.map { date ->
        val name = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        val note = byDate[date]
        when {
            date == today && known != null -> {
                val used = duration(known.usedToday / PetHealth.MINUTE).text()
                WeekDay(name, stringResource(R.string.week_so_far, used), mood(known.condition))
            }
            note != null -> WeekDay(name, duration(note.usedMinutes.toLong()).text(), mood(note.mood))
            else -> WeekDay(name, stringResource(R.string.week_empty), null)
        }
    }
    val good = dates.count { byDate[it]?.good == true }
    val summary = pluralStringResource(R.plurals.week_good, good, good)
    val title = stringResource(R.string.week_picture_title)
    val name = stringResource(R.string.app_name)
    val range = remember(today, locale) {
        val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
        "${dates.first().format(format)} – ${dates.last().format(format)}"
    }
    val picture by produceState<Bitmap?>(null, outfit, days.map { it.time to it.mood }) {
        if (notes == null) return@produceState
        value = withContext(Dispatchers.Default) { weekPicture(outfit, title, range, days, summary, name) }
    }
    WeekPage(
        picture?.asImageBitmap(),
        days.joinToString { "${it.name}: ${it.time}" },
        onShare = {
            picture?.let {
                scope.launch {
                    val share = withContext(Dispatchers.IO) { shareIntent(context, it) }
                    context.startActivity(share)
                }
            }
        },
        onBack,
    )
}
