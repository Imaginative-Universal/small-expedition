package com.jamesashley.expedition.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where somebody who falls comes to lie (full-game-rules.md, "Falling"): the first place under them that is level enough to sit on, on the rock or
 * on what the mountain stands on. Asked once a fall, not every frame.
 */
internal class Below(private val trek: Trek, private val stand: Stand) {
    /** The surface the mountain stands on: the real top, on [Base.Rock] the one under its base, on [Base.Cloud] the top of the bank. */
    private val floor = if (stand.on == Base.Cloud) stand.foot.y + CLOUD else stand.ground.y

    /** Height of what lies under [p] apart from the mountain: a thing on the table, the table, past its edge the room's floor. Where nothing is known of the room, the surface the mountain stands on. */
    fun under(p: P3): Float {
        val s = trek.surfaces.along(p, DOWN, MOST)?.takeIf { it.room }?.at?.y ?: return floor
        if (stand.on == Base.Rock) return max(s, floor) // the snow at the foot of that rock is up to 3 cm deep: they sit on it, not in it
        // A scan is a little out; and a bank of cloud hangs over whatever is below.
        return if (abs(s - floor) < ROUGH || stand.on == Base.Cloud && s < floor) floor else s
    }

    /** From [from] straight down, and down the slope wherever that is too steep to sit on. */
    fun land(from: P3): P3 {
        var x = from.x; var y = from.y; var z = from.z; val end = if (stand.on == Base.Wall) stand.foot.y - ROOTS else stand.foot.y; var wx = 0f; var wz = 0f; var last = from
        // A rope may graze the rock: who hangs in it comes out of the face first, not up through the mountain.
        for (i in 1..OUTS) {
            val d = depth(x, y, z); if (d >= TOUCH) break
            val nx = depth(x + E, y, z) - depth(x - E, y, z); val ny = depth(x, y + E, z) - depth(x, y - E, z); val nz = depth(x, y, z + E) - depth(x, y, z - E); val n = max(1e-6f, sqrt(nx * nx + ny * ny + nz * nz)); val k = (TOUCH + 0.0005f - d) / n
            x += nx * k; y += ny * k; z += nz * k; last = P3(x, y, z)
        }
        for (i in 1..STEPS) {
            var d = depth(x, y, z)
            while (d >= TOUCH && y > end) { y -= max(d * 0.98f, 0.001f); d = depth(x, y, z) }
            if (d >= TOUCH) return P3(x, under(P3(x, max(y, end) + LIFT, z)), z)
            // A step aside may have gone into the next face: up onto it, unless it is higher than where they were.
            var n = 0; while (d < -TOUCH && n++ < UPS) { y += max(-d, 0.001f); d = depth(x, y, z) }
            if (i > 1 && y > last.y + LIFT) return last
            last = P3(x, y, z)
            // The rock: which way it falls off.
            var nx = depth(x + E, y, z) - depth(x - E, y, z); val ny = depth(x, y + E, z) - depth(x, y - E, z); var nz = depth(x, y, z + E) - depth(x, y, z - E)
            val ice = ice(x, y, z)
            if (ice != null) { nx = ice.normal.x; nz = ice.normal.z } else if (ny > 0f && ny * ny >= FLAT * FLAT * (nx * nx + ny * ny + nz * nz)) return P3(x, y, z)
            var h = sqrt(nx * nx + nz * nz)
            if (h < 1e-6f) { nx = x - stand.foot.x; nz = z - stand.foot.z; h = max(1e-6f, sqrt(nx * nx + nz * nz)) }
            // Back the way they came: a gully, and they are at the bottom of it.
            nx /= h; nz /= h; if (i == STEPS || ice == null && nx * wx + nz * wz < BACK) return last
            wx = nx; wz = nz; x += nx * STEP; z += nz * STEP
        }
        return last
    }

