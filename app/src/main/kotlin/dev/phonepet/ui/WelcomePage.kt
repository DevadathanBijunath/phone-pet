package dev.phonepet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit

/** The first two pages a new person sees: what the app is, and why it needs to know which apps were used. */
@Composable
fun WelcomePage(onStart: () -> Unit) = Page(
    buttons = { BigButton(stringResource(R.string.start), onStart) },
) {
    val pet = rememberPet(Mood.HEALTHY, Outfit())
    Pet(pet, stringResource(R.string.app_name), Modifier.fillMaxWidth().height(300.dp))
    Spacer(Modifier.height(16.dp))
    Title(stringResource(R.string.welcome_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.welcome_body), Look.body)
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.welcome_promise), Look.body, color = Look.inkSoft)
}

@Composable
fun AccessPage(onOpenSettings: () -> Unit, onLater: () -> Unit) = Page(
    buttons = {
        BigButton(stringResource(R.string.access_open), onOpenSettings)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.access_later), onLater)
    },
) {
    Title(stringResource(R.string.access_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.access_body), Look.body)
    Spacer(Modifier.height(24.dp))
    Column(Modifier.card(), Arrangement.spacedBy(16.dp)) {
        Fact(R.string.access_can_title, R.string.access_can)
        Fact(R.string.access_cannot_title, R.string.access_cannot)
        Fact(R.string.access_offline_title, R.string.access_offline)
    }
    Spacer(Modifier.height(20.dp))
    Say(stringResource(R.string.access_help), Look.small, color = Look.inkSoft)
}
