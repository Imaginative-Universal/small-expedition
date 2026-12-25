package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** The six in the real room: on the look round ([Scouts]) and on the long rope from one piece of furniture to the next ([Slide]). */
class RoomTest {
    private val dt = 1f / 72f; private val eye = P3(0f, 1.2f, 0f)
    private fun look(yaw: Float) = P3(-sin(yaw), -0.25f, -cos(yaw)).unit()
    private fun Scouts.run(s: Float, yaw: Float = 0f, risen: P3? = null, over: Boolean = false, each: () -> Unit = {}) { for (i in 0 until (s / dt).toInt()) { step(dt, eye, look(yaw), if (i == 0) risen else null, over); each() } }

    @Test fun step_flagGoesUp_allPointThenAllCheer() { val s = Scouts(Kit.rigs); s.run(4f); s.run(0.7f, risen = P3(1f, 0.7f, -1.5f)); assertEquals(6, s.figures.count { it.pointing != null }); s.run(0.9f); assertEquals(6, s.figures.count { it.deed == Deed.Hooray }); s.run(2f); assertTrue(s.figures.count { it.deed == Deed.Shade } >= 3) }
    @Test fun step_smallLookAside_raftStays() { val s = Scouts(Kit.rigs); s.run(2f); val x = s.middleX; s.run(2f, 0.3f); assertEquals(x, s.middleX, 0.001f) }
    @Test fun step_playerTurnsRound_raftComesAlongGently() { val s = Scouts(Kit.rigs); s.run(2f); var fast = 0f; var x = s.middleX; var z = s.middleZ; s.run(4f, 2.4f) { fast = max(fast, hypot(s.middleX - x, s.middleZ - z) / dt); x = s.middleX; z = s.middleZ }; assertTrue("$fast m/s", fast < 1.1f); val a = look(2.4f); val l = hypot(a.x, a.z); assertEquals(a.x / l * Scouts.AWAY, s.middleX, 0.05f); assertEquals(a.z / l * Scouts.AWAY, s.middleZ, 0.05f) }
    @Test fun step_scouts_allOnTheRaftAndApart() { val s = Scouts(Kit.rigs); s.run(12f, 0.5f) { for (a in s.figures) if (a.visible) { assertTrue(hypot(a.x - s.middleX, a.z - s.middleZ) < Scouts.RAFT_U); for (b in s.figures) if (b.visible && b.id > a.id) assertTrue(hypot(a.x - b.x, a.z - b.z) > 0.035f) } } }

    private fun rope(a: P3, b: P3, n: Int = 24, high: Float = 0.22f) = FloatArray(n * 3).also { for (i in 0 until n) { val k = i / (n - 1f); it[i * 3] = a.x + (b.x - a.x) * k; it[i * 3 + 1] = a.y + high + (b.y - a.y) * k - 0.08f * 4f * k * (1f - k); it[i * 3 + 2] = a.z + (b.z - a.z) * k } }
    /** The crossing's own clock and numbers: play/Crossing.kt and Across. */
    private inner class Trip(val a: P3, val b: P3, high: Float = 0.22f, val next: Float = 0.28f, soft: Boolean = false) {
        val s = Slide(Kit.rigs); val line = rope(a, b, 33, high); val ride = (a.to(b) / 1.3f).coerceIn(1.1f, 2.8f); var clock = -0.45f; val all = ride + 5 * next + 0.5f; val old = Kit.rigs.take(6).mapIndexed { i, r -> Figure(r).also { it.worn = Worn(true, 2); it.tight = true; it.state = ClimberState.Wait; it.big = Figure.MAN; it.place(a.x + 0.02f * (i - 2.5f), a.y, a.z + 0.015f * (i % 2)); it.step(dt, eye.x, eye.y, eye.z) } }
        init { s.begin(old, soft) }
        /** To [s] seconds after the last one is over. */
        fun arrived(s: Float, each: () -> Unit = {}) { while (clock < ride + 5 * next + s) { tick(); each() } }
        fun deed(i: Int) = s.figures[i].deed
        fun tick() { clock += dt; s.step(dt, eye, line, 33, b, clock, ride, next) }
        fun run(each: () -> Unit = {}) { while (clock < all) { tick(); each() } }
    }

