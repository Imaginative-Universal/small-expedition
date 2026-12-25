@file:JvmName("ShadeStepsKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
/** The shadow at the foot in ten sheets, in two, and none ([Thrift]); on a light table. args: file. */
fun main(a: Array<String>) {
    val w = 760; val h = 420; val im = java.awt.image.BufferedImage(w * 3, h, 1); val r = Raster(w, h); val page = Pages.all.first { it.level.id == 1 }; val rock = Massif(page.level); val s = Stand(FOOT, 0f, Base.Top); val seat = FOOT + P3(0f, .45f, .75f)
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(seat.x, seat.y, seat.z); val run = Trek(page.level.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), seat); val view = PeakView(ctx, root); runBlocking { view.build(run, rock, s); view.finish() }
    repeat(200) { view.draw(run, emptyList(), 1 / 60f, 1f) }
    for (n in 0..2) { Thrift.to(n); view.draw(run, emptyList(), 1 / 60f, 1f); r.start(Eye(seat, FOOT + P3(0f, .05f, .05f), 66f), 0xC9C2B8); paintAll(root, r); r.into(im, n * w, 0) }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0]))
}
