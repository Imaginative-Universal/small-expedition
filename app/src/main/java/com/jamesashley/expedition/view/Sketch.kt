package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Peak
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** A printmaker's sketch of [level] before it stands there, from its peaks and ledges alone: no rock is made for it. In the mountain's frame, metres. */
internal class Sketch(level: Level) {
    /** The outline from left to right: x, y. */
    val ridge: FloatArray
    /** The front edge of every ledge, the camp's first: [each] points of x, y, z. */
    val lips: FloatArray; val each = 7
    /** The torn edge of the summit's snow, and strokes on the side away from the light: x, y, x, y. */
    val snow: FloatArray; val hatch: FloatArray

    /** The rock stands a hand higher than a peak that has a ledge before it (measured on all eight: 5 to 18 cm over the ledge). */
    private val peaks = level.peaks.map { p -> val l = level.ledges.filter { abs(it.at.x - p.tip.x) < 0.12f }.maxOfOrNull { it.at.y } ?: 0f; Peak(P3(p.tip.x, max(p.tip.y, l + 0.13f), p.tip.z), p.footX, p.footZ, p.radius) }
    /** How high the mountain is over [x]. */
    private fun high(level: Level, x: Float): Float {
        var y = 0f
        for (p in peaks) { val foot = if (x < p.tip.x) p.footX - p.radius else p.footX + p.radius; val run = p.tip.x - foot; if (abs(run) > 0.01f) y = max(y, p.tip.y * ((x - foot) / run).coerceIn(0f, 1f)) }
        for (l in level.ledges) y = max(y, l.at.y * (1f - (abs(x - l.at.x) - 0.060f) / 0.10f).coerceIn(0f, 1f))
        return y
    }
    init {
        val all = ArrayList<FloatArray>(); for (i in 0..STEPS) { val x = -0.60f + 1.20f * i / STEPS; val y = high(level, x); all += floatArrayOf(x, y) }
        val from = all.indexOfFirst { it[1] > 0f }.coerceAtLeast(1) - 1; val to = (all.indexOfLast { it[1] > 0f } + 1).coerceAtMost(STEPS)
        val keep = sortedSetOf(from, to); plain(all, from, to, keep); ridge = keep.flatMap { all[it].toList() }.toFloatArray()

        lips = FloatArray(level.ledges.size * each * 3)
        for ((i, l) in level.ledges.withIndex()) for (j in 0 until each) {
            val a = TAU * 0.5f * (0.12f + 0.76f * j / (each - 1)); val u = -cos(a) * 0.066f * (1f + 0.05f * sin(i * 3f + j * 2.4f)); val v = sin(a) * 0.044f; val o = (i * each + j) * 3
            lips[o] = l.at.x + l.out.z * u + l.out.x * v; lips[o + 1] = l.at.y; lips[o + 2] = l.at.z - l.out.x * u + l.out.z * v
        }

        val s = ArrayList<Float>(); val h = ArrayList<Float>(); val dark = if (Tones.toward(level.sky).x >= 0f) -1f else 1f
        for ((n, p) in peaks.sortedByDescending { it.tip.y }.withIndex()) {
            fun edge(side: Float, down: Float): Float { val foot = p.footX + side * p.radius; return p.tip.x + (foot - p.tip.x) * down }
            if (n == 0) { var x0 = edge(-1f, 0.20f); var y0 = p.tip.y * 0.80f; for (i in 1..5) { val x = edge(-1f, 0.20f) + (edge(1f, 0.20f) - edge(-1f, 0.20f)) * i / 5; val y = p.tip.y * (if (i == 5) 0.80f else if (i % 2 == 1) 0.73f else 0.82f); s.addAll(listOf(x0, y0, x, y)); x0 = x; y0 = y } }
            for (i in 0 until 4) { val d = 0.30f + 0.11f * i; val x = edge(dark, d) - dark * 0.016f; val y = p.tip.y * (1f - d); if (y < high(level, x) - 0.03f) continue; h.addAll(listOf(x, y, x - dark * (0.020f + 0.008f * (i % 2)), y - 0.050f - 0.012f * (i % 2))) }
        }
        snow = s.toFloatArray(); hatch = h.toFloatArray()
    }
    /** Keeps only the corners that show. */
    private fun plain(p: List<FloatArray>, a: Int, b: Int, keep: MutableSet<Int>) {
        var far = 0.012f; var at = -1
        for (i in a + 1 until b) { val u = (p[i][0] - p[a][0]) / (p[b][0] - p[a][0]); val d = abs(p[i][1] - (p[a][1] + (p[b][1] - p[a][1]) * u)); if (d > far) { far = d; at = i } }
        if (at >= 0) { keep += at; plain(p, a, at, keep); plain(p, at, b, keep) }
    }
    private companion object { const val STEPS = 120 }
}
