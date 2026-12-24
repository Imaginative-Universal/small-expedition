package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.cos
import kotlin.math.sin

/** The bank of cloud a mountain will stand on where there is no table: the terrain's fat lobes, run together, about the foot's middle. */
internal object Bank {
    /** How high the snow is where the tent stands, metres. */
    const val CAMP = 0.040f
    private const val WIDE = 0.40f; private const val DEEP = 0.22f; private const val ROUND = 15; private const val SIDES = 9

    /** Draws it in metres: under 900 quads, for a mesh baked once. */
    fun draw(pen: Pen, sky: Sky) {
        val was = pen.shade; pen.shade = false; pen.reset(); pen.frame(0f, 0f, 0f, 0f, 1f, 1f)
        val tone = FloatArray(12) { Tones.of(sky, Paint.SNOW.ordinal, it / 3, it % 3) }
        fun lobe(x: Float, z: Float, w: Float, d: Float, up: Float, turn: Float) = lobe(pen, tone, sky, x, z, w, d, up, turn)
        lobe(0f, 0f, WIDE, DEEP, 0.024f, 0.2f)
        for (i in 0 until ROUND) {
            val a = TAU * (i + 0.5f) / ROUND; val x = cos(a) * WIDE * 0.95f; val z = sin(a) * DEEP * 0.95f; val u = (i * 0.618034f) % 1f
            // Front left stays low: the tent stands there, on a lobe of its own.
            val low = x < -0.12f && z > 0.05f
            lobe(x, z, 0.098f + 0.028f * u, 0.072f + 0.022f * u, if (low) 0.028f + 0.008f * u else 0.050f + 0.026f * ((i * 0.38f) % 1f), i * 0.9f)
        }
        lobe(-0.32f, 0.165f, 0.125f, 0.105f, CAMP + 0.001f, 0.4f)
        pen.shade = was
    }
    /** One fat lobe about (x, z), [w] and [d] its half sizes, [up] its height, all in the pen's unit; [tone] as in [draw]. [low] is how far it hangs down. */
    fun lobe(pen: Pen, tone: FloatArray, sky: Sky, x: Float, z: Float, w: Float, d: Float, up: Float, turn: Float, low: Float = 0.040f) {
        val hs = floatArrayOf(-low, -0.55f * low, 0.12f * up, 0.62f * up, 0.92f * up, up)
        for (i in 0 until SIDES) for (j in 0..4) {
            val a = turn + TAU * i / SIDES; val b = turn + TAU * (i + 1) / SIDES; val m = (a + b) / 2; val r0 = RINGS[j]; val r1 = RINGS[j + 1]; val lit = cos(m) * Tones.toward(sky).x > 0f
            val band = if (j == 0) Tones.SHADE else if (j == 4 || j >= 2 && lit) Tones.LIGHT else Tones.MID
            val y0 = hs[j]; val y1 = hs[j + 1]
            pen.color(Paint.SNOW.r * tone[band * 3], Paint.SNOW.g * tone[band * 3 + 1], Paint.SNOW.b * tone[band * 3 + 2])
            pen.quad(x + cos(b) * w * r0, y0, z + sin(b) * d * r0, x + cos(a) * w * r0, y0, z + sin(a) * d * r0, x + cos(a) * w * r1, y1, z + sin(a) * d * r1, x + cos(b) * w * r1, y1, z + sin(b) * d * r1, cos(m), 0.3f, sin(m))
        }
    }
    private val RINGS = floatArrayOf(0.70f, 0.96f, 1f, 0.84f, 0.55f, 0f)
}
