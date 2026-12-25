package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.view.Contours
import com.jamesashley.expedition.view.CrossingView
import com.jamesashley.expedition.view.TourView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * The scan of the room at six moments, then the rope across it at six: `tools/studio/across-pic.sh`. The room is painted by hand (a table, a sofa, a shelf);
 * its triangles are those the lines are cut from. What only the device shows: how the lines lie on a real, bumpy scan.
 */
fun main(a: Array<String>) {
    val w = 800; val h = 560; val r = Raster(w, h); val im = BufferedImage(w * 3, h * 4, 1); val eye = P3(0f, 1.2f, 1.2f); var n = 0
    val tris = ArrayList<Float>(); val tint = ArrayList<Int>()
    fun quad(p: P3, q: P3, s: P3, t: P3, c: Int) { for (v in listOf(p, q, s, p, s, t)) { tris += v.x; tris += v.y; tris += v.z }; tint += c; tint += c }
    fun box(x: Float, z: Float, hx: Float, hz: Float, high: Float, c: Int) { fun dark(k: Float) = (((c shr 16 and 255) * k).toInt() shl 16) or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()
        val p = P3(x - hx, 0f, z - hz); val q = P3(x + hx, 0f, z - hz); val s = P3(x + hx, 0f, z + hz); val t = P3(x - hx, 0f, z + hz); val u = P3(0f, high, 0f)
        quad(p + u, t + u, s + u, q + u, c); quad(p, q, q + u, p + u, dark(.75f)); quad(q, s, s + u, q + u, dark(.85f)); quad(s, t, t + u, s + u, dark(.65f)); quad(t, p, p + u, t + u, dark(.8f)) }
    quad(P3(-2.6f, 0f, -2.6f), P3(-2.6f, 0f, 2.6f), P3(2.6f, 0f, 2.6f), P3(2.6f, 0f, -2.6f), 0x9A7B5C); quad(P3(-2.6f, 0f, -2.6f), P3(2.6f, 0f, -2.6f), P3(2.6f, 2.6f, -2.6f), P3(-2.6f, 2.6f, -2.6f), 0xD8D2C6); quad(P3(-2.6f, 0f, 2.6f), P3(-2.6f, 0f, -2.6f), P3(-2.6f, 2.6f, -2.6f), P3(-2.6f, 2.6f, 2.6f), 0xC4BEB2); quad(P3(2.6f, 0f, -2.6f), P3(2.6f, 0f, 2.6f), P3(2.6f, 2.6f, 2.6f), P3(2.6f, 2.6f, -2.6f), 0xCCC6BA)
    box(-0.1f, -0.1f, .55f, .35f, .74f, 0x7A4E2E); box(-1.7f, -1.5f, .8f, .4f, .45f, 0x3A3F55); box(1.7f, -1.7f, .4f, .3f, .95f, 0xE6E2DA)
    val room = tris.toFloatArray(); val at = listOf(P3(.05f, .74f, .05f), P3(-1.6f, .45f, -1.35f), P3(1.65f, .95f, -1.6f))
    fun paint(root: Entity, e: Eye) { r.start(e, 0x8A8078); for (i in tint.indices) { val o = i * 9; r.tri(room[o], room[o + 1], room[o + 2], room[o + 3], room[o + 4], room[o + 5], room[o + 6], room[o + 7], room[o + 8], tint[i], true) }; paintAll(root, r); r.into(im, n % 3 * w, n / 3 * h); n++ }

    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z); val t0 = System.nanoTime(); val map = Contours(room, 0f, eye); val ms = (System.nanoTime() - t0) / 1e6
    val tour = TourView(ctx, root); runBlocking { tour.build() }; tour.show(map); var t = 0f; var most = 0; var first = 0; val dt = 1 / 72f; val times = listOf(.8f, 1.8f, 3.2f, 5f, 7f, 7.35f)
    for (stop in times) { while (t < stop) { t += dt; com.jamesashley.expedition.view.Hold.reset(); val turn = .75f * sin(t * .9f); for (i in at.indices) tour.flag(i, at[i].x, at[i].y, at[i].z, t - 2f - i * 1.1f); tour.draw(dt, P3(-sin(turn), -.35f, -1f), t < 7f); if (t > .2f) most = maxOf(most, tour.sent) else first = maxOf(first, tour.sent) }
        paint(root, Eye(eye, P3(0f, .6f, -1.6f), 84f)) }
    println("scan: %d pieces of line in %.0f ms, at most ${first / 1024} KB in the first frames, then ${most / 1024} KB a frame".format(map.sectors.sumOf { it.size / 10 }, ms))
    repeat(80) { tour.draw(dt, P3(0f, 0f, -1f), false) }; println("scan: gone ${tour.gone}"); tour.close()

    val own = Entity(); val c2 = SceneContext(android.content.Context(), own); c2.eye = ctx.eye; val v = CrossingView(c2, own); v.build(); val s = P3(-.05f, 1.16f, -.1f); val line = FloatArray(99); val hand = P3(.45f, .95f, .55f); var big = 0
    fun hang(b: P3, sag: Float) { val deep = 4 * sag * s.to(b); for (i in 0 until 33) { val k = i / 32f; line[i * 3] = s.x + (b.x - s.x) * k; line[i * 3 + 1] = s.y + (b.y - s.y) * k - deep * k * (1 - k); line[i * 3 + 2] = s.z + (b.z - s.z) * k } }
    fun show(end: P3, sag: Float, waits: Boolean, hot: Boolean, help: Boolean, tied: Boolean, peg: P3?, frames: Int, e: Eye = Eye(eye, P3(0f, .75f, -1.2f), 84f)) { hang(end, sag); repeat(frames) { com.jamesashley.expedition.view.Hold.reset(); v.draw(dt, line, end, waits, hot, help, at[2], .25f, false, peg, 1f, tied); if (it > 8) big = maxOf(big, v.sent) }; paint(own, e) }
    val top = at[2] + P3(0f, .25f, 0f)
    show(s, .1f, true, false, false, false, null, 60); show(s, .1f, true, false, true, false, null, 170); show(hand, .1f, false, false, false, false, null, 30); show(top, .06f, false, true, false, false, null, 30); show(top, .06f, false, false, false, true, null, 30); show(top, .06f, false, false, false, true, null, 30, Eye(top + P3(-.5f, .15f, 1f), at[2] + P3(0f, .1f, 0f), 50f))
    println("rope: at most ${big / 1024} KB a frame"); v.close()
    File(a[0]).parentFile.mkdirs(); javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
