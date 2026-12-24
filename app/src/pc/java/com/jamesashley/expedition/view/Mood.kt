@file:JvmName("MoodKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
import java.io.File

/** <picture> 5 | 8: from the chair. 5: the first seconds of the night, then as the look moves. 8: the storm, and each change of sky at 0.5, 1.2, 2.2 and 4 s. */
fun main(a: Array<String>) {
    val id = a[1].toInt(); val w = 760; val h = 700; val r = Raster(w, h); val pics = ArrayList<BufferedImage>(); var sky: Sky? = null; var since = 0f; var next = 0; var most = 0; var early = 0f
    val at5 = listOf(1f, 2.6f, 4.5f, 8f, 14f, 20f, 27f, 35f); val at8 = listOf(.5f, 1.2f, 2.2f, 4f)
    playThrough(id, 0f) { st, b, root, _, _ -> val run = st.run; val sent = com.pico.spatial.core.ecs.resource.sentBytes; com.pico.spatial.core.ecs.resource.sentBytes = 0; if (run.time > 2f) most = maxOf(most, sent)
        if (run.sky != sky) { sky = run.sky; since = 0f; next = 0 }; since += b.dt; early += b.dt
        val due = if (id == 5) at5 else at8
        if (next < due.size && since >= due[next]) { next++; r.start(Eye(FOOT + P3(0f, .45f, .75f), FOOT + P3(0f, if (id == 8) .42f else .30f, 0f), if (id == 8) 84f else 66f), 0xB5ADA2); paintAll(root, r); val im = BufferedImage(w, h, 1); r.into(im, 0, 0); im.createGraphics().apply { color = java.awt.Color.BLACK; font = java.awt.Font("Arial", 1, 20); drawString("$sky ${"%.1f".format(due[next - 1])} s", 10, 26) }; pics += im } }
    val n = 4; val im = BufferedImage(w * n, h * ((pics.size + n - 1) / n), 1); for ((i, p) in pics.withIndex()) im.createGraphics().drawImage(p, i % n * w, i / n * h, null)
    javax.imageio.ImageIO.write(im, "png", File(a[0])); println("mood $id: ${pics.size} pictures, at most ${most / 1024} KB a frame")
}
