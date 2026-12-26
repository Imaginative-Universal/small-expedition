package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The rope home (design/ending-across-the-room.md, "Proof on the PC", 1 to 3): made-up rooms, three players who play and three who are careless. */
class HomewardTest {
    enum class Who(val sits: Boolean, val hands: Boolean) { Hand(false, true), Chair(true, true), Look(false, false), Nothing(true, false), Drops(false, true), Takes(false, true), TakesOpen(false, true) }

    /** What was seen of many rooms. */
    class Sum { var rooms = 0; var home = 0; var tent = 0; var peg = 0; var low = 0; var thrown = 0; var caught = 0; var wooden = 0; var longest = 0f; var usual = ArrayList<Float>(); var quiet = 0f; var aim = 0.0; var none = 0; val fails = ArrayList<String>()
        override fun toString() = "$home of $rooms rooms get the rope home, $tent to the tent's own piece, $peg over a peg, $low end more than 45 cm under the eye; usual %.1f s, longest %.1f s, longest without anything new %.1f s; $thrown thrown by the seven, $caught riders caught by an own hand, $wooden rooms end on the carved hand; a new rope took %.1f ms at most, $none times there was none${if (fails.isEmpty()) "" else "; FAILED (${fails.size}): ${fails.take(6)}"}".format(usual.sorted().getOrElse(usual.size / 2) { 0f }, longest, quiet, aim) }

    /** The room, where the tent first stood, the mountain of 8 and its coil, and where the player is. */
    class Scene(val room: Furniture, val flags: List<Flag>, val tent: P3, val present: P3, val from: P3, val eye: P3)

