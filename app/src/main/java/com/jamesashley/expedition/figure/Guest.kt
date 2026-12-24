package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * On one mountain of Free Climb in [Larks.RARE] somebody else lives in the tent: big, white, and shyer than Evan. Looks out of the door while the six have their
 * backs to it, is gone when one of them turns round, and when they have all left comes out, sits down by the tent and waves at the player for as long as the climb lasts.
 * No climber and nothing to the rules. Drawn with whichever figure is written first ([Figure.guest]). [step] allocates nothing. Main thread only.
 */
internal class Guest(private val toys: Toys) {
    /** 0 inside .. 1 all of it outside the door; there is something to draw. */
    var out = 0f; private set
    val visible get() = there && shown > 0.02f
    /** Somebody has just seen it: seconds since then, else a long time. */
    var seen = 99f; private set
    /** Where it is, metres. */
    var x = 0f; private set
    var y = 0f; private set
    var z = 0f; private set
    private var there = false; private var shown = 0f; private var clock = 0f; private var next = FIRST; private var alone = 0f; private var yaw = 0f; private var wave = 0f; private var hide = 0f; private var peeks = 0
    private val mat = Mat(); private val body = FloatArray(12); private val left = FloatArray(12); private val right = FloatArray(12)

    private var side = false

    /** [here]: it lives on this mountain. ([ox], [oz]): the way the ledge [camp] looks. */
    fun step(run: Run, dt: Float, here: Boolean, camp: Anchor?, ox: Float, oz: Float, ex: Float, ez: Float) {
        there = here && camp != null && run.phase != Phase.Camp; if (!there || camp == null) { shown = 0f; out = 0f; return }
        if (clock == 0f) { val b = run.basket; side = b != null && abs(b.at.y - camp.at.y) < 0.05f && (b.at.x - camp.at.x).let { it * it } + (b.at.z - camp.at.z).let { it * it } < 0.09f * 0.09f }
        clock += dt; seen += dt; val all = run.climbers; var by = 0; var close = false; val doorX = camp.at.x + oz * U + ox * V; val doorZ = camp.at.z - ox * U + oz * V
        for (i in all.indices) { val c = all[i]; if (c.state == ClimberState.Tent) { by++; close = true; continue }; val dx = c.at.x - camp.at.x; val dz = c.at.z - camp.at.z; if (abs(c.at.y - camp.at.y) < 0.03f && dx * dx + dz * dz < 0.11f * 0.11f) by++ }
        alone = if (by == 0) alone + dt else 0f
        val want = if (alone > 0.8f) 1f else if (by == 0 || close) 0f else if (hide > 0f) { hide -= dt; 0f } else if (clock > next) {
            // Out as far as the eyes; seen after a moment, by whoever is nearest, and gone.
            if (clock > next + LOOK) { seen = 0f; hide = 2.4f; peeks++; next = clock + 4.2f; 0f } else PEEK } else 0f
        out += (want - out) * (dt / (if (want < out) 0.07f else if (want == 1f) 0.30f else 0.22f)).coerceAtMost(1f)
        shown += ((if (want > 0f || out > 0.06f) 1f else 0f) - shown) * (dt / 0.06f).coerceAtMost(1f)
        // Out of the door; where a basket stands before it, round the tent's right side.
        val u = if (side) SIDE + 0.050f * out else U + 0.004f * out; val v = if (side) V - 0.050f + 0.020f * out else V - 0.022f + 0.046f * out; val sit = soft((alone - 1.8f) / 0.4f); val bob = abs(sin(clock * 9f)) * 0.003f * (if (abs(want - out) > 0.05f) 1f else 0f)
        x = camp.at.x + oz * u + ox * v; z = camp.at.z - ox * u + oz * v; y = camp.at.y + bob - 0.007f * sit
        // Toward the player once nobody else is about; before that a look to the one side, a look to the other.
        val face = atan2(ex - x, ez - z); val door = atan2(ox, oz) + (if (want == PEEK) 0.75f * sin((clock - next) * 4.2f) else 0f); val k = soft((alone - 1.2f) / 0.5f); var d = (face - door) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; yaw = door + d * k
        wave = if (alone > 2.2f && (alone - 2.2f) % 5.2f < 2.2f) (wave + dt / 0.2f).coerceAtMost(1f) else (wave - dt / 0.2f).coerceAtLeast(0f)
        val s = 0.001f * shown; val breath = 1f + 0.02f * sin(clock * 2.1f)
        mat.one(body, 0); body[3] = x; body[7] = y; body[11] = z; mat.turnY(body, 0, yaw); if (want == PEEK || sit > 0f) mat.turnZ(body, 0, 0.10f * sin(clock * (if (sit > 0f) 1.3f else 4.2f))); mat.scale(body, 0, s, s * breath, s)
        arm(left, 1f, 0.35f + 0.08f * sin(clock * 2.1f)); arm(right, -1f, 0.35f + (2.35f + 0.35f * sin(clock * 11f)) * soft(wave))
    }
    /** An arm that hangs from the shoulder at the side [s], [up] radians away from the body. */
    private fun arm(m: FloatArray, s: Float, up: Float) { body.copyInto(m); mat.shift(m, 0, s * 10.5f, 24f, 1f); mat.turnZ(m, 0, s * up) }
    fun write(b: Batch, r: Float, g: Float, bl: Float) { if (!visible) return; b.add(toys.guest, body, 0, r, g, bl); b.add(toys.paw, left, 0, r, g, bl); b.add(toys.paw, right, 0, r, g, bl) }

    companion object {
        /** The tent's door on the camp's ledge, metres. */
        private const val U = Tales.POLE_U; private const val V = 0.002f; private const val SIDE = -0.044f
        private const val FIRST = 0.9f; private const val LOOK = 1.7f; private const val PEEK = 0.42f; private const val TAU = (2 * PI).toFloat()
    }
}
