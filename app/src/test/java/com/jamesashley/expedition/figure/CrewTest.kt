package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** The six before there is a mountain: there at once, with the tent wherever it goes, in it at the end. */
class CrewTest {
    private val rigs = Kit.rigs; private val dt = 1f / 60f
    private val rest = P3(0f, 1.1f, -0.5f); private val spot = P3(-0.3f, 0.75f, -0.55f)

    /** Calls [look] after every frame of [seconds]; the tent goes where [tent] has it. */
    private fun Crew.play(seconds: Float, held: Boolean = false, hot: Boolean = false, at: P3? = spot, down: Float = -1f, tent: (Float) -> P3 = { rest }, look: (Float) -> Unit = {}) {
        for (i in 1..(seconds / dt).toInt()) { val t = i * dt; step(dt, tent(t), held, hot, at, 0.4f, if (down >= 0f) down + t else -1f, 0f, 1.2f, 0f); look(t) }
    }

    @Test fun step_firstSecond_allSixThereAndTwoWave() {
        val c = Crew(rigs); c.play(1f); assertEquals(6, c.figures.count { it.visible && it.size > 0.9f }); assertTrue(c.figures.count { it.wave > 0f } >= 2); assertEquals(1f, c.raft, 0.001f)
    }

    @Test fun step_waiting_clearOfEachOtherAndOnTheRaft() {
        val c = Crew(rigs); c.play(9f) { t -> if (t > 0.8f) for (a in c.figures) { assertTrue(kotlin.math.abs(a.x) < Crew.RAFT_U && kotlin.math.abs(a.z - rest.z) < Crew.RAFT_V)
            for (b in c.figures) if (b.id > a.id) assertTrue("${a.id} and ${b.id}", hypot(a.x - b.x, a.z - b.z) > 0.030f) } }
    }

    @Test fun heave_bramLifts_comesUpAndDrops() {
        val c = Crew(rigs); var most = 0f; c.play(5.5f) { most = maxOf(most, c.heave) }; assertTrue("$most", most > 0.9f); assertEquals(0f, c.heave, 0.001f)
    }

    @Test fun step_carried_threeHangOnAndThreeRunBelow() {
        val c = Crew(rigs); c.play(2f); val way = { t: Float -> rest + P3(0.2f * sin(t * 2f), -0.1f * t, 0f) }
        c.play(1.5f, held = true, tent = way); val now = way((1.5f / dt).toInt() * dt)
        assertEquals(3, c.figures.count { it.state == ClimberState.Dangle && P3(it.x, it.y, it.z).to(now) < 0.09f }); assertEquals(3, c.figures.count { kotlin.math.abs(it.y - spot.y) < 0.001f }); assertEquals(0f, c.raft, 0f)
    }

    @Test fun step_carriedWithNoPlace_allHangOn() {
        val c = Crew(rigs); c.play(1f); c.play(1f, held = true, at = null); assertEquals(6, c.figures.count { it.state == ClimberState.Dangle })
    }

    @Test fun step_tentTakenDroppedPutDown_nobodyFasterThanALeap() {
        val c = Crew(rigs); val was = HashMap<Int, P3>(); var most = 0f; c.play(1f)
        val look = { _: Float -> for (f in c.figures) if (f.visible) { val p = P3(f.x, f.y, f.z); was[f.id]?.let { most = maxOf(most, it.to(p) / dt) }; was[f.id] = p } else was.remove(f.id); Unit }
        c.play(1f, held = true, look = look); c.play(0.3f, look = look); c.play(0.2f, held = true, look = look); c.play(3f, down = 0f, look = look); c.play(1f, look = look)
        assertTrue("$most m/s", most < 3.2f)
    }

    @Test fun step_putDown_allInTheTentAndOutAgainWhenFolded() {
        val c = Crew(rigs); c.play(2f); c.play(1f, held = true); c.play(0.9f, down = 0f)
        for (f in c.figures) { assertTrue(hypot(f.x - spot.x, f.z - spot.z) in 0.050f..0.105f); assertEquals(Figure.MAN, f.big, 0.03f) }
        c.play(1.9f, down = 0.9f); assertTrue(c.away); c.play(1.5f); assertEquals(6, c.figures.count { it.visible && it.size > 0.9f })
    }

    /** The mountain is late: they wait for it outside, never all at the same thing, and are gone before it has them. */
    @Test fun step_mountainNotThere_stayOutUntilItComes() {
        val c = Crew(rigs); val peak = spot + P3(-0.05f, 0.5f, -0.3f); val was = HashMap<Int, P3>(); var most = 0f; val seen = HashSet<Deed>(); var pointed = 0; c.play(2f); c.play(1f, held = true)
        fun go(s: Float, from: Float, rising: Float, each: (Float) -> Unit = {}) { for (i in 1..(s / dt).toInt()) { c.step(dt, spot, false, false, spot, 0.4f, from + i * dt, 0f, 1.2f, 0f, 1f, if (rising < 0f) -1f else rising + i * dt, peak); for (f in c.figures) { if (f.visible) { val p = P3(f.x, f.y, f.z); was[f.id]?.let { most = maxOf(most, it.to(p) / dt) }; was[f.id] = p } else was.remove(f.id); f.deed?.let { seen += it }; if (f.pointing === peak) pointed++ }; each(i * dt) } }
        go(2f, 0f, -1f); go(9f, 2f, -1f) { assertEquals(6, c.figures.count { it.visible && it.size > 0.9f }); assertTrue("all alike", c.figures.map { it.deed }.toSet().size > 1) }
        assertFalse(c.away); assertTrue("$seen", seen.containsAll(listOf(Deed.Cold, Deed.High))); assertTrue(pointed > 100); assertFalse(Deed.Boo in seen)
        go(0.25f, 11f, 0f); assertEquals("${c.figures.map { it.deed }}", 6, c.figures.count { it.deed == Deed.Boo }); go(0.95f, 11.25f, 0.25f); assertTrue("${c.figures.map { it.visible to it.size }}", c.away); assertTrue("$most m/s", most < 3.2f)
    }

