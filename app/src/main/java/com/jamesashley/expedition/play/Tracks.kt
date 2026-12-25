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
 * Hob's boot prints, from the raft of the six to the next place to climb (design/across-the-room.md, 1): one after another they appear, left and right, as if he
 * walked there now, on an arc round the player and never through them. They stay until the place has its flag. Knows no SDK; [step] allocates nothing.
 * Example: `tracks.begin(eye, raft, flag); each frame: tracks.step(dt, on = theFlagIsNotUp); for (i in 0 until tracks.n) print(tracks.at, i * 5, tracks.size)`.
 */
internal class Tracks {
    /** Each print: x, y, z, and the way it goes, x and z; its size, 1 for a print seen from [NEAR]. */
    val at = FloatArray(MOST * 5); val big = FloatArray(MOST)
    /** How many are there now, and how whole they are, 0..1. */
    var n = 0; private set
    var fade = 0f; private set
    /** Prints made since the start, and the newest: a step is heard. */
    var made = 0; private set
    var newest = P3.ZERO; private set
    private var all = 0; private var run = 0f; private var pace = 1f

    /** Lays them from [from] to [to]; they are not seen yet. */
    fun begin(eye: P3, from: P3, to: P3) {
        val a0 = atan2(from.x - eye.x, from.z - eye.z); val r0 = hypot(from.x - eye.x, from.z - eye.z).coerceAtLeast(CLEAR); val r1 = hypot(to.x - eye.x, to.z - eye.z).coerceAtLeast(CLEAR)
        val turn = Lead.turn(atan2(to.x - eye.x, to.z - eye.z) - a0); val mid = (r0 + r1) / 2; val long = sqrt(turn * mid * turn * mid + (r1 - r0) * (r1 - r0) + (to.y - from.y) * (to.y - from.y))
        n = 0; all = 0; run = 0f; fade = 1f; val way = long - START - END; if (way < GAP) return
        // Farther away they are larger, and so are the steps.
        all = min(MOST, (way / (GAP * max(1f, mid / 0.9f))).toInt() + 1); pace = max(PACE, all / LONGEST); val gap = way / (all - 1).coerceAtLeast(1)
        fun x(u: Float) = eye.x + sin(a0 + turn * u) * (r0 + (r1 - r0) * u)
        fun z(u: Float) = eye.z + cos(a0 + turn * u) * (r0 + (r1 - r0) * u)
        for (i in 0 until all) { val u = (START + gap * i) / long; val dx = x(u + 0.01f) - x(u); val dz = z(u + 0.01f) - z(u); val l = hypot(dx, dz).coerceAtLeast(1e-6f); val y = from.y + (to.y - from.y) * u * u
            val k = sqrt((r0 + (r1 - r0) * u).let { it * it } + (y - eye.y) * (y - eye.y)) / NEAR; val s = (if (i % 2 == 0) 1f else -1f) * APART * k; val o = i * 5
            at[o] = x(u) + dz / l * s; at[o + 1] = y; at[o + 2] = z(u) - dx / l * s; at[o + 3] = dx / l; at[o + 4] = dz / l; big[i] = k }
    }
    /** [on] false: they go. */
    fun step(dt: Float, on: Boolean) {
        if (all == 0) return
        if (!on) { fade -= dt / GOES; if (fade <= 0f) { fade = 0f; n = 0; all = 0 }; return }
        run += dt * pace; val now = min(all, run.toInt() + 1); while (n < now) { val o = n * 5; newest = P3(at[o], at[o + 1], at[o + 2]); n++; made++ }
    }

    companion object {
        /** Prints at most; metres from one to the next, before the first and after the last; half the width of the walk. */
        const val MOST = 22; private const val GAP = 0.135f; private const val START = 0.26f; private const val END = 0.16f; private const val APART = 0.034f
        /** Prints a second; seconds that all of them take at most; seconds until they are gone. */ private const val PACE = 7.5f; private const val LONGEST = 1.8f; private const val GOES = 0.45f
        /** The distance at which a print has its own size; never nearer to the middle of the player, metres. */ const val NEAR = 1.2f; private const val CLEAR = 0.45f
    }
}
