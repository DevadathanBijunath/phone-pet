package dev.phonepet.health

/**
 * The running clock next to the pet: "23:41" is left, "+8:12" is over the limit.
 *
 * @param since how long ago [timeLeft] and [overLimit] were read, with the app open all the time
 */
fun timer(timeLeft: Long, overLimit: Long, since: Long): String {
    val left = if (timeLeft > 0) timeLeft - since else -overLimit - since
    // Rounded up while counting down, so 0:01 stays until the very end.
    val seconds = if (left > 0) (left + 999) / 1000 else -left / 1000
    val short = "%d:%02d".format(java.util.Locale.ROOT, seconds / 60 % 60, seconds % 60)
    val clock = if (seconds < 3600) short else "%d:%02d:%02d".format(java.util.Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
    return if (left > 0) clock else "+$clock"
}
