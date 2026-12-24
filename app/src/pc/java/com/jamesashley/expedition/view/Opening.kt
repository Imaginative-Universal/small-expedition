@file:JvmName("OpeningKt")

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

/**
 * The first ten seconds, two pictures a second: the title, Begin at 2.0 s, the tent carried from 2.9 s and put down at 4.5 s, the
 * mountain from 6.0 s. Chapters fade 0.45 s each way as the kit does it. The panels are not drawn; the title is seen from where one stands, the rest from the chair.
 */
fun main(a: Array<String>) = runBlocking<Unit> {
    val w = 640; val h = 560; val im = BufferedImage(w * 5, h * 4, 1); val r = Raster(w, h); val dt = 1 / 60f; var n = 0; var t = 0f; var took = false; val fadeIn = .45f
    val seat = FOOT + P3(0f, .45f, .75f); val eye = Eye(seat, FOOT + P3(0f, .24f, 0f), 66f)
    fun shot(root: Entity) { r.start(eye, 0x9A938A); paintAll(root, r); r.into(im, n % 5 * w, n / 5 * h); n++ }
    fun due() = n < 20 && t >= n * .5f - 1e-4f
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.scope = this; ctx.eye = Vector3(seat.x, seat.y, seat.z); val page = Pages.all[0]; val s = Stand(FOOT, 0f, Base.Top); val between = Between(ctx); between.build(); var most = 0
    val r1 = Entity(); root.addChild(r1); val title = TitleView(ctx, r1); title.outlives = a.size < 2; title.build(); delay(1200)
    // The gap: the old chapter is closed at 2.45 s, the camp is built by 2.6 s.
    while (t < 2.6f) { val f = if (t < 2f) (t / fadeIn).coerceAtMost(1f) else (1f - (t - 2f) / fadeIn).coerceAtLeast(0f); if (t < 2.45f) title.draw(dt, f) else { if (!took) { took = true; if (title.outlives) between.take(title) else title.dispose() }; between.draw(dt) }; if (due()) shot(root); t += dt }
    val own = Entity(); root.addChild(own); val camp = CampView(ctx, own); camp.build(page.level.sky, page.level); val from = FOOT + P3(-.12f, .22f, .35f); val t0 = t; between.end()
    while (t < 6f) { com.pico.spatial.core.ecs.resource.sentBytes = 0; between.draw(dt); val f = ((t - t0) / fadeIn).coerceAtMost(1f); val put = t >= 4.5f; val k = ((t - 3.2f) / 1.2f).coerceIn(0f, 1f); val at = from + (FOOT + P3(0f, .03f, 0f) - from) * (k * k * (3 - 2 * k))
        val out = if (t > 5.55f) (1f - (t - 5.55f) / fadeIn).coerceAtLeast(0f) else f
        camp.draw(at, !put && t > 2.9f, true, if (!put && t > 3.2f) s else null, dt, out, placed = if (put) s else null, camp = page.level.camp); if (t < 3.2f) most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes); if (due()) shot(root); t += dt }
    between.take(camp); val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val view = PeakView(ctx, root); view.build(st.run, rock, s); view.finish(); var met = false; val from2 = t
    while (n < 20) { between.draw(dt); view.draw(st.run, emptyList(), dt, ((t - from2) / fadeIn).coerceAtMost(1f)); if (!met) { met = true; between.end() }; if (due()) shot(root); t += dt }
    println("title and camp together at most ${most / 1024} KB a frame")
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
