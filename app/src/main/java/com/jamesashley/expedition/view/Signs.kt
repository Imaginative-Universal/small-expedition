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

/** The signs that tell the player where a hand or a rope may go. None is tinted by a sky. */
internal class Signs {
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

    /** Something small answers the player's first look at night: a star of light at ([x], [y], [z]), [since] seconds old; it opens, twinkles once and is gone after [SPARK]. */
    fun spark(pen: Pen, eye: Vector3, x: Float, y: Float, z: Float, since: Float, fade: Float) {
        val u = since / SPARK; if (u <= 0f || u >= 1f) return
        val k = smooth(u / 0.18f) * smooth((1f - u) / 0.35f) * (1f - 0.35f * sin(PI.toFloat() * ((u - 0.4f) / 0.25f).coerceIn(0f, 1f))) * fade; val was = pen.shade
        pen.face(eye, x, y + 0.016f, z); pen.shift(0f, 0f, 0.03f); pen.shade = false
        for (q in 0..1) { pen.paint(if (q == 0) Paint.INK else Paint.YELLOW); val e = if (q == 0) 0.0018f * k else 0f; val d = 0.0006f * q
            for (i in 0..7) { val a = PI.toFloat() * i / 4f + 0.5f * u; val c = cos(a); val s = sin(a); val r = (if (i % 2 == 0) 0.022f else 0.012f) * k + e; val w = 0.0040f * k + e
                pen.quad(0f, 0f, d, c * w - s * w, s * w + c * w, d, c * r, s * r, d, c * w + s * w, s * w - c * w, d, 0f, 0f, 1f) } }
        pen.paint(Paint.SNOW); pen.disc(0f, 0f, 0.0012f, 0.0038f * k, 0.0038f * k, 8)
        pen.shade = was; pen.reset()
    }

    /** Draws [c], or forgets the last one when there is none. What a hand has to do is shown by the [Guide]. */
    fun cue(pen: Pen, eye: Vector3, c: Cue?, dt: Float, fade: Float) {
        if (c == null) { clock = 0f; return }
        clock += dt
        if (c.kind == CueKind.GhostHand) return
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

    companion object {
        /** As long as the rules' answer lasts ([com.jamesashley.expedition.sim.Tuning.nightAnswer]), seconds. */ private const val SPARK = 1.2f
        /** The guide hand may show: not in the first moments in which they greet the player, show something or doze on the hand; [due]: seconds for which the rules have wanted it since. */
        fun free(aboard: com.jamesashley.expedition.figure.Aboard, due: Float) = aboard < com.jamesashley.expedition.figure.Aboard.Greet || due >= HELP
        const val HELP = 2.5f
        /** What the [Guide] shows for [c]. [riding]: somebody stands on the player's hand; [ledge]: the cue begins at a ledge. */
        fun act(c: Cue?, riding: Boolean, ledge: Boolean): Act? {
            val to = c?.to
            return when {
                c == null -> null
                c.kind == CueKind.Rope -> if (to != null) Act.Pull else Act.Hold
                // Anchor with an end: who hangs is pinched and lifted straight up, no rope; who is cut off is fetched with the palm.
                to == null || c.kind != CueKind.GhostHand && c.kind != CueKind.Anchor -> null
                c.flat -> if (riding) Act.Bring else if (ledge) Act.Carry else Act.Fetch
                c.kind == CueKind.Anchor -> Act.Pull
                (to.x - c.at.x) * (to.x - c.at.x) + (to.z - c.at.z) * (to.z - c.at.z) < 1e-4f && to.y < c.at.y && !ledge -> Act.Pull
                else -> Act.Tie
            }
        }
    }
}
