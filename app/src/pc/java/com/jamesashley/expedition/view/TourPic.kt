package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.view.CampView
import com.jamesashley.expedition.view.Contours
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.TourView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * The one opening, seen by a player in a chair: the six on their raft look round with them, flags go up, they cheer, and round the tent they are still the same six;
 * last a hand that takes them in the middle of it. `tools/studio/across-pic.sh tour`. Fails when one of the six jumps from one frame to the next.
 */
fun main(a: Array<String>) {
    val w = 640; val h = 480; val r = Raster(w, h); val im = BufferedImage(w * 4, h * 3, 1); val eye = P3(0f, 1.2f, 1.2f); var n = 0; val dt = 1 / 72f
    val tris = ArrayList<Float>(); val tint = ArrayList<Int>()
    fun quad(p: P3, q: P3, s: P3, t: P3, c: Int) { for (v in listOf(p, q, s, p, s, t)) { tris += v.x; tris += v.y; tris += v.z }; tint += c; tint += c }
    fun box(x: Float, z: Float, hx: Float, hz: Float, high: Float, c: Int, d: Int) { val p = P3(x - hx, 0f, z - hz); val q = P3(x + hx, 0f, z - hz); val s = P3(x + hx, 0f, z + hz); val t = P3(x - hx, 0f, z + hz); val u = P3(0f, high, 0f)
        quad(p + u, t + u, s + u, q + u, c); quad(p, q, q + u, p + u, d); quad(q, s, s + u, q + u, d); quad(s, t, t + u, s + u, d); quad(t, p, p + u, t + u, d) }
    quad(P3(-2.6f, 0f, -2.6f), P3(-2.6f, 0f, 2.6f), P3(2.6f, 0f, 2.6f), P3(2.6f, 0f, -2.6f), 0x9A7B5C); quad(P3(-2.6f, 0f, -2.6f), P3(2.6f, 0f, -2.6f), P3(2.6f, 2.6f, -2.6f), P3(-2.6f, 2.6f, -2.6f), 0xD8D2C6)
    box(-.1f, -.7f, .55f, .35f, .74f, 0x7A4E2E, 0x553620); box(-1.7f, -1.5f, .8f, .4f, .45f, 0x3A3F55, 0x2A2E40); box(1.7f, -1.7f, .4f, .3f, .95f, 0xE6E2DA, 0xB0ACA4)
    val room = tris.toFloatArray(); val at = listOf(P3(.05f, .74f, -.55f), P3(-1.6f, .45f, -1.35f), P3(1.65f, .95f, -1.6f))
    val level = Pages.all[0].level; val root0 = Entity(); val root = root0; val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
    val view = CampView(ctx, root); runBlocking { view.build(level.sky, level) }; val tour = TourView(ctx, root); runBlocking { tour.build() }; tour.show(Contours(room, 0f, eye)); val s = Stand(at[0], 0f, Base.Top)
    var t = 0f; var over = false; var most = 0; var early = 0; val was = Array(6) { P3.ZERO }; var jump = 0f; var step = 0f; val seen = BooleanArray(6); val sums = java.util.TreeMap<Int, IntArray>(); var know = false; var crossed = false; var tent = P3.ZERO; val ups = floatArrayOf(2f, 4.4f, 6.8f); val tracks = com.jamesashley.expedition.play.Tracks(); var led = -1
    // The six themselves, through both halves; the raft as it is drawn.
    fun of(v: CampView, name: String): Any? { val f = CampView::class.java.getDeclaredField(name); f.isAccessible = true; return f.get(v) }
    val six = (of(view, "crew") as com.jamesashley.expedition.figure.Crew).figures
    fun watch(first: Boolean) { for (i in 0..5) { val f = six[i]; val p = P3(f.x, f.y, f.z); if (know && f.visible && seen[i]) { val d = p.to(was[i]); jump = maxOf(jump, d); if (first) step = maxOf(step, d) }; was[i] = p; seen[i] = f.visible }; know = true }
    fun paint(e: Eye, root: Entity = root0) { r.start(e, 0x8A8078); for (i in tint.indices) { val o = i * 9; r.tri(room[o], room[o + 1], room[o + 2], room[o + 3], room[o + 4], room[o + 5], room[o + 6], room[o + 7], room[o + 8], tint[i], true) }; paintAll(root, r); r.into(im, n % 4 * w, n / 4 * h); n++ }
    fun frame(taken: Boolean) { t += dt; Hold.reset(); com.pico.spatial.core.ecs.resource.sentBytes = 0; val turn = if (t < 3.4f) 0f else if (t < 5.6f) .5f * ((t - 3.4f) / .8f).coerceAtMost(1f) else .5f - ((t - 5.6f) / 1f).coerceAtMost(1f); val look = P3(-sin(turn), -.25f, -1f).unit()
        for (i in at.indices) tour.flag(i, at[i].x, at[i].y, at[i].z, t - ups[i])
        if (!over && !taken) { view.scout(dt, look, at.indices.firstOrNull { t - ups[it] in 0f..dt }?.let { at[it] }, t > 7f, 1f, if (led > 0 && !(t > 7f)) com.jamesashley.expedition.play.Lead.bearing(eye, at[led]) * .75f else null, if (led > 0) at[led] else null); tent = view.raftAt!!
            val g = if (t in 2.6f..4.4f) 1 else if (t in 5f..6.8f) 2 else -1; if (g > 0 && g != led) { led = g; tracks.begin(eye, tent, at[g]) }; tracks.step(dt, g > 0) }
        else { over = true; val palm = if (taken) tent - P3(0f, .03f, 0f) else null; view.draw(tent, taken, false, s, dt, 1f, camp = level.camp, palm = palm) }; watch(over && !crossed); if (over) crossed = true
        tour.draw(dt, look, t < 7f, true); tour.prints(tracks.at, tracks.big, tracks.n, tracks.fade); sums.getOrPut(t.toInt()) { IntArray(2) }.let { it[0] = maxOf(it[0], com.pico.spatial.core.ecs.resource.sentBytes); it[1] = maxOf(it[1], tour.sent) }; if (t > 1f) most = maxOf(most, com.pico.spatial.core.ecs.resource.sentBytes) else early = maxOf(early, com.pico.spatial.core.ecs.resource.sentBytes) }
    fun to(stop: Float, end: Boolean = false) { if (end) over = true; while (t < stop - .06f) frame(false); Thread.sleep(900); while (t < stop) frame(false) }
    val wide = Eye(eye, P3(0f, .72f, -.8f), 84f); fun near() = Eye(eye, tent, 34f)
    to(.5f); paint(wide); to(3.1f); paint(wide); to(4.2f); paint(Eye(eye, P3(-.55f, .75f, -.6f), 40f)); to(6.6f); paint(wide); paint(near()); to(7.6f); paint(near()); to(8.2f);
    val prop = of(view, "raft")!!
    fun g(n: String): Float { val f = prop.javaClass.getDeclaredField(n); f.isAccessible = true; return f.getFloat(prop) }
    fun raft(): P3 { return P3(g("x"), g("y"), g("z")) }
    val kept = raft(); over = true; frame(false); val moved = kept.to(raft()); to(8.24f); paint(near()); to(8.45f); paint(near()); to(9.4f); paint(near()); to(11.2f); paint(wide)
    // Another one, and a hand in the middle of it.
    val own = Entity(); val c2 = SceneContext(android.content.Context(), own); c2.eye = ctx.eye; val v2 = CampView(c2, own); runBlocking { v2.build(level.sky, level) }; repeat(200) { v2.scout(dt, P3(0f, -.25f, -1f).unit(), null, false, 1f) }; tent = v2.raftAt!!
    fun held(frames: Int) { repeat(frames) { if (it == frames - 5) Thread.sleep(900); Hold.reset(); v2.draw(tent, true, false, null, dt, 1f, palm = tent - P3(0f, .03f, 0f)) } }
    held(18); paint(near(), own); held(60); paint(near(), own)
    println("opening: at most ${early / 1024} KB a frame in the first second (whole meshes), ${most / 1024} KB after it; the largest step of one of the six in a frame %.0f mm, %.0f mm as the tent comes; the raft moves %.0f mm then".format(jump * 1000, step * 1000, moved * 1000))
    println("KB a frame at most, all and the look round's own, by second: " + sums.map { "${it.key}: ${it.value[0] / 1024}/${it.value[1] / 1024}" })
    File(a[0]).parentFile.mkdirs(); javax.imageio.ImageIO.write(im, "png", File(a[0])); check(jump < .03f && moved < .006f) { "a jump" }
}
