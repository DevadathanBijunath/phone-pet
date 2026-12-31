package dev.phonepet.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import dev.phonepet.R
import dev.phonepet.bunny.Sound

/** The pet. Tap it, or grab it, pull and let go. */
@Composable
fun Pet(
    pet: PetState,
    description: String,
    modifier: Modifier = Modifier,
    floor: Color = Look.floor,
    motion: Motion? = null,
    talk: Talk? = null,
    onSound: (Sound) -> Unit = {},
) {
    val sound by rememberUpdatedState(onSound)
    val vibration = LocalHapticFeedback.current
    val hello = stringResource(R.string.pet_hello)
    val slop = LocalViewConfiguration.current.touchSlop / 2

    // This clock stops by itself when the app is not on the screen.
    LaunchedEffect(pet) {
        val animations = coroutineContext[MotionDurationScale]
        var last = 0L
        var shakes = motion?.shakes ?: 0
        while (true) {
            withFrameNanos { now ->
                // Animations turned off in the phone's settings: no idle movements and no wobbling lines.
                pet.bunny.calm = animations?.scaleFactor == 0f
                if (motion != null) {
                    pet.bunny.tilt = motion.tilt.toDouble()
                    if (shakes != motion.shakes) pet.bunny.shake()
                    shakes = motion.shakes
                }
                if (talk != null) {
                    pet.bunny.listening = talk.mode == Talk.Mode.LISTENING
                    pet.bunny.voice = if (talk.mode == Talk.Mode.SPEAKING) talk.level.toDouble() else null
                }
                if (last != 0L) pet.play.step((now - last) / 1e9)
                last = now
                pet.hits = pet.play.hits
                pet.bunny.takeSound()?.let(sound)
                val bump = pet.bunny.takeBump()
                if (bump > .45) vibration.performHapticFeedback(HapticFeedbackType.LongPress)
                else if (bump > .05) vibration.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pet.frame = now
            }
        }
    }

    Box(
        modifier
            .onGloballyPositioned {
                pet.place = it
                pet.bunny.room = pet.roomIn(it.size)
                pet.play.side = pet.sideIn(it.size)
            }
            .semantics {
                contentDescription = description
                role = Role.Image
                onClick(hello) {
                    pet.bunny.poke()
                    true
                }
            }
            .touches(pet, slop)
            .drawBehind {
                pet.frame // Draw again for every new frame, and only draw.
                drawPet(pet, floor)
            },
    )
}

private fun DrawScope.drawPet(pet: PetState, floor: Color) {
    val scale = size.height / PetState.BOX_HEIGHT
    val middle = size.width / 2
    val ground = size.height * PetState.FLOOR
    withTransform({
        translate(middle, ground)
        scale(scale, scale, Offset.Zero)
    }) { with(pet.painter) { draw(pet.bunny, floor, scale) } }
    pet.play.toy?.let { toy ->
        withTransform({
            translate(middle + toy.x.toFloat() * scale, ground + toy.y.toFloat() * scale)
            scale(scale, scale, Offset.Zero)
            rotate(degrees(toy.turn), Offset.Zero)
        }) { toy(toy.food) }
    }
}
