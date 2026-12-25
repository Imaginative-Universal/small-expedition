@file:JvmName("AheadKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Tabletop
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import kotlinx.coroutines.*

/** A mountain prepared before its place was known against one built there at once: the same picture? And how many pieces were kept. Logs are printed. */
fun main(a: Array<String>) = runBlocking<Unit> {
    val w = 700; val h = 560; val ids = a.getOrElse(0) { "1,2,3,4,5,6,7,8" }.split(',').map { it.toInt() }
    for (id in ids) { val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level)
        for (way in arrayOf("Top whole", "Top edge", "Cloud", "Wall")) {
            val on = Base.valueOf(way.substringBefore(' ')); val yaw = -0.5f; val s = Stand(FOOT, yaw, on)
            val table = if (way == "Top edge") Tabletop(listOf(floatArrayOf(-2f, -2f), floatArrayOf(2f, -2f), floatArrayOf(2f, 0.13f), floatArrayOf(-2f, 0.13f)).flatMap { it.toList() }.toFloatArray()) else if (on == Base.Top) Tabletop(floatArrayOf(-2f, -2f, 2f, -2f, 2f, 2f, -2f, 2f)) else null
            val standing = if (on == Base.Top) rock.standing(table) else null
            val shots = List(2) { ahead ->
                val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.scope = this; val seat = FOOT + P3(0f, .45f, .75f); ctx.eye = Vector3(seat.x, seat.y, seat.z)
                val view = PeakView(ctx, root); val run = Trek(page.level.placed(s.foot, s.yaw), rock.placed(s, com.jamesashley.expedition.sim.NoSurfaces), seat); var t0 = System.nanoTime()
                if (ahead == 1) { view.prepare(rock, Base.Top); t0 = System.nanoTime() }
                view.stand(run, rock, s, standing, table); val ms = (System.nanoTime() - t0) / 1000000; view.finish()
                val im = BufferedImage(w, h, 1); val r = Raster(w, h); for (i in 0..330) view.draw(run, emptyList(), 1 / 60f, 1f)
                r.start(Eye(seat, FOOT + P3(0f, .2f, 0f), 60f), 0x9A938A); paintAll(root, r); r.into(im, 0, 0); if (a.size > 1) javax.imageio.ImageIO.write(im, "png", java.io.File(a[1] + "-$id-${way.replace(' ', '-')}-$ahead.png")); view.dispose(); im to ms }
            var n = 0; for (y in 0 until h) for (x in 0 until w) if (shots[0].first.getRGB(x, y) != shots[1].first.getRGB(x, y)) n++
            println("AHEAD $id $way: $n of ${w * h} pixels differ; stand ${shots[0].second} ms at once, ${shots[1].second} ms prepared")
        } }
}
