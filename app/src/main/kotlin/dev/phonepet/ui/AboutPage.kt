package dev.phonepet.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.phonepet.R

/** How the pet feels, what helps it, and what the app does with what it knows. */
@Composable
fun AboutPage(onCoffee: () -> Unit, onBack: () -> Unit) = Page(
    buttons = { BigButton(stringResource(R.string.back), onBack) },
) {
    Title(stringResource(R.string.about_title))
    Spacer(Modifier.height(20.dp))
    Column(Modifier.card(), Arrangement.spacedBy(20.dp)) {
        Fact(R.string.about_feel_title, R.string.about_feel)
        Fact(R.string.about_better_title, R.string.about_better)
        Fact(R.string.about_widget_title, R.string.about_widget)
        Fact(R.string.about_private_title, R.string.about_private)
    }
    // The only place that mentions money. Never near the pet, and nothing in the app depends on it.
    Box(
        Modifier
            .padding(vertical = 12.dp)
            .align(Alignment.CenterHorizontally)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onCoffee)
            .padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        val underlined = Look.small.copy(textDecoration = TextDecoration.Underline)
        Say(stringResource(R.string.coffee), underlined, color = Look.inkSoft)
    }
}
