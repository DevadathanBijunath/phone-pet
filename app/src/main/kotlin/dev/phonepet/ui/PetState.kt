package dev.phonepet.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import dev.phonepet.bunny.Bunny
import dev.phonepet.bunny.Mood
import dev.phonepet.bunny.Playground
import dev.phonepet.pets.Outfit
import kotlinx.coroutines.delay

/** One living pet, and where it stands on the screen. [Pet] shows it. */
@Stable
class PetState(val bunny: Bunny, outfit: Outfit) {
    val play = Playground(bunny)

    /** How often the ball was kept in the air, to show it. */
    var hits by mutableIntStateOf(0)
        internal set
    internal val painter = PetPainter(outfit, phoneTriangles())
    internal var frame by mutableLongStateOf(0L)
    internal var place by mutableStateOf<LayoutCoordinates?>(null)
    internal var area: LayoutCoordinates? = null

    /** Turns a point inside the pet's box into the pet's own units. */
    internal fun units(point: Offset): Offset {
        val size = place?.size ?: return Offset.Zero
        val scale = size.height / BOX_HEIGHT
        return Offset((point.x - size.width / 2f) / scale, (point.y - size.height * FLOOR) / scale)
    }

    /** How far toys can go to each side. */
    internal fun sideIn(size: IntSize): Double = size.width / 2.0 / (size.height / BOX_HEIGHT) + SCREEN_EDGE

    /** How far the pet can go to each side before it touches the edge. */
    internal fun roomIn(size: IntSize): Double =
        (size.width / 2f / (size.height / BOX_HEIGHT) - HALF_PET).coerceAtLeast(0f).toDouble()

    internal companion object {
        private const val HALF_PET = 125f

        /** The box has a small margin on the screen that toys may use. */
        private const val SCREEN_EDGE = 20.0

        /** The box is this many drawing units high. Jumps may go above it. */
        const val BOX_HEIGHT = 470f

        /** How far down the box the floor is. */
        const val FLOOR = .93f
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
