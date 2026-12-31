package dev.phonepet.bunny

enum class Mouth { CAT, FLAT, WOBBLE, SMALL, YAWN }

/**
 * How the pet feels, and how it stands when it feels like that.
 *
 * Ear angles are in radians: 0 is straight up, and more falls outwards. [bendLeft] and [bendRight] add a
 * little at each joint. [lid] goes from 0 (eyes open) to 1 (shut), and [melt] from 0 (firm) to 1 (a puddle).
 */
enum class Mood(
    internal val height: Double,
    internal val earLeft: Double,
    internal val earRight: Double,
    internal val bendLeft: Double,
    internal val bendRight: Double,
    internal val lid: Double,
    internal val melt: Double,
    internal val mouth: Mouth,
    internal val breathDepth: Double,
    internal val breathSpeed: Double,
) {
    HEALTHY(1.0, .16, .10, .02, .13, .0, .0, Mouth.CAT, .012, 3.2),
    TIRED(.96, .7, 1.0, .2, .3, .52, .12, Mouth.FLAT, .018, 2.0),
    SICK(.94, 1.55, 1.75, .3, .27, .22, .2, Mouth.WOBBLE, .016, 2.6),
    VERY_SICK(.86, 1.75, 1.85, .17, .14, .72, .95, Mouth.FLAT, .03, 1.5),
    SLEEPING(.88, 1.65, 1.8, .27, .24, 1.0, .4, Mouth.SMALL, .035, 1.35),
}
