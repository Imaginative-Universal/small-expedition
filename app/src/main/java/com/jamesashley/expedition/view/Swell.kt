package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Sky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The snow under which the mountain waits: from the moment the tent has landed it swells behind it, higher the longer it takes, and breathes like something asleep,
 * until the rock breaks through. Three drifts, baked once; each is only stretched. It stays within the foot, so none of it hangs over a table's edge.
 */
internal object Swell {
    const val DRIFTS = 3
    /** The middle of each in the mountain's frame, metres; when it begins, seconds after the landing; how high it has swollen in the end, times as baked. */
    private val X = floatArrayOf(-0.190f, 0.025f, 0.225f); private val Z = floatArrayOf(0.015f, -0.045f, 0.015f); private val FROM = floatArrayOf(0f, 0.22f, 0.40f)
    fun x(i: Int) = X[i]
    fun z(i: Int) = Z[i]

    /** Drift [i] about its own middle, metres. */
    fun draw(pen: Pen, i: Int, tone: FloatArray, sky: Sky) {
        pen.shade = false; pen.reset(); pen.frame(0f, 0f, 0f, 0f, 1f, 1f)
        val w = if (i == 1) 0.165f else 0.125f; val d = if (i == 1) 0.120f else 0.095f; val up = if (i == 0) 0.070f else if (i == 1) 0.105f else 0.060f
        Bank.lobe(pen, tone, sky, 0f, 0f, w, d, up, i * 1.1f, 0.001f)
        for (k in 0 until 6) { val a = TAU * (k + 0.3f * i) / 6; val u = (k * 0.618034f + 0.3f * i) % 1f; Bank.lobe(pen, tone, sky, cos(a) * w * 0.72f, sin(a) * d * 0.72f, w * (0.40f + 0.14f * u), d * (0.46f + 0.14f * u), up * (0.34f + 0.30f * u), k * 1.7f, 0.001f) }
        pen.shade = true
    }
    /** How wide drift [i] is [t] seconds after the landing: it comes up with a little too much and settles. */
    fun wide(i: Int, t: Float) = Rise.pop((t - FROM[i]) / 0.6f, 0.08f) * (0.80f + 0.20f * smooth((t - FROM[i]) / 4f)) * (1f + 0.025f * breath(i, t))
    /** And how high: half at once, the rest over some seconds, and a breath on top, slow and deep. */
    fun high(i: Int, t: Float): Float { val s = (t - FROM[i]).coerceAtLeast(0f); return smooth(s / 0.6f) * (0.60f + 0.75f * (1f - exp(-s / 2.2f))) * (1f + 0.16f * breath(i, t)) }
    /** In quicker than out; the drifts one after another, as a breath goes through a sleeper. */
    private fun breath(i: Int, t: Float): Float { val u = ((t - FROM[i] - 0.3f * i) / BREATH).let { it - kotlin.math.floor(it) }; return if (t < FROM[i] + 0.6f) 0f else if (u < 0.4f) -cos(PI.toFloat() * u / 0.4f) else cos(PI.toFloat() * (u - 0.4f) / 0.6f) }
    const val BREATH = 1.9f
}
