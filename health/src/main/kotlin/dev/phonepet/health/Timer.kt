package dev.phonepet.health

import java.util.Locale

/**
 * The running clock next to the pet: "23:41" is left, "+8:12" is over the limit.
 *
 * @param since how long ago [timeLeft] and [overLimit] were read, with the app open all the time
 */
fun timer(timeLeft: Long, overLimit: Long, since: Long): String {
    val left = if (timeLeft > 0) timeLeft - since else -overLimit - since
    // Rounded up while counting down, so 0:01 stays until the very end.
    val seconds = if (left > 0) (left + 999) / 1000 else -left / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val clock =
        if (hours == 0L) "%d:%02d".format(Locale.ROOT, minutes, seconds % 60)
        else "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds % 60)
    return if (left > 0) clock else "+$clock"
}
