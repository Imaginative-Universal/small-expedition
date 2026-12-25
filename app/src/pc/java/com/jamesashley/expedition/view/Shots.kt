package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.Mitts
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.platform.Joint
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File

/** The change of sky of level [args 1] at its leg [args 2], frame by frame; or "hand": the autoplay's hand from behind. */
fun main(a: Array<String>) {
    val w = 796; val h = 600; val r = Raster(w, h)
    if (a[1] == "hand") {
        val jp = arrayOfNulls<Vector3>(52); val o = 26
        fun at(j: Int, x: Float, y: Float, z: Float) { jp[o + j] = Vector3(x, y, z) }
        at(Joint.WRIST, 0f, 0f, 0f); at(Joint.PALM, 0f, 0f, -.05f)
        for (f in 0..3) { val x = -.024f + .016f * f; at(Joint.meta(f), x * .7f, 0f, -.03f); at(Joint.prox(f), x, .002f, -.085f); at(Joint.prox(f) + 1, x * 1.1f, -.006f, -.122f); at(Joint.prox(f) + 2, x * 1.1f, -.022f, -.140f); at(Joint.tip(f), x * 1.1f, -.036f, -.146f) }
        at(Joint.THUMB_META, -.022f, -.004f, -.025f); at(Joint.THUMB_PROX, -.040f, -.012f, -.055f); at(Joint.THUMB_DIST, -.042f, -.022f, -.085f); at(Joint.THUMB_TIP, -.036f, -.030f, -.108f)
        val im = BufferedImage(w * 3, h, 1); val eyes = listOf(P3(-.05f, .25f, .33f), P3(.0f, .08f, .30f), P3(-.30f, .10f, -.02f))
        for ((i, e) in eyes.withIndex()) { r.start(Eye(e, P3(0f, 0f, -.04f), 40f), 0xA7A096); var n = 0; val pen = Pen { p, c -> n++; val k = Ink.pack(c[0], c[1], c[2]); r.tri(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], k, true); r.tri(p[0], p[1], p[2], p[6], p[7], p[8], p[9], p[10], p[11], k, true) }; Mitts.hand(pen, jp, 1); if (i == 0) println("$n quads a hand"); r.into(im, i * w, 0) }
        javax.imageio.ImageIO.write(im, "png", File(a[0])); return
    }
    if (a[1] == "seat") {
        // Every expedition from the chair, the mountain just risen: eight pictures.
        val im = BufferedImage(w * 4, h * 2, 1)
        for (id in 1..8) { var done = false
            playThrough(id, 0f) { st, _, root, _, _ -> if (!done && st.run.time > 1.5f) { done = true; r.start(st.scene.chair(FOOT + P3(0f, .45f, .75f), w.toFloat() / h), 0xA7A096); paintAll(root, r); r.into(im, (id - 1) % 4 * w, (id - 1) / 4 * h) } } }
        javax.imageio.ImageIO.write(im, "png", File(a[0])); return
    }
    if (a[1] == "load") { if (a.size > 2) Class.forName("com.jamesashley.expedition.view.Thrift").let { c -> c.getMethod("set", Boolean::class.java, String::class.java).invoke(c.getField("INSTANCE").get(null), true, "test") }
        for (id in 1..8) { var most = 0; var at = 0f; var sum = 0L; var n = 0; com.pico.spatial.core.ecs.resource.sentBytes = 0; val by = com.pico.spatial.core.ecs.resource.sentBy; by.clear(); val mean = HashMap<String, Long>(); var top = ""; val calls = com.pico.spatial.core.ecs.resource.sentCalls; var quiet = 0; val all = ArrayList<Int>()
            playThrough(id, 2f) { st, _, _, _, _ -> val b = com.pico.spatial.core.ecs.resource.sentBytes; com.pico.spatial.core.ecs.resource.sentBytes = 0; if (n++ == 0) calls.clear() else { sum += b; all.add(b); if (b == 0) quiet++; if (b > most) { most = b; at = st.run.time; top = by.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value / 1024}" } }; for ((k, x) in by) mean[k] = (mean[k] ?: 0L) + x }; by.clear() }
            all.sort(); println("$id: %.2f uploads a frame, half of the frames under ${all[all.size / 2] / 1024} KB, 95%% under ${all[all.size * 95 / 100] / 1024}; ".format(calls.values.sum() / (n - 1f)) + calls.entries.joinToString { "${it.key} in %.0f%%".format(100f * it.value / (n - 1)) }); println("$id: at most ${most / 1024} KB a frame (at %.1f s), ${sum / n / 1024} KB on average".format(at) + "; worst: $top; average: " + mean.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value / n / 1024}" }) }
        return
    }
    if (a[1] == "pull") {
        val im = BufferedImage(w * 4, h * 2, 1); var n = 0
        for (id in intArrayOf(1, 4, 5, 8)) { var k = 0; var held = 0f; var last = -9f
            playThrough(id, 0f) { st, b, root, _, _ -> val p = st.run.pull; held = if (p != null) held + b.dt else 0f
                if (k < 2 && p != null && held > .5f && st.run.time - last > 6f) { last = st.run.time; k++
                    r.start(st.scene.chair(FOOT + P3(0f, .45f, .75f), w.toFloat() / h), 0xA7A096); paintAll(root, r); r.into(im, n % 4 * w, n / 4 * h); n++ } } }
        javax.imageio.ImageIO.write(im, "png", File(a[0])); return
    }
    val leg = a[2].toInt(); val at = listOf(.05f, .6f, 1.1f, 1.7f, 2.3f, 2.9f, 3.5f, 4.1f, 4.7f); val im = BufferedImage(w * 3, h * 3, 1); var n = 0; var since = -1f
    playThrough(a[1].toInt(), 0f) { st, b, root, _, _ ->
        if (st.run.leg < leg || n >= 9) return@playThrough
        since = if (since < 0) 0f else since + b.dt; if (since < at[n]) return@playThrough
        r.start(st.scene.chair(FOOT + P3(0f, .45f, .75f), w.toFloat() / h), 0xA7A096); paintAll(root, r); r.into(im, n % 3 * w, n / 3 * h); n++
    }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
