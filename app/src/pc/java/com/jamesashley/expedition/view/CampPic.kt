package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.Between
import com.jamesashley.expedition.view.CampView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import kotlinx.coroutines.runBlocking

/** The place where the tent would go, for levels 1, 5, 7 and 8 on nothing and 1 on a table; and the whirl between two mountains at five moments. */
fun main(a: Array<String>) {
    if (a.size > 1 && a[1] == "palm") { palms(a); return }
    if (a.size > 1 && a[1] == "leave") { leaves(a); return }
    if (a.size > 1 && a[1] == "nowhere") { nowhere(a); return }
    if (a.size > 1) { over(a); return }
    val w = 796; val h = 700; val r = Raster(w, h); val im = BufferedImage(w * 5, h * 2, 1); val eye = FOOT + P3(0f, .45f, .75f); val e = Eye(eye, FOOT + P3(0f, .30f, 0f), 72f); var n = 0
    fun shot(root: Entity) { r.start(e, 0x8A8078); paintAll(root, r); r.into(im, n % 5 * w, n / 5 * h); n++ }
    for ((id, on) in listOf(1 to Base.Cloud, 5 to Base.Cloud, 7 to Base.Cloud, 8 to Base.Cloud, 1 to Base.Top)) {
        val l = Pages.all.first { it.level.id == id }.level; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
        val v = CampView(ctx, root); runBlocking { v.build(l.sky, l) }; repeat(90) { v.draw(FOOT + P3(-.1f, .2f, .3f), false, false, Stand(FOOT, 0f, on), 1 / 60f, 1f) }; shot(root)
    }
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z); val b = Between(ctx); b.build(); b.begin(Stand(FOOT, 0f, Base.Top), Sky.Dusk); var t = 0f
    for (at in listOf(.2f, .8f, 2f, 3.5f)) { while (t < at) { b.draw(1 / 60f); t += 1 / 60f }; shot(root) }
    b.end(); repeat(16) { b.draw(1 / 60f) }; shot(root)
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}

/** From the camp to its mountain, across the change of chapter, as Place, Between and Climb do it: on a cloud and on a table. */
private fun over(a: Array<String>) {
    val w = 640; val h = 560; val r = Raster(w, h); val times = listOf(-.02f, .0f, .1f, .3f, .6f, .9f, 1.3f, 1.8f, 2.4f, 3.2f); val im = BufferedImage(w * 5, h * 4, 1); val seat = FOOT + P3(0f, .45f, .75f); val e = Eye(seat, FOOT + P3(0f, .26f, 0f), 66f); var n = 0
    val page = Pages.all.first { it.level.id == a[1].toInt() }
    for (on in listOf(Base.Cloud, Base.Top)) {
        val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(seat.x, seat.y, seat.z); fun shot() { r.start(e, 0x8A8078); paintAll(root, r); r.into(im, n % 5 * w, n / 5 * h); n++ }
        val between = Between(ctx); between.build(); val own = Entity(); root.addChild(own); val camp = CampView(ctx, own); val s = Stand(FOOT, 0f, on); runBlocking { camp.build(page.level.sky, page.level) }
        repeat(60) { camp.draw(FOOT + P3(-.1f, .2f, .3f), true, true, s, 1 / 60f, 1f) }; repeat(84) { camp.draw(FOOT + P3(-.1f, .2f, .3f), false, false, s, 1 / 60f, 1f - it / 84f, placed = s, camp = page.level.camp) }; shot()
        between.take(camp); repeat(3) { between.draw(1 / 60f) }; shot()
        val rock = Massif(page.level); val st = Stage(page, rock, on); val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, s); view.finish() }; var t = 0f; var met = false; var fade = 0f; var most = 0; var own2 = 0
        for (at in times.drop(2)) { while (t < at) { t += 1 / 60f; fade = (fade + 1 / 27f).coerceAtMost(1f); com.pico.spatial.core.ecs.resource.sentBytes = 0; between.draw(1 / 60f); own2 = maxOf(own2, com.pico.spatial.core.ecs.resource.sentBytes); view.draw(st.run, emptyList(), 1 / 60f, fade); most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes); if (!met) { met = true; between.end() } }; shot() }
        println("${a[1]} on $on: camp and mountain together at most ${most / 1024} KB a frame, the camp ${own2 / 1024} KB")
    }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}

