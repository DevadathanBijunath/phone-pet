package dev.phonepet.pets

val BUNNY = Species(
    id = "bunny",
    name = "Bunny",
    body = doubleArrayOf(
        3.0, -250.0, 56.0, -239.0, 101.0, -203.0, 131.0, -146.0, 150.0, -78.0, 139.0, -20.0, 66.0, .0,
        -60.0, .0, -141.0, -18.0, -153.0, -76.0, -133.0, -143.0, -104.0, -201.0, -55.0, -240.0,
    ),
    // Round one eye and up into the ear.
    patch = doubleArrayOf(
        36.0, -250.0, 32.0, -190.0, 27.0, -140.0, 40.0, -100.0, 76.0, -84.0, 112.0, -100.0,
        128.0, -140.0, 150.0, -180.0, 110.0, -250.0,
    ),
    ears = Ears(
        length = 1.0,
        width = doubleArrayOf(21.0, 27.0, 31.0, 31.0, 27.0, 19.0),
        rightIsSecond = true,
    ),
    tail = Tail.PUFF,
    coats = listOf(
        Coat("Caramel", 0xFFFFFF, 0xF2A33C),
        Coat("Cocoa", 0xFFF6EA, 0x9A6A4B),
        Coat("Cloud", 0xFFFFFF, 0xA9B8CC),
        Coat("Sand", 0xF6DDB5, 0xFFFFFF),
    ),
)