    /**
     * How far aside from [at], where [land] has [c] come down, there is room to sit: clear of the rock beside them, of whoever sits there or is on the way there, and of
     * flagpoles, pegs and low ropes. The nearest such place on the same surface; without one, as far out of the rock as it goes; else nothing, and they sit at [at].
     */
    fun aside(c: Walker, at: P3): P3 {
        val here = clear(at); val alone = alone(c, at); if (here >= BODY && alone) return P3.ZERO
        val inside = depth(at.x, at.y + LIFT, at.z) < 0f; var best = P3.ZERO; var most = here + BETTER
        val y = FloatArray(WAYS) { at.y }; val on = BooleanArray(WAYS) { !inside }; val open = BooleanArray(WAYS) { true }
        for (i in 1..RINGS) for (k in 0 until WAYS) if (open[k]) {
            val a = 2 * PI.toFloat() * k / WAYS; val x = at.x + sin(a) * RING * i; val z = at.z + cos(a) * RING * i; val h = surface(x, y[k], z)
            // The surface ends here. From inside the rock the way out of it comes first.
            if (h.isNaN()) { if (on[k] || i * RING > DEEP) open[k] = false; continue }
            on[k] = true; y[k] = h; val p = P3(x, h, z); if (!alone(c, p)) continue
            val r = clear(p); if (r >= BODY) return p - at
            if (here < BODY && r > most) { most = r; best = p - at }
        }
        return best
    }
    /** Metres of air round a body that sits at [p]; the ground itself counts too, so on the open it is [SEAT]. */
    private fun clear(p: P3) = min(depth(p.x, p.y + SEAT, p.z), depth(p.x, p.y + 2 * SEAT, p.z))
    /** The height at (x, z) of the surface that a step before was at [y]; NaN where it goes up or down more steeply than one can sit on, or is ice. */
    private fun surface(x: Float, y: Float, z: Float): Float {
        var h = y + LIFT; if (depth(x, h, z) < 0f) return Float.NaN
        while (h > y - LIFT) { val d = depth(x, h, z); if (d < TOUCH) return if (ice(x, h, z) == null) h else Float.NaN; h -= max(d * 0.98f, 0.0005f) }
        return if (abs(under(P3(x, y + LIFT, z)) - y) < LIFT / 2) y else Float.NaN
    }
    private fun alone(c: Walker, p: P3): Boolean {
        for (o in trek.party.all) if (o !== c && (o.state == ClimberState.Fall || o.state == ClimberState.Fly) && near(o.lies, p, SITS) && abs(o.lies.y - p.y) < TALL) return false
        for (l in trek.w.ledges) {
            if (l.kind == AnchorKind.Peg && near(l.at, p, PEG) && abs(l.at.y - p.y) < TALL) return false
            // The last flag is up from the start, the others from when they are the goal.
            if (l.flag > 0 || l.key == last) { val n = l.normal; if (near(P3(l.at.x + n.x * POLE_OUT, l.at.y, l.at.z + n.z * POLE_OUT), p, POLE) && p.y - l.at.y in -TALL..HIGH) return false }
        }
        for (r in trek.w.cords) if (!r.leaving && low(r, p)) return false
        return true
    }
    private val last = trek.level.legs.lastOrNull { it.flag }?.goal
    private fun near(a: P3, p: P3, r: Float): Boolean { val x = a.x - p.x; val z = a.z - p.z; return x * x + z * z < r * r }
    /** [r] passes through somebody who sits at [p]. */
    private fun low(r: Cord, p: P3): Boolean {
        r.point(0f, f); val ax = f[0]; val az = f[2]; r.point(1f, f); val x = f[0] - ax; val z = f[2] - az; val l = max(1e-6f, x * x + z * z)
        val t = (((p.x - ax) * x + (p.z - az) * z) / l).coerceIn(0f, 1f); val dx = ax + x * t - p.x; val dz = az + z * t - p.z; val q = ROPE * ROPE - dx * dx - dz * dz; if (q <= 0f) return false
        val w = sqrt(q / l); var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
        for (k in -1..1) { r.point((t + k * w).coerceIn(0f, 1f), f); lo = min(lo, f[1]); hi = max(hi, f[1]) }
        return lo < p.y + TALL && hi > p.y
    }
    private val f = FloatArray(3)

    /** The ledge of ice whose top this is: it may be gone, or go while they sit on it. */
    private fun ice(x: Float, y: Float, z: Float): Ledge? {
        for (l in trek.w.ledges) if (l.ground == Ground.Ice) { val dx = x - l.at.x; val dz = z - l.at.z; if (abs(y - l.at.y) < THICK && dx * dx + dz * dz < WIDE * WIDE) return l }
        return null
    }
    private fun depth(x: Float, y: Float, z: Float) = trek.surfaces.depth(P3(x, y, z))

    private companion object {
        val DOWN = P3(0f, -1f, 0f)
        /** Metres: how far down the room is asked; how far a scan may be out; the top of the bank of cloud over the foot (view/Bank.kt); as good as on the rock; a step down a slope. */
        const val MOST = 2.5f; const val ROUGH = 0.03f; const val CLOUD = 0.04f; const val TOUCH = 0.0015f; const val STEP = 0.012f; const val STEPS = 60; const val LIFT = 0.004f; const val E = 0.002f; const val BACK = -0.3f; const val UPS = 30
        /** How far the rock on a wall reaches down below its foot, at most. */
        const val ROOTS = 0.5f
        /** Upright part of the normal of a slope one can sit on: 37 degrees. */
        const val FLAT = 0.8f
        /** The body that sits, metres: the height its middle is at, the air it wants round that, its height, and what a place that is still too tight must be better by. */
        const val SEAT = 0.015f; const val BODY = 0.0115f; const val TALL = 0.035f; const val BETTER = 0.002f
        /** From middle to middle: two who sit; a pole, a peg, a rope and who sits. The flagpole stands so far out from its ledge's middle, so high (view/PeakLive.kt, POLE_Z). */
        const val SITS = 0.028f; const val POLE = 0.016f; const val PEG = 0.018f; const val ROPE = 0.014f; const val POLE_OUT = -0.026f; const val HIGH = 0.15f
        /** The search: rings of so many metres, so many ways; how far inside the rock a place may be. */
        const val RING = 0.004f; const val RINGS = 15; const val OUTS = 12; const val WAYS = 16; const val DEEP = 0.024f
        const val THICK = 0.05f; const val WIDE = 0.11f
    }
}
