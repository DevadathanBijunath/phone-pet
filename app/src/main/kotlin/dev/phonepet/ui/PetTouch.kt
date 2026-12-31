package dev.phonepet.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs
import kotlin.math.hypot

// What fingers can do with the pet: pat it, stroke it, pull it, carry it, and throw its ball.
// What the pet then does is decided in the bunny module.

/** Lets the pet's eyes follow a finger anywhere in this area, without taking the touch away. */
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

/** @param slop how many pixels a finger may slip before it counts as moving */
internal fun Modifier.touches(pet: PetState, slop: Float): Modifier = pointerInput(pet) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = pet.units(down.position)
        if (pet.play.grab(start.x.toDouble(), start.y.toDouble())) {
            moveToy(pet, down, slop)
        } else if (abs(start.x - pet.bunny.x) <= PET_WIDTH && start.y >= pet.bunny.y - PET_HEIGHT) {
            touchPet(pet, down, start, slop)
        }
    }
}

/** How far from its middle, and how far above its feet, a finger still touches the pet. */
private const val PET_WIDTH = 200
private const val PET_HEIGHT = 400

private suspend fun AwaitPointerEventScope.moveToy(pet: PetState, down: PointerInputChange, slop: Float) {
    var moved = false
    try {
        while (true) {
            val change = next(down) ?: break
            val way = change.position - down.position
            if (hypot(way.x, way.y) > slop) moved = true
            val now = pet.units(change.position)
            if (moved) pet.play.drag(now.x.toDouble(), now.y.toDouble())
            change.consume()
            if (!change.pressed) break
        }
    } finally {
        pet.play.release(tap = !moved)
    }
}

/** A tap pats the pet. A finger that moves pulls it, or strokes it when it goes back and forth. */
private suspend fun AwaitPointerEventScope.touchPet(
    pet: PetState, down: PointerInputChange, start: Offset, slop: Float,
) {
    val rubbing = Rubbing()
    var pulling = false
    try {
        while (true) {
            val change = next(down) ?: break
            // The page is being scrolled.
            if (change.isConsumed && !pulling) return
            val moved = change.position - down.position
            if (!pulling && hypot(moved.x, moved.y) > slop) pulling = true
            if (!change.pressed) {
                if (!pulling) pet.bunny.touch(start.x.toDouble(), start.y.toDouble())
                break
            }
            if (pulling) {
                change.consume()
                val now = pet.units(change.position)
                val dx = (now.x - start.x).toDouble()
                val dy = (now.y - start.y).toDouble()
                if (!pet.bunny.carried && rubbing.isRubbed(now, start)) pet.bunny.stroke(dx)
                else pet.bunny.pull(dx, dy)
            }
        }
    } finally {
        pet.bunny.letGo()
    }
}

/** The next thing the same finger does, or null when it is gone. */
private suspend fun AwaitPointerEventScope.next(down: PointerInputChange) =
    awaitPointerEvent().changes.firstOrNull { it.id == down.id }

/** Tells rubbing from pulling: the finger goes back and forth without going far. */
private class Rubbing {
    private var turningPoint = 0f
    private var way = 0f
    private var turns = 0

    fun isRubbed(at: Offset, start: Offset): Boolean {
        val x = at.x - start.x
        val moved = x - turningPoint
        if (way == 0f) {
            if (abs(moved) > FAR_ENOUGH) way = moved
        } else if (moved * way > 0) {
            turningPoint = x
        } else if (abs(moved) > FAR_ENOUGH) {
            turns++
            way = moved
            turningPoint = x
        }
        return turns >= 2 && abs(at.y - start.y) < 90
    }

    private companion object {
        /** A smaller step back is only a shaky finger. */
        const val FAR_ENOUGH = 14
    }
}
