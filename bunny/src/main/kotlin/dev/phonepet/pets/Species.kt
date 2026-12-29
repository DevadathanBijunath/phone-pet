package dev.phonepet.pets

import dev.phonepet.bunny.Food

/**
 * One kind of animal. To add your own, copy Cat.kt, change the numbers and add it to [ALL_PETS].
 * There is a guide with pictures in docs/make-a-pet.md.
 *
 * Units: the pet stands on y = 0 and up is negative. A body is about 250 high and 300 wide.
 * A shape is a list of corners, x and y in turn, and the pencil draws a smooth line through them.
 */
class Species(
    /** Saved on the phone, so never change it later. Small letters only. */
    val id: String,
    val name: String,
    /** Go round clockwise, starting at the top. At most 18 corners. */
    val body: DoubleArray,
    /** Colours to choose from. The first is the normal one. */
    val coats: List<Coat>,
    /** An area in the second colour. It may stick out of the body in one place. Go round the other way. */
    val patch: DoubleArray? = null,
    val ears: Ears? = null,
    /** Short lines in the second colour, four numbers each: from x, y to x, y. */
    val stripes: DoubleArray = doubleArrayOf(),
    val tail: Tail = Tail.NONE,
    val eyeX: Double = 63.0,
    val eyeY: Double = -113.0,
    /** Size of the bumps the eyes sit on, like a frog has. 0 for none. */
    val eyeBumps: Double = 0.0,
    val cheekY: Double = -86.0,
    val nose: Boolean = true,
    val whiskers: Boolean = false,
    /** Where hats and the ice bag sit. */
    val top: Double = -250.0,
    val food: Food = Food.CARROT,
)

/** Colours are written as 0xRRGGBB. */
class Coat(val name: String, val fur: Int, val second: Int, val pink: Int = 0xF58E84)

/** Ears swing by themselves. You only say how long and how wide they are. */
class Ears(
    /** 1 is a bunny ear. */
    val length: Double,
    /** Half the width at six places, from the head to the tip. */
    val width: DoubleArray,
    /** How far they fall when the pet is unwell. 1 is all the way down. */
    val droop: Double = 1.0,
    /** Distance from the middle of the head. */
    val x: Double = 55.0,
    /** The right ear has the second colour. */
    val rightIsSecond: Boolean = false,
    /** Both ears have the second colour. */
    val bothSecond: Boolean = false,
)

enum class Tail { NONE, PUFF, LONG }

/** Every pet in the app, in the order they are shown. */
val ALL_PETS: List<Species> = listOf(BUNNY, CAT, FROG)

fun petCalled(id: String?): Species = ALL_PETS.find { it.id == id } ?: BUNNY
