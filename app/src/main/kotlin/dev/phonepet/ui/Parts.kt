package dev.phonepet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.phonepet.R

/** The colours and letter sizes of the app. The colours come from res/values and res/values-night. */
object Look {
    val background @Composable get() = colorResource(R.color.background)
    val ground @Composable get() = colorResource(R.color.ground)
    val ink @Composable get() = colorResource(R.color.ink)
    val inkSoft @Composable get() = colorResource(R.color.ink_soft)
    val line @Composable get() = colorResource(R.color.line)
    val used @Composable get() = colorResource(R.color.used)
    val floor @Composable get() = colorResource(R.color.floor)

    val number = TextStyle(
        fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp,
    )
    val title = TextStyle(
        fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
    )
    val label = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val strong = label.copy(fontWeight = FontWeight.Bold)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 25.sp)
    val small = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun Words.text(): String {
    val filled = parts.map { if (it is Words) it.text() else it }.toTypedArray()
    return stringResource(id, *filled)
}

/** A light card with round corners, like the ones on the home screen. */
@Composable
fun Modifier.card(): Modifier = clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp)

/** Any text in the app. */
@Composable
fun Say(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Look.ink,
    align: TextAlign = TextAlign.Start,
) {
    // Centred lines look better when they are about the same length.
    val lineBreak = if (align == TextAlign.Center) LineBreak.Heading else LineBreak.Paragraph
    BasicText(text, modifier, style.copy(color = color, textAlign = align, lineBreak = lineBreak))
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Say(text, Look.title, modifier.semantics { heading() })

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer {
                val scale = if (pressed) 0.98f else 1f
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.35f
            }
            .clip(RoundedCornerShape(18.dp))
            .background(Look.ink)
            .clickable(touches, null, enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Say(text, Look.strong, color = Look.background, align = TextAlign.Center)
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Say(text, Look.label, align = TextAlign.Center)
    }
}
