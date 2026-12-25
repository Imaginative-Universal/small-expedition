package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The dots of light that lead the look to a flag that is out of view. */
class TrailTest {
    private val dt = 1 / 72f; private val eye = P3(0f, 1.2f, 0f); private val rope = P3(0.05f, 1.1f, -0.7f); private val ahead = P3(0f, -0.25f, -1f)
    /** A flag [far] metres away, [side] degrees to the right of straight ahead, at the height of a sofa. */
    private fun flag(side: Float, far: Float = 1.6f): P3 { val a = side * PI.toFloat() / 180f; return P3(sin(a) * far, 0.6f, -cos(a) * far) }
    private fun Trail.dot(i: Int) = P3(at[i * 3], at[i * 3 + 1], at[i * 3 + 2])
    private fun Trail.run(seconds: Float, look: P3, end: P3, to: P3, on: Boolean = true) { repeat((seconds / dt).toInt()) { step(dt, eye, look, end, to, on) } }

    @Test fun ropeInView_trailRunsFromTheRopeToTheFlag() {
        for (side in -180..180 step 15) { val t = Trail(); t.begin(); t.run(2f, ahead, rope, flag(side.toFloat())); if (t.found) continue
            assertTrue("$side: first dot at the rope", t.dot(0).to(rope) < 0.15f); assertTrue("$side: last dot at the flag, ${t.dot(t.n - 1).to(flag(side.toFloat()))} m", t.dot(t.n - 1).to(flag(side.toFloat())) < 0.25f) }
    }
    @Test fun ropeOutOfView_firstDotIsWhereThePlayerLooks() {
        for (turn in 60..300 step 30) { val a = turn * PI.toFloat() / 180f; val look = P3(sin(a), -0.2f, -cos(a)); val t = Trail(); t.begin(); t.run(0.3f, look, rope, flag(turn + 150f)); assertTrue(t.n > 0); assertTrue("$turn: ${Tour.angle(eye, look, t.dot(0))} degrees", Tour.angle(eye, look, t.dot(0)) < 20f) }
    }
    @Test fun anyFlag_noDotComesNearThePlayer() {
        for (side in -180..180 step 5) for (far in listOf(0.7f, 1.5f, 3.5f)) { val t = Trail(); t.begin(); t.run(2f, ahead, rope, flag(side.toFloat(), far)); for (i in 0 until t.n) assertTrue("$side, $far m", hypot(t.dot(i).x, t.dot(i).z) >= Trail.CLEAR - 0.01f) }
    }
    /** The rope's end hangs 12 cm over the summit's ledge; the mountain under it is up to 30 cm wide to each side and would hide what goes lower. */
    @Test fun flagLowerThanTheSummit_dotsStayOverTheMountainUntilTheyAreBesideIt() {
        for (side in -180..180 step 10) for (far in listOf(1.2f, 1.6f, 2.5f)) for (down in listOf(0f, -0.45f, -0.7f)) { val f = flag(side.toFloat(), far); if (hypot(f.x - rope.x, f.z - rope.z) < 0.8f) continue
            val t = Trail(); t.begin(); t.run(0.9f, P3(0f, down, -1f), rope, f); for (i in 0 until t.n) { val d = t.dot(i); if (hypot(d.x - rope.x, d.z - rope.z) < 0.3f) assertTrue("$side, $far m, look $down: a dot ${rope.y - d.y} m under the rope's end", rope.y - d.y < 0.12f) } }
    }
    @Test fun flagInViewForASecond_trailGoesAndStaysAway() {
        val t = Trail(); t.begin(); val f = flag(120f); t.run(1f, ahead, rope, f); assertFalse(t.found); t.run(0.9f, f - eye, rope, f); assertFalse("not yet", t.found); t.run(0.2f, f - eye, rope, f); assertTrue(t.found); t.run(0.5f, ahead, rope, f); assertEquals(0, t.n)
    }
    @Test fun flagGlancedAt_trailStays() { val t = Trail(); t.begin(); val f = flag(120f); repeat(4) { t.run(0.6f, f - eye, rope, f); t.run(0.4f, ahead, rope, f) }; assertFalse(t.found); assertTrue(t.n > 0) }
    @Test fun lookedAwayFromAllOfIt_trailBeginsAnewInView() {
        val t = Trail(); t.begin(); val f = flag(60f); t.run(1.5f, ahead, rope, f); val back = P3(-0.5f, -0.1f, 1f); t.run(1.2f, back, rope, f); var least = 180f; for (i in 0 until t.n) least = minOf(least, Tour.angle(eye, back, t.dot(i))); assertTrue("$least degrees", least < Trail.VIEW)
    }
    /** Somebody who turns 90 degrees a second to the farthest dot they can see, 40 degrees to each side. */
    @Test fun followedByEye_flagIsFoundFromEveryDirectionWithinFourSeconds() {
        var slowest = 0f
        for (side in -180..180 step 10) { val t = Trail(); t.begin(); val f = flag(side.toFloat()); var look = ahead.unit(); var s = 0f
            while (!t.found && s < 10f) { s += dt; t.step(dt, eye, look, rope, f, true); val to = if (Tour.angle(eye, look, f) < 40f) f else (t.n - 1 downTo 0).firstOrNull { Tour.angle(eye, look, t.dot(it)) < 40f }?.let { t.dot(it) } ?: continue
                val want = (to - eye).unit(); val off = Tour.angle(eye, look, to); if (off > 0.5f) look = (look + (want - look) * minOf(1f, 90f * dt / off)).unit() }
            assertTrue("$side: $s s", s < 4f); slowest = maxOf(slowest, s) }
        println("a flag anywhere round the player is found after %.1f s at the latest, a second's look in it".format(slowest))
    }
}
