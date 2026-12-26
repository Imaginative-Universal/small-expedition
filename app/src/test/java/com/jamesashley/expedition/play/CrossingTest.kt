package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** The rope across the room, by four people: one with their hands who walks, one with looks only, one who never leaves the chair, one who does nothing. */
class CrossingTest {
    private val dt = 1 / 72f
    private class Sum { var asked = 0; var none = 0; var floor = 0; var peg = 0; var longest = 0f; var thrown = 0; val fails = ArrayList<String>()
        override fun toString() = "$asked crossings done, $floor to bare floor, $peg over a peg, $thrown thrown by the six, longest wait and way %.1f s; $none rooms without a second place${if (fails.isEmpty()) "" else "; FAILED: ${fails.take(5)} (${fails.size})"}".format(longest) }

    private fun furnished(seed: Int): FloatArray { val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
        val s = Soup(); fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        val half = r(1f, 3f)
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        repeat(6) { s.box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }; return s.result() }

    /** The way from the first mountain, for a player at [eye]; the summit's coil is over the foot. */
    private fun first(tris: FloatArray, eye: P3, seated: Boolean): Triple<Furniture, Flags, Way?> {
        val f = Furniture(tris, emptyList(), eye); val flags = Flags(); flags.take(f)
        // Where the game stands today: the best place without asking.
        val g = com.jamesashley.expedition.kit.platform.Ground(tris, eye.x, eye.y, eye.z); val now = Camps.suggest(g, eye, 0f, Camps.Asks(Levels.of(1))).stand; present = now.foot
        val coil = P3(now.foot.x + 0.02f, now.foot.y + 0.42f, now.foot.z - 0.03f)
        return Triple(f, flags, Ways.pick(f, flags.all, coil, now.foot, null, eye, P3(0f, -0.2f, -1f), seated, Camps.Asks(Levels.of(2))))
    }

    /** The low cabinet is nearer, the sideboard at hand height further: the mountain goes to the sideboard, and to the cabinet only when nothing else is there. */
    @Test fun pick_topAtHandHeight_beforeANearerLowOne() {
        fun room(far: Boolean): FloatArray { val s = Soup(); fun p(x: Float, z: Float): Vector3 { return Vector3(x, 0f, z) }; s.quad(p(-4f, -4f), p(4f, -4f), p(4f, 4f), p(-4f, 4f)); s.box(0f, 0f, 1.9f, 0.5f, 0.45f, 0.35f); if (far) s.box(-0.3f, 0f, -3f, 0.5f, 0.85f, 0.35f); return s.result() }
        val eye = P3(0f, 1.62f, 0f); val foot = P3(0f, 0.95f, 0.7f)
        fun go(far: Boolean, seated: Boolean): Way { val f = Furniture(room(far), emptyList(), eye); val g = Flags(); g.take(f); return Ways.pick(f, g.all, foot + P3(0f, 0.45f, 0f), foot, null, eye, P3(0f, -0.2f, 1f), seated, Camps.Asks(Levels.of(2)))!! }
        for (seated in listOf(false, true)) { val w = go(true, seated); assertEquals("%.2f m over the floor".format(w.flag.piece.over), Base.Top, w.stand.on); assertEquals(0.85f, w.flag.piece.over, 0.05f); val low = go(false, seated); assertEquals(Base.Rock, low.stand.on); assertEquals(0.45f, low.flag.piece.over, 0.05f) }
    }

