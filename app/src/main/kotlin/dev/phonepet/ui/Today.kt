package dev.phonepet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading

/** The day from midnight to midnight, with the moments spent in the chosen apps marked on it. */
@Composable
internal fun Today(reading: Reading.Known, now: Long, clock: (Long) -> String) {
    val line = Look.line
    val used = Look.used
    val ink = Look.ink
    val usedText = duration(reading.usedToday / PetHealth.MINUTE).text()
    val limitText = duration(reading.limit / PetHealth.MINUTE).text()
    val description = stringResource(R.string.day_description, usedText, limitText)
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
                // Even a very short visit can be seen.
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
