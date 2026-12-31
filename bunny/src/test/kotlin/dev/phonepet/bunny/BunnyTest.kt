package dev.phonepet.bunny

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BunnyTest {
    private fun Bunny.run(seconds: Double, each: () -> Unit = {}) = repeat((seconds * 60).toInt()) {
        step(1 / 60.0)
        each()
    }

    @Test fun `every pose matches the shared bunny`() {
        val poses = Json(javaClass.getResource("/golden.json")!!.readText()).read()["poses"] as List<*>
        val wrong = mutableListOf<String>()
        var worst = 0.0
        for ((key, group) in poses.map { it as Map<*, *> }.groupBy { it["action"] to it["mood"] }) {
            val (action, moodName) = key
            val mood = Mood.entries.first {
                it.name.replace("_", "").equals(moodName as String, ignoreCase = true)
            }
            val bunny = Bunny(mood) { .6 }
            bunny.nextIdle = 99.0
            bunny.blinkAt = 99.0
            if (action == "pull") bunny.pull(90.0, -130.0)
            else if (action != null) bunny.play(Move.valueOf((action as String).uppercase()))
            for (frame in 1..60) {
                bunny.step(1 / 60.0)
                if (action == "pull" && frame == 30) bunny.letGo()
                val pose = group.find { abs(it["t"] as Double - frame / 60.0) < 1e-6 } ?: continue
                fun check(what: String, expected: Any?, actual: Double) {
                    val off = abs(expected as Double - actual)
                    worst = maxOf(worst, off)
                    if (off <= TOLERANCE) return
                    wrong += "$action/$moodName at ${pose["t"]}: $what is $actual, not $expected"
                }
                check("py", pose["py"], bunny.y)
                val springs = pose["springs"] as Map<*, *>
                assertEquals(20, springs.size)
                for ((name, value) in springs) check(name as String, value, bunny.spring(name).now)
                for ((name, ear) in listOf("earL" to bunny.ears[0], "earR" to bunny.ears[1])) {
                    val angles = pose[name] as List<*>
                    angles.forEachIndexed { i, value -> check("$name[$i]", value, ear.angle[i]) }
                }
                val top = DoubleArray(2).also { bunny.bend(.0, -250.0, it) }
                (pose["top"] as List<*>).forEachIndexed { i, value -> check("top[$i]", value, top[i]) }
            }
        }
        println("${poses.size} poses, largest difference $worst")
        assertEquals(68, poses.size)
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** golden.json was made by the first, JavaScript bunny, which had shorter names. */
    private fun Bunny.spring(name: String) = when (name) {
        "sy" -> stretch
        "lean" -> lean
        "rot" -> twist
        "px" -> shift
        "melt" -> melt
        "lid" -> lid
        "lookX" -> lookX
        "lookY" -> lookY
        "open" -> mouthOpen
        "foot" -> foot
        "squint" -> squint
        "prop" -> prop
        "pawLx" -> pawLeftX
        "pawLy" -> pawLeftY
        "pawRx" -> pawRightX
        "pawRy" -> pawRightY
        "earL" -> earLeft
        "earR" -> earRight
        "bendL" -> bendLeft
        "bendR" -> bendRight
        else -> error(name)
    }

    @Test fun `nothing breaks in a minute of rough play`() {
        for (mood in Mood.entries) {
            val bunny = Bunny(mood)
            for (i in 0 until 3600) {
                bunny.step(1 / 60.0)
                if (i % 500 == 9) bunny.pull(190.0, -190.0)
                if (i % 500 == 40) bunny.letGo()
                if (i % 700 == 300) bunny.poke()
                assertTrue("$mood ears", bunny.ears.all { e -> e.angle.all { it.isFinite() } })
                assertTrue("$mood height", bunny.stretch.now.isFinite() && abs(bunny.stretch.now) < 4)
                assertTrue("$mood floor", bunny.y <= 0)
            }
        }
    }

    @Test fun `every movement ends`() {
        assertEquals(21, Move.entries.size)
        for (move in Move.entries) {
            val bunny = Bunny(Mood.HEALTHY).apply { play(move) }
            var frames = 0
            while (bunny.move == move && frames < 360) {
                bunny.step(1 / 60.0)
                frames++
            }
            assertTrue("$move never ends", frames < 360)
        }
    }

    @Test fun `getting well is a happy jump and getting worse is not`() {
        val bunny = Bunny(Mood.SICK)
        bunny.changeMood(Mood.HEALTHY)
        assertEquals(Move.BINKY, bunny.move)
        var highest = 0.0
        bunny.run(1.0) { highest = minOf(highest, bunny.y) }
        assertTrue("jumped $highest", highest < -100)
        bunny.changeMood(Mood.TIRED)
        assertEquals(null, bunny.move)
    }

    @Test fun `calm means no idle movements and no jump`() {
        val bunny = Bunny(Mood.SICK, calm = true)
        bunny.changeMood(Mood.HEALTHY)
        bunny.run(30.0) {
            assertEquals(null, bunny.move)
            assertFalse(bunny.inAir)
        }
    }

    @Test fun `it looks at a finger and then away`() {
        val bunny = Bunny(Mood.HEALTHY, calm = true)
        bunny.lookAt(300.0, -130.0)
        bunny.run(1.0)
        assertEquals(1.0, bunny.lookX.now, .05)
        bunny.lookAway()
        bunny.run(1.0)
        assertEquals(.0, bunny.lookX.now, .05)
    }

    @Test fun `it stretches when pulled up and springs back`() {
        val bunny = Bunny(Mood.HEALTHY, calm = true)
        bunny.pull(.0, -150.0)
        bunny.run(1.0)
        assertTrue(bunny.stretch.now > 1.4)
        bunny.letGo()
        bunny.run(2.0)
        assertEquals(1.0, bunny.stretch.now, .01)
    }

    private companion object {
        const val TOLERANCE = .001
    }

    private fun free(mood: Mood = Mood.HEALTHY) = Bunny(mood) { .6 }.apply { room = 200.0 }

    @Test fun `a pull upwards lifts it and a flick throws it, and it comes home on its feet`() {
        val bunny = free()
        for (i in 1..20) {
            bunny.pull(i * 6.0, -i * 14.0)
            bunny.step(1 / 60.0)
        }
        assertTrue(bunny.carried)
        assertTrue("lifted to ${bunny.y}", bunny.y < -80)
        bunny.letGo()
        assertFalse(bunny.carried)
        var highest = 0.0
        bunny.run(1.0) { highest = minOf(highest, bunny.y) }
        assertTrue("flew to $highest", highest < -180)
        bunny.run(9.0)
        assertEquals(0.0, bunny.x, 3.0)
        assertEquals(0.0, bunny.turn, .05)
        assertEquals(0.0, bunny.dizzy, 0.0)
    }

    @Test fun `it stays in the room however it is thrown, tipped and shaken`() {
        for (mood in Mood.entries) {
            val bunny = Bunny(mood).apply { room = 170.0 }
            for (i in 0 until 5400) {
                when (i % 300) {
                    in 10..25 -> bunny.pull((i % 7 - 3) * 90.0, -(i % 11) * 40.0)
                    26 -> bunny.letGo()
                    150 -> bunny.shake()
                    in 200..230 -> bunny.stroke((i % 5 - 2) * 30.0)
                }
                bunny.tilt = if (i / 400 % 2 == 0) 0.0 else if (i / 800 % 2 == 0) .9 else -.9
                bunny.step(1 / 60.0)
                assertTrue("$mood x ${bunny.x}", abs(bunny.x) <= 170.0)
                assertTrue("$mood y ${bunny.y}", bunny.y <= 0 && bunny.y > -700)
                val stretch = bunny.stretch.now
                assertTrue("$mood shape $stretch", stretch.isFinite() && abs(stretch) < 5)
                assertTrue("$mood turn", bunny.turn.isFinite())
                assertTrue("$mood ears", bunny.ears.all { e -> e.angle.all { it.isFinite() } })
            }
        }
    }

    @Test fun `tipping the phone slides it and holding it straight brings it back`() {
        val bunny = free().apply { tilt = .6 }
        bunny.run(1.5)
        assertTrue("slid to ${bunny.x}", bunny.x > 150)
        bunny.tilt = 0.0
        bunny.run(6.0)
        assertEquals(0.0, bunny.x, 3.0)
    }

    @Test fun `stroking makes hearts and then stops`() {
        val bunny = free(Mood.SICK)
        var hearts = 0
        bunny.run(2.0) {
            bunny.stroke(20.0)
            hearts = maxOf(hearts, bunny.bits.count { it.kind == BitKind.HEART })
        }
        assertTrue(hearts >= 2)
        assertTrue(bunny.joy.now > .9)
        bunny.run(3.0)
        assertTrue(bunny.joy.now < .05)
    }

    @Test fun `without room it stays where it is`() {
        val bunny = Bunny(Mood.HEALTHY) { .6 }
        bunny.pull(190.0, -190.0)
        bunny.tilt = 1.0
        bunny.shake()
        bunny.run(1.0)
        assertEquals(0.0, bunny.x, 0.0)
        assertFalse(bunny.carried)
    }
}

/** Just enough JSON for golden.json. */
private class Json(private val text: String) {
    private var at = 0

    @Suppress("UNCHECKED_CAST")
    fun read() = value() as Map<String, Any?>

    /** The next character that is not a space. */
    private fun peek(): Char {
        while (text[at].isWhitespace()) at++
        return text[at]
    }

    private fun value(): Any? = when (peek()) {
        '{' -> buildMap {
            items('}') {
                val key = string()
                check(peek() == ':')
                at++
                put(key, value())
            }
        }
        '[' -> buildList { items(']') { add(value()) } }
        '"' -> string()
        'n' -> null.also { at += "null".length }
        else -> number()
    }

    private fun items(end: Char, item: () -> Unit) {
        at++
        while (peek() != end) {
            item()
            if (peek() == ',') at++
        }
        at++
    }

    private fun number(): Double {
        val from = at
        while (text[at] in "-+.eE0123456789") at++
        return text.substring(from, at).toDouble()
    }

    private fun string(): String {
        peek()
        val from = ++at
        at = text.indexOf('"', at) + 1
        return text.substring(from, at - 1)
    }
}
