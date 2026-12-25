@file:JvmName("LitKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
/** args: png levels: the light on the find 1.6, 2.4 and 3.4 s after the end, near, from the chair's side. */
fun main(a: Array<String>) {
    val ids = a[1].split(',').map { it.toInt() }; val w = 560; val h = 480; val o = BufferedImage(w * 3, h * ids.size, 1); val r = Raster(w, h); val at = floatArrayOf(2.0f, 2.9f, 3.7f); class Out : RuntimeException()
    for ((n, id) in ids.withIndex()) { var i = 0
        try { playThrough(id, 9f) { st, _, root, _, over -> if (i < 3 && over >= at[i]) { val p = st.run.climbers.filter { it.state != ClimberState.Tent }.map { it.at }.let { l -> l.fold(P3.ZERO) { s, q -> s + q } * (1f / l.size) }; val eye = FOOT + P3(0f, .45f, .75f)
            r.start(Eye(p + (eye - p).unit() * .42f, p + P3(0f, .045f, 0f), 34f), 0xA8A196); paintAll(root, r); val im = BufferedImage(w, h, 1); r.into(im, 0, 0); o.createGraphics().drawImage(im, i * w, n * h, null); if (++i == 3) throw Out() } } } catch (e: Out) {} }
    javax.imageio.ImageIO.write(o, "png", java.io.File(a[0]))
}
