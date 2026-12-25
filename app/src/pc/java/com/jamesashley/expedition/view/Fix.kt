@file:JvmName("FixKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.view.*
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.max
/** args: png level seconds,... [w]: the level from the chair at those seconds of its run (over 100: that much after the end less 100), and what did not fit into the meshes. */
fun main(a: Array<String>) {
    val at = a[2].split(',').map { it.toFloat() }; val w = a.getOrNull(3)?.toInt() ?: 760; val h = w * 5 / 6; val got = ArrayList<BufferedImage>(); var i = 0; var pv: PeakView? = null; val r = Raster(w, h); var most = 0
    fun f(v: PeakView, n: String): Any? { val x = PeakView::class.java.getDeclaredField(n); x.isAccessible = true; return x.get(v) }
    class Out : RuntimeException()
    try { playThrough(a[1].toInt(), 14f) { st, _, root, view, over -> pv = view; val t = if (over < 0f) st.run.time else 100f + over; most = max(most, (f(view, "moving") as Slim).count)
        if (i < at.size && t >= at[i] && (at[i] < 100f || over >= 0f)) { i++; r.start(if (a.size > 4) Eye(FOOT + com.jamesashley.expedition.sim.P3(.10f, .50f, 1.05f), FOOT + com.jamesashley.expedition.sim.P3(0f, .37f, 0f), a[4].toFloat()) else st.scene.chair(FOOT + com.jamesashley.expedition.sim.P3(0f, .45f, .75f), w.toFloat() / h), 0xC4BCB0); paintAll(root, r); val im = BufferedImage(w, h, 1); r.into(im, 0, 0); got += im; if (i == at.size) throw Out() } } } catch (e: Out) {}
    val n = minOf(3, got.size); val o = BufferedImage(w * n, h * ((got.size + n - 1) / n), 1); val g = o.createGraphics(); for ((k, im) in got.withIndex()) g.drawImage(im, k % n * w, k / n * h, null); javax.imageio.ImageIO.write(o, "png", File(a[0]))
    val v = pv!!; println("level ${a[1]}: still ${(f(v, "still") as Slim).count} quads, ${(f(v, "still") as Slim).lost} lost; moving at most $most, ${(f(v, "moving") as Slim).lost} lost; pool ${(f(v, "patch") as Slim?)?.count} quads")
}
