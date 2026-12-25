@file:JvmName("GloryKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
/** The light on the find: just before it, in it, and after it, from the chair, near. A row an expedition. args: file, levels. */
fun main(a: Array<String>) {
    val ids = a[1].split(',').map { it.toInt() }; val w = 560; val h = 440; val r = Raster(w, h); val im = BufferedImage(w * 4, h * ids.size, 1); val at = floatArrayOf(.25f, 1.0f, 2.5f, 3.6f)
    for ((row, id) in ids.withIndex()) { var n = 0; var said = false; var most = 0
        playThrough(id, 6f) { st, _, root, v, over -> if (over < 0f) return@playThrough; val t = v.cast.sceneT; if (!said && v.cast.scene > 0) { said = true; println("$id: scene ${v.cast.scene}, held ${v.cast.held.on}") }
            most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes); com.pico.spatial.core.ecs.resource.sentBytes = 0
            if (n < 4 && v.cast.scene > 0 && t >= at[n]) { val eye = FOOT + P3(0f, .45f, .75f); val f = v.cast.shown ?: v.cast.held.let { if (it.on) P3(it.x, it.y, it.z) else v.cast.figures[6].let { q -> P3(q.x, q.y, q.z) } }; r.start(Eye(eye, f + P3(0f, .01f, 0f), 26f), 0xA7A096); paintAll(root, r); r.into(im, n * w, row * h); n++ } }
        println("$id: $n pictures, at most ${most / 1024} KB a frame") }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0]))
}
