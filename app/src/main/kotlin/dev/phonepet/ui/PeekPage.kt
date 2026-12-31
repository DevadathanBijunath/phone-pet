package dev.phonepet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.phonepet.R

/** Lets the pet come out over other apps, with the timer and the blanket. */
@Composable
fun PeekPage(on: Boolean, onTurnOn: () -> Unit, onTurnOff: () -> Unit, onBack: () -> Unit) = Page(
    buttons = {
        val text = if (on) R.string.peek_turn_off else R.string.peek_turn_on
        BigButton(stringResource(text), if (on) onTurnOff else onTurnOn)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.back), onBack)
    },
) {
    Title(stringResource(R.string.peek_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.peek_body), Look.body)
    Spacer(Modifier.height(24.dp))
    Column(Modifier.card(), Arrangement.spacedBy(16.dp)) {
        Fact(R.string.peek_over_title, R.string.peek_over_body)
        Fact(R.string.peek_touch_title, R.string.peek_touch)
        Fact(R.string.peek_see_title, R.string.peek_see)
        Fact(R.string.peek_battery_title, R.string.peek_battery)
    }
    Spacer(Modifier.height(20.dp))
    if (!on) Say(stringResource(R.string.peek_help), Look.small, color = Look.inkSoft)
}
