package dev.phonepet.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.ALL_PETS
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Wear

@StringRes
fun wearName(wear: Wear): Int = when (wear) {
    Wear.SCARF -> R.string.wear_scarf
    Wear.FLOWER -> R.string.wear_flower
    Wear.GLASSES -> R.string.wear_glasses
    Wear.BOW -> R.string.wear_bow
    Wear.BEANIE -> R.string.wear_beanie
    Wear.CROWN -> R.string.wear_crown
}

/** Choose the animal, its colours and what it wears. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PetPage(outfit: Outfit, goodDays: Int, onChange: (Outfit) -> Unit, onDone: () -> Unit) = Page(
    buttons = { BigButton(stringResource(R.string.done), onDone) },
) {
    key(outfit) {
        Pet(rememberPet(Mood.HEALTHY, outfit), outfit.species.name, Modifier.fillMaxWidth().height(250.dp))
    }
    Spacer(Modifier.height(16.dp))
    val gap = Arrangement.spacedBy(10.dp)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        Say(stringResource(R.string.pet_animal), Look.label)
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            for (species in ALL_PETS) Choice(species.name, species == outfit.species) { onChange(Outfit(species, wear = outfit.wear)) }
        }
        Spacer(Modifier.height(4.dp))
        Say(stringResource(R.string.pet_colour), Look.label)
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            for (coat in outfit.species.coats) Swatch(coat.name, coat.fur, coat.second, coat == outfit.coat) { onChange(outfit.copy(coat = coat)) }
        }
    }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        Say(stringResource(R.string.pet_wear), Look.label)
        Say(pluralStringResource(R.plurals.good_days_so_far, goodDays, goodDays), Look.small, color = Look.inkSoft)
        val earned = Wear.earned(goodDays)
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            Choice(stringResource(R.string.wear_nothing), outfit.wear == null) { onChange(outfit.copy(wear = null)) }
            for (wear in Wear.entries) {
                if (wear in earned) {
                    Choice(stringResource(wearName(wear)), wear == outfit.wear) { onChange(outfit.copy(wear = wear)) }
                } else {
                    val left = wear.goodDays - goodDays
                    Later(stringResource(wearName(wear)), pluralStringResource(R.plurals.good_days_left, left, left))
                }
            }
        }
        Say(stringResource(R.string.wear_promise), Look.small, color = Look.inkSoft)
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Choice(name: String, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Look.ink else Look.background)
        .selectable(on, role = Role.RadioButton, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
    Alignment.Center,
) { Say(name, Look.label, color = if (on) Look.background else Look.ink) }

/** Something the pet will get later. */
@Composable
private fun Later(name: String, wait: String) = Column(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, Look.line, RoundedCornerShape(16.dp))
        .semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 6.dp),
) {
    Say(name, Look.label, color = Look.inkSoft)
    Say(wait, Look.small, color = Look.inkSoft)
}

/** Two halves in the two colours of a coat. */
@Composable
private fun Swatch(name: String, fur: Int, second: Int, on: Boolean, onClick: () -> Unit) {
    val edge = if (on) Look.ink else Look.line
    Box(
        Modifier.size(52.dp).clip(CircleShape).border(if (on) 3.dp else 1.5.dp, edge, CircleShape)
            .selectable(on, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name }.padding(6.dp).clip(CircleShape)
            .drawBehind {
                drawRect(PetPainter.solid(fur))
                drawRect(PetPainter.solid(second), Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
            },
    )
}

/** The diary page as the picture that can be shared, so what you see is what you send. */
@Composable
fun WeekPage(picture: ImageBitmap?, description: String, onShare: () -> Unit, onBack: () -> Unit) = Page(
    buttons = {
        BigButton(stringResource(R.string.week_share), onShare, enabled = picture != null)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.back), onBack)
    },
) {
    Title(stringResource(R.string.week_title))
    Spacer(Modifier.height(16.dp))
    val frame = Modifier.fillMaxWidth().aspectRatio(4 / 5f).clip(RoundedCornerShape(24.dp))
    if (picture != null) {
        Image(picture, description, frame.border(1.dp, Look.line, RoundedCornerShape(24.dp)))
    } else {
        Box(frame.background(Look.ground))
    }
    Spacer(Modifier.height(16.dp))
    Say(stringResource(R.string.week_note), Look.small, color = Look.inkSoft)
}

@Composable
fun PeekPage(on: Boolean, onTurnOn: () -> Unit, onTurnOff: () -> Unit, onBack: () -> Unit) = Page(
    buttons = {
        BigButton(stringResource(if (on) R.string.peek_turn_off else R.string.peek_turn_on), if (on) onTurnOff else onTurnOn)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.back), onBack)
    },
) {
    Title(stringResource(R.string.peek_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.peek_body), Look.body)
    Spacer(Modifier.height(24.dp))
    Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Fact(R.string.peek_over_title, R.string.peek_over_body)
        Fact(R.string.peek_touch_title, R.string.peek_touch)
        Fact(R.string.peek_see_title, R.string.peek_see)
        Fact(R.string.peek_battery_title, R.string.peek_battery)
    }
    Spacer(Modifier.height(20.dp))
    if (!on) Say(stringResource(R.string.peek_help), Look.small, color = Look.inkSoft)
}