    @Test fun step_everyGapFromShortestToLongest_allAcrossOnTheCrossingsClockAndNobodyJumps() {
        for (next in listOf(0.28f, 0.55f)) for (gap in listOf(0.8f, 1.6f, 2.6f, 4f)) for (up in listOf(-0.5f, 0f, 0.4f)) { val a = P3(-gap / 2, 0.7f, -1f); val b = P3(gap / 2, 0.7f + up, -1.2f); val p = Trip(a, b, next = next); var fast = 0f; var say = ""; val was = arrayOfNulls<P3>(6); for (f in p.old) was[f.id] = P3(f.x, f.y, f.z)
            // Who hangs is told by the rope, who stands by the ground: between the two the place is another one.
            p.run { assertEquals((0..5).count { p.clock - it * next >= p.ride }, p.s.landed); for (f in p.s.figures) { val q = P3(f.x, f.y - if (f.state == ClimberState.Zip) 0.026f * f.big else 0f, f.z); val v = was[f.id]!!.to(q) / dt; if (v > fast) { fast = v; say = "${f.id} at ${p.clock} s of $gap m, $up up, ${f.state}" }; was[f.id] = q } }
            assertTrue("$say: $fast m/s", fast < 6f); assertEquals(6, p.s.landed); for (f in p.s.figures) { assertEquals(b.y, f.y, 0.001f); assertTrue(hypot(f.x - b.x, f.z - b.z) < 0.17f) } }
    }
    @Test fun step_allOver_oneTriesTheGroundOneWavesBackAndItIsShort() {
        for (soft in listOf(false, true)) { val b = P3(1f, 0.6f, -1f); val p = Trip(P3(-1f, 0.7f, -1f), b, next = 0.55f, soft = soft); p.arrived(0.5f); val tries = if (soft) Figure.DOT else Figure.BRAM
            assertEquals(if (soft) Deed.Bounce else Deed.Stamp, p.deed(tries)); assertEquals(Deed.Phew, p.deed(Figure.EVAN)); val c = p.s.figures[Figure.CORA]; assertEquals(1f, c.wave, 0f); assertTrue("looks back", c.faceX < 0f); assertEquals(-1f, c.gazing!!.x, 0.01f); assertEquals(2, p.s.figures.count { it.deed == Deed.Laugh }); assertEquals(Deed.Hooray, p.deed(Figure.ADA)); for (f in p.s.figures) for (o in p.s.figures) if (o.id > f.id) assertTrue("${f.id} and ${o.id}", hypot(f.x - o.x, f.z - o.z) > 0.024f * f.big)
            p.arrived(2.6f) { for (f in p.s.figures) assertEquals(b.y, f.y, 0.001f) }; for (f in p.s.figures) { assertNull(f.deed); assertEquals(0f, f.wave, 0f); assertEquals(eye.x, f.gazing!!.x, 0.03f) } }
    }
    @Test fun step_somebodyWanted_overInThatFrame() { val p = Trip(P3(-1f, 0.7f, -1f), P3(1f, 0.6f, -1f), soft = true); p.arrived(0.9f); assertEquals(Deed.Bounce, p.deed(Figure.DOT)); p.s.home = true; p.tick(); for (f in p.s.figures) { assertNull(f.deed); assertEquals(0f, f.wave, 0f) } }
    /** Dot's face at the top of her third leap, as the player sees it from a chair or standing, is on nobody's face. */
    @Test fun step_onASofa_theBounceHidesNoFace() {
        val p = Trip(P3(-1f, 0.6f, -1f), P3(1f, 0.6f, -1f), next = 0.55f, soft = true); p.arrived(0.15f + 1.59f); assertEquals(Deed.Bounce, p.deed(Figure.DOT)); val m = Array(6) { val f = p.s.figures[it]; val o = Bone.Head.ordinal * 12; val b = f.bones; P3(b[o + 3] + 7f * b[o + 1], b[o + 7] + 7f * b[o + 5], b[o + 11] + 7f * b[o + 9]) }
        val d = m[Figure.DOT]; for (i in 0..5) if (i != Figure.DOT) { val a = d - eye; val b = m[i] - eye; val k = (a.x * b.x + a.y * b.y + a.z * b.z) / (a.len() * a.len()); val off = (b - a * k).len(); assertTrue("$i: ${off * 1000} mm beside hers", off > 0.012f * p.s.figures[i].big) }
    }
    /** Seen across a room they were dots: half as large again on the rope, soft at both ends, with snow behind them. */
    @Test fun step_onTheRope_halfAsLargeAgainWithSnowBehind() {
        val p = Trip(P3(-1.3f, 0.7f, -1.2f), P3(1.3f, 0.6f, -1.4f)); var most = 0f; var jump = 0f; var snow = 0; val was = FloatArray(6) { p.old[it].big }
        p.run { for (f in p.s.figures) { jump = max(jump, abs(f.big - was[f.id])); was[f.id] = f.big; if (f.state == ClimberState.Zip && f.ropeT in 0.45f..0.6f) { val seen = P3(f.x, f.y, f.z).to(eye); most = max(most, f.big / (Figure.MAN * seen / Slide.NEAR)); snow = max(snow, f.wake!!.count) } } }
        assertTrue("$most times", most in 1.42f..1.6f); assertTrue("$snow balls", snow >= 6); assertTrue("$jump in a frame", jump < 0.2f); p.arrived(1.2f); for (f in p.s.figures) { assertTrue(f.big <= Slide.MOST); assertEquals("no snow left", 0, f.wake!!.count) }
    }
    @Test fun step_farAway_largerThanOnTheMountainAndHomeShrinksThem() { val p = Trip(P3(-1.3f, 0.7f, -1.5f), P3(1.3f, 0.5f, -2f)); p.run(); assertTrue(p.s.figures.all { it.big > 2.5f && it.big <= Slide.MOST }); p.s.home = true; for (i in 0 until 160) p.tick(); for (f in p.s.figures) assertEquals(Figure.MAN, f.big, 0.03f) }
    @Test fun step_ropeLowOverTheLanding_bootsStayOnTop() { val b = P3(1f, 0.6f, -1f); val p = Trip(P3(-1f, 0.7f, -1f), b, high = 0.06f); p.run { for (f in p.s.figures) if (abs(f.x - b.x) < 0.12f) assertTrue("${f.id}: ${f.y - b.y}", f.y - (if (f.state == ClimberState.Zip) 0.026f * f.big else 0f) > b.y - 0.002f) } }
    @Test fun begin_fromTheMountain_nobodyLeavesTheirPlaceBeforeTheirTurn() { val p = Trip(P3(-1f, 0.7f, -1f), P3(1f, 0.7f, -1f)); while (p.clock < -dt) { p.tick(); for (f in p.s.figures) { assertEquals(p.old[f.id].x, f.x, 1e-4f); assertEquals(p.old[f.id].y, f.y, 1e-4f) } } }
    @Test fun write_bothInARoom_fitsTheCrewsMesh() { val b = Batch(2800); var most = 0; val c = Scouts(Kit.rigs); for (f in c.figures) f.worn = Worn(true, 2); c.run(8f, 0.4f) { b.begin(); b.eye(eye.x, eye.y, eye.z); for (f in c.figures) f.write(b); most = max(most, b.count + b.lost) }; val scouts = most; most = 0; val p = Trip(P3(-1f, 0.7f, -1f), P3(1f, 0.7f, -1f)); p.run { b.begin(); b.eye(eye.x, eye.y, eye.z); for (f in p.s.figures) f.write(b); most = max(most, b.count + b.lost) }; println("in the room, all with belt and patches: the scouts at most $scouts quads, on the long rope $most"); assertTrue("$scouts", scouts <= 2800); assertTrue("$most", most <= 2600) }
}
