package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** When a head that comes near makes the climbers hold their hats. */
class LeanTest {
    private val dt = 1f / 72f
    private val party = listOf(P3(0f, 1f, -0.70f), P3(0.03f, 1f, -0.70f))
    private val far = P3(0.45f, 1f, -0.70f)

    /** Moves the eye from [a] to [b] metres before the party in [secs]; the most it blew. */
    private fun Lean.go(a: Float, b: Float, secs: Float, each: (Float) -> Unit = {}): Float {
        var t = 0f; var most = 0f
        while (t < secs) {
            t += dt; val d = a + (b - a) * (t / secs).coerceAtMost(1f)
            begin(P3(0f, 1f, party[0].z + d)); for (p in party) near(p); end(dt); each(t); most = maxOf(most, force)
        }
        return most
    }

    @Test fun test_lean_in_blows_once_and_passes() {
        val l = Lean(); l.go(0.75f, 0.75f, 1f); assertEquals(0f, l.force, 0f)
        assertTrue(l.go(0.75f, 0.35f, 0.8f) > 0.5f)
        assertTrue("does not blow on the nearest", l.on(party[0]) > 0.5f)
        // Staying there it dies down and does not come back.
        l.go(0.35f, 0.35f, 4f); assertEquals(0f, l.force, 0f); l.go(0.35f, 0.33f, 0.2f); l.go(0.33f, 0.36f, 0.3f); assertEquals(1, l.count)
        // Back and in again.
        l.go(0.36f, 0.60f, 0.6f); l.go(0.60f, 0.36f, 0.6f); assertEquals(2, l.count)
    }

    @Test fun test_sitting_still_or_swaying_never_blows() {
        // The nearest a seated player sits to the party in play, and a head that drifts by 2 cm.
        for (d in listOf(0.44f, 0.60f, 0.80f)) { val l = Lean(); l.go(d, d, 10f) { }; var t = 0f
            while (t < 20f) { t += dt; l.begin(P3(0f, 1f, party[0].z + d + 0.02f * sin(t * 1.5f))); for (p in party) l.near(p); l.end(dt) }
            if (d > 0.5f) assertEquals("$d", 0, l.count) else assertTrue("$d: ${l.count} times", l.count <= 1) }
    }

    @Test fun test_climbers_who_come_to_the_player_or_a_moved_origin_do_not_blow() {
        val l = Lean(); var t = 0f
        while (t < 3f) { t += dt; l.begin(P3.ZERO); l.near(P3(0f, 0f, -0.8f + 0.2f * t)); l.end(dt) }
        assertEquals(0, l.count)
        val m = Lean(); m.go(1.2f, 1.2f, 1f); m.go(0.40f, 0.40f, 1f); assertEquals(0, m.count)
    }

    @Test fun test_the_party_along_the_mountain_feels_nothing_and_no_party_is_no_lean() {
        val l = Lean(); l.go(0.75f, 0.38f, 0.8f)
        assertEquals(0f, l.on(far + P3(0.1f, 0f, 0f)), 0f); assertTrue(l.on(party[1]) > 0.5f)
        val n = Lean(); for (i in 0..100) { n.begin(P3(0f, 1f, -0.01f * i)); n.end(dt) }; assertEquals(0f, n.force, 0f)
    }
}
