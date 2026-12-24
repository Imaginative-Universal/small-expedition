@file:JvmName("ChangeKt")

package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.math.*
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

/**
 * "leave" n [Base]: the mountain of expedition n rising (above) and, after its end, sinking (below), 0.45 s as the game does it.
 * "gust" n: calm, the warning and the blow, from the chair.
 */
fun main(a: Array<String>) {
    val w = 640; val h = 560; val r = Raster(w, h); val id = a[2].toInt(); val dt = 1 / 60f; val eye = FOOT + P3(0f, .45f, .75f)
    if (a[1] == "gust") {
        val im = BufferedImage(w * 3, h * 2, 1); var n = 0; var was = GustStage.None; var since = 0f; var shot = false; var most = 0; com.pico.spatial.core.ecs.resource.sentBytes = 0
        playThrough(id, 0f) { st, b, root, _, _ -> val b0 = com.pico.spatial.core.ecs.resource.sentBytes; com.pico.spatial.core.ecs.resource.sentBytes = 0; val g = st.run.gust; if (st.run.time > 2f) most = maxOf(most, b0)
            if (g.stage != was) { was = g.stage; since = 0f; shot = false } else since += b.dt
            val due = when (g.stage) { GustStage.None -> since > 1f && n % 3 == 0; GustStage.Warn -> since > 2.2f && n % 3 == 1; GustStage.Blow -> since > 1.2f && n % 3 == 2 }
            if (due && !shot && n < 6 && st.run.leg > 0) { shot = true; r.start(st.scene.chair(eye, w.toFloat() / h), 0xD8D4CC); paintAll(root, r); r.into(im, n % 3 * w, n / 3 * h); n++ } }
        javax.imageio.ImageIO.write(im, "png", File(a[0])); println("gust $id: $n pictures, at most ${most / 1024} KB a frame"); return
    }
    if (a[1] == "edge") {
        // A table that ends under the front of the foot and at its right: above rising, below done, sinking, and from under the edge.
        val rim = floatArrayOf(-.6f, -.45f, .27f, -.45f, .27f, .17f, -.6f, .17f); val im = BufferedImage(w * 3, h * 2, 1); var n = 0; val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
        val board = com.jamesashley.expedition.view.bake("table") { p -> p.shade = false; p.frame(0f, 0f, 0f, 0f, 1f, 1f); p.color(.10f, .07f, .05f); val t = FOOT; p.quad(t.x - .6f, t.y - .002f, t.z - .45f, t.x + .27f, t.y - .002f, t.z - .45f, t.x + .27f, t.y - .002f, t.z + .17f, t.x - .6f, t.y - .002f, t.z + .17f, 0f, 1f, 0f); p.color(.05f, .035f, .025f); p.quad(t.x - .6f, t.y - .03f, t.z + .17f, t.x + .27f, t.y - .03f, t.z + .17f, t.x + .27f, t.y - .002f, t.z + .17f, t.x - .6f, t.y - .002f, t.z + .17f, 0f, 0f, 1f); p.quad(t.x + .27f, t.y - .03f, t.z + .17f, t.x + .27f, t.y - .03f, t.z - .45f, t.x + .27f, t.y - .002f, t.z - .45f, t.x + .27f, t.y - .002f, t.z + .17f, 1f, 0f, 0f) }
        root.addChild(ModelEntity(board, com.jamesashley.expedition.kit.scene.flat()))
        val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, Stand(FOOT, 0f, Base.Top), rock.standing(com.jamesashley.expedition.terrain.Tabletop(rim))); view.finish() }; var t = 0f
        fun shot(e: P3) { r.start(Eye(e, FOOT + P3(0f, .17f, 0f), 66f), 0xA7A096); paintAll(root, r); r.into(im, n % 3 * w, n / 3 * h); n++ }
        for (at in listOf(.3f, .9f, 3.4f)) { while (t < at) { t += dt; view.draw(st.run, emptyList(), dt, (t / .45f).coerceAtMost(1f)) }; shot(eye) }
        shot(FOOT + P3(.5f, .02f, .8f)); var fade = 1f; repeat(14) { fade -= dt / .45f; view.draw(st.run, emptyList(), dt, fade) }; shot(eye); repeat(7) { fade -= dt / .45f; view.draw(st.run, emptyList(), dt, fade) }; shot(eye)
        javax.imageio.ImageIO.write(im, "png", File(a[0])); return
    }
    val on = Base.valueOf(a.getOrElse(3) { "Top" }); val im = BufferedImage(w * 5, h * 2, 1); var n = 0
    fun shot(root: Entity) { r.start(Eye(eye, FOOT + P3(0f, .27f, 0f), 66f), 0xA7A096); paintAll(root, r); r.into(im, n % 5 * w, n / 5 * h); n++ }
    val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, on); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
    val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, Stand(FOOT, 0f, on)); view.finish() }; var t = 0f
    for (at in listOf(.4f, .8f, 1.3f, 1.8f, 2.4f)) { while (t < at) { t += dt; view.draw(st.run, emptyList(), dt, (t / .45f).coerceAtMost(1f)) }; shot(root) }
    repeat(120) { view.draw(st.run, emptyList(), dt, 1f) }
    st.play(false, Skill.careful, 1) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); view.draw(st.run, b.fresh, b.dt, 1f) }
    var fade = 1f; ctx.eye = Vector3(eye.x, eye.y, eye.z); var k = 0
    for (at in listOf(1, 7, 13, 19, 25)) { while (k < at) { k++; fade = (fade - dt / .45f).coerceAtLeast(0f); view.draw(st.run, emptyList(), dt, fade) }; shot(root) }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
