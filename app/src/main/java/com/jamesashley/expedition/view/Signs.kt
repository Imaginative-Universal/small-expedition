package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The signs that tell the player where a hand or a rope may go. None is tinted by a sky. [cords] lends its dashed rope. */
internal class Signs(private val cords: Cords) {
    /** The heading the ghost hand comes from: the player's side. */
    var yaw = 0f
    private var clock = 0f

    /** Time runs out for a climber hanging: the ring closes on them and turns red. [left] 1 just slipped .. 0 falls. */
    fun ring(pen: Pen, eye: Vector3, x: Float, y: Float, z: Float, left: Float, t: Float, fade: Float) {
        val k = left.coerceIn(0f, 1f)
        pen.face(eye, x, y, z)
        val rad = 0.024f + 0.05f * k; val beat = if (k < 0.35f) 1f + 0.12f * sin(t * 18f) else 1f
        pen.paint(if (k < 0.35f) Paint.RED else Paint.YELLOW)
        pen.band(0f, 0f, 0f, (rad - 0.0032f * beat) * fade, rad * fade, 20)
    }

    /** The slice's bright ring on the ledge a rope would tie to. */
    fun halo(pen: Pen, x: Float, y: Float, z: Float, t: Float, fade: Float) {
        val r = 0.052f + 0.004f * sin(t * 9f)
        pen.aim(x, y + 0.0025f, z, 0f, 1f, 0f); pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, (r - 0.007f) * fade, r * fade, 20)
    }

    /** The art bible's: yellow 6 mm at 38 mm with an ink edge, breathing; it stands for "yes, here". */
    fun here(pen: Pen, x: Float, y: Float, z: Float, t: Float, fade: Float) {
        val r = 0.038f + 0.002f * sin(t * 6f)
        pen.aim(x, y + 0.0022f, z, 0f, 1f, 0f); pen.shade = false
        pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, (r - 0.006f) * fade, r * fade, 22)
        pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r * fade, (r + 0.003f) * fade, 22); pen.shade = true
    }

    /** Draws [c], or forgets the last one when there is none. [beside]: they are at something on the hand, so the ghost hand starts next to them. */
    fun cue(pen: Pen, eye: Vector3, c: Cue?, dt: Float, fade: Float, beside: Boolean = false) {
        if (c == null) { clock = 0f; return }
        clock += dt
        val to = c.to
        if (c.kind == CueKind.GhostHand && to != null) { ghostHand(pen, c.at, to, fade, beside); return }
        if (c.kind == CueKind.Look) { look(pen, eye, c.at, fade); return }
        // "Hand here": a snow ring with an ink edge closes on the place, twice in 1.3 s, and a small one waits there.
        val up = if (c.kind == CueKind.Coil) 0.015f else 0f
        pen.face(eye, c.at.x, c.at.y + up, c.at.z); pen.shift(0f, 0f, 0.03f)
        val k = (clock / 0.65f) % 1f; val r = 0.072f - 0.046f * smooth(k); val w = 0.0045f * sin(PI.toFloat() * min(1f, k * 1.15f + 0.1f)).coerceAtLeast(0f) * fade
        pen.paint(Paint.SNOW); pen.band(0f, 0f, 0f, r - w, r, 18); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r, r + w * 0.45f, 18)
    }

    /** "Look here": an open eye over the place, with rays of light over it; it blinks now and then. No hand is wanted, so nothing of the hand's ring. */
    private fun look(pen: Pen, eye: Vector3, at: P3, fade: Float) {
        val c = clock % 2.8f; val lid = if (c > 2.55f) kotlin.math.abs(c - 2.675f) / 0.125f else 1f; val k = smooth(clock / 0.3f) * fade * (1f + 0.05f * sin(clock * 4f)); val was = pen.shade
        pen.face(eye, at.x, at.y + 0.056f, at.z); pen.shift(0f, 0f, 0.03f); pen.shade = false
        fun almond(w: Float, h: Float, z: Float) { val n = 8; for (i in 0 until n) { val a = i * 2f / n - 1f; val b = (i + 1) * 2f / n - 1f; val ha = h * (1f - a * a); val hb = h * (1f - b * b); pen.quad(a * w, -ha, z, b * w, -hb, z, b * w, hb, z, a * w, ha, z, 0f, 0f, 1f) } }
        val open = 0.013f * lid.coerceAtLeast(0.08f) * k
        pen.paint(Paint.INK); almond(0.0275f * k, open + 0.0032f * k, 0f); pen.paint(Paint.SNOW); almond(0.0235f * k, open, 0.0006f)
        if (lid > 0.5f) { pen.paint(Paint.YELLOW); pen.disc(0f, 0f, 0.0012f, 0.0082f * k, 0.0082f * k * lid, 10); pen.paint(Paint.INK); pen.disc(0f, 0f, 0.0018f, 0.0040f * k, 0.0040f * k * lid, 8) }
        for (i in -2..2) { val a = i * 0.42f; val x = sin(a); val y = cos(a); val r0 = 0.0215f * k; val r1 = r0 + (0.0085f + 0.002f * sin(clock * 5f + i)) * k
            for (q in 0..1) { val w = (if (q == 0) 0.0026f else 0.0014f) * k; val e = if (q == 0) 0.0011f * k else 0f; pen.paint(if (q == 0) Paint.INK else Paint.YELLOW); val z = 0.0006f * q
                pen.quad(x * (r0 - e) - y * w, y * (r0 - e) + x * w, z, x * (r0 - e) + y * w, y * (r0 - e) - x * w, z, x * (r1 + e) + y * w, y * (r1 + e) - x * w, z, x * (r1 + e) - y * w, y * (r1 + e) + x * w, z, 0f, 0f, 1f) } }
        pen.shade = was; pen.reset()
    }

    /** Shows how: reach, pinch, draw the rope across, let go. Then it goes, and comes again. */
    private fun ghostHand(pen: Pen, at: P3, to: P3, fade: Float, beside: Boolean) {
        // On the side it goes to, and reaching in from there: neither the hand nor its arm lies over them.
        val way = if (beside && cos(yaw) * (to.x - at.x) - sin(yaw) * (to.z - at.z) < 0f) -1f else 1f; val off = if (beside) way * BESIDE else 0f; val fx = at.x + cos(yaw) * off; val fz = at.z - sin(yaw) * off; val turn = yaw + way * HAND_TURN
        val c = clock % 3.6f
        val come = smooth(c / 0.4f) * (1f - smooth((c - 3.0f) / 0.35f)); val pinch = smooth((c - 0.55f) / 0.25f) * (1f - smooth((c - 2.4f) / 0.2f))
        val go = smooth((c - 0.95f) / 1.35f); val up = 0.05f * (1f - smooth((c - 0.1f) / 0.45f)) + 0.05f * smooth((c - 2.55f) / 0.5f)
        val x = fx + (to.x - fx) * go; val y = at.y + (to.y - at.y) * go + up + 0.03f * sin(PI.toFloat() * go); val z = fz + (to.z - fz) * go
        if (come > 0.02f) { pen.frame(x, y, z, sin(turn), cos(turn), 0.0006f * come * fade); Mitts.ghost(pen, pinch) }
        if (c in 0.9f..3.2f) {
            // The rope it would pull, dashed. A picture only: the real droop is the simulation's.
            val n = 18; val y1 = if (c > 2.45f) to.y else y; val p = cords.pts
            for (i in 0..n) { val u = i.toFloat() / n; p[i * 3] = fx + (x - fx) * u; p[i * 3 + 1] = at.y + (y1 - at.y) * u - 0.16f * go * u * (1f - u); p[i * 3 + 2] = fz + (z - fz) * u }
            pen.reset(); cords.dashed(pen, n, come.coerceAtMost(1f))
        }
    }

    companion object {
        /** The ghost hand may show: not while they greet the player, show something or doze on the hand, unless it has [rested] so long that help is due. */
        fun free(aboard: com.jamesashley.expedition.figure.Aboard, rested: Float) = aboard < com.jamesashley.expedition.figure.Aboard.Greet || rested >= HELP
        const val HELP = 25f; private const val BESIDE = 0.12f
        /** The ghost hand reaches in from the right, so that it reads from the side and does not cover the camp. */ private const val HAND_TURN = 1.1f }
}
