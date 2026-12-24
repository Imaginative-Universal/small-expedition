@file:JvmName("WaitsKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.*

/** The six at their tent while the mountain is made: put down at 0 s, the mountain there at 4.0 s; seen from the chair, but near. */
fun main(a: Array<String>) = runBlocking<Unit> {
    val w = 640; val h = 420; val n = 12; val im = BufferedImage(w * 4, h * 3, 1); val r = Raster(w, h); val dt = 1 / 60f; val page = Pages.all[0]; val s = Stand(FOOT, 0f, Base.Top); val seat = FOOT + P3(0f, .45f, .75f)
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.scope = this; ctx.eye = Vector3(seat.x, seat.y, seat.z); val between = Between(ctx); between.build(); val at = page.level.camp.at + FOOT; val eye = Eye(seat + (at - seat) * .35f, at + P3(.05f, .05f, 0f), 44f)
    val own = Entity(); root.addChild(own); val camp = CampView(ctx, own); camp.build(page.level.sky, page.level); val times = floatArrayOf(.9f, 1.4f, 1.7f, 2.0f, 2.2f, 2.6f, 3.2f, 3.9f, 4.15f, 4.35f, 4.6f, 5.0f); var i = 0; var t = -.5f; var took = false
    val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val view = PeakView(ctx, root); var built = false; val put = FOOT + P3(0f, .03f, 0f); var met = false
    while (i < n) { t += dt; between.draw(dt)
        if (t < 4f) camp.draw(put, t < 0f, true, s, dt, 1f, placed = if (t >= 0f) s else null, camp = page.level.camp)
        else { if (!built) { built = true; between.take(camp); view.build(st.run, rock, s); view.finish() }; view.draw(st.run, emptyList(), dt, 1f); if (!met) { met = true; between.end() } }
        if (t >= times[i]) { r.start(eye, 0x9A938A); paintAll(root, r); r.into(im, i % 4 * w, i / 4 * h); i++ } }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
