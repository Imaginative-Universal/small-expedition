@file:JvmName("ContrastKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.Bands
import java.awt.image.BufferedImage
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How well every rope is seen from the chair, in numbers: at places along each rope the lightest and the darkest of its own pixels
 * against what is drawn right beside it, the better of the two; what is under 3 to 1, and on what. Then how the rock's area falls on the four bands.
 */
fun main(a: Array<String>) {
    val w = 2400; val h = 1800; val r = Raster(w, h); val im = BufferedImage(w, h, 1); val back = 0xA7A096
    fun lin(c: Int) = (c / 255.0).pow(2.2)
    fun lum(p: Int) = 0.2126 * lin(p shr 16 and 255) + 0.7152 * lin(p shr 8 and 255) + 0.0722 * lin(p and 255)
    fun ratio(x: Double, y: Double) = (max(x, y) + .05) / (min(x, y) + .05)
    for (id in if (a.isNotEmpty()) a[0].split(',').map { it.toInt() } else (1..8).toList()) {
        val seen = HashSet<Int>(); val since = HashMap<Int, Float>(); var missed = 0; val all = ArrayList<Double>(); val poor = ArrayList<Triple<Double, Int, String>>(); val v = FloatArray(3); var last = -9f
        playThrough(id, 0f) { st, _, root, _, _ ->
            for (q in st.run.ropes) since.getOrPut(q.id) { st.run.time }; val fresh = st.run.ropes.filter { it.id !in seen && !it.held && st.run.time - since.getValue(it.id) > 1.2f }; if (fresh.isEmpty() || st.run.time - last < 1.5f) return@playThrough
            last = st.run.time; val eye = FOOT + P3(0f, .45f, .75f); r.start(st.scene.chair(eye, w.toFloat() / h), back); paintAll(root, r); r.into(im, 0, 0)
            for (rope in fresh) { seen += rope.id
                for (i in 3..37) {
                    rope.point(i / 40f, v, 0); val p = P3(v[0], v[1], v[2]); val s = r.spot(p)?.copyOf() ?: continue; if (!r.open(p, .008f)) continue; rope.point((i + .3f) / 40f, v, 0); val q = r.spot(P3(v[0], v[1], v[2])) ?: continue
                    val dx = q[0] - s[0]; val dy = q[1] - s[1]; val l = sqrt(dx * dx + dy * dy); if (l < .5f) continue; val nx = -dy / l; val ny = dx / l; var lo = 9.0; var hi = -1.0
                    fun at(u: Float, k: Float): Int { val x = (s[0] + dx / l * u + nx * k).toInt(); val y = (s[1] + dy / l * u + ny * k).toInt(); return if (x in 0 until w && y in 0 until h) im.getRGB(x, y) and 0xffffff else back }
                    // Wind blows the drawn rope aside of the reckoned one: the middle of its own orange, across it.
                    var near = 99; var sum = 0; var num = 0
                    for (u in -14..14) for (k in -14..14) { val p2 = at(u.toFloat(), k.toFloat()); if ((p2 shr 16 and 255) > 150 && (p2 and 255) < 60 && (p2 shr 8 and 255) in 50..150) { sum += k; num++; near = min(near, kotlin.math.abs(k)) } }
                    if (num < 6) { missed++; continue }
                    val off = sum.toFloat() / num; s[0] += nx * off; s[1] += ny * off
                    for (u in -14..14) for (k in -1..1) { val c = lum(at(u.toFloat(), k.toFloat())); lo = min(lo, c); hi = max(hi, c) }
                    for (k in floatArrayOf(-13f, 13f)) { val c = at(0f, k); if (c == back) continue; val b = lum(c); val best = max(ratio(hi, b), ratio(lo, b)); all += best; if (best < 3) { poor += Triple(best, c, "${rope.a.key}-${rope.b.key}"); if (a.size > 1) println("  %s-%s at %d%% %.2f on %06X, rope %.2f to %.2f, beside %.3f, off %.1f, %s".format(rope.a.key, rope.b.key, i * 100 / 40, best, c, lo, hi, b, off, st.scene.sky(st.run.leg))) } }
                } }
        }
        all.sort(); if (all.isEmpty()) { println("$id: no ropes"); continue }
        println("$id: ${seen.size} ropes, ${all.size} places ($missed missed): least %.1f, a tenth under %.1f, middle %.1f, %d%% under 3".format(all[0], all[all.size / 10], all[all.size / 2], poor.size * 100 / all.size) +
            poor.groupBy { it.second }.entries.sortedByDescending { it.value.size }.take(3).joinToString("") { (c, l) -> "; %06X %d x, %.1f, %s".format(c, l.size, l.minOf { it.first }, l.groupBy { it.third }.maxByOrNull { it.value.size }!!.key) })
        println(Bands.of(Pages.all.first { it.level.id == id }.level, Massif(Pages.all.first { it.level.id == id }.level)))
    }
}
