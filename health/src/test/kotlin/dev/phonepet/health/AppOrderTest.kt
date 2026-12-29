package dev.phonepet.health

import org.junit.Assert.assertEquals
import org.junit.Test

class AppOrderTest {
    private fun order(used: Map<String, Long>, vararg names: String) =
        mostUsedFirst(names.toList(), used, { it.lowercase() }, { it })

    // This once closed the app: some apps had a recorded time and others had none.
    @Test fun `apps with and without recorded use sort together`() = assertEquals(
        listOf("Video", "Chat", "Maps", "notes"),
        order(mapOf("video" to 9_000L, "chat" to 20L), "notes", "Chat", "Maps", "Video"),
    )

    @Test fun `without any recorded use they go by name`() =
        assertEquals(listOf("chat", "Maps", "Video"), order(emptyMap(), "Video", "chat", "Maps"))
}
