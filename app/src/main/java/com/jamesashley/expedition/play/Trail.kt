package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The dots of light that lead the look from the rope's end to the next flag, round the player and never through them, for the flag is mostly out of view when the
 * rope appears. They begin where the player looks now, and are gone once the flag has been in view for a second. Knows no SDK; no allocation in [step] but for a few
 * points. Example: `trail.begin(); each frame: trail.step(dt, eye, look, ropeEnd, flag, on = nobodyHasTiedItYet); for (i in 0 until trail.n) dot(trail.at, i * 3, trail.size[i])`.
 */
internal class Trail {
    /** The dots, x, y, z of each in the room's frame, the first nearest to the rope; their radius, metres; how many there are now. */
    val at = FloatArray(MOST * 3); val size = FloatArray(MOST); /** 0..1: how much of the running light is on each. */ val lit = FloatArray(MOST); var n = 0; private set
    /** The flag has been in view long enough. */
    var found = false; private set
    /** How long the trail has been there, seconds. */
    var age = 0f; private set
    private var held = 0f; private var astray = 0f; private var fade = 0f; private var run = 0f; private var way = 0f; private var start: P3? = null

    /** Another flag: from the beginning. */
    fun begin() { found = false; age = 0f; held = 0f; astray = 0f; fade = 0f; run = 0f; way = 0f; start = null; n = 0 }

    /** [look]: where the player looks, any length; [end]: the rope's; [flag]: the middle of the flag; [on]: false, and it goes at once, fading. */
    fun step(dt: Float, eye: P3, look: P3, end: P3, flag: P3, on: Boolean) {
        age += dt; held = if (Tour.angle(eye, look, flag) <= SEES) held + dt else 0f; if (held >= LONG) found = true
        fade = if (on && !found) min(1f, fade + dt / 0.2f) else max(0f, fade - dt / GOES); if (fade <= 0f) { n = 0; return }
        // Whoever has lost sight of all of it gets it anew, from where they look now.
        astray = if (n > 0 && !near(eye, look)) astray + dt else 0f; if (astray > LOST) start = null
        val a = start ?: from(eye, look, end).also { start = it; run = 0f; way = 0f; astray = 0f }
        lay(dt, eye, a, flag)
    }

    /** The rope's end if that is in view, else a place before the player's eyes. */
    private fun from(eye: P3, look: P3, end: P3): P3 {
        if (Tour.angle(eye, look, end) <= START) return end
        val l = look.len().coerceAtLeast(1e-4f); val y = (look.y / l - LOWER).coerceIn(-0.6f, 0.3f); val h = hypot(look.x, look.z).coerceAtLeast(1e-4f); val k = sqrt(1f - y * y)
        return P3(eye.x + look.x / h * k * AHEAD, eye.y + y * AHEAD, eye.z + look.z / h * k * AHEAD)
    }
    /** Some dot is well in view. */
    private fun near(eye: P3, look: P3): Boolean { for (i in 0 until n) if (Tour.angle(eye, look, P3(at[i * 3], at[i * 3 + 1], at[i * 3 + 2])) <= VIEW) return true; return false }

    /** Dots from [a] to [b] on an arc round the eye: direction and distance go evenly from one to the other, the height late, for the mountain under the rope's end would hide them. */
    private fun lay(dt: Float, eye: P3, a: P3, b: P3) {
        val a0 = atan2(a.x - eye.x, a.z - eye.z); val r0 = hypot(a.x - eye.x, a.z - eye.z).coerceAtLeast(CLEAR); val r1 = hypot(b.x - eye.x, b.z - eye.z).coerceAtLeast(CLEAR)
        var turn = atan2(b.x - eye.x, b.z - eye.z) - a0; val all = 2 * PI.toFloat(); while (turn > PI) turn -= all; while (turn < -PI) turn += all
        // Nearly behind the player both ways are as short: it keeps to the one it took.
        if (way == 0f) way = if (turn < 0f) -1f else 1f else if (turn * way < 0f) { if (kotlin.math.abs(turn) > PI / 2) turn += way * all else way = -way }
        val mid = (r0 + r1) / 2; val long = sqrt((turn * mid) * (turn * mid) + (r1 - r0) * (r1 - r0) + (b.y - a.y) * (b.y - a.y)); val gap = max(GAP, long / (MOST - 1))
        run += dt * SPREADS; n = 0; var d = (age * FLOWS) % gap
        while (d < min(long, run) && n < MOST) { val u = d / long; val r = r0 + (r1 - r0) * u; val c = a0 + turn * u; val o = n * 3
            at[o] = eye.x + sin(c) * r; at[o + 1] = a.y + (b.y - a.y) * u * u; at[o + 2] = eye.z + cos(c) * r
            // As large to the eye everywhere; a wave runs along them toward the flag; the first and the last come and go softly.
            val far = hypot(r, at[o + 1] - eye.y); val wave = max(0f, sin(all * (d / WAVE - age * RUNS))); size[n] = RADIUS * far * (0.85f + 0.35f * wave) * fade * min(1f, d / 0.05f) * min(1f, (long - d) / 0.05f).coerceAtLeast(0.2f); lit[n] = wave
            n++; d += gap }
    }

    companion object {
        /** Dots at most. */ const val MOST = 48
        /** The flag is seen when the look is within so many degrees of it, for so many seconds. */ const val SEES = 22f; const val LONG = 1f
        /** What lies within so many degrees of the look is well in view; and a trail that nowhere is, for so many seconds, begins anew. */ const val VIEW = 32f; private const val LOST = 0.6f
        /** The rope's end is in view, if only at the edge, within so many degrees of the look: then it begins there. */ private const val START = 45f
        /** Where it begins when the rope's end is not in view: so far before the eyes, metres, and so much lower than the look, share of the distance. */ private const val AHEAD = 0.8f; private const val LOWER = 0.10f
        /** Never nearer to the middle of the player than this, metres. */ const val CLEAR = 0.45f
        /** Metres between two dots; a dot's radius for a metre of distance; metres a second at which the trail grows, the dots move and the wave runs, waves a second; and its length. */
        private const val GAP = 0.09f; private const val RADIUS = 0.0120f; private const val SPREADS = 2.5f; private const val FLOWS = 0.25f; private const val RUNS = 1.6f; private const val WAVE = 0.6f
        private const val GOES = 0.4f
    }
}
