package dev.phonepet.health

import dev.phonepet.health.UsageEvent.Kind.CLOSED
import dev.phonepet.health.UsageEvent.Kind.OPENED
import dev.phonepet.health.UsageEvent.Kind.PAUSED
import dev.phonepet.health.UsageEvent.Kind.SCREEN_OFF
import dev.phonepet.health.UsageEvent.Kind.SHUTDOWN
import dev.phonepet.health.UsageEvent.Kind.STARTUP
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionsTest {
    private val chosen = setOf("video", "photos")

    private fun event(time: Long, kind: UsageEvent.Kind, app: String = "video", screen: String = "main") =
        UsageEvent(time, kind, app, screen)

    private fun sessions(vararg events: UsageEvent, now: Long = 1_000) =
        buildSessions(events.toList(), chosen, now)

    @Test fun `no events means no sessions`() = assertEquals(emptyList<Session>(), sessions())

    @Test fun `open and pause make one session`() =
        assertEquals(listOf(Session(10, 50)), sessions(event(10, OPENED), event(50, PAUSED)))

    @Test fun `other apps do not count`() =
        assertEquals(emptyList<Session>(), sessions(event(10, OPENED, "maps"), event(50, PAUSED, "maps")))

    @Test fun `an app still open counts until now`() =
        assertEquals(listOf(Session(900, 1_000)), sessions(event(900, OPENED)))

    @Test fun `events arrive in any order`() =
        assertEquals(listOf(Session(10, 50)), sessions(event(50, PAUSED), event(10, OPENED)))

    @Test fun `a pause without an open is ignored`() =
        assertEquals(emptyList<Session>(), sessions(event(50, PAUSED)))

    @Test fun `split screen counts once`() = assertEquals(
        listOf(Session(10, 80)),
        sessions(
            event(10, OPENED), event(20, OPENED, "photos"),
            event(60, PAUSED), event(80, PAUSED, "photos"),
        ),
    )

    @Test fun `moving between screens of one app is one session`() = assertEquals(
        listOf(Session(10, 90)),
        sessions(
            event(10, OPENED), event(40, OPENED, screen = "player"), event(41, PAUSED),
            event(90, PAUSED, screen = "player"),
        ),
    )

    @Test fun `a late close does not end a newer copy of the same screen`() = assertEquals(
        listOf(Session(10, 30), Session(31, 90)),
        sessions(event(10, OPENED), event(30, PAUSED), event(31, OPENED), event(32, CLOSED), event(90, PAUSED)),
    )

    @Test fun `a close without a pause ends the session`() =
        assertEquals(listOf(Session(10, 40)), sessions(event(10, OPENED), event(40, CLOSED)))

    @Test fun `turning the screen off ends the session`() =
        assertEquals(listOf(Session(10, 40)), sessions(event(10, OPENED), event(40, SCREEN_OFF, "", "")))

    @Test fun `shutting down ends the session`() =
        assertEquals(listOf(Session(10, 40)), sessions(event(10, OPENED), event(40, SHUTDOWN, "", "")))

    @Test fun `a dead battery ends the session at the last thing seen`() = assertEquals(
        listOf(Session(10, 30)),
        sessions(event(10, OPENED), event(30, OPENED, "maps"), event(800, STARTUP, "", "")),
    )

    @Test fun `events from the future are ignored after the clock moves back`() = assertEquals(
        listOf(Session(10, 50)),
        sessions(event(10, OPENED), event(50, PAUSED), event(5_000, OPENED), event(9_000, PAUSED)),
    )

    @Test fun `a session that ends in the future stops at now`() =
        assertEquals(listOf(Session(900, 1_000)), sessions(event(900, OPENED), event(5_000, PAUSED)))

    @Test fun `merge drops empty and backwards sessions`() =
        assertEquals(listOf(Session(5, 9)), mergeSessions(listOf(Session(7, 7), Session(9, 3), Session(5, 9))))
}
