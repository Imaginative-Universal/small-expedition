@file:JvmName("IcePicKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
import java.io.File

/** <picture> 6: an ice ledge at each of its jumps and as it goes, near and from the chair. <picture> 7: the haul's knob, the same. */
fun main(a: Array<String>) {
    val id = a[1].toInt(); val w = 560; val h = 500; val r = Raster(w, h); val seat = FOOT + P3(0f, .45f, .75f); val pics = ArrayList<BufferedImage>(); var step = 0f; var since = 0f; var at: P3? = null; var due = 0; var most = 0; val falls = listOf(.12f, .35f, .6f)
    playThrough(id, 0f) { st, b, root, view, _ -> val run = st.run; val sent = com.pico.spatial.core.ecs.resource.sentBytes; com.pico.spatial.core.ecs.resource.sentBytes = 0; if (run.time > 2f) most = maxOf(most, sent); since += b.dt
        fun shot(p: P3, what: String) { val k = BufferedImage(w, h * 2, 1); for ((i, e) in listOf(Eye(p + (seat - p).unit() * .34f, p, 46f), Eye(seat, FOOT + P3(0f, .30f, 0f), 66f)).withIndex()) { r.start(e, 0xB5ADA2); paintAll(root, r); r.into(k, 0, i * h) }
            k.createGraphics().apply { color = java.awt.Color.BLACK; font = java.awt.Font("Arial", 1, 18); drawString(what, 8, 22) }; pics += k }
        if (id == 6) { if (due == 0 && run.time > 1f) { due = 1; val p = run.anchors.filter { it.key.startsWith("ice") }.maxByOrNull { it.at.z }!!; val l = p as Ledge
                fun on(sec: Float) { var t = 0f; while (t < sec - 1e-4f) { t += 1 / 60f; view.draw(run, emptyList(), 1 / 60f, 1f) } }
                for (c in listOf(.1f, .4f, .75f)) { l.crack = c; on(.4f); shot(p.at, "crack %.2f".format(c)) }
                l.crack = 1f; var t = 0f; for (f in falls) { on(f - t); t = f; shot(p.at, "gone %.2f s".format(f)) }; l.crack = 0f; on(1f) } }
        else { val k = run.basket; if (k != null && pics.size < 3 && run.time > 1f + 3f * pics.size) shot(k.handle, "knob") } }
    val im = BufferedImage(w * pics.size.coerceAtLeast(1), h * 2, 1); for ((i, p) in pics.withIndex()) im.createGraphics().drawImage(p, i * w, 0, null); javax.imageio.ImageIO.write(im, "png", File(a[0])); println("ice $id: ${pics.size} pictures, at most ${most / 1024} KB a frame")
}
