package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Run
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Expedition 5, the camp at night: Dot holds her mittens before the lantern, and on the tent's cloth a hare as tall as they are wiggles its ears; then a wolf that snaps. Evan runs and hides
 * behind somebody; Dot laughs. Once a mountain, while they wait for the first rope; it holds nobody up, for it is over in the frame anybody who plays in it is wanted. The cloth's place is
 * the tent model's (assets/models/tent_open) where view/PeakView.kt puts it. Drawn with Dot ([Figure.shadow]). Poses: [Deed.Puppet] in [Plays]. No allocation. Main thread only.
 * Example, once a frame: `if (shadows.step(run, dt, climbers, nobodyInNeed)) noOtherStory()`.
 */
internal class Shadows(private val t: Tales, private val toys: Toys) {
    /** Seconds since the mittens are before the light, below 0 while they are not. */
    var clock = -1f; private set
    private var walks = -1f; private var seen: Level? = null; private var behind = -1
    private var show = 0f; private var wolf = false; private var time = 0f
    private val mat = Mat(); private val m = FloatArray(4 * 12)
    val visible get() = show > 0.02f

    /** True while it is on, or about to begin: the lantern is wanted for this. */
    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean {
        time += dt; val level = run.level; val a = run.anchors.firstOrNull()
        if (level == null || level.id != 5 || a == null || seen === level || run.leg != 0) { end(dt); return false }
        val dot = t.find(all, Figure.DOT); val evan = t.find(all, Figure.EVAN)
        if (!may || dot == null || evan == null || !here(dot, a) || !here(evan, a)) { if (clock > WOLF) seen = level; walks = -1f; clock = -1f; end(dt); return may && run.time < DUE && run.ropes.isEmpty() }
        t.stage(run, a); if (walks < 0f) { walks = 0f; behind = -1; var least = 9f; for (i in all.indices) { val c = all[i]; if (c.id == Figure.EVAN || c.id == Figure.DOT || c.id >= Figure.HOB || !here(c, a)) continue; val d = t.far(c.at, evan.at); if (d < least) { least = d; behind = c.id } } }
        walks += dt; val x = t.atX(DOT_U, DOT_V); val z = t.atZ(DOT_U, DOT_V); val there = t.go(dot, x, a.at.y, z, 0.15f, dt); if (there || clock >= 0f) clock = if (clock < 0f) 0f else clock + dt
        if (clock > LONG) { seen = level; clock = -1f; walks = -1f; return false }
        val cx = t.atX(CLOTH_U, CLOTH_V); val cz = t.atZ(CLOTH_U, CLOTH_V); wolf = clock > WOLF - 0.1f
        if (there) t.toward(dot, cx, cz, 0.9f); t.play(dot.id, if (clock < 0f) null else if (clock < OUT) Deed.Puppet else Deed.Laugh, dt, if (wolf) 1 else 0)
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k == Figure.DOT || k >= Figure.HOB || !here(c, a)) continue
            if (k == Figure.EVAN && clock > WOLF + 0.18f) { flees(all, c, a, cx, cz, dt); continue }
            t.toward(c, cx, cz, 0.9f); val fun0 = clock > WOLF + 1.1f; t.play(k, if (clock < 0.25f) null else if (wolf && !fun0) Deed.Gape else if (fun0 || k % 2 == 0) Deed.Laugh else Deed.Hooray, dt, k) }
        val want = if (clock in HARE..HARE_GONE || clock in WOLF..OUT) 1f else 0f; show = if (want > show) min(1f, show + dt / 0.22f) else max(0f, show - dt / 0.12f)
        lay(a); return true
    }
    private fun end(dt: Float) { show = max(0f, show - dt / 0.10f) }
    private fun here(c: Climber, a: Anchor) = c.state == ClimberState.Wait && c.rope < 0 && t.far(a.at, c.at) < 0.10f && !t.arrives(c.id)

    /** There, there! And away, behind whoever is nearest, as the cloth sees it. */
    private fun flees(all: List<Climber>, evan: Climber, a: Anchor, cx: Float, cz: Float, dt: Float) {
        val own = clock - WOLF - 0.18f; val b = if (behind < 0) null else t.find(all, behind)
        if (own < 0.6f || b == null) { t.toward(evan, cx, cz, 0.8f); t.play(evan.id, if (own < 0.7f) Deed.Alarm else Deed.Eek, dt); return }
        val bx = b.at.x + t.offX[b.id]; val bz = b.at.z + t.offZ[b.id]; val dx = bx - cx; val dz = bz - cz; val l = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        if (t.go(evan, bx + dx / l * HIDES, a.at.y, bz + dz / l * HIDES, 0.24f, dt)) { t.toward(evan, cx, cz, 0.6f); t.play(evan.id, Deed.Eek, dt) } else t.play(evan.id, null, dt)
    }

    /** The shapes on the cloth, a sheet that slopes: x to the back pole, y up the slope, z out of it. */
    private fun lay(a: Anchor) {
        val ux = t.atX(1f, 0f) - a.at.x; val uz = t.atZ(1f, 0f) - a.at.z; val vx = t.atX(0f, 1f) - a.at.x; val vz = t.atZ(0f, 1f) - a.at.z
        val pop = soft(show) * (1f + 0.18f * sin(kotlin.math.PI.toFloat() * show)); val own = clock - WOLF
        // The hare hops on the spot; the wolf leans into its bite.
        val s = 0.001f * pop * if (wolf) 0.62f + 0.40f * soft(own / 0.5f) else 1f; val high = if (wolf) 0.0035f else 0.003f + 0.004f * abs(sin(clock * 5.5f)); val along = if (wolf) 0.004f * soft((own - 0.35f) / 0.2f) else 0.001f
        val px = TENT_U + FOOT_X - high * 0.59f; val py = FOOT_Y + high * 0.81f; val pz = TENT_V - along
        val o = 0; m[o] = -vx * s; m[o + 4] = 0f; m[o + 8] = -vz * s; m[o + 1] = -0.59f * ux * s; m[o + 5] = 0.81f * s; m[o + 9] = -0.59f * uz * s; m[o + 2] = 0.81f * ux * s; m[o + 6] = 0.59f * s; m[o + 10] = 0.81f * uz * s
        m[o + 3] = t.atX(px, pz); m[o + 7] = a.at.y + py; m[o + 11] = t.atZ(px, pz)
        for (i in 1..3) m.copyInto(m, i * 12, 0, 12)
        if (wolf) { mat.shift(m, 12, -2f, 11f, 0f); mat.turnZ(m, 12, -bite(own)) }
        else { mat.shift(m, 12, 1.5f, 15f, 0f); mat.turnZ(m, 12, 0.22f + 0.30f * sin(time * 9f)); mat.shift(m, 24, 6.5f, 14.5f, 0f); mat.turnZ(m, 24, -0.30f + 0.30f * sin(time * 9f + 2.1f)) }
    }
    /** How far its jaw hangs, radians: two bites. */
    private fun bite(t: Float) = 0.62f * (0.35f * soft(t / 0.3f) + 0.65f * max(hump3(t - 0.45f), hump3(t - 0.95f)))
    private fun hump3(t: Float) = soft(t / 0.22f) * (1f - soft((t - 0.24f) / 0.07f))

    fun write(b: Batch, r: Float, g: Float, bl: Float) {
        if (!visible) return
        if (wolf) { b.add(toys.wolf, m, 0, r, g, bl); b.add(toys.jaw, m, 12, r, g, bl) } else { b.add(toys.hare, m, 0, r, g, bl); b.add(toys.ear, m, 12, r, g, bl); b.add(toys.ear, m, 24, r, g, bl) }
    }

    companion object {
        /** Seconds: the hare is there, is gone; the wolf; the light is free again; all of it. Until then after the start the lantern is kept for this. */
        const val HARE = 0.25f; const val HARE_GONE = 1.75f; const val WOLF = 2.0f; const val OUT = 3.6f; const val LONG = 4.8f; private const val DUE = 6f
        /** view/PeakView's place for the tent, metres to the right of the camp's middle and out; from there the foot of the cloth on the right, and its middle. */
        private const val TENT_U = -0.040f; private const val TENT_V = -0.032f; private const val FOOT_X = 0.0308f; private const val FOOT_Y = 0.0052f; private const val CLOTH_U = -0.022f; private const val CLOTH_V = -0.032f
        /** Dot, beside the lantern and in front of the cloth's near end, so that she hides none of it; who hides stands so far behind the other. */
        private const val DOT_U = -0.012f; private const val DOT_V = 0.026f; private const val HIDES = 0.024f
    }
}
