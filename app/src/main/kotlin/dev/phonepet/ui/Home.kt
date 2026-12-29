package dev.phonepet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.bunny.Sound
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.Unknown
import dev.phonepet.pets.Outfit

private val PET_HEIGHT = 300.dp

/** Under the pet. See-through, so it fits every ground. */
val SHADOW = Color(0x2E10182F)

@Composable
fun HomePage(
    reading: Reading?,
    lastMood: Mood?,
    outfit: Outfit,
    newPresent: Boolean,
    peek: Boolean,
    motion: Motion?,
    talk: Talk,
    sounds: Boolean,
    /** Ask once if the pet may come out over other apps. */
    askPeek: Boolean,
    hour: Float,
    now: Long,
    clock: (Long) -> String,
    appsPicked: Int,
    limitMinutes: Int,
    onSound: (Sound) -> Unit,
    onTalk: () -> Unit,
    onSounds: () -> Unit,
    onNoPeek: () -> Unit,
    onAccess: () -> Unit,
    onApps: () -> Unit,
    onLimit: () -> Unit,
    onPet: () -> Unit,
    onWeek: () -> Unit,
    onPeek: () -> Unit,
    onAbout: () -> Unit,
) {
    // Until the first reading arrives, keep the space but claim nothing.
    val pet = if (reading == null) null else mood(reading).let { rememberPet(it, outfit, lastMood ?: it) }
    Box(
        Modifier.fillMaxSize().background(Look.background).then(if (pet == null) Modifier else Modifier.watchedBy(pet)),
        Alignment.TopCenter,
    ) {
        val scroll = rememberScrollState()
        val floor = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() + 16.dp + PET_HEIGHT * PetState.FLOOR
        if (reading != null) Scene(hour, mood(reading), motion, floor, Look.background, Modifier.graphicsLayer { translationY = -scroll.value.toFloat() })
        Column(
            // The room for the status bar is inside the scrolling part, so a jump is never cut off.
            Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(scroll).safeDrawingPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(PET_HEIGHT)) {
                if (pet != null && reading != null) {
                    Pet(pet, stringResource(R.string.pet_description, feeling(reading).text()), Modifier.fillMaxSize(), SHADOW, motion, talk, onSound)
                    if (pet.hits > 1) Say(pet.hits.toString(), Look.number, Modifier.align(Alignment.TopStart).padding(start = 8.dp), if (isNight(hour)) Color(0xFFF6F2E9) else Color(0xFF22305F))
                }
            }
            if (reading != null) {
                Spacer(Modifier.height(26.dp))
                if (pet != null) {
                    val food = outfit.species.food
                    ToyRow(food, talk, { pet.play.feed(food) }, { pet.play.throwBall() }, onTalk)
                }
                Spacer(Modifier.height(22.dp))
                Headline(reading, onAccess, onApps)
                Spacer(Modifier.height(24.dp))
                if (reading is Reading.Known) {
                    Today(reading, now, clock)
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (askPeek && reading is Reading.Known) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp),
                    Arrangement.spacedBy(6.dp),
                ) {
                    Say(stringResource(R.string.ask_peek_title), Look.label.copy(fontWeight = Look.title.fontWeight))
                    Say(stringResource(R.string.ask_peek), Look.body)
                    Spacer(Modifier.height(6.dp))
                    BigButton(stringResource(R.string.ask_peek_yes), onPeek)
                    QuietButton(stringResource(R.string.ask_peek_no), onNoPeek)
                }
                Spacer(Modifier.height(12.dp))
            }
            if (newPresent) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp),
                    Arrangement.spacedBy(14.dp),
                ) {
                    Say(stringResource(R.string.present_title), Look.label)
                    BigButton(stringResource(R.string.present_look), onPet)
                }
                Spacer(Modifier.height(12.dp))
            }
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Look.ground)) {
                Setting(stringResource(R.string.setting_apps), pluralStringResource(R.plurals.apps_picked, appsPicked, appsPicked), onApps)
                Setting(stringResource(R.string.setting_limit), duration(limitMinutes.toLong()).text(), onLimit)
                Setting(stringResource(R.string.setting_pet), outfit.species.name, onPet)
                Setting(stringResource(R.string.setting_week), "", onWeek)
                Setting(stringResource(R.string.setting_peek), stringResource(if (peek) R.string.on else R.string.off), onPeek)
                Setting(stringResource(R.string.setting_sounds), stringResource(if (sounds) R.string.on else R.string.off), onSounds)
                Setting(stringResource(R.string.setting_about), "", onAbout)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Headline(reading: Reading, onAccess: () -> Unit, onApps: () -> Unit) {
    val center = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    if (reading is Reading.Known) {
        val over = reading.timeLeft == 0L
        val minutes = if (over) reading.overLimit / PetHealth.MINUTE else roundedUp(reading.timeLeft)
        Say(duration(minutes).text(), Look.number, center, align = TextAlign.Center)
        Say(stringResource(if (over) R.string.over_today else R.string.left_today), Look.label, center, Look.inkSoft, TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Say(feeling(reading).text(), Look.label.copy(fontWeight = Look.title.fontWeight), center, align = TextAlign.Center)
        Spacer(Modifier.height(2.dp))
        Say(whatHelps(reading).text(), Look.body, center, align = TextAlign.Center)
    } else if (reading is Reading.NotSure) {
        Say(feeling(reading).text(), Look.title, center, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Say(whatHelps(reading).text(), Look.body, center, align = TextAlign.Center)
        val button = when (reading.why) {
            Unknown.NO_ACCESS -> R.string.unsure_access_button to onAccess
            Unknown.NO_APPS_CHOSEN -> R.string.unsure_apps_button to onApps
            Unknown.NO_DATA -> null
        }
        if (button != null) {
            Spacer(Modifier.height(20.dp))
            BigButton(stringResource(button.first), button.second)
        }
    }
}

/** The day from midnight to midnight, with the moments spent in the chosen apps marked on it. */
@Composable
private fun Today(reading: Reading.Known, now: Long, clock: (Long) -> String) {
    val line = Look.line
    val used = Look.used
    val ink = Look.ink
    val usedText = duration(reading.usedToday / PetHealth.MINUTE).text()
    val description = stringResource(R.string.day_description, usedText, duration(reading.limit / PetHealth.MINUTE).text())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Look.ground)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Say(stringResource(R.string.day_title), Look.label)
            Say(stringResource(R.string.day_used, usedText), Look.label, color = Look.inkSoft)
        }
        Spacer(Modifier.height(16.dp))
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val length = (reading.dayEnd - reading.dayStart).toFloat()
            fun x(time: Long) = ((time - reading.dayStart) / length).coerceIn(0f, 1f) * size.width
            bar(0f, size.width, 6.dp.toPx(), line)
            for (session in reading.todaySessions) {
                val start = x(session.start)
                bar(start, maxOf(x(session.end), start + 3.dp.toPx()), 20.dp.toPx(), used)
            }
            bar(x(now) - 1.5f.dp.toPx(), x(now) + 1.5f.dp.toPx(), size.height, ink)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            val quarter = (reading.dayEnd - reading.dayStart) / 4
            for (i in 0..4) Say(clock(reading.dayStart + i * quarter), Look.small, color = Look.inkSoft)
        }
    }
}

private fun DrawScope.bar(from: Float, to: Float, height: Float, color: Color) = drawRoundRect(
    color, Offset(from, (size.height - height) / 2), Size(to - from, height),
    CornerRadius(minOf(height, to - from) / 2),
)

@Composable
private fun Setting(name: String, value: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 14.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Say(name, Look.label, Modifier.weight(1f))
    Say(value, Look.label, color = Look.inkSoft)
}