/** The hand that shows how, then on a palm: just taken, over the place, almost set down, put down; near and from the chair. */
private fun palms(a: Array<String>) {
    val w = 700; val h = 600; val r = Raster(w, h); val im = BufferedImage(w * 6, h * 2, 1); val eye = FOOT + P3(0f, .45f, .75f); var n = 0; val l = Pages.all[0].level; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
    val v = CampView(ctx, root); runBlocking { v.build(l.sky, l) }; var tent = FOOT + P3(-.1f, .2f, .3f); val s = Stand(FOOT, 0f, Base.Top); com.pico.spatial.core.ecs.resource.sentBytes = 0; var most = 0
    fun shot() { for ((k, e) in listOf(Eye(eye, tent, 32f), Eye(eye, FOOT + P3(0f, .30f, 0f), 72f)).withIndex()) { r.start(e, 0x8A8078); paintAll(root, r); r.into(im, n * w, k * h) }; n++ }
    fun go(frames: Int, palm: Boolean, firm: Float = 0f, placed: Stand? = null) = repeat(frames) { com.pico.spatial.core.ecs.resource.sentBytes = 0; v.draw(tent, palm, false, s, 1 / 60f, 1f, placed, l.camp, if (palm) tent - P3(0f, .03f, 0f) else null, if (!palm && placed == null) tent - P3(0f, .055f, 0f) else null, firm); most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes) }
    go(130, false); shot(); go(100, false); shot(); go(40, true); shot(); tent = FOOT + P3(-.12f, .12f, .15f); go(60, true, .4f); shot(); go(30, true, 1f); shot(); go(80, false, 0f, s); shot()
    javax.imageio.ImageIO.write(im, "png", File(a[0])); println("palm: at most ${most / 1024} KB a frame")
}

/** The rolled tent leaves the palm: the last frame on it and the five after, 60 a second; near. */
private fun leaves(a: Array<String>) {
    val w = 520; val h = 460; val r = Raster(w, h); val im = BufferedImage(w * 6, h, 1); val eye = FOOT + P3(0f, .45f, .75f); val l = Pages.all[0].level; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
    val v = CampView(ctx, root); runBlocking { v.build(l.sky, l) }; val tent = FOOT + P3(-.12f, .12f, .15f); val s = Stand(FOOT, -.6f, Base.Top)
    repeat(120) { v.draw(tent, false, false, s, 1 / 60f, 1f, null, l.camp) }; repeat(150) { v.draw(tent, true, false, s, 1 / 60f, 1f, null, l.camp, tent - P3(0f, .03f, 0f), settling = 1f, ahead = P3(.5f, 0f, -.866f)) }
    for (n in 0..5) { if (n > 0) v.draw(tent, false, false, s, 1 / 60f, 1f, s, l.camp); r.start(Eye(eye, tent, 20f), 0x8A8078); paintAll(root, r); r.into(im, n * w, 0) }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}

/** Row 1: an offer on a cloud in the hand, small; it lands and grows (0, 0.2, 0.5, 0.8, 1.2 s). Rows 2 and 3: carried in the fingers, then on a palm, to where nothing fits: 0, 0.1, 0.2, 0.35, 1.2 s, and 0.15 s after a place is found again. */
private fun nowhere(a: Array<String>) {
    val w = 560; val h = 500; val r = Raster(w, h); val im = BufferedImage(w * 6, h * 3, 1); val eye = FOOT + P3(0f, .45f, .75f); val l = Pages.all[0].level; val c = l.camp.at
    for (row in 0..2) { val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z); val v = CampView(ctx, root); runBlocking { v.build(l.sky, l) }; var n = 0; var most = 0
        val on = if (row == 0) Base.Cloud else Base.Top; val s = Stand(FOOT, 0f, on); val mark = FOOT + P3(c.x, if (row == 0) com.jamesashley.expedition.view.Bank.CAMP else 0f, c.z); val tent = mark + P3(0f, .07f, 0f); val hand = if (row == 2) tent - P3(0f, .03f, 0f) else null
        fun shot() { r.start(if (row == 0) Eye(eye, FOOT + P3(-.05f, .16f, .05f), 56f) else Eye(eye, FOOT + P3(-.12f, .14f, .10f), 46f), 0x8A8078); paintAll(root, r); r.into(im, n * w, row * h); n++ }
        fun go(k: Int, there: Boolean, placed: Stand? = null) = repeat(k) { com.pico.spatial.core.ecs.resource.sentBytes = 0; v.draw(tent, placed == null, false, if (there) s else null, 1 / 60f, 1f, placed, l.camp, if (placed == null) hand else null, ahead = P3(.3f, 0f, -.95f), mark = if (there) mark else null, nowhere = !there); most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes) }
        go(90, true); shot(); if (row == 0) { for (k in listOf(1, 12, 18, 18, 24)) { go(k, true, s); shot() } } else { for (k in listOf(6, 6, 9, 51)) { go(k, false); shot() }; go(9, true); shot() }
        println("row $row: at most ${most / 1024} KB a frame") }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
