@file:JvmName("LeanKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage

/** Fixed moments of a level from the chair: the storm, the line to the night, the night, the line to the morning; a picture each. args: file, level, [thrift]. */
fun main(a: Array<String>) {
    val w = 700; val h = 600; val r = Raster(w, h); val id = a[1].toInt(); val eye = FOOT + P3(0f, .45f, .75f); val im = BufferedImage(w * 5, h, 1); var n = 0; var frame = 0
    if (a.size > 2) Class.forName("com.jamesashley.expedition.view.Thrift").let { c -> c.getMethod("set", Boolean::class.java, String::class.java).invoke(c.getField("INSTANCE").get(null), true, "test") }
    val at = a.getOrElse(3) { "900,1500,1560,1900,3000" }.split(',').map { it.toInt() }
    playThrough(id, 0f) { _, _, root, _, _ -> frame++; if (n < 5 && frame == at[n]) { r.start(Eye(eye, FOOT + P3(0f, .28f, 0f), 60f), 0x8A8078); paintAll(root, r); r.into(im, n * w, 0); n++ } }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0]))
}
