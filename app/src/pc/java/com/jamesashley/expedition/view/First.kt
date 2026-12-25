@file:JvmName("FirstKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import kotlinx.coroutines.runBlocking

/** What a player who does nothing sees of a level from the seat: 1, 5 and 10 s after the mountain stands. A row a level. args: file, levels. */
fun main(a: Array<String>) {
    val w = 640; val h = 560; val ids = a.getOrElse(1) { "2,3,4,5,6,7,8" }.split(',').map { it.toInt() }; val times = floatArrayOf(1f, 5f, 10f); val im = BufferedImage(w * 3, h * ids.size, 1); val r = Raster(w, h); val dt = 1 / 60f
    for ((row, id) in ids.withIndex()) { val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val s = Stand(FOOT, 0f, Base.Top); val seat = FOOT + P3(0f, .45f, .75f)
        val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(seat.x, seat.y, seat.z); val l = (FOOT + P3(0f, .28f, 0f) - seat).unit(); ctx.look = Vector3(l.x, l.y, l.z)
        val run = Trek(page.level.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), seat); val view = PeakView(ctx, root); runBlocking { view.build(run, rock, s); view.finish() }
        var t = 0f; var n = 0; val ev = ArrayList<Event>(); while (!view.risen) view.draw(run, emptyList(), dt, 1f)
        while (n < 3) { run.step(dt); ev.clear(); run.drain(ev); view.draw(run, ev, dt, 1f); t += dt; if (t >= times[n]) { r.start(Eye(seat, FOOT + P3(0f, .36f, 0f), 78f), 0x9A938A); paintAll(root, r); r.into(im, n * w, row * h); n++ } }
        view.dispose() }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0]))
}
