package dev.phonepet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.phonepet.R

/** The limits to choose from, in minutes: small steps for short ones, bigger steps for long ones. */
private val LIMITS = (5..60 step 5) + (75..180 step 15) + (210..480 step 30)

/** The limit after this one, or the same one again at either end. */
internal fun nextLimit(minutes: Int, up: Boolean): Int =
    if (up) LIMITS.firstOrNull { it > minutes } ?: LIMITS.last()
    else LIMITS.lastOrNull { it < minutes } ?: LIMITS.first()

/** Choose how many minutes a day the picked apps may be used. */
@Composable
fun LimitPage(minutes: Int, buttonText: String, onChange: (Int) -> Unit, onDone: () -> Unit) = Page(
    buttons = { BigButton(buttonText, onDone) },
) {
    Title(stringResource(R.string.limit_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.limit_body), Look.body)
    Spacer(Modifier.height(32.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Look.ground).padding(20.dp),
    ) {
        Say(
            duration(minutes.toLong()).text(), Look.number,
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            align = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            StepButton(false, stringResource(R.string.limit_less), Modifier.weight(1f)) {
                onChange(nextLimit(minutes, up = false))
            }
            StepButton(true, stringResource(R.string.limit_more), Modifier.weight(1f)) {
                onChange(nextLimit(minutes, up = true))
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Say(stringResource(R.string.limit_change), Look.small, color = Look.inkSoft)
}

/** A button with a plus or a minus on it. */
@Composable
private fun StepButton(plus: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    val ink = Look.ink
    Box(
        modifier.height(64.dp).clip(RoundedCornerShape(18.dp)).background(Look.background)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .drawBehind {
                val across = Offset(10.dp.toPx(), 0f)
                val down = Offset(0f, 10.dp.toPx())
                drawLine(ink, center - across, center + across, 3.dp.toPx(), StrokeCap.Round)
                if (plus) drawLine(ink, center - down, center + down, 3.dp.toPx(), StrokeCap.Round)
            },
    )
}
