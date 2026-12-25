package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Scouts
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** The six lead the player round the room ([Lead]), with the raft as it flies ([Scouts]) and the tour's own rules ([Tour]); and Hob's prints ([Tracks]). */
class LeadTest {
    private val eye = P3(0f, 1.65f, 0f); private val dt = 1 / 72f
    private val room by lazy { Furniture(Rooms.virtual(), emptyList(), eye) }
    private fun deg(a: Float) = a * 180f / PI.toFloat()
    private class Went(val tour: Tour, val lead: Lead, /** Longest time without a break that the raft was out of view, s. */ val lost: Float, val turned: Float, val flags: Flags)

    /** How somebody turns their head: the time, where it is, where the raft is; gives where it would be. */
    private fun play(known: Float = 0f, start: Float = 0f, speed: Float = 1.6f, hand: (Float) -> Boolean = { false }, each: (Float, Float, Lead) -> Unit = { _, _, _ -> }, wants: (Float, Float, Float) -> Float): Went {
        val tour = Tour(); val lead = Lead(); val flags = Flags(); val six = Scouts(emptyList(), emptyList()); var t = 0f; var yaw = start; var told = false; var raft = start; var gone = 0f; var lost = 0f; var low = start; var high = start
        while (!tour.done && t < 30f) { t += dt; if (!told && t >= known) { told = true; flags.take(room) }
            yaw += (wants(t, yaw, raft) - yaw).coerceIn(-speed * dt, speed * dt); low = minOf(low, yaw); high = max(high, yaw)
            val look = P3(-sin(yaw) * cos(.35f), -sin(.35f), -cos(yaw) * cos(.35f)); tour.step(dt, eye, look, flags, false, lead.shown); lead.step(dt, eye, look, raft, flags, hand(t), tour.done)
            six.step(dt, eye, look, tour.risen?.at, tour.done, 1f, lead.to, lead.point); raft = atan2(eye.x - six.middleX, eye.z - six.middleZ)
            gone = if (abs(Lead.turn(raft - yaw)) > 0.80f) gone + dt else 0f; lost = max(lost, gone); each(t, raft, lead) }
        return Went(tour, lead, lost, deg(high - low), flags).also { println("ended by ${tour.end} after %.1f s, ${tour.found} of ${flags.all.size} flags, turned %.0f deg, called ${lead.calls} times, the raft out of view %.1f s at most".format(tour.time, it.turned, lost)) }
    }
    /** Turns to the raft, [late] seconds after it has left the middle of the view. */
    private fun follower(late: Float): (Float, Float, Float) -> Float { var off = 0f; var going = false; return { _, yaw, raft -> val d = Lead.turn(raft - yaw); if (abs(d) > .25f) { off += dt; if (off > late) going = true }; if (abs(d) < .05f) { going = false; off = 0f }; if (going) yaw + d else yaw } }