    companion object {
        private const val DT = 1 / 72f
        private val ROOMS = (System.getenv("ROOMS") ?: "200").toInt()
        fun furnished(seed: Int): FloatArray { val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
            val s = Soup(); fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
            val half = r(1f, 3f)
            s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
            for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
            repeat(6) { s.box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }; return s.result() }

        /** The game until 8's summit: the tent of 1 where the game puts it, and 8 where a crossing leads from there. */
        fun scene(tris: FloatArray, start: P3, seated: Boolean): Scene {
            val f = Furniture(tris, emptyList(), start); val flags = Flags(); flags.take(f); val look = P3(0f, -0.2f, -1f)
            val one = Camps.suggest(Ground(tris, start.x, start.y, start.z), start, 0f, Camps.Asks(Levels.of(1))).stand; val tent = Camps.mark(Camps.Asks(Levels.of(1)), one)
            val asks = Camps.Asks(Levels.of(8)); val w = Ways.pick(f, flags.all, one.foot + P3(0f, 0.42f, 0f), one.foot, null, start, look, seated, asks); val now = w?.stand ?: one
            // Whoever can walk has gone there.
            val eye = if (seated || Ways.reaches(now, start)) start else P3(now.foot.x + sin(now.yaw) * 0.72f, start.y, now.foot.z + cos(now.yaw) * 0.72f)
            val l = Levels.of(8).placed(now.foot, now.yaw); return Scene(f, flags.all, tent, now.foot, l.ledge(l.legs[2].goal).at + P3(0f, 0.12f, 0f), eye)
        }

        /** One ending, checked in every frame; returns the finished one. */
        fun play(s: Scene, w: Way, who: Who, sum: Sum, name: String, catches: Boolean): Homeward {
            val ropes = Home.Ropes(s.room, s.from, w.land); val h = Homeward(w, catches, who.sits) { e -> val t0 = System.nanoTime(); val l = ropes.best(e, !who.sits); sum.aim = maxOf(sum.aim, (System.nanoTime() - t0) / 1e6); if (ropes.pick(e, !who.sits) == null) sum.none++; l }; val d = Doing(); val c = Cup(); var eye = s.eye; var look = (P3(w.line[0], w.line[1], w.line[2]) - eye).unit(); var hand = eye + P3(0.15f, -0.4f, -0.25f); var drops = if (who == Who.Drops) 2 else 0
            var ties = 0; var t = 0f; var news = 0f; var quiet = 0f; var help = false; val fails = ArrayList<String>(); val out = FloatArray(3); val was = Array(7) { FloatArray(3) }; var landed = 0; var fast = 0f; var tied = -1f; fun fail(x: String) { if (fails.size < 2) fails += "$name $who %.1f s: $x (eye %.2f from the coil, %.2f from the flag, they %.2f apart, by ${h.by}, aimed ${h.way !== w})".format(t, eye.to(s.from), hypot(eye.x - w.land.x, eye.z - w.land.z), hypot(s.from.x - w.land.x, s.from.z - w.land.z)) }
            // Round the mountain, not through it.
            fun walk(v: P3) { eye = eye + P3(v.x, 0f, v.z).unit() * (0.9f * DT); val mx = eye.x - s.present.x; val mz = eye.z - s.present.z; val m = hypot(mx, mz).coerceAtLeast(0.01f); if (m < 0.55f) { val side = if (mx * v.z - mz * v.x > 0f) 1f else -1f; eye = P3(s.present.x + mx / m * 0.55f + side * mz / m * 0.010f, eye.y, s.present.z + mz / m * 0.55f - side * mx / m * 0.010f) } }
            while (!h.done && t < 60f) { t += DT; val r = h.rope; val end = P3(r.ex, r.ey, r.ez); val goal = h.way.end; val shoulder = eye + P3(0f, -0.2f, 0f)
                fun reach(to: P3): Float { val v = to - shoulder; val want = if (v.len() > 0.68f) shoulder + v.unit() * 0.66f else to; val m = want - hand; hand = if (m.len() < 1.2f * DT) want else hand + m.unit() * (1.2f * DT); return m.len() }
                d.closed.fill(false); c.at[0] = null
                if (h.phase == Homeward.Phase.Carry) { if (who != Who.Nothing && t > 1.5f) { val held = r.phase == Crossing.Phase.Held; val to = if (held) goal else end; look = (look + ((to - eye).unit() - look) * (DT / 0.15f).coerceAtMost(1f)).unit(); val aim = Tour.angle(eye, look, to) < 4f
                    if (!who.hands) d.closed[2] = if (held) !r.hot || r.since < 0.4f else r.phase == Crossing.Phase.Waits && aim && t % 1f > 0.3f
                    else { val v = to - shoulder; if (!who.sits && v.len() > 0.65f) walk(v)
                        val left = reach(to); d.seen[0] = true; d.x[0] = hand.x; d.y[0] = hand.y; d.z[0] = hand.z
                        d.closed[0] = if (held) { if (drops > 0 && r.since > 0.5f) { drops--; false } else !r.hot || r.since < 0.4f || !who.sits && hand.to(goal) > 0.2f && r.since < 8f } else r.phase == Crossing.Phase.Waits && (hand.to(end) < 0.06f || aim && left < 0.02f) && t % 1f > 0.3f } } }
                else if (who.hands) { // Now the hand lies under the pole, open.
                    val gone = landed >= 3 && (who == Who.Takes || who == Who.TakesOpen); val f = P3(goal.x - eye.x, 0f, goal.z - eye.z).unit(); if (!who.sits && hypot(goal.x - eye.x, goal.z - eye.z) > 0.58f) walk(f); reach(if (gone) shoulder + f * 0.45f + P3(-f.z, 0f, f.x) * 0.35f + P3(0f, -0.15f, 0f) else h.spot); d.x[0] = hand.x; d.y[0] = hand.y; d.z[0] = hand.z; if (!gone || who == Who.TakesOpen) { c.at[0] = hand; c.flat[0] = 0.8f } }
                h.step(DT, eye, look, d, c)
                if (h.tied) { ties++; tied = t }; if (h.landed >= 0) { landed++; if (h.on[h.landed] == Homeward.On.Palm) sum.caught++ }
                if (h.tied || h.rope.taken || h.rope.missed || h.help && !help || h.landed >= 0 || h.stepped >= 0) { quiet = maxOf(quiet, t - news); news = t }; help = h.help
                // The rope once it is taut, also when nobody rides yet, and all who ride.
                if (tied >= 0f && t - tied > Across.FLIGHT + 0.001f && h.phase <= Homeward.Phase.Rides) for (i in 0 until Ways.POINTS) { val x = h.line[i * 3]; val y = h.line[i * 3 + 1]; val z = h.line[i * 3 + 2]; if (!s.room.clear(x, y, z, Across.CLEAR)) { fail("the rope touches something"); break }; if (Home.faces(x, y, z, eye)) { fail("the rope passes the face"); break } }
                if (h.phase >= Homeward.Phase.Rides) for (i in 0 until 7) { if (h.on[i] == Homeward.On.Summit) { h.at(i, was[i]); continue }; h.at(i, out)
                    if (h.on[i] == Homeward.On.Rope) { if (hypot(out[0] - w.land.x, out[2] - w.land.z) > Homing.PULLED + 0.02f && !s.room.clear(out[0], out[1], out[2], Across.CLEAR)) fail("rider $i touches something"); if (h.clock(i) > 0.1f) fast = maxOf(fast, hypot(hypot(out[0] - was[i][0], out[1] - was[i][1]), out[2] - was[i][2]) / DT) }
                    if (P3(out[0], out[1], out[2]).to(eye) < Across.FACE) fail("rider $i is in the face, ${h.on[i]}"); if (h.clock(i) > 0.05f && hypot(hypot(out[0] - was[i][0], out[1] - was[i][1]), out[2] - was[i][2]) > 0.12f) fail("rider $i jumps, ${h.on[i]}"); out.copyInto(was[i]) }
            }
            if (!h.done) fail("never over: ${h.phase}, ${h.on.toList()}"); if (ties != 1) fail("tied $ties times"); if (landed != 7) fail("$landed landed"); if (t > Homeward.LONGEST) fail("took %.1f s".format(t)); if (quiet > 10.05f) fail("%.1f s without anything new".format(quiet))
            if (catches) { val a = h.on.toSet(); if (a.size != 1 || a.first() != Homeward.On.Palm && a.first() != Homeward.On.Wood) fail("not on one hand: ${h.on.toList()}") else if (a.first() == Homeward.On.Wood) sum.wooden++ } else if (h.on.any { it != Homeward.On.Pole }) fail("not at the pole: ${h.on.toList()}")
            if (h.by == Crossing.By.Six) { sum.thrown++; if (who != Who.Nothing && who != Who.Drops) fail("had to be helped") }
            sum.longest = maxOf(sum.longest, t); sum.usual += t; sum.quiet = maxOf(sum.quiet, quiet); sum.fails += fails; return h
        }
        fun ending(tris: FloatArray, start: P3, who: Who, sum: Sum, name: String, catches: Boolean) {
            sum.rooms++; val s = scene(tris, start, who.sits); val w = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, who.sits) ?: return; sum.home++
            if (w.flag.piece.label == Label.Floor || w.flag.piece.over < Across.FLOOR) sum.fails += "$name: the floor is home"; if (Home.holds(w.flag.piece, s.present)) sum.fails += "$name: home is under the mountain"
            if (Home.holds(w.flag.piece, s.tent)) sum.tent++; if (w.peg != null) sum.peg++; if (s.eye.y - w.end.y > 0.45f) sum.low++; play(s, w, who, sum, name, catches)
        }
    }
    private fun all(who: Who, catches: Boolean, sum: Sum = Sum()): Sum { val eye = P3(0f, if (who.sits) 1.15f else 1.65f, 0f)
        for (i in 0 until ROOMS) ending(furnished(i), eye, who, sum, "room $i", catches); println("${if (catches) "caught" else "to the pole"}, $who: $sum"); return sum }
    private fun good(who: Who, catches: Boolean) { val s = all(who, catches); assertEquals(emptyList<String>(), s.fails); assertTrue("some rooms have a way home", s.home > 0) }

    // ---- A: to the pole.
    @Test fun rope_toThePole_byHand() = good(Who.Hand, false)
    @Test fun rope_toThePole_fromTheChair() = good(Who.Chair, false)
    @Test fun rope_toThePole_byLookAndPinch() = good(Who.Look, false)
    @Test fun rope_toThePole_byNobody() = good(Who.Nothing, false)
    @Test fun rope_toThePole_droppedTwice() = good(Who.Drops, false)
    // ---- C: into a hand.
    @Test fun caught_byAnOpenHand() = good(Who.Hand, true)
    @Test fun caught_fromTheChair() = good(Who.Chair, true)
    @Test fun caught_byTheCarvedHandForLooks() = good(Who.Look, true)
    @Test fun caught_byTheCarvedHandForNobody() = good(Who.Nothing, true)
    @Test fun caught_ropeDroppedTwice() = good(Who.Drops, true)
    @Test fun caught_handClosedAfterTheThird() = good(Who.Takes, true)
    @Test fun caught_handTakenAwayOpenAfterTheThird() = good(Who.TakesOpen, true)

    // ---- Off, and the rooms without a home.
    @Test fun wanted_onlyForTheLastExpedition_andNeverWithNohome() {
        for (id in 1..8) { assertFalse("$id", Home.wanted(true, Levels.of(id))); assertEquals("$id", id == 8, Home.wanted(false, Levels.of(id))) }
        for (n in 1..5) assertFalse("free $n", Home.wanted(false, Levels.free(7, n)))
    }
    private fun room(vararg tops: P3): FloatArray { val s = Soup(); fun p(x: Float, z: Float) = Vector3(x, 0f, z)
        s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); for (t in tops) s.box(t.x, 0f, t.z, 0.45f, t.y, 0.35f); return s.result() }
    private fun home(tris: FloatArray, tent: P3?, present: P3, eye: P3 = P3(0f, 1.2f, 0f), seated: Boolean = false): Way? { val f = Furniture(tris, emptyList(), eye); val flags = Flags(); flags.take(f); return Home.find(f, flags.all, tent, present + P3(0f, 0.6f, 0f), present, eye, seated) }
    @Test fun find_onePieceAndTheMountainOnIt_none() { val t = P3(0f, 0.7f, -0.8f); assertNull(home(room(t), t, t)) }
    @Test fun find_bareFloorOnly_none() { assertNull(home(room(), P3(0f, 0.5f, -0.8f), P3(0f, 0.3f, 1f))) }
    @Test fun find_mountainOnTheFloorBesideTheOnlyPiece_thatPiece() { val t = P3(0f, 0.7f, -0.8f); val w = home(room(t), t, P3(0.2f, 0.4f, 0.8f)); assertNotNull(w); assertEquals(0.7f, w!!.land.y, 0.03f) }
    @Test fun find_theTentsPieceBeforeANearerOne() { val tent = P3(-1.4f, 0.7f, -0.6f); val w = home(room(tent, P3(0.9f, 0.7f, -0.3f)), tent, P3(0.3f, 0.4f, 0.9f)); assertNotNull(w); assertEquals(tent.x, w!!.land.x, 0.45f) }
    @Test fun find_theMountainStandsOnTheTentsPiece_theOther() { val tent = P3(-0.9f, 0.7f, -0.6f); val w = home(room(tent, P3(0.9f, 0.7f, -0.6f)), tent, tent); assertNotNull(w); assertEquals(0.9f, w!!.land.x, 0.45f) }
    @Test fun find_fromTheChairOutOfReach_none() { val t = P3(0f, 0.7f, -2.2f); assertNull(home(room(t), t, P3(0f, 0.4f, 0.8f), seated = true)); assertNotNull(home(room(t), t, P3(0f, 0.4f, 0.8f), P3(0f, 1.65f, 0f))) }
    @Test fun tent_comesUpOnTheSameTopClearOfThePole() { var n = 0; var none = 0; val eye = P3(0f, 1.65f, 0f)
        for (i in 0 until ROOMS) { val s = scene(furnished(i), eye, false); val w = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, false) ?: continue; n++; val t = Home.tent(s.room, w, s.eye); if (t == null) { none++; continue }
            assertEquals("room $i", w.land.y, t.y, 0.001f); assertTrue("room $i: beside the pole", hypot(t.x - w.land.x, t.z - w.land.z) in 0.12f..0.25f) }
        println("tent: $none of $n homes have no room for it"); assertTrue(none * 5 < n) }
    /** The card: beside the seven and not over them, to be read, and out of the furniture if either side is free. */
    @Test fun card_besideTheSeven_clearOfRealThings() { var n = 0; var inside = 0; val w = 0.273f; val h = 0.238f
        for (sits in listOf(false, true)) for (i in 0 until ROOMS) { val s = scene(furnished(i), P3(0f, if (sits) 1.15f else 1.65f, 0f), sits); val way = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, sits) ?: continue; n++
            val eye = if (sits) s.eye else Home.before(way.land, s.eye); val seven = P3(way.end.x, way.end.y - Homing.BELOW, way.end.z)
            for (right in listOf(false, true)) { val c = Home.card(s.room, eye, seven, w, h, right); val d = hypot(c.x - eye.x, c.z - eye.z); assertTrue("room $i: $d m off", d in 0.5f..1.0f)
                val ux = (seven.x - eye.x); val uz = (seven.z - eye.z); val far = hypot(ux, uz); val side = abs((c.x - eye.x) * uz - (c.z - eye.z) * ux) / far; assertTrue("room $i: it hides the seven", side > w / 2 + 0.08f)
                assertTrue("room $i: %.2f m under the eye".format(eye.y - c.y), eye.y - c.y in 0.09f..0.31f); if (!s.room.clear(c.x, c.y, c.z, 0.04f)) inside++ } }
        println("card: $inside of ${2 * n} stand in something"); assertTrue("$inside of ${2 * n}", inside * 10 < 2 * n) }
    /** A hand that ties is closed, so no palm is seen in that moment: the carved hand must not come for it. */
    @Test fun carvedHand_tiedByAClosedHandWithinReach_staysAway() {
        for (hands in listOf(true, false)) { val s = scene(Rooms.virtual(), P3(0f, 1.65f, 0f), false); val w = Home.find(s.room, s.flags, null, s.from, s.present, s.eye, false)!!; val at = P3(w.land.x, w.end.y + 0.2f, w.land.z + 0.58f)
            val h = Homeward(w, true) { null }; val d = Doing(); val c = Cup(); d.seen[0] = hands; d.x[0] = 9f; var t = 0f
            while (h.phase == Homeward.Phase.Carry && t < 20f) { h.step(1f / 60, at, P3(0f, 0f, 1f), d, c); t += 1f / 60 }
            assertEquals("hands seen: $hands", !hands, h.wood != null) } }
    @Test fun find_tentNotKnown_stillAPiece() { val s = scene(Rooms.virtual(), P3(0f, 1.65f, 0f), false); assertNotNull(Home.find(s.room, s.flags, null, s.from, s.present, s.eye, false)) }
}
