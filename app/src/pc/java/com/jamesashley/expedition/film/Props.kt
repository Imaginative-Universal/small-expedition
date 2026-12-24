package com.jamesashley.expedition.film

import com.jamesashley.expedition.figure.Paints
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.sim.P3
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** A turn and a shift, row by row. */
internal class Turn(val m: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f)) {
    operator fun times(o: Turn): Turn { val r = FloatArray(12); for (i in 0..2) for (j in 0..3) { var s = if (j == 3) m[i * 4 + 3] else 0f; for (k in 0..2) s += m[i * 4 + k] * o.m[k * 4 + j]; r[i * 4 + j] = s }; return Turn(r) }
    fun of(p: P3) = P3(m[0] * p.x + m[1] * p.y + m[2] * p.z + m[3], m[4] * p.x + m[5] * p.y + m[6] * p.z + m[7], m[8] * p.x + m[9] * p.y + m[10] * p.z + m[11])
    companion object {
        fun at(p: P3, k: Float = 1f) = Turn(floatArrayOf(k, 0f, 0f, p.x, 0f, k, 0f, p.y, 0f, 0f, k, p.z))
        fun yaw(a: Float): Turn { val c = cos(a); val s = sin(a); return Turn(floatArrayOf(c, 0f, s, 0f, 0f, 1f, 0f, 0f, -s, 0f, c, 0f)) }
        fun roll(a: Float): Turn { val c = cos(a); val s = sin(a); return Turn(floatArrayOf(c, -s, 0f, 0f, s, c, 0f, 0f, 0f, 0f, 1f, 0f)) }
    }
}

/** art/'s models as the game reads them, and the climbers' rigs. */
internal object Models {
    private val all = HashMap<String, Sxm>()
    fun of(name: String): Sxm = synchronized(all) { all.getOrPut(name) { Sxm.read(ByteBuffer.wrap(File("app/src/main/assets/models/$name.sxm").readBytes())) } }
    val rigs: List<Rig> by lazy { val p = Paints(Ink.hex, intArrayOf(0, 1, 2, 3, 4, 5, Ink.FELT)); Rig.NAMES.mapIndexed { i, n -> Rig(i, of(n), p) } }
}

private val KEY = P3(0.45f, 0.74f, 0.50f).unit()
/** A model in metres as [at] places it, its colours times [tint]. */
internal fun Raster.model(m: Sxm, at: Turn, tint: FloatArray, only: (String) -> Boolean = { true }) {
    val g = at.m; val w = FloatArray(12); val k = 0.001f; val size = kotlin.math.sqrt(g[0] * g[0] + g[4] * g[4] + g[8] * g[8])
    for (part in m.parts) {
        if (!only(part.name)) continue; val glass = part.name.endsWith("glass")
        part.each { f, p, n ->
            for (i in 0..3) { val x = p[i * 3] * k; val y = p[i * 3 + 1] * k; val z = p[i * 3 + 2] * k; for (q in 0..2) w[i * 3 + q] = g[q * 4] * x + g[q * 4 + 1] * y + g[q * 4 + 2] * z + g[q * 4 + 3] }
            fun d(q: Int) = (g[q * 4] * n[0] + g[q * 4 + 1] * n[1] + g[q * 4 + 2] * n[2]) / size
            val l = part.shade[f] / 200f * if (glass) 1f else max(0.35f, 0.335f + 0.595f * (d(0) * KEY.x + d(1) * KEY.y + d(2) * KEY.z)); val c = part.paint[f].let { if (it == Sxm.PARKA) 0 else it }
            val rgb = Ink.pack(Ink.of(c, 0) * l * tint[0], Ink.of(c, 1) * l * tint[1], Ink.of(c, 2) * l * tint[2])
            tri(w[0], w[1], w[2], w[3], w[4], w[5], w[6], w[7], w[8], rgb); if (part.face[f * 4 + 2] != part.face[f * 4 + 3]) tri(w[0], w[1], w[2], w[6], w[7], w[8], w[9], w[10], w[11], rgb)
        }
    }
}
