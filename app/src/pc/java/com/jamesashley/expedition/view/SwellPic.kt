@file:JvmName("SwellPicKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import kotlinx.coroutines.runBlocking
/** The wait: the tent is put down and the mountain comes 6 s later; on a table and on a cloud. Seconds since set-down; the last three are of the rise. */
fun main(a: Array<String>) {
    val w = 520; val h = 420; val r = Raster(w, h); val at = floatArrayOf(.5f, 1f, 2f, 3.6f, 4.5f, 5.9f, 6.5f, 6.9f, 7.4f); val im = BufferedImage(w * 5, h * 4, 1); val seat = FOOT + P3(0f, .45f, .75f); val page = Pages.all.first { it.level.id == a[1].toInt() }
    for ((row, on) in listOf(Base.Top, Base.Cloud).withIndex()) { val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(seat.x, seat.y, seat.z); val s = Stand(FOOT, 0f, on); val l = page.level
        val between = Between(ctx); between.build(); val own = Entity(); root.addChild(own); val camp = CampView(ctx, own); runBlocking { camp.build(l.sky, l) }; val tent = FOOT + P3(l.camp.at.x, .07f, l.camp.at.z)
        repeat(60) { camp.draw(tent, true, false, s, 1 / 60f, 1f, camp = l.camp) }; var view: PeakView? = null; var st: Stage? = null; var t = 0f; var n = 0
        while (n < at.size) { t += 1 / 60f
            if (t < 6f) camp.draw(tent, false, false, s, 1 / 60f, 1f, placed = s, camp = l.camp) else { if (view == null) { between.take(camp); val rock = Massif(l); st = Stage(page, rock, on); view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, s); view.finish() } }; between.draw(1 / 60f); view.draw(st!!.run, emptyList(), 1 / 60f, 1f) }
            if (t >= at[n]) { r.start(Eye(seat, FOOT + P3(-.02f, .14f, 0f), 58f), 0x8A8078); paintAll(root, r); r.into(im, n % 5 * w, (row * 2 + n / 5) * h); n++ } } }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0]))
}
