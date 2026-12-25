@file:JvmName("TablePicKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Tabletop
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import kotlinx.coroutines.runBlocking
/** What the mountain does to a wooden table whose edge is in view, from the seat. args: file, "sun" | "gust" | "ice", level, "old" to leave the new things out. */
fun main(a: Array<String>) {
    val w = 760; val h = 520; val r = Raster(w, h); val id = a[2].toInt(); val rim = floatArrayOf(-.72f, -.42f, .62f, -.42f, .62f, .36f, -.72f, .36f); val im = BufferedImage(w * 3, h * 2, 1); var n = 0; val dt = 1 / 60f
    val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val table = Tabletop(rim, -.70f); val st = Stage(page, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); val seat = FOOT + P3(0f, .45f, .75f); ctx.eye = Vector3(seat.x, seat.y, seat.z)
    val board = bake("table") { p -> p.shade = false; p.frame(0f, 0f, 0f, 0f, 1f, 1f); val t = FOOT; val y = t.y - .002f; p.color(.36f, .24f, .14f); p.quad(t.x + rim[0], y, t.z + rim[1], t.x + rim[6], y, t.z + rim[7], t.x + rim[4], y, t.z + rim[5], t.x + rim[2], y, t.z + rim[3], 0f, 1f, 0f)
        p.color(.20f, .13f, .08f); p.quad(t.x + rim[6], y, t.z + rim[7], t.x + rim[6], y - .03f, t.z + rim[7], t.x + rim[4], y - .03f, t.z + rim[5], t.x + rim[4], y, t.z + rim[5], 0f, 0f, 1f) }
    root.addChild(ModelEntity(board, com.jamesashley.expedition.kit.scene.flat()))
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top), rock.standing(table), table); view.finish() }; var most = 0; com.pico.spatial.core.ecs.resource.sentBytes = 0
    fun shot() { if (n >= 6) return; r.start(Eye(seat, FOOT + P3(0f, .16f, .02f), 88f), 0x7C7670); paintAll(root, r); r.into(im, n % 3 * w, n / 3 * h); n++ }
    fun count() { most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes); com.pico.spatial.core.ecs.resource.sentBytes = 0 }
    if (a[1] == "sun") { var t = 0f; val ev = ArrayList<Event>(); for (at in listOf(1.2f, 3.5f, 10f, 20f, 30f, 46f)) { while (t < at) { t += dt; if (t > 3f) run.step(dt); ev.clear(); run.drain(ev); view.draw(run, ev, dt, 1f); count() }; shot() } }
    else { repeat(200) { view.draw(run, emptyList(), dt, 1f) }; com.pico.spatial.core.ecs.resource.sentBytes = 0; var was = GustStage.None; var since = -9f; var next = 0; val marks = if (a[1] == "gust") floatArrayOf(.3f, .9f, 1.6f, 2.4f, 3.6f, 5.5f) else floatArrayOf(.45f, .8f, 1.3f, 2.2f, 3.6f, 5f); val broken = HashSet<String>()
        st.play(false, Skill.careful, 1) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); view.draw(run, b.fresh, b.dt, 1f); count(); if (since >= 0f) since += b.dt
            if (a[1] == "gust") { val g = run.gust.stage; if (g != was) { if (g == GustStage.Blow && since < 0f) since = 0f; was = g } } else for (q in run.anchors) if (q.crack >= 1f && broken.add(q.key) && since < 0f) { since = 0f; println("ice ${q.key} at ${q.at}") }
            if (since >= 0f && next < marks.size && since >= marks[next]) { next++; shot() } } }
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0])); println("table ${a[1]} $id: $n pictures, at most ${most / 1024} KB a frame")
}