    @Test fun follower_isLedToPlaces_andTheRaftStaysInView() {
        for (late in listOf(0.3f, 0.6f, 1.2f)) for (start in listOf(0f, 1.5f, 3f, -1.5f)) { val w = play(start = start, wants = follower(late)); assertEquals("late $late, start $start", Tour.End.Found, w.tour.end); assertTrue(w.tour.found >= 2); assertTrue("out of view ${w.lost} s", w.lost < 0.5f) }
    }
    /** The headset tells nothing for seven seconds, as on the emulator: meanwhile the player is led to both sides, which is what shows it the room. */
    @Test fun roomKnownLate_playerIsLedToBothSidesMeanwhile() {
        var left = 0f; var right = 0f; val w = play(known = 7f, each = { t, raft, _ -> if (t < 7f) { left = max(left, raft); right = minOf(right, raft) } }, wants = follower(.5f))
        assertTrue("left ${deg(left)}, right ${deg(right)}", deg(left) > 60f); assertTrue(w.turned > 90f); assertTrue(w.tour.found >= 2); assertEquals(Tour.End.Found, w.tour.end)
    }
    /** Who only looks ahead has the six before them again and again, and nothing lasts longer than before. */
    @Test fun whoDoesNotFollow_getsTheRaftBack() {
        var near = 0f; var t0 = 0f; val w = play(known = 99f, each = { t, raft, _ -> if (abs(raft) < .4f) near += t - t0; t0 = t }) { _, _, _ -> 0f }
        assertEquals(Tour.End.Nothing, w.tour.end); assertTrue("before them for $near s of ${w.tour.time}", near > 2f); assertTrue("never out of view", w.lost == 0f)
        val v = play { _, _, _ -> 0f }; assertTrue(v.tour.time <= Across.TOUR_LONGEST + .1f); assertTrue("never out of view", v.lost == 0f); assertTrue("asked again", v.lead.calls >= 2)
    }
    @Test fun whoLooksSomewhereElse_hasTheRaftSoon() { val w = play { t, _, _ -> 1.9f * sin(t * .8f) }; assertTrue("out of view ${w.lost} s", w.lost < 2.5f); assertTrue(w.tour.found >= 2) }
    /** A hand near the raft: it keeps where it is; a hand that lies there for good stops nothing. */
    @Test fun handNear_raftKeepsStill() {
        var at = Float.NaN; var moved = 0f; play(hand = { it > 2.2f && it < 4.2f }, each = { t, raft, _ -> if (t > 2.7f && t < 4.2f) { if (at.isNaN()) at = raft; moved = max(moved, abs(Lead.turn(raft - at))) } }, wants = follower(.4f)); assertTrue("${deg(moved)} deg", deg(moved) < 3f)
        val w = play(hand = { true }, wants = follower(.4f)); assertTrue(w.lead.calls > 0)
    }
    /** Somebody turns to the raft to take it: it waits there long enough for a look and a pinch. */
    @Test fun lookedAt_raftDoesNotRunAway() {
        var was = 0f; var fast = 0f; play(wants = follower(.4f), each = { _, raft, _ -> fast = max(fast, abs(Lead.turn(raft - was)) / dt); was = raft }); assertTrue("${deg(fast)} deg/s", fast < 1.7f)
    }

    /** Near furniture lies behind the raft: it waits beside the flag and not before it, also when the player looks that way already. */
    @Test fun raftWaitsBesideTheFlag() {
        for (start in listOf(0f, .6f, -.7f, 3f)) play(start = start, wants = follower(.4f), each = { _, _, lead -> val g = lead.goal; val to = lead.to; if (g != null && to != null) assertTrue(abs(Lead.turn(to - Lead.bearing(eye, g.at))) > .3f) })
    }

    @Test fun tracks_goFromTheRaftToTheFlag_leftAndRight_neverThroughThePlayer() {
        for (b in listOf(P3(1f, .7f, -1.5f), P3(-2f, .45f, 1f), P3(.1f, .75f, 1.6f), P3(-3f, 0f, -2f))) {
            val a = eye + P3(0f, -Scouts.LOW, -Scouts.AWAY); val t = Tracks(); t.begin(eye, a, b); assertEquals(0, t.n); var s = 0f; var last = 0; var n = 0
            while (s < 2f) { s += dt; t.step(dt, true); assertTrue(t.n - last <= 1); last = t.n }; n = t.n; assertTrue("$n prints", n in 5..Tracks.MOST); assertEquals(n, t.made)
            for (i in 0 until n) { val o = i * 5; assertTrue(hypot(t.at[o] - eye.x, t.at[o + 2] - eye.z) > .4f); assertEquals(1f, hypot(t.at[o + 3], t.at[o + 4]), .01f)
                if (i > 0) { val x = t.at[o] - t.at[o - 5]; val z = t.at[o + 2] - t.at[o - 3]; assertTrue("goes on", x * t.at[o + 3] + z * t.at[o + 4] > 0f) } }
            val o = (n - 1) * 5; assertTrue("ends at the flag", P3(t.at[o], t.at[o + 1], t.at[o + 2]).to(b) < .25f)
            repeat(72) { t.step(dt, false) }; assertEquals(0, t.n)
        }
    }
}
