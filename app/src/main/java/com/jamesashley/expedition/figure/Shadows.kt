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
 * behind Cora; Dot laughs. Once a mountain, while they wait for the first rope; it holds nobody up, for it is over in the frame anybody who plays in it is wanted, or somebody is lost in the dark and needs the lantern. The cloth's place is
 * the tent model's (assets/models/tent_open) where view/PeakView.kt puts it. Drawn with Dot ([Figure.shadow]). Poses: [Deed.Puppet] in [Plays]. No allocation. Main thread only.
 * Example, once a frame: `if (shadows.step(run, dt, climbers, nobodyInNeed)) noOtherStory()`.
 */
internal class Shadows(private val t: Tales, private val toys: Toys) {
    /** Seconds since the mittens are before the light, below 0 while they are not. */
    var clock = -1f; private set
    private var walks = -1f; private var seen: Level? = null; private var busy = false; private var pulled: Level? = null
    private var show = 0f; private var wolf = false; private var time = 0f
    private val mat = Mat(); private val m = FloatArray(4 * 12)
    val visible get() = show > 0.02f

    /** Nothing may be drawn over it now: it is about to begin or on, until the wolf is gone. Not once the player has pulled at a rope: whoever tries is to be helped at once. */
    val playing get() = busy && clock < OUT && pulled == null
    /** True while it is on, or about to begin: the lantern is wanted for this. */
    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean { if (run.pull != null) pulled = run.level else if (pulled !== run.level) pulled = null; busy = plays(run, dt, all, may); return busy }
    private fun plays(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean {
        time += dt; var lost = false; for (i in all.indices) if (all[i].state == ClimberState.Freeze) lost = true; val level = run.level; val a = run.anchors.firstOrNull()
        if (level == null || level.id != 5 || a == null || seen === level || run.leg != 0) { end(dt); return false }
        val dot = t.find(all, Figure.DOT); val evan = t.find(all, Figure.EVAN)
        if (!may || lost || dot == null || !here(dot, a) || clock > WOLF - 0.3f && clock < WOLF + 0.5f && (evan == null || !here(evan, a))) { if (clock > WOLF) seen = level; walks = -1f; clock = -1f; end(dt); return may && !lost && run.time < DUE && run.ropes.isEmpty() }
        t.stage(run, a); if (walks < 0f) { walks = 0f }
        walks += dt; val x = t.atX(DOT_U, DOT_V); val z = t.atZ(DOT_U, DOT_V); val there = t.go(dot, x, a.at.y, z, 0.15f, dt); if (there || clock >= 0f) clock = if (clock < 0f) 0f else clock + dt
        if (clock > LONG) { seen = level; clock = -1f; walks = -1f; return false }
        val cx = t.atX(CLOTH_U, CLOTH_V); val cz = t.atZ(CLOTH_U, CLOTH_V); wolf = clock > WOLF - 0.1f
        if (there) t.toward(dot, cx, cz, 0.9f); t.play(dot.id, if (clock < 0f) null else if (clock < OUT) Deed.Puppet else Deed.Laugh, dt, if (wolf) 1 else 0)
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k == Figure.DOT || k >= Figure.HOB || !here(c, a)) continue
            if (k == Figure.EVAN && clock > WOLF + 0.18f) { flees(c, a, cx, cz, dt); continue }
            // Out of the light and out of the player's sight of the cloth: the front row, at the near edge.
            val q = if (k == Figure.CORA) 0 else if (k == Figure.ADA) 1 else -1; if (q >= 0 && !t.go(c, t.atX(ROW_U[q], ROW_V[q]), a.at.y, t.atZ(ROW_U[q], ROW_V[q]), 0.15f, dt)) { t.play(k, null, dt); continue }
            t.toward(c, cx, cz, 0.9f); val fun0 = clock > WOLF + 1.1f; t.play(k, if (clock < 0.25f) null else if (wolf && !fun0) Deed.Gape else if (fun0 || k % 2 == 0) Deed.Laugh else Deed.Hooray, dt, k) }
        val want = if (clock in HARE..HARE_GONE || clock in WOLF..OUT) 1f else 0f; show = if (want > show) min(1f, show + dt / 0.22f) else max(0f, show - dt / 0.12f)
        lay(a); return true
    }
    private fun end(dt: Float) { show = max(0f, show - dt / 0.10f) }
    private fun here(c: Climber, a: Anchor) = c.state == ClimberState.Wait && c.rope < 0 && t.far(a.at, c.at) < 0.10f && !t.arrives(c.id)

    /** There, there! And away, to the near corner behind Cora, where the player sees him shake. */
    private fun flees(evan: Climber, a: Anchor, cx: Float, cz: Float, dt: Float) {
        val own = clock - WOLF - 0.18f; if (own < 0.6f) { t.toward(evan, cx, cz, 0.8f); t.play(evan.id, Deed.Alarm, dt); return }
        if (t.go(evan, t.atX(HIDE_U, HIDE_V), a.at.y, t.atZ(HIDE_U, HIDE_V), 0.24f, dt)) { t.toward(evan, cx, cz, 0.9f); t.play(evan.id, Deed.Eek, dt) } else t.play(evan.id, null, dt)
    }

    /** The shapes on the cloth, a sheet that slopes: x to the back pole, y up the slope, z out of it. */
    private fun lay(a: Anchor) {
        val ux = t.atX(1f, 0f) - a.at.x; val uz = t.atZ(1f, 0f) - a.at.z; val vx = t.atX(0f, 1f) - a.at.x; val vz = t.atZ(0f, 1f) - a.at.z
        val pop = soft(show) * (1f + 0.18f * sin(kotlin.math.PI.toFloat() * show)); val own = clock - WOLF
        // The hare hops on the spot; the wolf leans into its bite.
        val s = 0.001f * pop * if (wolf) 0.55f + 0.38f * soft(own / 0.5f) else 1f; val high = if (wolf) 0.0095f else 0.0085f + 0.0035f * abs(sin(clock * 5.5f)); val along = if (wolf) 0.004f * soft((own - 0.35f) / 0.2f) else 0.001f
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
        /** Dot, beside the lantern and in front of the cloth's near end, so that she hides none of it; who hides. */
        private const val DOT_U = -0.012f; private const val DOT_V = 0.026f; private const val HIDE_U = -0.018f; private const val HIDE_V = 0.057f
        /** Cora and Ada in the front row. */
        private val ROW_U = floatArrayOf(0.014f, 0.042f); private val ROW_V = floatArrayOf(0.050f, 0.040f)
    }
}
