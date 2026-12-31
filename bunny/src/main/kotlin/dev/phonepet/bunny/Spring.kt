package dev.phonepet.bunny

/**
 * A number on a spring. Set [to], and [now] swings there and overshoots a little.
 * This is what makes the pet feel soft: nothing ever jumps straight to its new place.
 */
class Spring internal constructor(
    private val stiffness: Double,
    private val damping: Double,
    start: Double = 0.0,
) {
    var now = start
        internal set
    var speed = 0.0
        internal set
    internal var to = start

    internal fun tick(dt: Double) {
        speed += (stiffness * (to - now) - damping * speed) * dt
        now += speed * dt
    }
}
