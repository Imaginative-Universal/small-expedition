package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.scene.Pen
import com.pico.spatial.core.math.Vector3
import kotlin.math.sqrt

/** Woollen hands: the ghost hand that shows a pinch, and the autoplay's hands for screenshots. */
internal object Mitts {
    /**
     * A right hand whose pinch is the frame's origin, in millimetres: the fingers come down from the player's side (+z) and
     * above. [closed] 0 open .. 1 pinching.
     */
    fun ghost(pen: Pen, closed: Float) {
        val gap = 24f * (1f - closed)
        pen.paint(Paint.SNOW)
        pen.push(); pen.shift(26f, 30f, 62f); pen.turnX(0.45f); pen.turnY(0.3f); pen.ball(0f, 0f, 0f, 37f, 20f, 42f, 9, 4); pen.pop()
        // Four fingers in one mitten, bent once; then the thumb from below.
        pen.tube(16f, 38f, 30f, 2f, 28f + gap * 0.9f, 4f, 21f, 14f, 8); pen.tube(2f, 28f + gap * 0.9f, 4f, 0f, 7f + gap * 0.7f, 0f, 14f, 7.5f, 8, 2)
        pen.ball(2f, 28f + gap * 0.9f, 4f, 14f, 14f, 14f, 8, 3)
        pen.paint(Paint.SNOW, 0.86f)
        pen.tube(8f, 10f, 56f, -3f, 1f - gap * 0.4f, 26f, 14f, 10f, 7); pen.tube(-3f, 1f - gap * 0.4f, 26f, 0f, -6f - gap * 0.5f, 1f, 10f, 7f, 7, 2)
        pen.paint(Paint.RED); pen.tube(36f, 40f, 96f, 45f, 52f, 134f, 25f, 30f, 9, 3)
    }

    /** Hand [k] (0 left, 1 right) from the kit's joints [jp], in metres. Nothing where the hand is not there. */
    fun hand(pen: Pen, jp: Array<Vector3?>, k: Int) {
        val b = k * Joint.N
        val w = jp[b + Joint.WRIST] ?: return; val m = jp[b + Joint.prox(1)] ?: return
        pen.reset(); pen.paint(Paint.SNOW, 0.95f)
        for (f in 0..3) {
            bone(pen, jp, b + Joint.WRIST, b + Joint.meta(f), 0.017f, 0.0135f); bone(pen, jp, b + Joint.meta(f), b + Joint.prox(f), 0.0135f, 0.012f)
            for (s in 0..2) bone(pen, jp, b + Joint.prox(f) + s, b + Joint.prox(f) + s + 1, 0.0115f - s * 0.001f, 0.0105f - s * 0.001f, if (s == 2) 2 else 0)
        }
        bone(pen, jp, b + Joint.WRIST, b + Joint.THUMB_META, 0.017f, 0.015f); bone(pen, jp, b + Joint.THUMB_META, b + Joint.THUMB_PROX, 0.015f, 0.0125f)
        bone(pen, jp, b + Joint.THUMB_PROX, b + Joint.THUMB_DIST, 0.0125f, 0.011f); bone(pen, jp, b + Joint.THUMB_DIST, b + Joint.THUMB_TIP, 0.011f, 0.009f, 2)
        // A red cuff, away from the fingers.
        val dx = w.x - m.x; val dy = w.y - m.y; val dz = w.z - m.z; val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        pen.paint(Paint.RED)
        pen.tube(w.x - dx * l * 0.005f, w.y - dy * l * 0.005f, w.z - dz * l * 0.005f, w.x + dx * l * 0.05f, w.y + dy * l * 0.05f, w.z + dz * l * 0.05f, 0.027f, 0.033f, 10, 3)
    }

    private fun bone(pen: Pen, jp: Array<Vector3?>, i: Int, j: Int, ra: Float, rb: Float, lids: Int = 0) {
        val a = jp[i] ?: return; val c = jp[j] ?: return
        // Each bone runs on into the next, so that a bent finger shows no gap.
        val dx = c.x - a.x; val dy = c.y - a.y; val dz = c.z - a.z; val k = OVERLAP / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-3f)
        pen.tube(a.x - dx * k, a.y - dy * k, a.z - dz * k, c.x + dx * k, c.y + dy * k, c.z + dz * k, ra, rb, 6, lids)
    }
    private const val OVERLAP = 0.005f
}
