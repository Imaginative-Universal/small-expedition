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
    private const val WIDE = 0.40f; private const val DEEP = 0.22f; private const val ROUND = 15; private const val DRIFTS = 9; private const val SIDES = 9

    /** Draws it in metres: some 1200 quads, for a mesh baked once. */
    fun draw(pen: Pen, sky: Sky, level: Int = 0) {
        val was = pen.shade; pen.shade = false; pen.reset(); pen.frame(0f, 0f, 0f, 0f, 1f, 1f)
        val tone = Looks.snow(level, sky)
        fun lobe(x: Float, z: Float, w: Float, d: Float, up: Float, turn: Float) = lobe(pen, tone, sky, x, z, w, d, up, turn)
        // The middle is many small drifts, not one blank sheet.
        lobe(0f, 0f, WIDE * 0.96f, DEEP * 0.96f, 0.010f, 0.2f)
        for (i in 0 until DRIFTS) { val a = TAU * (i * 0.381966f); val r = kotlin.math.sqrt((i + 0.5f) / DRIFTS) * 0.80f; val u = (i * 0.618034f) % 1f; lobe(cos(a) * WIDE * r, sin(a) * DEEP * r, 0.080f + 0.035f * u, 0.048f + 0.020f * u, 0.022f + 0.014f * ((i * 0.38f) % 1f), i * 1.7f) }
        for (i in 0 until ROUND) {
            val a = TAU * (i + 0.5f) / ROUND; val x = cos(a) * WIDE * 0.95f; val z = sin(a) * DEEP * 0.95f; val u = (i * 0.618034f) % 1f
            // Front left stays low: the tent stands there, on a lobe of its own.
            val low = x < -0.12f && z > 0.05f
            lobe(x, z, 0.098f + 0.028f * u, 0.072f + 0.022f * u, if (low) 0.028f + 0.008f * u else 0.050f + 0.026f * ((i * 0.38f) % 1f), i * 0.9f)
        }
        lobe(-0.32f, 0.165f, 0.125f, 0.105f, CAMP + 0.001f, 0.4f)
        pen.shade = was
    }
    /** A low sheet of snow round (0, [cz]), as far as [far] says in as many directions as it has, from +x toward +z, metres: light in the middle, a few broad tongues of shade, a darker lip. */
    fun sheet(pen: Pen, tone: FloatArray, far: FloatArray, cz: Float) {
        val n = far.size
        for (i in 0 until n) { val a = 6.2831855f * i / n; val b = 6.2831855f * (i + 1) / n; val p = far[i]; val q = far[(i + 1) % n]
            for (j in 0..2) { val r0 = SHEET[j]; val r1 = SHEET[j + 1]; val y0 = HEIGHT[j]; val y1 = HEIGHT[j + 1]
                val band = if (j == 2) Tones.SHADE else if (j == 0 || i * 7 / n % 2 == 0) Tones.LIGHT else Tones.MID
                pen.color(Paint.SNOW.r * tone[band * 3], Paint.SNOW.g * tone[band * 3 + 1], Paint.SNOW.b * tone[band * 3 + 2])
                pen.quad(cos(b) * q * r0, y0, cz + sin(b) * q * r0, cos(a) * p * r0, y0, cz + sin(a) * p * r0, cos(a) * p * r1, y1, cz + sin(a) * p * r1, cos(b) * q * r1, y1, cz + sin(b) * q * r1, 0f, 1f, 0f) } }
    }
    private val SHEET = floatArrayOf(0f, 0.62f, 0.965f, 1f); private val HEIGHT = floatArrayOf(0.006f, 0.005f, 0.003f, 0.0005f)
    /** One fat lobe about (x, z), [w] and [d] its half sizes, [up] its height, all in the pen's unit; [tone] as in [draw]. [low] is how far it hangs down. */
    fun lobe(pen: Pen, tone: FloatArray, sky: Sky, x: Float, z: Float, w: Float, d: Float, up: Float, turn: Float, low: Float = 0.040f) {
        val hs = floatArrayOf(-low, -0.55f * low, 0.12f * up, 0.62f * up, 0.92f * up, up)
        for (i in 0 until SIDES) for (j in 0..4) {
            val a = turn + TAU * i / SIDES; val b = turn + TAU * (i + 1) / SIDES; val m = (a + b) / 2; val r0 = RINGS[j]; val r1 = RINGS[j + 1]; val sun = Tones.toward(sky); val lit = cos(m) * sun.x + sin(m) * sun.z * 0.5f > 0f
            val band = if (j == 0) Tones.SHADE else if (j >= 2 && lit) Tones.LIGHT else if (j == 1 && !lit) Tones.SHADE else Tones.MID
            val y0 = hs[j]; val y1 = hs[j + 1]
            pen.color(Paint.SNOW.r * tone[band * 3], Paint.SNOW.g * tone[band * 3 + 1], Paint.SNOW.b * tone[band * 3 + 2])
            pen.quad(x + cos(b) * w * r0, y0, z + sin(b) * d * r0, x + cos(a) * w * r0, y0, z + sin(a) * d * r0, x + cos(a) * w * r1, y1, z + sin(a) * d * r1, x + cos(b) * w * r1, y1, z + sin(b) * d * r1, cos(m), 0.3f, sin(m))
        }
    }
    private val RINGS = floatArrayOf(0.70f, 0.96f, 1f, 0.84f, 0.55f, 0f)
}
