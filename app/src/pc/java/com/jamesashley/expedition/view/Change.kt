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
    if (a[1] == "edge") { edge(a[0], id, a.getOrElse(3) { "near" }, w, h, dt, eye); return }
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

/**
 * A mountain at a table's edge: rising 0.3, 0.9 and 1.5 s, done, and four moments of sinking. [table]: "near" ends under the front of the foot and at its right,
 * "long" runs on to both sides, "room" is the worst stand in PICO's emulator room.
 */
private fun edge(to: String, id: Int, table: String, w: Int, h: Int, dt: Float, eye: P3) {
    val top = when (table) { "near" -> com.jamesashley.expedition.terrain.Tabletop(floatArrayOf(-.6f, -.45f, .27f, -.45f, .27f, .17f, -.6f, .17f)); "long" -> com.jamesashley.expedition.terrain.Tabletop(floatArrayOf(-1.2f, -.45f, 1.2f, -.45f, 1.2f, .17f, -1.2f, .17f)); else -> cabinet(Massif(Pages.all.first { it.level.id == id }.level)) }
    val r = Raster(w, h); val im = BufferedImage(w * 4, h * 2, 1); var n = 0; val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
    // The table itself in cells of 1 cm, dark, so that all snow over its edge shows against the gray.
    val board = com.jamesashley.expedition.view.bake("table") { p -> p.shade = false; p.frame(0f, 0f, 0f, 0f, 1f, 1f); p.color(.10f, .07f, .05f); val f = FOOT; val c = .01f
        for (i in -100 until 100) for (j in -60 until 60) { val x = i * c; val z = j * c; if (top.beyond(x + c / 2, z + c / 2) < 0f) p.quad(f.x + x, f.y - .002f, f.z + z, f.x + x + c, f.y - .002f, f.z + z, f.x + x + c, f.y - .002f, f.z + z + c, f.x + x, f.y - .002f, f.z + z + c, 0f, 1f, 0f) } }
    root.addChild(ModelEntity(board, com.jamesashley.expedition.kit.scene.flat()))
    val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, Stand(FOOT, 0f, Base.Top), rock.standing(top), top); view.finish() }; var t = 0f
    fun shot() { r.start(Eye(eye, FOOT + P3(0f, .10f, 0f), 66f), 0xA7A096); paintAll(root, r); r.into(im, n % 4 * w, n / 4 * h); n++ }
    for (at in listOf(.3f, .9f, 1.5f, 3.4f)) { while (t < at) { t += dt; view.draw(st.run, emptyList(), dt, (t / .45f).coerceAtMost(1f)) }; shot() }
    var fade = 1f; for (k in listOf(6, 13, 18, 23)) { while ((1f - fade) * .45f / dt < k - .01f) { fade -= dt / .45f; view.draw(st.run, emptyList(), dt, fade.coerceAtLeast(0f)) }; shot() }
    javax.imageio.ImageIO.write(im, "png", File(to))
}
/**
 * The stand at an edge in PICO's emulator room where the sheet of the rise used to run furthest past the foot: every top of the room is tried on a grid, four ways round, and each outline
 * is traced as the game does it (play/CampPlacer.kt, tabletop). The film's own stand is not in this scan's frame.
 */
private fun cabinet(rock: Massif): com.jamesashley.expedition.terrain.Tabletop {
    val b = java.util.zip.GZIPInputStream(File("tools/studio/rooms/emulator-room.f32.gz").inputStream()).use { it.readBytes() }; val f = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); val v = FloatArray(f.remaining()); f.get(v)
    var worst = -1f; var best: com.jamesashley.expedition.terrain.Tabletop? = null; val seen = HashSet<Triple<Int, Int, Int>>(); var tried = 0; val all = ArrayList<Float>()
    for (i in 0 until v.size / 9) {
        val q = i * 9; val lo = minOf(v[q + 1], v[q + 4], v[q + 7]); val hi = maxOf(v[q + 1], v[q + 4], v[q + 7]); if (hi - lo > .01f || lo < .75f || hi > 1.3f) continue
        val x = (v[q] + v[q + 3] + v[q + 6]) / 3; val z = (v[q + 2] + v[q + 5] + v[q + 8]) / 3; if (!seen.add(Triple(Math.round(x / .35f), Math.round(z / .35f), Math.round(lo / .1f)))) continue
        for (turn in listOf(0f, 90f, 180f, 270f)) { val top = traced(v, P3(x, lo, z), turn + 14f) ?: continue; if (top.beyond(0f, 0f) > -.03f) continue
            val o = rock.standing(top) ?: continue; val over = com.jamesashley.expedition.view.Overrun.of(rock, o, top); tried++; all += over[0]
            if (over[0] > worst) { worst = over[0]; best = top; println("stand %.2f %.2f %.2f turned %.0f: the sheet ran %.1f cm past the foot, now %.1f; past the table %.1f, now %.1f".format(x, lo, z, turn + 14f, over[0] * 100, over[1] * 100, over[2] * 100, over[3] * 100)) } }
    }
    all.sort(); println("$tried stands with snow over an edge, half of them under ${all[all.size / 2] * 100} cm"); return best!!
}
private fun traced(v: FloatArray, o: P3, turn: Float): com.jamesashley.expedition.terrain.Tabletop? {
    val yaw = Math.toRadians(turn.toDouble()).toFloat(); val c = kotlin.math.cos(yaw); val s = kotlin.math.sin(yaw)
    val near = (0 until v.size / 9).filter { i -> (0..2).all { k -> kotlin.math.abs(v[i * 9 + k * 3 + 1] - o.y) < .04f && kotlin.math.hypot(v[i * 9 + k * 3] - o.x, v[i * 9 + k * 3 + 2] - o.z) < 1.5f } }
    fun side(q: Int, k: Int, l: Int, x: Float, z: Float): Float = (v[q + l * 3] - v[q + k * 3]) * (z - v[q + k * 3 + 2]) - (v[q + l * 3 + 2] - v[q + k * 3 + 2]) * (x - v[q + k * 3])
    fun holds(x: Float, z: Float): Boolean = near.any { i ->
        val d = side(i * 9, 0, 1, x, z); val e = side(i * 9, 1, 2, x, z); val g = side(i * 9, 2, 0, x, z)
        minOf(d, e, g) >= 0f || maxOf(d, e, g) <= 0f
    }
    val top = com.jamesashley.expedition.terrain.Tabletop.trace { x, z -> holds(o.x + c * x + s * z, o.z - s * x + c * z) }
    return top
}
