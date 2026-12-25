package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.pico.spatial.core.math.Vector3
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The pen's frame at a place, turned to the [eye]. */
internal fun Pen.face(eye: Vector3, x: Float, y: Float, z: Float, s: Float = 1f) {
    val dx = eye.x - x; val dy = eye.y - y; val dz = eye.z - z; val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
    aim(x, y, z, dx * l, dy * l, dz * l, s)
}

/** Scraps of paper snow thrown out by whatever happens: at most [most] at once, the oldest make room. */
internal class Scraps(private val most: Int = 24) {
    private val px = FloatArray(most * 7); private val age = FloatArray(most) { 9f }; private val hue = arrayOfNulls<Paint>(most); private var next = 0; private var dice = 1
    private fun roll(): Float { dice = dice * 1103515245 + 12345; return ((dice ushr 16) and 0x7FFF) / 32767f }

    fun clear() = age.fill(9f)
    /** [n] scraps thrown out from a place at about [speed] metres a second; they fall, shrink and are gone. */
    fun puff(x: Float, y: Float, z: Float, n: Int, speed: Float, c: Paint) {
        val n = Thrift.some(n)
        for (i in 0 until n) {
            val o = next * 7; val a = TAU * (i + roll()) / n; val s = speed * (0.6f + 0.8f * roll())
            px[o] = x; px[o + 1] = y; px[o + 2] = z; px[o + 3] = cos(a) * s; px[o + 4] = s * (0.5f + 0.7f * roll()); px[o + 5] = sin(a) * s; px[o + 6] = 0.004f + 0.004f * roll()
            age[next] = 0f; hue[next] = c; next = (next + 1) % most
        }
    }

    /** Moves them on and draws them; ([wx], [wz]) is the wind's push, m/s2. */
    fun draw(pen: Pen, eye: Vector3, dt: Float, wx: Float, wz: Float, fade: Float) {
        for (i in 0 until most) {
            if (age[i] >= 1f) continue
            age[i] += dt / 0.8f
            val o = i * 7; val drag = exp(-dt * 2.4f)
            px[o + 3] = px[o + 3] * drag + wx * dt; px[o + 4] = px[o + 4] * drag - 0.12f * dt; px[o + 5] = px[o + 5] * drag + wz * dt
            px[o] += px[o + 3] * dt; px[o + 1] += px[o + 4] * dt; px[o + 2] += px[o + 5] * dt
            val k = age[i].coerceAtMost(1f); val r = px[o + 6] * min(1f, k * 6f) * (1f - k * k) * fade
            if (r < 2e-4f) continue
            pen.face(eye, px[o], px[o + 1], px[o + 2]); pen.paint(hue[i] ?: Paint.SNOW); pen.disc(0f, 0f, 0f, r, r, 6)
        }
        pen.reset()
    }
}
