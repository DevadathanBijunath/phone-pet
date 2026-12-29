package dev.phonepet.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.res.stringResource
import dev.phonepet.R
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot

/** One living bunny, and where it stands on the screen. */
@Stable
class PetState(val bunny: Bunny, outfit: Outfit) {
    internal val painter = PetPainter(outfit, phoneTriangles())
    internal var frame by mutableLongStateOf(0L)
    internal var place by mutableStateOf<LayoutCoordinates?>(null)
    internal var area: LayoutCoordinates? = null

    /** Turns a point inside the pet's box into the bunny's own units. */
    internal fun units(point: Offset): Offset {
        val size = place?.size ?: return Offset.Zero
        val scale = size.height / BOX_HEIGHT
        return Offset((point.x - size.width / 2f) / scale, (point.y - size.height * FLOOR) / scale)
    }

    /** How far the pet can go to each side before it touches the edge. */
    internal fun roomIn(size: IntSize): Double =
        (size.width / 2f / (size.height / BOX_HEIGHT) - HALF_PET).coerceAtLeast(0f).toDouble()

    internal companion object {
        private const val HALF_PET = 125f

        /** The box is this many drawing units high. Jumps may go above it. */
        const val BOX_HEIGHT = 470f
        const val FLOOR = .93f
    }
}

/** Tells rubbing from pulling: the finger goes back and forth without going far. */
private class Rubbing {
    private var turningPoint = 0f
    private var way = 0f
    private var turns = 0

    fun isRubbed(at: Offset, start: Offset): Boolean {
        val x = at.x - start.x
        val moved = x - turningPoint
        if (way == 0f) {
            if (abs(moved) > 14) way = moved
        } else if (moved * way > 0) {
            turningPoint = x
        } else if (abs(moved) > 14) {
            turns++
            way = moved
            turningPoint = x
        }
        return turns >= 2 && abs(at.y - start.y) < 90
    }
}

/** A body that fits the animal. */
fun bodyOf(outfit: Outfit, mood: Mood, calm: Boolean = false) =
    outfit.species.ears?.let { Bunny(mood, calm, it) } ?: Bunny(mood, calm)

/** @param cameFrom the mood the person saw last. The pet starts there and then changes. */
@Composable
fun rememberPet(mood: Mood, outfit: Outfit, cameFrom: Mood = mood): PetState {
    val pet = remember(outfit) { PetState(bodyOf(outfit, cameFrom), outfit) }
    LaunchedEffect(mood, pet) {
        // Give the person a moment to see how it was.
        if (pet.bunny.mood != mood) delay(500)
        pet.bunny.changeMood(mood)
    }
    return pet
}

/** Lets the bunny's eyes follow a finger anywhere in this area, without taking the touch away. */
fun Modifier.watchedBy(pet: PetState): Modifier = this
    .onGloballyPositioned { pet.area = it }
    .pointerInput(pet) {
        awaitPointerEventScope {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                val box = pet.place
                val area = pet.area
                if (change.pressed && box != null && area != null && box.isAttached && area.isAttached) {
                    val at = pet.units(box.localPositionOf(area, change.position))
                    pet.bunny.lookAt(at.x.toDouble(), at.y.toDouble())
                } else {
                    pet.bunny.lookAway()
                }
            }
        }
    }

/** The pet. Tap it, or grab it, pull and let go. */
@Composable
fun Pet(pet: PetState, description: String, modifier: Modifier = Modifier, floor: Color = Look.floor, motion: Motion? = null) {
    val touch = LocalHapticFeedback.current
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
                if (last != 0L) pet.bunny.step((now - last) / 1e9)
                last = now
                val bump = pet.bunny.takeBump()
                if (bump > .45) touch.performHapticFeedback(HapticFeedbackType.LongPress)
                else if (bump > .05) touch.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pet.frame = now
            }
        }
    }

    Box(
        modifier
            .onGloballyPositioned {
                pet.place = it
                pet.bunny.room = pet.roomIn(it.size)
            }
            .semantics {
                contentDescription = description
                role = Role.Image
                onClick(hello) { pet.bunny.poke(); true }
            }
            .pointerInput(pet) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = pet.units(down.position)
                    if (abs(start.x - pet.bunny.x) > 200 || start.y < pet.bunny.py - 400) return@awaitEachGesture
                    val rubbing = Rubbing()
                    var pulling = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed && !pulling) return@awaitEachGesture
                            val moved = change.position - down.position
                            if (!pulling && hypot(moved.x, moved.y) > slop) pulling = true
                            if (!change.pressed) {
                                if (!pulling) pet.bunny.poke()
                                break
                            }
                            if (pulling) {
                                change.consume()
                                val now = pet.units(change.position)
                                if (!pet.bunny.carried && rubbing.isRubbed(now, start)) pet.bunny.stroke((now.x - start.x).toDouble())
                                else pet.bunny.pull((now.x - start.x).toDouble(), (now.y - start.y).toDouble())
                            }
                        }
                    } finally {
                        pet.bunny.letGo()
                    }
                }
            }
            .drawBehind {
                pet.frame // Draw again for every new frame, and only draw.
                val scale = size.height / PetState.BOX_HEIGHT
                withTransform({
                    translate(size.width / 2, size.height * PetState.FLOOR)
                    scale(scale, scale, Offset.Zero)
                }) { with(pet.painter) { draw(pet.bunny, floor, scale) } }
            },
    )
}
