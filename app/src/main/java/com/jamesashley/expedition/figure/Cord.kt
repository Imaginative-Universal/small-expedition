package com.jamesashley.expedition.figure

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A rope from mitten to mitten, for as many as hold it: Hob's, on the fourth summit ([Finale]). Hangs a little between two, and from the last one down to the ground.
 * Drawn with the first of them ([Figure.cord]). [through] allocates nothing. Main thread only.
 */
internal class Cord(private val toys: Toys) {
    private val mat = Mat(); private val m = FloatArray(MOST * LINKS * 12); private var n = 0; private val p = FloatArray(3); private val a = FloatArray(3); private val b = FloatArray(3)
    val visible get() = n > 0
    fun clear() { n = 0 }

    /** From [f]'s mittens to [g]'s, [k] 0..1 of the way; none: down to the ground at [y] beside them. */
    fun through(f: Figure, g: Figure?, k: Float, y: Float) {
        if (k < 0.02f || n + LINKS > MOST * LINKS) return
        hold(f, a); if (g != null) hold(g, b) else { val l = sqrt(f.faceX * f.faceX + f.faceZ * f.faceZ).coerceAtLeast(1e-4f); b[0] = a[0] - 0.022f * f.faceZ / l; b[1] = y + 0.002f; b[2] = a[2] + 0.022f * f.faceX / l }
        val x0 = a[0]; val y0 = a[1]; val z0 = a[2]; val sag = if (g != null) 0.003f else 0.003f
        for (i in 0 until LINKS) { val q = (i + 1f) / LINKS * k; p[0] = x0 + (b[0] - x0) * q; p[1] = y0 + (b[1] - y0) * q - sag * sin(PI.toFloat() * q); p[2] = z0 + (b[2] - z0) * q; link(a, p); p.copyInto(a) }
    }
    private fun hold(f: Figure, o: FloatArray) { f.mitten(true, o, 0); val x = o[0]; val y = o[1]; val z = o[2]; f.mitten(false, o, 0); o[0] = (o[0] + x) / 2f; o[1] = (o[1] + y) / 2f; o[2] = (o[2] + z) / 2f }
    private fun link(p: FloatArray, q: FloatArray) {
        val dx = q[0] - p[0]; val dy = q[1] - p[1]; val dz = q[2] - p[2]; val h = sqrt(dx * dx + dz * dz); val l = sqrt(h * h + dy * dy); val o = n++ * 12
        mat.one(m, o); m[o + 3] = p[0]; m[o + 7] = p[1]; m[o + 11] = p[2]; mat.turnY(m, o, atan2(dx, dz)); mat.turnX(m, o, atan2(h, dy)); mat.scale(m, o, 0.0021f, l * 1.04f, 0.0021f)
    }
    fun write(to: Batch, r: Float, g: Float, bl: Float) { for (i in 0 until n) to.add(toys.strand, m, i * 12, r, g, bl) }

    private companion object { const val MOST = 7; const val LINKS = 3 }
}
