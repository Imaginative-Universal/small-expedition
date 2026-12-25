@file:JvmName("AlikeKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
import java.io.File

/**
 * Two versions of the view, frame for frame. args: folder, "keep" or "compare", levels. "keep" writes every 37th frame of a careful climb and the one before
 * it, 20 pixels to a degree; "compare" draws the same frames with the version compiled now and says how many pixels differ, beside how many differ from one frame to the next anyway.
 */
fun main(a: Array<String>) {
    com.pico.spatial.core.ecs.resource.weigh = false
    val w = 1000; val h = 900; val r = Raster(w, h); val eye = FOOT + P3(0f, .45f, .75f); val dir = File(a[0]); dir.mkdirs(); val keep = a[1] == "keep"
    fun load(f: File) = javax.imageio.ImageIO.read(f)
    fun off(p: BufferedImage, q: BufferedImage): Int { var n = 0; for (y in 0 until h) for (x in 0 until w) { val c = p.getRGB(x, y); val d = q.getRGB(x, y); if (maxOf(kotlin.math.abs((c shr 16 and 255) - (d shr 16 and 255)), kotlin.math.abs((c shr 8 and 255) - (d shr 8 and 255)), kotlin.math.abs((c and 255) - (d and 255))) > 12) n++ }; return n }
    for (id in a[2].split(',').map { it.toInt() }) { var f = 0; var same = 0; var n = 0; var sum = 0L; var base = 0L; var most = 0; var where = 0
        playThrough(id, 1f) { _, _, root, _, _ -> f++; val at = f % 37; if (at == 0 || keep && at == 36) { val im = BufferedImage(w, h, 1); r.start(Eye(eye, FOOT + P3(0f, .28f, 0f), 50f), 0x8A8078); paintAll(root, r); r.into(im, 0, 0)
            if (keep) javax.imageio.ImageIO.write(im, "png", File(dir, "$id-$f.png")) else { val d = off(im, load(File(dir, "$id-$f.png"))); n++; sum += d; if (d == 0) same++; if (d > most) { most = d; where = f; javax.imageio.ImageIO.write(im, "png", File(dir, "$id-worst.png")) }; base += off(load(File(dir, "$id-$f.png")), load(File(dir, "$id-${f - 1}.png"))) } } }
        if (!keep) println("$id: $n frames, $same alike to the pixel; differ on average ${sum / n} of ${w * h} pixels (%.3f%%), at most $most in frame $where; one frame to the next in the old version ${base / n}".format(100.0 * sum / n / w / h)) }
}
