package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Run

/**
 * Expedition 6: they stand on ice that groans, and Bram has to sneeze. All of them beg him not to; the nearest has a mitten on his nose at the last moment; nothing has
 * happened, they breathe again; and then it is Evan, a very small one. Once a mountain, on the first ice where all wait. It holds nobody up: over in the frame Bram or whoever
 * helps him is wanted, and any other leaves it alone when they go. If it was broken off before the mitten, the next ice has it. Poses: [Deed.Achoo] and [Deed.Hush] in [Plays].
 * No allocation. Main thread only.
 * Example, once a frame: `if (sneeze.step(run, dt, climbers, nothingElseGoesOn)) endWhatTheListenerDoes()`.
 */
internal class Sneeze(private val t: Tales) {
    private var clock = -1f; private var helper = -1; private var small = -1; private var seen: Level? = null; private var side = 1f; private var x = 0f; private var z = 0f
    val on: Boolean get() = clock >= 0f

    /** [may]: nothing else goes on that it would spoil. True in the frame it begins. */
    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean {
        var began = false; val bram = t.find(all, Figure.BRAM)
        if (clock < 0f) { if (!may || seen === run.level || bram == null || !begins(run, all, bram)) return false; began = true }
        clock += dt; val h = t.find(all, helper)
        if (!may || clock > LONG || bram == null || h == null || !here(bram, bram) || !here(h, bram)) { if (clock > NOSE) seen = run.level; clock = -1f; return began }
        t.toward(bram, t.eyeX, t.eyeZ, 0f); act(bram, Deed.Achoo, 0)
        // Beside him as the player sees them, so that both faces are clear.
        if (clock > 0.35f) t.go(h, x, bram.at.y, z, HURRIES, dt); t.toward(h, t.eyeX, t.eyeZ, 0f); t.aimX[h.id] = bram.at.x; t.aimZ[h.id] = bram.at.z; act(h, Deed.Hush, 1)
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k == Figure.BRAM || k == helper || k >= Tales.N || !here(c, bram)) continue; t.toward(c, bram.at.x, bram.at.z, 1.3f); act(c, Deed.Hush, if (k == small) 2 else 0) }
        return began
    }
    private fun act(c: Climber, d: Deed, n: Int) { t.play(c.id, d, 0f, n); t.since[c.id] = clock }
    private fun here(c: Climber, bram: Climber) = c.state == ClimberState.Wait && c.rope < 0 && t.far(c.at, bram.at) < 0.16f

    private fun begins(run: Run, all: List<Climber>, bram: Climber): Boolean {
        var ice: Anchor? = null; val l = run.anchors; for (i in l.indices) if (l[i].crack > 0f && l[i].crack < 0.5f && t.near(l[i], bram)) ice = l[i]
        if (ice == null || !t.free(bram)) return false
        var n = 0; helper = -1; var least = 9f
        for (i in all.indices) { val c = all[i]; if (c.id >= Figure.HOB || !here(c, bram) || !t.free(c)) continue; n++; if (c.id == Figure.BRAM || c.id == Figure.EVAN) continue; val d = t.far(c.at, bram.at) - (if (c.id == Figure.DOT) 0.03f else 0f); if (d < least) { least = d; helper = c.id } }
        if (n < CROWD || helper < 0) return false
        small = Figure.EVAN; val vx = t.eyeX - bram.at.x; val vz = t.eyeZ - bram.at.z; val v = kotlin.math.sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); val h = t.find(all, helper)!!
        side = if ((h.at.x - bram.at.x) * vz - (h.at.z - bram.at.z) * vx < 0f) -1f else 1f
        // Not over the edge: on the side where the ledge is.
        val hx = side * vz / v * BESIDE; val hz = -side * vx / v * BESIDE; val bx = bram.at.x - ice.at.x; val bz = bram.at.z - ice.at.z; if (bx * hx + bz * hz > 0.018f * BESIDE) side = -side
        x = bram.at.x + side * vz / v * BESIDE; z = bram.at.z - side * vx / v * BESIDE; clock = 0f; return true
    }

    companion object {
        /** Seconds: the mitten is there; they breathe again; the small one; the end. */
        const val NOSE = 1.45f; const val OUT = 2.25f; const val SMALL = 3.0f; const val LONG = 3.9f
        private const val BESIDE = 0.019f; private const val HURRIES = 0.14f; private const val CROWD = 5
        /** How full of air he is, 0..1: three times more, and never quite back. */
        fun breath(t: Float): Float = if (t >= NOSE) 1f - soft((t - NOSE) / 0.10f) else max3(0.45f * span(t, 0.05f, 0.42f, 0.16f), 0.72f * span(t, 0.45f, 0.86f, 0.16f), soft((t - 0.88f) / 0.24f))
        private fun span(t: Float, a: Float, b: Float, e: Float) = soft((t - a) / e) * soft((b - t) / e)
        private fun max3(a: Float, b: Float, c: Float) = kotlin.math.max(a, kotlin.math.max(b, c))
    }
}
