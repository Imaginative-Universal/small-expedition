package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/**
 * The six lead the player round the room (design/across-the-room.md, 1): their raft flies a short way ahead, never out of view, calls, and waits there until the
 * player has turned to it; then it goes on, to the nearest piece of furniture that has no flag yet. While the room is not known it leads to the left and to the right,
 * which is what makes the headset see it. Who does not follow gets the raft back, and is asked again. Knows no SDK. Angles are turns about +y in radians, 0 looks to -z, as [Tour]'s.
 * Example, once a frame: `lead.step(dt, eye, look, raftTurn, flags, hold = aHandIsNear, over = tour.done); raft.goTo(lead.to)`.
 */
internal class Lead {
    /** Where the raft shall be, seen from the player; null: before them, wherever they look. */
    var to: Float? = null; private set
    /** The place it leads to now, null while it leads to a side of an unknown room, or nowhere. */
    var goal: Flag? = null; private set
    /** The place the player has been led to and has turned to: it can have its flag. */
    val shown: Flag? get() = goal?.takeIf { last && to != null && seen >= Across.LEAD_REST }
    /** What the six look and point at while they lead. */
    var point: P3? = null; private set
    /** How often they have called the player so far. */
    var calls = 0; private set

    private var time = 0f; private var first = Float.NaN; private var yaw = 0f; private var side = 0; private var way = 0f
    private var last = false; private var seen = 0f; private var waited = 0f; private var pause = 0f; private var held = 0f; private var stays = 0f

    /** [raft]: where it is now. [hold]: a real hand comes for it, so it keeps still; a look alone never holds it, for looking at it is what makes it go on. [over]: the look round has ended, and it comes to the player. */
    fun step(dt: Float, eye: P3, look: P3, raft: Float, flags: Flags, hold: Boolean, over: Boolean) {
        time += dt; if (hypot(look.x, look.z) > 0.2f) yaw = atan2(-look.x, -look.z); if (first.isNaN()) first = yaw
        if (over) { to = null; goal = null; point = null; return }
        // Nobody is made to run after it; but a hand that only lies there does not stop it for good.
        if (hold && held < Across.LEAD_HOLD) { if (held == 0f) stays = raft; held += dt; to = stays; return }
        if (!hold) held = 0f
        if (time < Across.LEAD_FIRST) return
        val g = goal; if (g != null && (g.up || g !in flags.all)) { goal = null; point = null; pause = Across.LEAD_CHEER; way = 0f; seen = 0f; waited = 0f }
        if (pause > 0f) { pause -= dt; return }
        val at = to; if (at == null) { hop(eye, flags); return }
        val off = abs(turn(at - yaw)); waited += dt; seen = if (off <= Across.LEAD_FACED) seen + dt else 0f
        if (off > Across.LEAD_LOST || waited >= Across.LEAD_WAIT) back()
        else if (seen >= Across.LEAD_REST && !(last && goal != null)) { if (last) side++; hop(eye, flags) }
    }
    /** To the player again; after a moment another try. */
    private fun back() { to = null; pause = Across.LEAD_BACK; point = null; if (goal == null) side++ }

    private fun hop(eye: P3, flags: Flags) {
        val g = goal ?: flags.all.filter { !it.up }.minByOrNull { abs(turn(bearing(eye, it.at) - yaw)) }; goal = g
        if (g == null && side >= SIDES.size) { to = null; point = null; return }
        val b = if (g != null) bearing(eye, g.at) else first + SIDES[side] * Across.LEAD_SIDE; var d = turn(b - yaw)
        // Nearly behind the player both ways are as short: it keeps to the one it took.
        if (way != 0f && d * way < 0f && abs(d) > 2f) d += way * 2 * PI.toFloat(); way = if (d == 0f) 1f else sign(d)
        val short = if (g != null) Across.LEAD_SHORT else 0f; last = abs(d) <= Across.LEAD_HOP + short
        // Always beside the flag, also when the player looks at that already: the raft would hide it.
        to = if (last) b - way * short else yaw + way * Across.LEAD_HOP
        point = g?.at ?: P3(eye.x - sin(b) * 2f, eye.y - 0.5f, eye.z - cos(b) * 2f); seen = 0f; waited = 0f; calls++
    }

    companion object {
        private val SIDES = floatArrayOf(1f, -1f)
        /** The turn from the eye to [p]. */
        fun bearing(eye: P3, p: P3) = atan2(eye.x - p.x, eye.z - p.z)
        /** [a] between minus and plus half a turn. */
        fun turn(a: Float): Float { val all = 2 * PI.toFloat(); var d = a % all; if (d > all / 2) d -= all; if (d < -all / 2) d += all; return d }
    }
}
