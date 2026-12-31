package dev.phonepet.health

/** The most used apps first, then the rest by name. Apps missing from [used] count as never used. */
fun <T> mostUsedFirst(
    apps: List<T>,
    used: Map<String, Long>,
    id: (T) -> String,
    name: (T) -> String,
): List<T> =
    apps.sortedWith(compareByDescending<T> { used[id(it)] ?: 0L }.thenBy { name(it).lowercase() })
