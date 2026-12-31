package dev.phonepet.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

/** The first page of the app: the pet in its meadow, the time that is left, today, and the settings. */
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
        Modifier
            .fillMaxSize()
            .background(Look.background)
            .then(if (pet == null) Modifier else Modifier.watchedBy(pet)),
        Alignment.TopCenter,
    ) {
        val scroll = rememberScrollState()
        val statusBar = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        val floor = statusBar + 16.dp + PET_HEIGHT * PetState.FLOOR
        if (reading != null) {
            val scrolled = Modifier.graphicsLayer { translationY = -scroll.value.toFloat() }
            Scene(hour, mood(reading), motion, floor, Look.background, scrolled)
        }
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(scroll)
                // The room for the status bar is inside the scrolling part, so a jump is never cut off.
                .safeDrawingPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(PET_HEIGHT)) {
                if (pet != null && reading != null) {
                    val description = stringResource(R.string.pet_description, feeling(reading).text())
                    Pet(pet, description, Modifier.fillMaxSize(), SHADOW, motion, talk, onSound)
                    if (pet.hits > 1) BallHits(pet.hits, isNight(hour), Modifier.align(Alignment.TopStart))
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
                AskPeek(onPeek, onNoPeek)
                Spacer(Modifier.height(12.dp))
            }
            if (newPresent) {
                NewPresent(onPet)
                Spacer(Modifier.height(12.dp))
            }
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Look.ground)) {
                val apps = pluralStringResource(R.plurals.apps_picked, appsPicked, appsPicked)
                Setting(stringResource(R.string.setting_apps), apps, onApps)
                val limit = duration(limitMinutes.toLong()).text()
                Setting(stringResource(R.string.setting_limit), limit, onLimit)
                Setting(stringResource(R.string.setting_pet), outfit.species.name, onPet)
                Setting(stringResource(R.string.setting_week), "", onWeek)
                Setting(stringResource(R.string.setting_peek), onOrOff(peek), onPeek)
                Setting(stringResource(R.string.setting_sounds), onOrOff(sounds), onSounds)
                Setting(stringResource(R.string.setting_about), "", onAbout)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** How often the ball was kept in the air. It is written on the sky, so its colour goes with the hour. */
@Composable
private fun BallHits(hits: Int, night: Boolean, modifier: Modifier) {
    val color = if (night) Color(0xFFF6F2E9) else Color(0xFF22305F)
    Say(hits.toString(), Look.number, modifier.padding(start = 8.dp), color)
}

/** The time that is left, how the pet feels, and what helps. Or what is missing to know that. */
@Composable
private fun Headline(reading: Reading, onAccess: () -> Unit, onApps: () -> Unit) {
    val center = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    if (reading is Reading.Known) {
        val over = reading.timeLeft == 0L
        val minutes = if (over) reading.overLimit / PetHealth.MINUTE else roundedUp(reading.timeLeft)
        val meaning = stringResource(if (over) R.string.over_today else R.string.left_today)
        Say(duration(minutes).text(), Look.number, center, align = TextAlign.Center)
        Say(meaning, Look.label, center, Look.inkSoft, TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Say(feeling(reading).text(), Look.strong, center, align = TextAlign.Center)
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

@Composable
private fun AskPeek(onYes: () -> Unit, onNo: () -> Unit) =
    Column(Modifier.fillMaxWidth().card(), Arrangement.spacedBy(6.dp)) {
        Say(stringResource(R.string.ask_peek_title), Look.strong)
        Say(stringResource(R.string.ask_peek), Look.body)
        Spacer(Modifier.height(6.dp))
        BigButton(stringResource(R.string.ask_peek_yes), onYes)
        QuietButton(stringResource(R.string.ask_peek_no), onNo)
    }

@Composable
private fun NewPresent(onLook: () -> Unit) =
    Column(Modifier.fillMaxWidth().card(), Arrangement.spacedBy(14.dp)) {
        Say(stringResource(R.string.present_title), Look.label)
        BigButton(stringResource(R.string.present_look), onLook)
    }

@Composable
private fun Setting(name: String, value: String, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 60.dp)
        .padding(horizontal = 20.dp, vertical = 14.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Say(name, Look.label, Modifier.weight(1f))
    Say(value, Look.label, color = Look.inkSoft)
}

@Composable
private fun onOrOff(on: Boolean) = stringResource(if (on) R.string.on else R.string.off)
