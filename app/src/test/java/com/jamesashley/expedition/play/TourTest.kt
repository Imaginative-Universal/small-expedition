package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** The guided look round the room, by people who look about, who press Start, and who do nothing. */
class TourTest {
    private val eye = P3(0f, 1.65f, 0f)
    private val room by lazy { Furniture(Rooms.virtual(), emptyList(), eye) }
    private val dt = 1 / 72f
    private fun look(yaw: Float, down: Float = 0.35f) = P3(-sin(yaw) * cos(down), -sin(down), -cos(yaw) * cos(down))

    /** Plays until it ends; [yaw] where the head is turned at each second, [start] when "Start" is pinched, [known] when the room is known. */
    private fun play(known: Float = 0f, start: Float = 99f, yaw: (Float) -> Float): Pair<Tour, List<Float>> {
        val t = Tour(); val f = Flags(); val up = ArrayList<Float>(); var s = 0f; var told = false
        while (!t.done && s < 60f) { s += dt; if (!told && s >= known) { told = true; f.take(room) }; t.step(dt, eye, look(yaw(s)), f, s >= start); if (t.risen != null) up += s }
        if (known < s) assertTrue("a flag stands on every piece", f.all.all { it.up } && f.all.size == room.offers.size)
        println("ended by ${t.end} after %.1f s, flags at ${up.map { "%.1f".format(it) }}, looked round %.0f degrees, \"${t.line}\"".format(t.time, t.swept)); return t to up
    }

    @Test fun test_whoever_looks_about_is_done_soon() { val (t, up) = play { s -> 0.5f * s }
        assertTrue(t.found >= 2); assertEquals(Tour.End.Found, t.end); assertTrue("${t.time} s", t.time in Across.TOUR_SOONEST..14f); assertTrue("flags wait for the floor", up.first() >= Across.TOUR_FLOOR); assertEquals("${t.found} places to climb.", t.line) }
    @Test fun test_whoever_does_nothing_waits_twenty_seconds_and_no_longer() { val (t, _) = play { 0f }; assertEquals(Tour.End.Time, t.end); assertEquals(20f, t.time, 0.1f) }
    @Test fun look_everyFlagSeenWithoutTurningTheHead_endsSoonAfterTheLast() {
        val s = com.jamesashley.expedition.kit.platform.Soup(); fun p(x: Float, z: Float): com.pico.spatial.core.math.Vector3 { return com.pico.spatial.core.math.Vector3(x, 0f, z) }
        s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); s.box(-0.85f, 0f, -1.7f, 0.5f, 0.75f, 0.35f); s.box(0.85f, 0f, -1.7f, 0.5f, 0.7f, 0.35f)
        val f = Flags(); f.take(Furniture(s.result(), emptyList(), eye)); assertEquals(2, f.all.size); val t = Tour(); var last = 0f; var time = 0f
        while (!t.done && time < 30f) { time += dt; t.step(dt, eye, look(0.35f * sin(time)), f, false); if (t.risen != null) last = time }
        assertTrue("${t.swept} degrees", t.swept < Across.TOUR_ROUND); assertEquals(Tour.End.Found, t.end); assertEquals(maxOf(Across.TOUR_SOONEST, last + 1.5f), t.time, 0.1f)
    }
    @Test fun test_start_ends_it_at_once() { val (t, _) = play(start = 2f) { 0f }; assertEquals(Tour.End.Start, t.end); assertEquals(2f, t.time, 0.05f); assertEquals(Tour.LOOK, t.line) }
    @Test fun test_a_room_that_is_never_known_ends_too() { val (t, up) = play(known = 99f) { s -> s }; assertEquals(Tour.End.Nothing, t.end); assertTrue("${t.time} s", t.time < 9f); assertEquals(0, up.size) }
    /** An open hand or a pinch in the middle of it ends it at once, and every flag stands. */
    @Test fun test_a_hand_that_takes_the_six_ends_it_at_once() {
        val t = Tour(); val f = Flags(); f.take(room); repeat(72 * 3) { t.step(dt, eye, look(0f), f, false) }; t.take(f)
        assertEquals(Tour.End.Taken, t.end); assertTrue(t.done); assertTrue(f.all.isNotEmpty() && f.all.all { it.up })
        f.forget(); assertTrue("looking round again finds them once more", f.all.none { it.up })
    }
    /**
     * The first summit within 90 s of the launch, for whoever only stands there: the longest look round, the cheer, and what the owner took from the title to
     * the first summit on the headset without it (2026-12-24, shots/headset/play2-full19.txt: 22:33:11.5 to 22:33:59.6).
     */
    @Test fun test_the_longest_look_round_leaves_the_first_summit_within_ninety_seconds() { val without = 48.1f; val worst = Across.TOUR_LONGEST + Across.TOUR_CHEER + without; println("launch to first summit with the longest look round: %.0f s".format(worst)); assertTrue(worst < 90f) }
    /** The headset knows the room only after a while: the look round waits for it. */
    @Test fun test_a_room_that_comes_after_six_seconds_still_gets_its_flags() { val (t, up) = play(known = 6f) { s -> 0.8f * s }; assertEquals(Tour.End.Found, t.end); assertTrue(up.size >= 2) }
    /** A room that comes late, or trembles from one scan to the next, moves no flag and shows none twice. */
    @Test fun test_flags_stay_while_the_scan_trembles() {
        val f = Flags(); val base = Rooms.virtual(); f.take(Furniture(base, emptyList(), eye)); val at = f.all.map { it.at }; val rnd = kotlin.random.Random(3)
        repeat(12) { val dx = (rnd.nextFloat() - 0.5f) * 0.04f; val dy = (rnd.nextFloat() - 0.5f) * 0.03f; f.take(Furniture(FloatArray(base.size) { base[it] + if (it % 3 == 1) dy else dx }, emptyList(), eye)) }
        assertEquals(at, f.all.map { it.at })
        repeat(3) { f.take(Furniture(base.copyOf(9 * 2), emptyList(), eye)) }; assertTrue("furniture that is gone loses its flag, after a while", f.all.none { it.piece.label != Label.Floor })
    }
}
