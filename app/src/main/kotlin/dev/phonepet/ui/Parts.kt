package dev.phonepet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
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
import dev.phonepet.health.PetState
import dev.phonepet.health.Reading
import kotlinx.coroutines.launch

object Look {
    val background @Composable get() = colorResource(R.color.background)
    val ground @Composable get() = colorResource(R.color.ground)
    val ink @Composable get() = colorResource(R.color.ink)
    val inkSoft @Composable get() = colorResource(R.color.ink_soft)
    val line @Composable get() = colorResource(R.color.line)
    val used @Composable get() = colorResource(R.color.used)

    val number = TextStyle(fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
    val title = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val label = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 25.sp)
    val small = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun Words.text(): String {
    val filled = parts.map { if (it is Words) it.text() else it }.toTypedArray()
    return stringResource(id, *filled)
}

@Composable
fun Say(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Look.ink, align: TextAlign = TextAlign.Start) =
    BasicText(text, modifier, style.copy(
        color = color,
        textAlign = align,
        // Centred lines look better when they are about the same length.
        lineBreak = if (align == TextAlign.Center) LineBreak.Heading else LineBreak.Paragraph,
    ))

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
        Say(text, Look.label.copy(fontWeight = FontWeight.Bold), color = Look.background, align = TextAlign.Center)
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

/** The pet. It breathes, slower when unwell, and gives a little hop when you tap it. */
@Composable
fun Pet(reading: Reading?, modifier: Modifier = Modifier, picture: Int = petPicture(reading)) {
    val unwell = reading !is Reading.Known || reading.state != PetState.HEALTHY
    val breath by rememberInfiniteTransition(label = "breathing").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (unwell) 2600 else 1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val hop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val name = if (reading == null) stringResource(R.string.app_name) else stringResource(R.string.pet_description, feeling(reading).text())

    Crossfade(
        targetState = picture,
        animationSpec = tween(400),
        modifier = modifier
            .clickable(remember { MutableInteractionSource() }, null) {
                scope.launch {
                    hop.animateTo(1f, tween(130))
                    hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
                }
            }
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.88f)
                translationY = -hop.value * size.height * (if (unwell) 0.03f else 0.09f)
                scaleY = 1f + breath * 0.018f + hop.value * 0.05f
                scaleX = 1f - breath * 0.006f - hop.value * 0.03f
            },
        label = "pet",
    ) {
        Image(painterResource(it), name, Modifier.fillMaxSize())
    }
}