    /** Where the mountain of [first] stands now. */
    private var present = P3.ZERO
    private enum class Who { Hand, Look, Seated, Nobody }
    /** One crossing; returns seconds. The hand moves 0.6 m a second at most, whoever walks 0.9; a look turns 120 degrees a second. */
    private fun cross(w: Way, start: P3, who: Who, sum: Sum): Float {
        val c = Crossing(w); val d = Doing(); var eye = start; var look = (P3(w.line[0], w.line[1], w.line[2]) - eye).unit(); var hand = eye + P3(0.15f, -0.4f, -0.25f); var ties = 0; val down = BooleanArray(6); var s = 0f
        while (!c.done && s < 60f) { s += dt; val end = P3(c.ex, c.ey, c.ez); val goal = w.end
            if (who != Who.Nobody && s > 1.5f) {
                val held = c.phase == Crossing.Phase.Held; val to = if (held) goal else end; look = (look + ((to - eye).unit() - look) * (dt / 0.15f).coerceAtMost(1f)).unit(); val aim = Tour.angle(eye, look, to) < 4f
                if (who == Who.Look) { d.closed[2] = if (held) !c.hot || c.since < 0.4f else c.phase == Crossing.Phase.Waits && aim && s % 1f > 0.3f }
                else {
                    // The arm is 0.65 m long; whoever stands walks toward it, whoever sits holds it out that way.
                    val shoulder = eye + P3(0f, -0.2f, 0f); val v = to - shoulder; val want = if (v.len() > 0.65f) shoulder + v.unit() * 0.6f else to
                    if (who == Who.Hand && v.len() > 0.65f) eye = eye + P3(v.x, 0f, v.z).unit() * (0.9f * dt)
                    val m = want - hand; hand = if (m.len() < 1.2f * dt) want else hand + m.unit() * (1.2f * dt); d.seen[0] = true; d.x[0] = hand.x; d.y[0] = hand.y; d.z[0] = hand.z
                    // From the chair, an end out of the arm's reach is taken with the look.
                    d.closed[0] = if (held) !c.hot || c.since < 0.4f || (who == Who.Hand && hand.to(goal) > 0.2f && c.since < 8f) else c.phase == Crossing.Phase.Waits && (hand.to(end) < 0.06f || who == Who.Seated && aim && m.len() < 0.02f) && s % 1f > 0.3f
                }
            }
            c.step(dt, eye, look, d); if (c.tied) ties++; if (c.landed >= 0) down[c.landed] = true }
        sum.asked++; if (c.by == Crossing.By.Six) sum.thrown++; if (w.peg != null) sum.peg++; if (w.flag.piece.label == Label.Floor) sum.floor++; sum.longest = maxOf(sum.longest, s)
        if (!c.done || ties != 1 || down.any { !it }) sum.fails += "$who ${c.phase} ties $ties landed ${down.count { it }}"
        if (who != Who.Nobody && c.by == Crossing.By.Six) sum.fails += "$who had to be helped"
        return s
    }

    private fun all(who: Who, eye: P3, seated: Boolean): Sum { val sum = Sum()
        for (i in 0 until ROOMS) { val (f, _, w) = first(furnished(i), eye, seated); if (w == null) { sum.none++; continue }; check(f, w, eye, present, "$who $i"); cross(w, eye, who, sum) }
        println("$who: $sum"); assertEquals(emptyList<String>(), sum.fails); return sum }
    private fun check(f: Furniture, w: Way, eye: P3, present: P3, name: String) {
        for (i in 0 until Ways.POINTS) assertTrue("$name: the rope is clear", f.clear(w.line[i * 3], w.line[i * 3 + 1], w.line[i * 3 + 2], Across.CLEAR))
        val best = f.pieces.any { p -> Ways.way(f, Flag(0, p.flag, p), P3(w.line[0], w.line[1], w.line[2]), present, eye, Camps.Asks(Levels.of(2))) != null && hypot(p.flag.x - present.x, p.flag.z - present.z) in Across.SHORTEST..Across.LONGEST }
        if (w.flag.piece.label == Label.Floor) assertTrue("$name: bare floor, though furniture fits", !best) }

    @Test fun test_a_hand_carries_it_across_every_room() { val s = all(Who.Hand, P3(0f, 1.65f, 0f), false); assertTrue("${s.longest}", s.longest < 25f) }
    @Test fun test_a_look_and_a_pinch_are_enough_in_every_room() { all(Who.Look, P3(0f, 1.65f, 0f), false) }
    @Test fun test_whoever_sits_gets_across_in_every_room() { all(Who.Seated, P3(0f, 1.15f, 0f), true) }
    @Test fun test_whoever_does_nothing_is_carried_on_after_fourteen_seconds() { val s = all(Who.Nobody, P3(0f, 1.15f, 0f), true); assertEquals(s.asked, s.thrown); assertTrue("${s.longest}", s.longest < 22f) } // the throw at 14 s, the longest slide, and the scene after the landing

