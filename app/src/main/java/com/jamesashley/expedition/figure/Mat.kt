package com.jamesashley.expedition.figure

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The few matrix steps the figures need, on flat arrays without allocation. A matrix is twelve floats at an offset, by
 * rows: r00 r01 r02 x, r10 r11 r12 y, r20 r21 r22 z. Not thread-safe: one instance a thread.
 */
internal class Mat {
    private val t = FloatArray(12)

    fun one(m: FloatArray, o: Int) { m.fill(0f, o, o + 12); m[o] = 1f; m[o + 5] = 1f; m[o + 10] = 1f }

    /** c = a b. c may be a or b. */
    fun mul(a: FloatArray, ao: Int, b: FloatArray, bo: Int, c: FloatArray, co: Int) {
        for (r in 0..2) {
            val x = a[ao + r * 4]; val y = a[ao + r * 4 + 1]; val z = a[ao + r * 4 + 2]
            t[r * 4] = x * b[bo] + y * b[bo + 4] + z * b[bo + 8]
            t[r * 4 + 1] = x * b[bo + 1] + y * b[bo + 5] + z * b[bo + 9]
            t[r * 4 + 2] = x * b[bo + 2] + y * b[bo + 6] + z * b[bo + 10]
            t[r * 4 + 3] = x * b[bo + 3] + y * b[bo + 7] + z * b[bo + 11] + a[ao + r * 4 + 3]
        }
        t.copyInto(c, co)
    }

    /** m = m times a turn of [a] about x. */
    fun turnX(m: FloatArray, o: Int, a: Float) {
        if (a == 0f) return
        val s = sin(a); val c = cos(a)
        for (r in 0..2) { val q = o + r * 4; val y = m[q + 1]; val z = m[q + 2]; m[q + 1] = y * c + z * s; m[q + 2] = z * c - y * s }
    }
    fun turnY(m: FloatArray, o: Int, a: Float) {
        if (a == 0f) return
        val s = sin(a); val c = cos(a)
        for (r in 0..2) { val q = o + r * 4; val x = m[q]; val z = m[q + 2]; m[q] = x * c - z * s; m[q + 2] = x * s + z * c }
    }
    fun turnZ(m: FloatArray, o: Int, a: Float) {
        if (a == 0f) return
        val s = sin(a); val c = cos(a)
        for (r in 0..2) { val q = o + r * 4; val x = m[q]; val y = m[q + 1]; m[q] = x * c + y * s; m[q + 1] = y * c - x * s }
    }
    /** m = m times a shift. */
    fun shift(m: FloatArray, o: Int, x: Float, y: Float, z: Float) { for (r in 0..2) { val q = o + r * 4; m[q + 3] += m[q] * x + m[q + 1] * y + m[q + 2] * z } }
    fun scale(m: FloatArray, o: Int, x: Float, y: Float, z: Float) { for (r in 0..2) { val q = o + r * 4; m[q] *= x; m[q + 1] *= y; m[q + 2] *= z } }

    /** Where m takes the point (x, y, z), into out. */
    fun at(m: FloatArray, o: Int, x: Float, y: Float, z: Float, out: FloatArray, p: Int) {
        for (r in 0..2) { val q = o + r * 4; out[p + r] = m[q] * x + m[q + 1] * y + m[q + 2] * z + m[q + 3] }
    }
    /** Where m takes the direction (x, y, z), into out. */
    fun way(m: FloatArray, o: Int, x: Float, y: Float, z: Float, out: FloatArray, p: Int) {
        for (r in 0..2) { val q = o + r * 4; out[p + r] = m[q] * x + m[q + 1] * y + m[q + 2] * z }
    }

    private val f = FloatArray(9); private val g = FloatArray(9)
    private fun frame(d: FloatArray, dO: Int, n: FloatArray, nO: Int, to: FloatArray) {
        val dx = d[dO]; val dy = d[dO + 1]; val dz = d[dO + 2]; val nx = n[nO]; val ny = n[nO + 1]; val nz = n[nO + 2]
        to[0] = dx; to[1] = dy; to[2] = dz; to[3] = nx; to[4] = ny; to[5] = nz
        to[6] = dy * nz - dz * ny; to[7] = dz * nx - dx * nz; to[8] = dx * ny - dy * nx
    }

    /**
     * The turning part of m: takes the unit way [a] to [b] and the unit normal [an], square to it, to [bn]; and stretches
     * by [k] along the way. The place (x, y, z) goes in beside it.
     */
    fun aim(m: FloatArray, o: Int, a: FloatArray, aO: Int, an: FloatArray, anO: Int, b: FloatArray, bO: Int, bn: FloatArray, bnO: Int, k: Float, x: Float, y: Float, z: Float) {
        frame(a, aO, an, anO, f); frame(b, bO, bn, bnO, g)
        for (r in 0..2) for (c in 0..2) m[o + r * 4 + c] = g[r] * k * f[c] + g[3 + r] * f[3 + c] + g[6 + r] * f[6 + c]
        m[o + 3] = x; m[o + 7] = y; m[o + 11] = z
    }

    /** Stretches m by [k] along the unit way [d] of its outer frame. */
    fun pull(m: FloatArray, o: Int, d: FloatArray, k: Float) {
        for (i in 0..2) { val s = (m[o + i] * d[0] + m[o + 4 + i] * d[1] + m[o + 8 + i] * d[2]) * (k - 1f); m[o + i] += d[0] * s; m[o + 4 + i] += d[1] * s; m[o + 8 + i] += d[2] * s }
    }

    /** Turns m's three axes by the least turn that takes the unit way [a] to the unit way [b] (both in m's outer frame). */
    fun swing(m: FloatArray, o: Int, a: FloatArray, aO: Int, b: FloatArray, bO: Int) {
        val ax = a[aO]; val ay = a[aO + 1]; val az = a[aO + 2]; val bx = b[bO]; val by = b[bO + 1]; val bz = b[bO + 2]
        val vx = ay * bz - az * by; val vy = az * bx - ax * bz; val vz = ax * by - ay * bx
        val c = (ax * bx + ay * by + az * bz).coerceIn(-0.9995f, 1f); val h = 1f / (1f + c)
        for (i in 0..2) {
            val x = m[o + i]; val y = m[o + 4 + i]; val z = m[o + 8 + i]; val d = (vx * x + vy * y + vz * z) * h
            m[o + i] = c * x + vy * z - vz * y + vx * d; m[o + 4 + i] = c * y + vz * x - vx * z + vy * d; m[o + 8 + i] = c * z + vx * y - vy * x + vz * d
        }
    }
}

/** Makes the three floats at [o] a unit way and says how long they were; ([x], [y], [z]) if they had no length. */
internal fun unit(v: FloatArray, o: Int, x: Float = 0f, y: Float = -1f, z: Float = 0f): Float {
    val l = sqrt(v[o] * v[o] + v[o + 1] * v[o + 1] + v[o + 2] * v[o + 2])
    if (l < 1e-5f) { v[o] = x; v[o + 1] = y; v[o + 2] = z; return 0f }
    v[o] /= l; v[o + 1] /= l; v[o + 2] /= l; return l
}

/** 0 at 0 and below, 1 at 1 and above, soft at both ends. */
internal fun soft(k: Float): Float { val x = k.coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
/** 1 while |x| is under [flat], 0 from [flat] + [edge] on. */
internal fun hump(x: Float, flat: Float, edge: Float) = 1f - soft((abs(x) - flat) / edge)
internal const val TAU = 6.2831855f
