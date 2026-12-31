package dev.phonepet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.bunny.Food
import dev.phonepet.bunny.Toy

// The ball, the food and the microphone, and the row of buttons they are on.
// Each one is drawn with its middle at (0, 0), in the pet's own units.

private val PENCIL = Color(0xFF2B3F7E)
private val RED = Color(0xFFF0614F)
private val ORANGE = Color(0xFFF28C38)
private val LEAF = Color(0xFF7DB35F)
private val BLUE = Color(0xFF86C5DD)
private val GREY_BLUE = Color(0xFF6F7BA8)
private val CREAM = Color(0xFFFFFCF3)
private const val LINE = 4.6f
private val EDGE = Stroke(LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)

private inline fun shape(build: Path.() -> Unit) = Path().apply(build)

/** A shape with a pencil line around it. The colour is a little off the line. */
private fun DrawScope.pencil(path: Path, fill: Color) {
    withTransform({ translate(2.4f, 1.6f) }) { drawPath(path, fill) }
    drawPath(path, PENCIL, style = EDGE)
}

/** Draws this food, or the ball for null. */
internal fun DrawScope.toy(food: Food?) = when (food) {
    null -> ball()
    Food.CARROT -> carrot()
    Food.FISH -> fish()
    Food.FLY -> fly()
}

private fun DrawScope.ball() {
    val r = Toy.BALL.toFloat() - 2
    val round = shape { addOval(Rect(Offset.Zero, r)) }
    drawPath(round, RED)
    clipPath(round) {
        val band = shape {
            moveTo(-r, -r * .1f)
            quadraticTo(0f, r * .35f, r, -r * .1f)
            lineTo(r, r * .38f)
            quadraticTo(0f, r * .85f, -r, r * .38f)
            close()
        }
        drawPath(band, CREAM)
        drawPath(band, PENCIL, style = Stroke(3f))
        drawOval(Color.White, Offset(-r * .55f, -r * .72f), Size(r * .5f, r * .3f), alpha = .8f)
    }
    drawPath(round, PENCIL, style = EDGE)
}

private fun DrawScope.carrot() {
    // Three leaves: left, middle and right.
    for (side in -1..1) {
        val leaf = shape {
            moveTo(-2f + side * 3, -14f)
            quadraticTo(-9f + side * 15, -28f, -2f + side * 13, -40f + side * side * 5)
            quadraticTo(5f + side * 13, -28f, 4f + side * 3, -14f)
            close()
        }
        pencil(leaf, LEAF)
    }
    val root = shape {
        moveTo(-17f, -10f)
        quadraticTo(0f, -23f, 17f, -10f)
        quadraticTo(15f, 14f, 1f, 37f)
        quadraticTo(-14f, 14f, -17f, -10f)
        close()
    }
    pencil(root, ORANGE)
    drawLine(PENCIL, Offset(-12f, 0f), Offset(-3f, 1f), 3.4f, StrokeCap.Round)
    drawLine(PENCIL, Offset(9f, 9f), Offset(1f, 10f), 3.4f, StrokeCap.Round)
}

private fun DrawScope.fish() {
    val body = shape {
        moveTo(-32f, 2f)
        cubicTo(-18f, -22f, 8f, -20f, 18f, -2f)
        lineTo(35f, -16f)
        quadraticTo(29f, 1f, 35f, 17f)
        lineTo(18f, 5f)
        cubicTo(8f, 22f, -18f, 22f, -32f, 2f)
        close()
    }
    pencil(body, BLUE)
    drawCircle(PENCIL, 3.6f, Offset(-19f, -2f))
    val gill = shape {
        moveTo(-8f, -10f)
        quadraticTo(-1f, 2f, -8f, 12f)
    }
    drawPath(gill, PENCIL, style = Stroke(3.2f, cap = StrokeCap.Round))
}

private fun DrawScope.fly() {
    for (side in SIDES) {
        val wing = shape {
            moveTo(0f, -4f)
            cubicTo(side * 10f, -34f, side * 40f, -30f, side * 30f, -8f)
            quadraticTo(side * 18f, 2f, 0f, -4f)
            close()
        }
        pencil(wing, CREAM)
    }
    pencil(shape { addOval(Rect(-15f, -12f, 15f, 20f)) }, GREY_BLUE)
    for (side in SIDES) {
        drawCircle(Color.White, 6f, Offset(side * 7f, -5f))
        drawCircle(PENCIL, 2.8f, Offset(side * 7f, -5f))
    }
}

private fun DrawScope.microphone() {
    pencil(shape { addRoundRect(RoundRect(-11f, -32f, 11f, 9f, CornerRadius(11f))) }, RED)
    val holder = shape {
        moveTo(-20f, -5f)
        cubicTo(-20f, 25f, 20f, 25f, 20f, -5f)
    }
    drawPath(holder, PENCIL, style = EDGE)
    drawLine(PENCIL, Offset(0f, 18f), Offset(0f, 32f), LINE, StrokeCap.Round)
    drawLine(PENCIL, Offset(-11f, 32f), Offset(11f, 32f), LINE, StrokeCap.Round)
}

/** Feed it, play with it, talk to it. */
@Composable
internal fun ToyRow(food: Food, talk: Talk, onFeed: () -> Unit, onBall: () -> Unit, onTalk: () -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        ToyButton(stringResource(R.string.toy_feed), false, onFeed) { toy(food) }
        ToyButton(stringResource(R.string.toy_ball), false, onBall) { toy(null) }
        val talkName = if (talk.mode == Talk.Mode.LISTENING) R.string.toy_listening else R.string.toy_talk
        ToyButton(stringResource(talkName), talk.mode != Talk.Mode.QUIET, onTalk) { microphone() }
    }

@Composable
private fun ToyButton(name: String, on: Boolean, onClick: () -> Unit, picture: DrawScope.() -> Unit) = Column(
    Modifier.clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
    Arrangement.spacedBy(6.dp),
    Alignment.CenterHorizontally,
) {
    val ground = if (on) Look.used else CREAM
    Canvas(Modifier.size(62.dp).clip(CircleShape).background(ground).padding(11.dp)) {
        val scale = size.minDimension / 84f
        withTransform({
            translate(size.width / 2, size.height / 2)
            scale(scale, scale, Offset.Zero)
        }) { picture() }
    }
    Say(name, Look.small, color = Look.inkSoft)
}
