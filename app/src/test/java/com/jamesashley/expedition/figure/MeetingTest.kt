package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Hob is found: gathered round, held, lifted into the basket, and nobody jumps. */
class MeetingTest {
    private val dt = 1f / 60f
    /** Where the rules let them wait, mm: to the right, and outward. */
    private val slots = listOf(-50f to 20f, -10f to 20f, 30f to 20f, -30f to -20f, 10f to -20f, 50f to -20f)
    private fun found(who: IntRange = 0..5) = CastTest.Fake(who.map { CastTest.Man(it, at = P3(slots[it].first * 0.001f, 0f, slots[it].second * 0.001f)) } + CastTest.Man(6, ClimberState.Ride, P3(0f, 0.012f, 0.036f))).apply {
        anchors = listOf(CastTest.Ice(P3.ZERO, 0f)); basket = Basket(0f, P3(0f, 0f, 0.036f), P3(0.1f, 0.3f, 0.036f), P3.ZERO, 0f, true) }
    /** The rules' clock: [wait] seconds for the last of them, then three. */
    private fun Cast.play(r: CastTest.Fake, wait: Float, seconds: Float, look: (Float) -> Unit = {}) {
        for (i in 0 until (seconds / dt).toInt()) { val t = i * dt; r.still = if (t < wait) 3f else (3f - (t - wait)).coerceAtLeast(0f); step(r, dt, 0f, 0.45f, 0.75f); look(t) }
    }

    @Test fun step_found_hobInTheBasketAtTheEnd() {
        val c = Cast(Kit.rigs); val r = found(); val hob = c.figures[6]; c.play(r, 0f, 2f)
        assertTrue("beside the basket", hypot(hob.x, hob.z - 0.036f) > 0.028f); assertFalse(hob.boxed); assertEquals(Deed.Lost, hob.deed)
        c.play(r, -2f, 1.6f); assertTrue(hypot(hob.x, hob.z - 0.036f) < 0.002f); assertTrue(hob.boxed); assertEquals(-1f, c.meetT, 0f)
    }

    @Test fun step_found_dotIsWithHim() {
        val c = Cast(Kit.rigs); c.play(found(), 0f, 2.2f); val dot = c.figures[Figure.DOT]; val hob = c.figures[6]
        assertEquals(Deed.Hug, dot.deed); assertTrue(hypot(dot.x - hob.x, dot.z - hob.z) < 0.022f); assertEquals(5, c.figures.count { it.deed == Deed.Gather })
    }

    @Test fun step_onlyOneThere_sheHoldsHim() { val c = Cast(Kit.rigs); c.play(found(0..0), 0f, 2.2f); assertEquals(Deed.Hug, c.figures[0].deed) }

    @Test fun step_rulesWaitForTheLast_hobCallsUntilThen() {
        val c = Cast(Kit.rigs); val r = found(); c.play(r, 9f, 2f); assertEquals(0f, c.meetT, 0f); assertEquals(Face.Joy, c.figures[6].face); val m = FloatArray(3); c.figures[6].mitten(true, m, 0); assertTrue("arms up", m[1] > 0.035f); c.play(r, 0f, 0.8f); assertEquals(Face.Open, c.figures[6].face)
    }

    @Test fun step_wholeMoment_nobodyJumpsNorStandsInAnother() {
        val c = Cast(Kit.rigs); val r = found(); var most = 0f; var near = 9f; val was = Array(7) { P3.ZERO }
        c.play(r, 0f, 4.5f) { t -> for (f in c.figures) { val p = P3(f.x, f.y, f.z); if (t > 0.05f) most = max(most, was[f.id].to(p) / dt); was[f.id] = p }
            if (t in 1.6f..2.3f) for (a in c.figures) { assertTrue("${a.id} on the ledge", abs(a.x) < 0.065f && a.z > -0.045f && a.z < 0.045f); for (b in c.figures) if (b.id > a.id) near = minOf(near, hypot(a.x - b.x, a.z - b.z)) } }
        println("Hob: at most $most m/s, at least ${near * 1000} mm"); assertTrue("$most m/s", most < 0.6f); assertTrue("$near", near > 0.0125f)
    }

    @Test fun step_afterwards_backWhereTheRulesHaveThem() { val c = Cast(Kit.rigs); val r = found(); c.play(r, 0f, 5f); for (i in 0..5) assertTrue(hypot(c.figures[i].x - r.climbers[i].at.x, c.figures[i].z - r.climbers[i].at.z) < 0.001f); assertEquals(Figure.MAN, c.figures[0].big, 0.01f) }
}
