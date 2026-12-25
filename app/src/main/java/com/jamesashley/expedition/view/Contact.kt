package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.glow
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.Tones
import com.pico.spatial.core.math.Color4
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The soft dark band where a thing stands on the real table: [SHEETS] thin sheets of ink lying in one another, each a little wider than the last,
 * see-through, so that they add up toward the thing. One static mesh and one entity; it writes no depth and lies under all that is opaque.
 */
internal object Contact {
    const val SHEETS = 10; /** What one sheet takes of the light under it. */ const val THIN = 0.07f; private const val UP = 0.001f
    /** The same dark in two sheets, for [Thrift]: how far out each lies among the ten, and what each takes, so that the innermost is as dark as before. */
    val FEW = floatArrayOf(0.30f, 0.75f); const val THICK = 0.304f
    private val ALL = FloatArray(SHEETS) { (it + 1f) / SHEETS }
    fun material(few: Boolean = false) = glow(Color4(Paint.INK.r * 0.15f, Paint.INK.g * 0.15f, Paint.INK.b * 0.15f, 1f), if (few) THICK else THIN)

    /** For the shadow the whole mountain throws ([Umbra]); [Umbra.THIN] of it when it is all there. */
    fun sheer() = glow(Color4(Paint.INK.r * 0.15f, Paint.INK.g * 0.15f, Paint.INK.b * 0.15f, 1f), 0f)

    /** Round an [outline], metres from (0, [cz]) in as many directions as it has, from +x toward +z; 0 or less: none there. [soft]: how far it reaches where no side has the sun. */
    fun draw(pen: Pen, outline: FloatArray, cz: Float, soft: Float, sky: Sky, few: Boolean = false, reach: (Float, Float) -> Boolean = { _, _ -> true }) {
        val sun = Tones.toward(sky); val l = sqrt(sun.x * sun.x + sun.z * sun.z).coerceAtLeast(1e-3f); val ax = -sun.x / l; val az = -sun.z / l; val much = min(1f, l * 1.3f); val n = outline.size
        pen.shade = false; pen.frame(0f, 0f, 0f, 0f, 1f, 1f); pen.color(1f, 1f, 1f)
        // Softer than the snow's own outline, and in under it as far as the bays between its tongues.
        val r = FloatArray(n) { i -> var s = 0f; for (d in -2..2) s += outline[(i + d + n) % n]; s / 5 }; val low = FloatArray(n) { i -> var m = 9f; for (d in -3..3) m = min(m, outline[(i + d + n) % n]); max(0f, m - 0.03f) }
        val wide = FloatArray(n) { i -> val a = TAU * i / n; soft * (1f + 0.85f * much * (cos(a) * ax + sin(a) * az)) }
        for (q in if (few) FEW else ALL) { val k = q.pow(1.4f)
            fun end(i: Int): Float { var e = r[i] + wide[i] * k; while (e > r[i] && !reach(cos(TAU * i / n) * e, cz + sin(TAU * i / n) * e)) e -= 0.006f; return max(e, low[i]) }
            var e0 = end(0); val first = e0
            for (i in 0 until n) { val j = (i + 1) % n; val e1 = if (j == 0) first else end(j)
                if (outline[i] > 0f && outline[j] > 0f) { val c0 = cos(TAU * i / n); val s0 = sin(TAU * i / n); val c1 = cos(TAU * j / n); val s1 = sin(TAU * j / n)
                    pen.quad(c0 * low[i], UP, cz + s0 * low[i], c0 * e0, UP, cz + s0 * e0, c1 * e1, UP, cz + s1 * e1, c1 * low[j], UP, cz + s1 * low[j], 0f, 1f, 0f) }
                e0 = e1 }
        }
        pen.shade = true
    }
    /** Under a small thing [w] by [d] metres, half sizes. */
    fun oval(pen: Pen, w: Float, d: Float, soft: Float, sky: Sky) = draw(pen, FloatArray(28) { val a = TAU * it / 28; w * d / sqrt((d * cos(a)).pow(2) + (w * sin(a)).pow(2)) }, 0f, soft, sky)
}
