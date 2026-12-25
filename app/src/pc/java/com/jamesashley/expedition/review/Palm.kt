@file:JvmName("PalmKt")
package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

/** In every expedition, as a simulated newcomer plays it: the first three times the hand of light is up, a hand of the player's comes to what it shows. Is it gone, and how fast? And back when that hand has left? */
private fun near(id: Int) {
    val page = Pages.all.first { it.level.id == id }; val rock = com.jamesashley.expedition.terrain.Massif(page.level); val st = Stage(page, rock, com.jamesashley.expedition.sim.Base.Top); val root = Entity(); val e = FOOT + P3(0f, .45f, .75f)
    val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(e.x, e.y, e.z); val view = PeakView(ctx, root); PeakLive.atOnce = true; val dt = 1 / 60f; val run = st.run
    runBlocking { view.build(run, rock, com.jamesashley.expedition.sim.Stand(FOOT, 0f, com.jamesashley.expedition.sim.Base.Top)); view.finish() }; while (!view.risen) { Hold.reset(); view.draw(run, emptyList(), dt, 1f) }
    fun <T> look(o: Any, n: String): T { val f = o.javaClass.getDeclaredField(n); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return f.get(o) as T }
    val live: PeakLive = look(view, "live"); fun up(): Boolean { val g = live.guide ?: return false; return look<Entity>(g, "hand").components.t.p.y > -10f }
    fun frame() { Hold.reset(); view.draw(run, emptyList(), dt, 1f) }; var done = 0; val said = StringBuilder(); var last: P3? = null
    st.meet(Learnt(), false, 1, 420f) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); Hold.reset(); view.draw(run, b.fresh, b.dt, 1f); val q = run.cue
        if (done < 3 && q != null && q.strength > 0f && up() && last.let { it == null || it.to(q.at) > .05f }) { last = q.at; done++; val h = ctx.poses[1]; val act: Act = look(live.guide!!, "act"); val place = if (act == Act.Bring) q.to!! else q.at
            h.tracked = true; h.indexTip = Vector3(place.x + .05f, place.y - .05f, place.z + .06f); var n = 0; while (up() && n < 300) { frame(); n++ }; var m = 0; repeat(60) { frame(); if (up()) m++ }
            h.tracked = false; h.indexTip = null; var k = 0; while (!up() && k < 300) { frame(); k++ }; said.append(" $act gone after ${"%.2f".format(n * dt)} s, seen in $m of the next 60 frames, back after ${"%.2f".format(k * dt)} s;") } }
    println("$id:$said"); view.dispose()
}

/**
 * The open palm of the opening, on a dark blanket and on a white table: PalmKt <to.png> [tour]. The seconds count from the frame in which the camp stands and wants a hand;
 * the hand's meshes are made in the same frames as in the game, a few frames apart, with [tour] while the six look round the room before.
 */
fun main(a: Array<String>) {
    if (a[0] == "near") { for (id in 1..8) near(id); return }
    Guide.warmed(); val e = FOOT + P3(0f, .45f, .75f); val shots = ArrayList<Pair<String, BufferedImage>>(); val page = Pages.all[0]; val dt = 1 / 60f
    for ((name, cloth) in listOf("dark blanket" to 0x2C4340, "white table" to 0xECE9E3)) {
        val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eyeHeight = e.y; ctx.eye = Vector3(e.x, e.y, e.z); val camp = CampView(ctx, root); runBlocking { camp.build(page.level.sky, page.level) }
        val tent = FOOT + P3(-.02f, .22f, .20f); var t = 0f; if ("tour" in a) repeat(180) { Hold.reset(); camp.scout(dt, P3(0f, -.2f, -1f), null, false, 1f) }
        for (s in listOf(.1f, .25f, .5f, 1f, 2f, 2.6f)) {
            while (t < s) { Hold.reset(); camp.draw(tent, false, false, null, dt, 1f, showPalm = tent - P3(0f, .06f, 0f)); t += dt }
            val r = Raster(560, 480); r.start(Eye(e, tent + P3(.03f, -.02f, 0f), 50f), 0x9A968E); val y = FOOT.y; val c = floatArrayOf(-2f, .9f, 2f, .9f, 2f, -.6f, -2f, -.6f)
            for (h in 0..1) { val k = if (h == 0) intArrayOf(0, 1, 2) else intArrayOf(0, 2, 3); r.tri(FOOT.x + c[k[0] * 2], y, FOOT.z + c[k[0] * 2 + 1].coerceAtMost(.35f), FOOT.x + c[k[1] * 2], y, FOOT.z + c[k[1] * 2 + 1].coerceAtMost(.35f), FOOT.x + c[k[2] * 2], y, FOOT.z + c[k[2] * 2 + 1].coerceAtMost(.35f), cloth, true) }
            paintAll(root, r); val im = BufferedImage(560, 480, 1); r.into(im, 0, 0); shots += "$name, %.2f s".format(s) to im
        }
    }
    val im = BufferedImage(560 * 6, 506 * 2, 1); val g = im.createGraphics(); g.font = java.awt.Font("Arial", 1, 20); for ((i, p) in shots.withIndex()) { g.drawImage(p.second, i % 6 * 560, i / 6 * 506 + 26, null); g.drawString(p.first, i % 6 * 560 + 8, i / 6 * 506 + 20) }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
