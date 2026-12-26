package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Wind that shows in a still picture: snow torn off every ledge and every summit in long solid plumes, all one way, and a
 * windsock on the last ledge. In the warning the plumes rise and grow, so a gust is seen before it comes. [rims] as in
 * [PeakLive]; [tips]: the highest rock of each peak, in the root's frame.
 */
internal class Gale(private val level: Level, private val stand: Stand, rims: Map<String, FloatArray>, tips: List<P3>) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    /** Where a plume starts, blowing left and blowing right, and how big it is. */
    private class Root(val left: P3, val right: P3, val big: Float)
    private val roots = level.ledges.map { l ->
        val r = rims[l.key] ?: FloatArray(0); var lo = 0; var hi = 0; fun x(i: Int) = c * r[i * 2] - s * r[i * 2 + 1]
        for (i in 0 until r.size / 2) { if (x(i) < x(lo)) lo = i; if (x(i) > x(hi)) hi = i }
        fun at(i: Int) = if (r.isEmpty()) l.at else P3(l.at.x + r[i * 2] * 0.96f, l.at.y, l.at.z + r[i * 2 + 1] * 0.96f)
        Root(at(lo), at(hi), 1f)
    } + tips.map { Root(it, it, 1.6f) }
    /** The goal's ledge, or the highest one where the way ends at the camp again. */
    private val last = level.legs.lastOrNull()?.way?.lastOrNull()?.let { k -> level.ledges.firstOrNull { it.key == k } }?.takeIf { it.key != level.camp.key } ?: level.ledges.maxByOrNull { it.at.y }

    /** The paper sun, in the root's frame, or null. */
    var sun: P3? = null
    /** How much of a way of [dx], [dy], [dz] from (x, y, z) stays clear of the sun as [eye] sees it: 0..1. */
    private fun clear(eye: Vector3, x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float): Float {
        val p = sun ?: return 1f; val sx = p.x - eye.x; val sy = p.y - eye.y; val sz = p.z - eye.z; val sl = kotlin.math.sqrt(sx * sx + sy * sy + sz * sz); val near = cos(SUN / sl)
        for (i in 0..16) { val u = i / 16f; val ax = x + dx * u - eye.x; val ay = y + dy * u * u - eye.y; val az = z + dz * u - eye.z; if ((ax * sx + ay * sy + az * sz) / (sl * kotlin.math.sqrt(ax * ax + ay * ay + az * az)) > near) return max(0f, (i - 1) / 16f) }
        return 1f
    }

    /** [wind] is signed: over 0 it blows to the player's right; its size 0..1. [lift] 0..1: how far a gust is on its way. */
    fun draw(pen: Pen, eye: Vector3, t: Float, wind: Float, lift: Float, fade: Float, tone: FloatArray, sock: Float = 1f) {
        val w = abs(wind); if (w < 0.04f || fade < 0.02f) return
        val way = if (wind > 0f) 1f else -1f; val dx = c * way; val dz = -s * way
        pen.reset(); pen.shade = false
        for (n in roots.indices) {
            val r = roots[n]; val o = if (way > 0f) r.right else r.left; val u0 = (n * 0.618034f) % 1f
            var long = (0.030f + 0.150f * w) * r.big * (0.80f + 0.40f * u0) * fade; val half = (0.0035f + 0.0085f * w) * r.big * fade; val up = 0.10f + 0.45f * lift
            val free = clear(eye, o.x, o.y, o.z, dx * long * 1.25f, long * up * 1.25f, dz * long * 1.25f); if (free < 0.15f) continue; long *= free; val rise = long * up
            var px = o.x; var py = o.y + half * 0.4f; var pz = o.z; var ph = half * 0.55f
            for (i in 1..PARTS) {
                val u = i.toFloat() / PARTS; val wave = 0.10f * long * u * sin(t * (5f + 4f * w) - u * 5.5f + n * 1.7f)
                val x = o.x + dx * long * u; val y = o.y + half * 0.4f + rise * u * u + wave; val z = o.z + dz * long * u
                val torn = if ((i + n) % 2 == 0) 1.15f else 0.80f; val h = half * (0.55f + 1.9f * u) * (1f - u) * torn * 1.35f
                // Light above, the sky's shaded snow below: it reads on dark rock and on a pale wall.
                pen.color(tone[0], tone[1], tone[2]); pen.quad(px, py, pz, x, y, z, x, y + h, z, px, py + ph, pz, s, 0f, c)
                pen.color(tone[6], tone[7], tone[8]); pen.quad(px, py - ph * 0.95f, pz, x, y - h * 0.95f, z, x, y, z, px, py, pz, s, 0f, c)
                px = x; py = y; pz = z; ph = h
            }
            // Flakes that have come off its end.
            for (k in 0..1) {
                val u = (t * (0.9f + 0.6f * w) + u0 + k * 0.5f) % 1f; val a = half * 0.55f * sin(3.14f * u); if (a < 3e-4f) continue
                val x = o.x + dx * long * (0.8f + 0.6f * u); val y = o.y + rise * (0.7f + 0.8f * u) + half * (k * 2 - 1) * 0.7f; val z = o.z + dz * long * (0.8f + 0.6f * u)
                pen.color(tone[k * 3], tone[k * 3 + 1], tone[k * 3 + 2]); pen.quad(x - c * a, y - a * 0.6f, z + s * a, x + c * a * 0.8f, y - a, z - s * a * 0.8f, x + c * a, y + a * 0.7f, z - s * a, x - c * a * 0.7f, y + a, z + s * a * 0.7f, s, 0f, c)
            }
        }
        last?.let { sock(pen, it.at, atanOut(it.out), t, way, w, fade * sock) }
        pen.shade = true; pen.reset()
    }
    private fun atanOut(o: P3) = kotlin.math.atan2(o.x, o.z)

    /** Lower than the cloth of the goal's flag, which stands on the same ledge. Striped red and snow: it hangs when it is calm and stands straight out in a blow. */
    private fun sock(pen: Pen, at: P3, yaw: Float, t: Float, way: Float, w: Float, fade: Float) {
        val u = -0.070f; val v = -0.044f; val x = at.x + cos(yaw) * u + sin(yaw) * v; val z = at.z - sin(yaw) * u + cos(yaw) * v
        pen.frame(x, at.y, z, s, c, 0.001f * fade); pen.shade = true
        pen.paint(Paint.INK); pen.tube(0f, 0f, 0f, 0f, 54f, 0f, 1.3f, 1.1f, 5, 2)
        val a = 1.25f * (1f - min(1f, w * 1.15f)); var px = way * 2f; var py = 50f; var r = 10f
        for (i in 0 until STRIPES) {
            val b = a * (1f + 0.25f * i) + 0.10f * w * sin(t * 13f - i * 1.1f); val nx = px + way * 13f * cos(b.coerceAtMost(1.5f)); val ny = py - 13f * sin(b.coerceAtMost(1.5f)); val q = max(4f, r - 1.3f)
            pen.paint(if (i % 2 == 0) Paint.RED else Paint.SNOW); pen.tube(px, py, 0f, nx, ny, 0f, r, q, 7, if (i == STRIPES - 1) 2 else 0); px = nx; py = ny; r = q
        }
    }

    companion object { /** The sun's size with its rays and a little room, metres. */ private const val SUN = 0.085f; private const val PARTS = 6; private const val STRIPES = 5
        /** Snow in light, middle and shade under a sky, linear: what [draw] takes as tone. */
        fun tones(sky: com.jamesashley.expedition.sim.Sky, level: Int, to: FloatArray) { // some garbage: only when the sky changes
            for (b in 0..2) for (q in 0..2) { val own = when (q) { 0 -> Paint.SNOW.r; 1 -> Paint.SNOW.g; else -> Paint.SNOW.b }; to[b * 3 + q] = own * Looks.of(level, sky, Paint.SNOW.ordinal, b, q) }
        }
    }
}