    @Test fun test_help_comes_after_seven_seconds_or_a_rope_let_go_elsewhere() {
        val eye = P3(0f, 1.65f, 0f); val w = first(Rooms.virtual(), eye, false).third; assertNotNull(w); val c = Crossing(w!!); val d = Doing(); val away = P3(0f, 1f, 0f); var s = 0f
        while (s < 6.9f) { c.step(dt, eye, away, d); s += dt }; assertTrue(!c.help); repeat(20) { c.step(dt, eye, away, d) }; assertTrue(c.help)
        val e = Crossing(w); repeat(5) { e.step(dt, eye, away, d) }; d.seen[0] = true; d.x[0] = e.ex; d.y[0] = e.ey; d.z[0] = e.ez; e.step(dt, eye, away, d); d.closed[0] = true; e.step(dt, eye, away, d); assertEquals(Crossing.Phase.Held, e.phase); d.y[0] += 0.3f; repeat(30) { e.step(dt, eye, away, d) }
        d.closed[0] = false; repeat(60) { e.step(dt, eye, away, d) }; assertEquals(Crossing.Phase.Waits, e.phase); assertTrue("shown at once after a miss", e.help)
        // A pinch from before the menu does not take it.
        val h = Crossing(w); d.x[0] = h.ex; d.y[0] = h.ey; d.z[0] = h.ez; d.closed[0] = true; h.hold(); repeat(30) { h.step(dt, eye, away, d) }; assertEquals(Crossing.Phase.Waits, h.phase)
    }
    /** Three mountains and more: another place each time, and not the one they just came from while there is a third. */
    @Test fun test_the_journey_goes_round_the_room() {
        val eye = P3(0f, 1.65f, 0f); val (f, flags, w) = first(Rooms.virtual(), eye, false); var now = w!!; var before: Flag? = null; val names = ArrayList<Int>(); names += now.flag.number
        for (id in 3..8) { val coil = now.stand.foot + P3(0f, 0.42f, 0f); val at = now.flag; val n = Ways.pick(f, flags.all, coil, now.stand.foot, before, P3(now.stand.foot.x, 1.65f, now.stand.foot.z), P3(0f, -0.2f, -1f), false, Camps.Asks(Levels.of(id))); assertNotNull("no way on from ${now.flag.number} to expedition $id", n); assertTrue(n!!.flag !== at); before = at; now = n; names += n.flag.number }
        println("made-up room, expeditions 2 to 8 on flags $names"); assertTrue(names.toSet().size >= 3)
    }
    /** The next place in a room with boxes at [tops] (x, height, z), for an eye at 1.2 m; the present mountain is behind the player. */
    private fun next(vararg tops: P3, floor: Boolean = false, seated: Boolean = false): Way? {
        val s = Soup(); fun p(x: Float, z: Float): Vector3 { return Vector3(x, 0f, z) }
        s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); for (t in tops) s.box(t.x, 0f, t.z, 0.45f, t.y, 0.35f)
        val eye = P3(0f, 1.2f, 0f); val f = Furniture(s.result(), emptyList(), eye); val flags = Flags(); flags.take(f); val here = P3(0f, 0.3f, 0.6f)
        if (floor) assertTrue("there is bare floor to choose", flags.all.any { it.piece.label == Label.Floor && Ways.way(f, it, here + P3(0f, 0.42f, 0f), here, eye, Camps.Asks(Levels.of(2))) != null })
        return Ways.pick(f, flags.all.filter { floor || it.piece.label != Label.Floor }, here + P3(0f, 0.42f, 0f), here, null, eye, P3(0f, -0.2f, -1f), seated, Camps.Asks(Levels.of(2)))
    }
    @Test fun pick_fromTheChair_furnitureOutOfReachBeforeBareFloor() {
        val w = next(P3(-1.2f, 0.75f, -1.9f), floor = true, seated = true); assertNotNull(w); assertEquals(0.75f, w!!.flag.at.y, 0.03f); assertTrue("not in reach", !Ways.reaches(w.stand, P3(0f, 1.2f, 0f)))
        assertEquals("on the table itself, for somebody who stands before it", Base.Top, w.stand.on)
    }
    @Test fun pick_furnitureInReachAndFurtherOff_takesTheOneInReach() { for (seated in listOf(true, false)) { val w = next(P3(0f, 0.75f, -2.2f), P3(0.95f, 0.70f, -0.35f), seated = seated); assertNotNull(w); assertEquals("seated $seated", 0.70f, w!!.flag.at.y, 0.02f) } }
    @Test fun pick_nothingButBareFloor_standsAsFarOffAsOnATable() { for (seated in listOf(true, false)) { val w = next(floor = true, seated = seated); assertNotNull(w); val f = w!!.stand.foot; assertEquals(Base.Cloud, w.stand.on); assertTrue("${hypot(f.x, f.z)} m", hypot(f.x, f.z) in 0.9f..1.12f); assertTrue(Ways.reaches(w.stand, P3(0f, 1.2f, 0f))) } }
    @Test fun pick_aNearHighCabinet_isPassedOverForALowerSofa() { val w = next(P3(0.7f, 0.93f, -0.9f), P3(-1.2f, 0.45f, -1.9f)); assertNotNull(w); assertEquals(0.45f, w!!.flag.at.y, 0.03f) }
    @Test fun pick_nothingButAHighCabinet_takesTheCabinet() { val w = next(P3(0.7f, 0.93f, -0.9f)); assertNotNull(w); assertEquals(0.93f, w!!.flag.at.y, 0.03f) }

    @Test fun pick_aHighCabinetOrBareFloor_takesTheCabinet() { val w = next(P3(0.7f, 0.93f, -0.9f), floor = true); assertNotNull(w); assertEquals(0.93f, w!!.flag.at.y, 0.03f) }

    /** The longest time without anything new to see, for somebody who [holds] the rope from [from] until [to] seconds and looks elsewhere. */
    private fun quiet(from: Float, to: Float): Float {
        val eye = P3(0f, 1.65f, 0f); val c = Crossing(first(Rooms.virtual(), eye, false).third!!); val d = Doing(); val away = P3(0f, 1f, 0f); var s = 0f; var news = 0f; var most = 0f; var phase = c.phase; var help = c.help
        while (!c.done && s < 60f) { s += dt; d.seen[0] = true; d.x[0] = c.line[0]; d.y[0] = c.line[1]; d.z[0] = c.line[2]; d.closed[0] = s in from..to; c.step(dt, eye, away, d)
            if (c.phase != phase || c.help && !help || c.landed >= 0) { most = maxOf(most, s - news); news = s }; phase = c.phase; help = c.help }
        assertTrue("never over", c.done); return most
    }
    @Test fun waiting_neverLongerThanTenSecondsWithoutAnythingNew() {
        for ((who, q) in listOf("does nothing" to quiet(99f, 99f), "holds it for ever" to quiet(1f, 99f), "drops it at once" to quiet(1f, 2f), "drops it late" to quiet(6f, 12f))) { println("$who: at most %.1f s without anything new".format(q)); assertTrue("$who: $q s", q <= 10f) }
    }
    @Test fun ropeDroppedOften_isNeverThrownInThePlayersPlace() {
        val eye = P3(0f, 1.65f, 0f); val c = Crossing(first(Rooms.virtual(), eye, false).third!!); val d = Doing(); d.seen[0] = true; var s = 0f
        // Takes it every 5 s for a second, and lets go elsewhere.
        while (s < 60f) { s += dt; d.x[0] = c.line[0]; d.y[0] = c.line[1]; d.z[0] = c.line[2]; d.closed[0] = s % 5f > 4f; c.step(dt, eye, P3(0f, 1f, 0f), d); assertTrue("thrown at $s s", c.phase <= Crossing.Phase.Back) }
    }

    private companion object { val ROOMS = (System.getenv("ROOMS") ?: "200").toInt() }

    // ---- What a search tells of itself.

    @Test fun hunt_everyFlagRefused_isOver_andSaysWhy() {
        val (f, flags, _) = first(furnished(3), P3(0f, 1.6f, 0f), false); val h = Hunt(); val far = P3(40f, 0f, 0f)
        assertEquals(null, Ways.pick(Furniture(FloatArray(0), emptyList(), P3(0f, 1.6f, 0f)), flags.all, far, far, null, P3(0f, 1.6f, 0f), P3(0f, 0f, -1f), false, null, h))
        assertTrue(h.over); assertEquals(null, h.best); val said = h.notes(); assertEquals(flags.all.size, said.size); assertTrue("$said", said.all { "too far" in it }); assertTrue(f.pieces.isNotEmpty())
    }
    @Test fun hunt_stopped_isNotOver() {
        val (f, flags, _) = first(furnished(3), P3(0f, 1.6f, 0f), false); val h = Hunt(); h.stop(); val here = P3(0f, 0.7f, 2f)
        assertEquals(null, Ways.pick(f, flags.all, here + P3(0f, 0.4f, 0f), here, null, P3(0f, 1.6f, 0f), P3(0f, 0f, -1f), false, null, h)); assertFalse("nobody may take this for: there is none", h.over); assertTrue(h.ended > 0L)
    }
}
