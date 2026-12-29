package dev.phonepet.pets

import dev.phonepet.bunny.Food

val FROG = Species(
    id = "frog",
    name = "Frog",
    body = doubleArrayOf(
        .0, -196.0, 62.0, -198.0, 116.0, -176.0, 146.0, -128.0, 158.0, -70.0, 142.0, -18.0, 68.0, .0,
        -64.0, .0, -144.0, -16.0, -160.0, -68.0, -148.0, -126.0, -118.0, -175.0, -62.0, -198.0,
    ),
    patch = doubleArrayOf(
        .0, -70.0, -58.0, -62.0, -92.0, -34.0, -70.0, 16.0, 70.0, 16.0, 92.0, -34.0, 58.0, -62.0,
    ),
    eyeX = 70.0,
    eyeY = -204.0,
    eyeBumps = 37.0,
    cheekY = -108.0,
    nose = false,
    top = -200.0,
    coats = listOf(
        Coat("Leaf", 0x9CCB6B, 0xF3F2C9),
        Coat("Pond", 0x6FBFA9, 0xE6F4E4),
        Coat("Berry", 0xF08C8C, 0xFFE7DC, 0xD9626B),
        Coat("Lemon", 0xF6D25E, 0xFFF7DC),
    ),
    food = Food.FLY,
)
