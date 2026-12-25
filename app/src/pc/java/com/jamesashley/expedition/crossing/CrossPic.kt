package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.play.Camps
import com.jamesashley.expedition.play.Crossing
import com.jamesashley.expedition.play.Doing
import com.jamesashley.expedition.play.Flags
import com.jamesashley.expedition.play.Furniture
import com.jamesashley.expedition.play.PassageView
import com.jamesashley.expedition.play.Trail
import com.jamesashley.expedition.play.Ways
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.sim.Tuning
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.sentBy
import com.pico.spatial.core.ecs.resource.sentBytes
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.File

/**
 * The crossing after expedition 1 in the living room of RoomPic.kt, with what ships: the place from [Ways.pick], the course from [Crossing], drawn by [PassageView], one
 * mountain sinking and the next rising. `tools/studio/across-pic.sh cross`. Prints the kilobytes a frame of each part. By look and pinch; nobody's hand is drawn.
 */
fun main(a: Array<String>) {
    val w = 800; val h = 560; val room = LivingRoom(false); val r = Raster(w, h); val im = BufferedImage(w * 3, h * 3, 1); var n = 0; val dt = 1 / 72f; val eye = FOOT + P3(0f, .45f, .75f); val kb = LinkedHashMap<String, Int>(); var done = false
    try { playThrough(1, 3.4f) { stage, _, top, old, over -> if (over > 3.2f && !done) { done = true
        val ctx = SceneContext(android.content.Context(), top); ctx.eye = Vector3(eye.x, eye.y, eye.z); PeakView::class.java.getDeclaredField("ctx").let { f -> f.isAccessible = true; (f.get(old) as SceneContext).eye = ctx.eye }
        val f = Furniture(room.scan, emptyList(), eye); val flags = Flags(); flags.take(f); val l2 = Pages.all[1]
        val from = stage.run.anchors.filter { it.flag > 0 }.maxBy { it.at.y }.at + P3(0f, .12f, 0f)
        val way = Ways.pick(f, flags.all, from, FOOT, null, eye, P3(0f, -.3f, -1f), false, Camps.Asks(l2.level))!!; println("cross: flag ${way.flag.piece.said(eye)}; rope %.2f m; stands on ${way.stand.on}".format(way.length))
        val c = Crossing(way); var next: PeakView? = null; var ups = -1f; val v = PassageView(ctx, { old.cast.figures }, { old.crossed = true }, { (if (ups >= 0f) next else old)?.gave ?: 0 }, {}); check(runBlocking { v.build() }); val trail = Trail(); trail.begin(); var part = "cheer"; var most = 0; var lost = 0; var run: Trek? = null; var sunk = false; var fade = 1f; val d = Doing(); d.head = true; var look = P3(0f, -.3f, -1f)
        val nRoot = Entity(); var jump = 0f; var jumped = ""; val was = Array<P3?>(6) { null }; val own = LinkedHashMap<String, Int>(); val runs = LinkedHashMap<String, ArrayList<String>>()
        val big = ArrayList<String>()
        fun frame() { Hold.reset(); sentBytes = 0; sentBy.clear(); if (part == "cheer") v.rest() else { c.step(dt, eye, look, d); if (ups >= 0f) ups += dt; trail.step(dt, eye, look, P3(c.ex, c.ey, c.ez), P3(way.land.x, (way.land.y + way.end.y) / 2, way.land.z), c.phase < Crossing.Phase.Flies); v.lead(trail); v.draw(dt, c, sunk, ups) }; most = maxOf(most, v.quads); lost += v.lost
            if (sunk) fade = maxOf(0f, fade - dt / .45f); if (fade > 0f) old.draw(stage.run, emptyList(), dt, fade); if (ups >= 0f) next!!.draw(run!!, emptyList(), dt, 1f)
            for (i in v.figures.indices) { val g = v.figures[i]; val p = if (g.visible && c.phase >= Crossing.Phase.Flies) P3(g.x, g.y, g.z) else null; val q = was[i]; if (p != null && q != null && p.to(q) > jump) { jump = p.to(q); jumped = "number $i in ${c.phase} at %.2f s".format(c.since) }; was[i] = p }; own[part] = maxOf(own[part] ?: 0, v.sent / 1024)
            if (sentBytes > 200 * 1024) big += "$part, frame ${runs[part]?.size ?: 0}: ${sentBytes / 1024} KB, " + sentBy.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value / 1024}" }
            kb[part] = maxOf(kb[part] ?: 0, sentBytes / 1024); runs.getOrPut(part) { ArrayList() } += "${sentBytes / 1024}/${v.sent / 1024}" }
        fun go(secs: Float) { var t = 0f; while (t < secs) { t += dt; frame() } }
        fun shot(e: Eye) { room.paint(r, e); paintAll(top, r); r.into(im, n % 3 * w, n / 3 * h); n++ }
        val mid = P3((FOOT.x + way.end.x) / 2, (FOOT.y + way.end.y) / 2 + .1f, (FOOT.z + way.end.z) / 2); val e = Eye(eye, mid, 84f)
        go(.6f); v.begin(l2.level); v.leave(); part = "waits"; go(.3f); part = "waiting"; go(1.2f); shot(Eye(eye, mid + P3(.25f, .28f, 0f), 100f)); part = "with help"; go(9.5f); shot(e)
        part = "carried"; look = (P3(c.ex, c.ey, c.ez) - eye).unit(); go(.1f); d.closed[2] = true; go(.1f); check(c.phase == Crossing.Phase.Held) { "${c.phase}" }; val half = (mid + P3(0f, .15f, 0f) - eye).unit(); look = half; go(.5f); shot(e); look = (way.end - eye).unit(); go(.6f); check(c.hot); d.closed[2] = false; part = "sliding"; go(.45f + 1.0f); shot(e); go(.7f); shot(Eye(eye, mid, 50f)); while (!c.across) frame()
        part = "all across"; sunk = true; go(.25f); shot(e); go(.6f); shot(e);
        val rock = Massif(l2.level); val s = way.stand; top.addChild(nRoot); run = Trek(l2.level.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), eye, Tuning(), 0); next = PeakView(SceneContext(android.content.Context(), nRoot).also { it.eye = ctx.eye }, nRoot); runBlocking { next!!.build(run!!, rock, s); next!!.finish() }
        part = "the next one rises"; ups = 0f; go(.8f); shot(e); go(2.6f); part = "over"; v.hide(); go(.2f); shot(e)
        for (l in big) println("cross: over 200: $l")
        for ((k, l) in runs) println("cross: $k, KB a frame in all / of it the crossing's, first 40 frames: ${l.take(40).joinToString(" ")}; frames over 200 KB: ${l.count { it.substringBefore('/').toInt() > 200 }} of ${l.size}")
        println("cross: at most, KB a frame: $kb, of it rope, flag and six: $own; the six at most $most quads, $lost found no room; the longest step of one of the six in a frame %.0f mm, $jumped".format(jump * 1000)); throw IllegalStateException("done") } } } catch (x: IllegalStateException) { if (x.message != "done") throw x }
    File(a[0]).parentFile.mkdirs(); javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
