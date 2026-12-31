package dev.phonepet.pets

import dev.phonepet.bunny.Food

val CAT = Species(
    id = "cat",
    name = "Cat",
    body = doubleArrayOf(
        .0, -232.0, 58.0, -230.0, 108.0, -202.0, 138.0, -146.0, 150.0, -78.0, 138.0, -20.0, 66.0, .0,
        -62.0, .0, -140.0, -18.0, -152.0, -76.0, -138.0, -144.0, -110.0, -200.0, -60.0, -230.0,
    ),
    // The light muzzle and tummy.
    patch = doubleArrayOf(
        .0, -132.0, -28.0, -112.0, -62.0, -84.0, -78.0, -40.0, -58.0, 16.0, 58.0, 16.0,
        78.0, -40.0, 62.0, -84.0, 28.0, -112.0,
    ),
    ears = Ears(length = .5, width = doubleArrayOf(37.0, 34.0, 28.0, 21.0, 13.0, 6.0), droop = .6, x = 74.0),
    stripes = doubleArrayOf(.0, -222.0, .0, -186.0, -28.0, -218.0, -24.0, -192.0, 28.0, -218.0, 24.0, -192.0),
    tail = Tail.LONG,
    whiskers = true,
    top = -232.0,
    coats = listOf(
        Coat("Ginger", 0xF4AE54, 0xFFF3DF),
        Coat("Smoke", 0xA7B1C2, 0xFFFFFF),
        Coat("Night", 0x59607C, 0xE9ECF5),
        Coat("Cream", 0xFFF0D6, 0xFFFFFF, 0xEE8F86),
    ),
    food = Food.FISH,
)