    private fun Crew.ride(seconds: Float, p: Perch, at: P3? = spot, way: (Float) -> P3, look: (Float) -> Unit = {}) { for (i in 1..(seconds / dt).toInt()) { val t = i * dt; p.at = way(t); step(dt, p.at, true, false, at, 0.4f, -1f, 0f, 1.2f, 0f, perch = p); look(t) } }

    @Test fun step_onThePalm_allOnItApartAndDotOnTheRoll() {
        for (right in listOf(true, false)) { val c = Crew(rigs); val p = Perch(normal = P3(0.1f, 1f, 0f).unit(), ahead = P3(0.3f, 0f, -1f).unit(), right = right); c.play(2f); val was = HashMap<Int, P3>(); var most = 0f; for (f in c.figures) was[f.id] = P3(f.x, f.y, f.z)
            c.ride(2f, p, way = { rest }) { for (f in c.figures) { val q = P3(f.x, f.y, f.z); most = maxOf(most, was[f.id]!!.to(q) / dt); was[f.id] = q } }; assertTrue("$most m/s", most < 3.2f); assertTrue(c.aboard)
            for (a in c.figures) { assertTrue("${a.id}", hypot(a.x - rest.x, a.z - rest.z) < 0.065f); assertTrue(a.y > rest.y - 0.008f); for (b in c.figures) if (b.id > a.id) assertTrue("${a.id} and ${b.id}", P3(a.x, a.y, a.z).to(P3(b.x, b.y, b.z)) > 0.026f) }
            assertTrue(c.figures[Figure.DOT].y > rest.y + 0.02f); assertEquals(1f, c.pack, 0f); assertEquals(1f, c.packBig, 0.001f) }
    }

    @Test fun step_palmGoesFast_theyHoldOnAndLetGoWhenItIsStill() {
        val c = Crew(rigs); val p = Perch(); c.play(1f); c.ride(1.5f, p, way = { rest }); assertFalse(c.clings); c.ride(0.6f, p, way = { rest + P3(0.7f * it, 0f, 0f) }); assertTrue(c.clings); assertTrue(c.figures.all { it.deed == Deed.Cling })
        c.ride(1f, p, way = { rest + P3(0.42f, 0f, 0f) }); assertFalse(c.clings)
    }

    @Test fun step_palmOverTheOutline_fourOrMorePointAtIt() { val c = Crew(rigs); val p = Perch(); c.play(1f); c.ride(3f, p, way = { spot + P3(0f, 0.08f, 0.05f) }); var most = 0; c.ride(3f, p, way = { spot + P3(0f, 0.08f, 0.05f) }) { most = maxOf(most, c.figures.count { it.pointing != null }) }; assertTrue("$most", most >= 4) }

    @Test fun step_setDownOffThePalm_theyLeapRoundTheTentAndGoIn() {
        val c = Crew(rigs); val p = Perch(); c.play(1f); c.ride(2f, p, way = { spot + P3(0f, 0.08f, 0.05f) }); c.play(0.9f, down = 0f); assertFalse(c.aboard); for (f in c.figures) assertTrue(hypot(f.x - spot.x, f.z - spot.z) in 0.050f..0.105f); c.play(1.9f, down = 0.9f); assertTrue(c.away)
    }

    @Test fun step_handComesNear_theyCallItAndStopWhenItLeaves() {
        val c = Crew(rigs); c.play(3f); assertTrue(c.calls < 0f); c.near(rest + P3(0.1f, -0.2f, 0.1f)); c.play(1f); assertTrue(c.figures.count { it.deed == Deed.Come } >= 5); c.near(rest + P3(0.4f, -0.3f, 0.3f)); c.play(0.1f); assertTrue(c.calls < 0f)
    }

    @Test fun write_night_fitsTheMesh() {
        val c = Crew(rigs); val b = Batch(2800); var most = 0
        for (f in c.figures) { f.tintR = 0.4f; f.tintG = 0.45f; f.tintB = 0.7f }
        val look = { _: Float -> b.begin(); b.eye(0f, 1.2f, 0f); for (f in c.figures) f.write(b); most = maxOf(most, b.count + b.lost); Unit }
        c.play(6f, look = look); c.play(1.5f, held = true, look = look); c.play(3f, down = 0f, look = look); println("the crew: at most $most quads"); assertTrue("$most", most <= 2800)
    }
}
