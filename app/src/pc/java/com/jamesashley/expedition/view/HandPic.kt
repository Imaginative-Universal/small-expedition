@file:JvmName("HandPicKt")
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
import kotlinx.coroutines.runBlocking

private const val HW = 900; private const val HH = 720
private val seat = FOOT + P3(0f, .45f, .75f); private fun v(p: P3) = Vector3(p.x, p.y, p.z)
/** A made-up room, blurred like a photograph: a wall, a window or a lamp, a sofa, a table in front. */
private fun room(r: Raster, dark: Boolean) {
    val w = HW * 2; val h = HH * 2; val im = BufferedImage(w, h, 1); val g = im.createGraphics(); fun c(l: Int, d: Int) { g.color = java.awt.Color(if (dark) d else l) }
    c(0xDDD6CA, 0x2A2826); g.fillRect(0, 0, w, h); c(0xFBFCFF, 0x10141C); g.fillRect(180, 60, 420, 560); c(0xB9A58A, 0x3A2E22); g.fillRect(380, 60, 14, 560)
    c(0x8C9AA6, 0x1B2026); g.fillRoundRect(760, 420, 980, 420, 80, 80); c(0xA9B4BD, 0x242A31); g.fillRoundRect(820, 360, 400, 240, 60, 60); g.fillRoundRect(1250, 360, 400, 240, 60, 60); c(0xC7663C, 0x4A2A1E); g.fillRoundRect(1420, 440, 170, 160, 30, 30)
    c(0xF4EEDC, 0xD9A860); g.fillOval(1560, 90, 150, 150); c(0xC9A67A, 0x33261A); g.fillRect(0, 860, w, h - 860); c(0xF5F3EE, 0x55504A); g.fillRect(240, 960, 330, 230); c(0x4B4640, 0x141210); g.fillRect(1180, 1000, 420, 60)
    val a = IntArray(w * h); im.getRGB(0, 0, w, h, a, 0, w); val rnd = java.util.Random(4)
    fun soft(step: Int, len: Int, lines: Int, off: Int) { val t = IntArray(len); val R = 9; for (l in 0 until lines) { val o = l * off; for (i in 0 until len) { var x = 0; var y = 0; var z = 0; for (k in -R..R) { val p = a[o + (i + k).coerceIn(0, len - 1) * step]; x += p shr 16 and 255; y += p shr 8 and 255; z += p and 255 }; val n = 2 * R + 1; t[i] = (x / n shl 16) or (y / n shl 8) or z / n }; for (i in 0 until len) a[o + i * step] = t[i] } }
    repeat(2) { soft(1, w, h, w); soft(w, h, w, 1) }
    fun grain(p: Int, s: Int, q: Double): Int { return ((p shr s and 255) + q).toInt().coerceIn(0, 255) shl s }
    for (i in a.indices) { val q = rnd.nextGaussian() * 5; val p = a[i]; a[i] = grain(p, 16, q) or grain(p, 8, q) or grain(p, 0, q) }
    val f = Raster::class.java.getDeclaredField("c"); f.isAccessible = true; System.arraycopy(a, 0, f.get(r) as IntArray, 0, a.size)
}
private val out = ArrayList<Pair<String, BufferedImage>>()
private fun shoot(n: String, r: Raster, root: Entity) { paintAll(root, r); val im = BufferedImage(HW, HH, 1); r.into(im, 0, 0); out += n to im }
private fun made() { Guide.warmed() }
/** The guide by itself: a second one hung into [root], [at] seconds into its round. */
private fun by(root: Entity, act: Act, a: P3, b: P3, at: Float, urge: Float = 0f): Guide { val g = Guide(root, Meshes()); var n = 0; while (!g.ready) { g.draw(null, a, b, v(seat), 1 / 60f); check(n++ < 9999) }; var t = 0f; while (t < at) { g.draw(act, a, b, v(seat), 1 / 60f, 1f, urge); t += 1 / 60f }; return g }

fun main(a: Array<String>) {
    made(); val kb = Guide.sheets.map { it.size * 4 / 1024 }; println("${kb.size} meshes, ${kb.sum()} KB, the largest ${kb.maxOrNull()} KB"); val r = Raster(HW, HH)
    if ("rooms" in a[1]) for (dark in listOf(false, true)) for ((act, t) in listOf(Act.Tie to 2.1f, Act.Carry to 2.6f)) { val root = Entity(); by(root, act, FOOT + P3(-.14f, .12f, .05f), FOOT + P3(.12f, .26f, 0f), t); r.start(Eye(seat, FOOT + P3(0f, .2f, 0f), 52f), 0); room(r, dark); shoot("${if (dark) "dark" else "light"} room, $act", r, root) }
    if ("poses" in a[1]) for ((act, ts) in listOf(Act.Tie to listOf(.45f, .74f, 1.0f, 1.8f, 2.7f, 3.3f), Act.Carry to listOf(.25f, .45f, .9f, 1.25f, 2.6f, 3.9f))) for (t in ts) { val root = Entity(); by(root, act, FOOT + P3(-.06f, .16f, .05f), FOOT + P3(.10f, .24f, 0f), t); r.start(Eye(seat, FOOT + P3(.03f, .2f, 0f), 30f), 0x6E7F78); room(r, false); shoot("$act %.2f s".format(t), r, root) }
    for (id in a[1].split(',').mapNotNull { it.toIntOrNull() }) {
        val page = Pages.all.first { it.level.id == id }; val want = if (id == 5) Sky.Night else if (id == 8) Sky.Storm else null
        if (want != null) { var got = 0; try { playThrough(id, 1f) { st, _, root, _, _ -> val run = st.run; if (got < 1 && st.scene.sky(run.leg) == want && run.time > 8f) { got++; val l = run.level!!.legs[run.leg]; fun p(k: String) = run.anchors.firstOrNull { it.key == k }?.at ?: run.level!!.ledges.first { it.key == k }.at
                by(root, Act.Tie, p(l.way.dropLast(1).lastOrNull() ?: run.level!!.camp.key), p(l.goal), 2.1f); r.start(st.scene.chair(seat, HW.toFloat() / HH), 0xA7A096); room(r, id == 5); shoot("expedition $id, ${want.name.lowercase()}", r, root); error("done") } } } catch (e: IllegalStateException) { if (e.message != "done") throw e }; continue }
        // Nobody does anything: what the rules ask for and the view shows by itself.
        val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = v(seat); val view = PeakView(ctx, root)
        runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(200) { view.draw(run, emptyList(), 1 / 60f, 1f) }
        var since = -1f; val ev = ArrayList<Event>(); val goal = if (id == 3) 2.6f else 2.1f
        for (i in 0 until 60 * 60) { run.step(1 / 60f); ev.clear(); run.drain(ev); view.draw(run, ev, 1 / 60f, 1f); val q = run.cue; if (q?.kind == CueKind.GhostHand) { if (since < 0) { since = run.time; println("level $id: the hand from ${run.time} s, flat ${q.flat}") }; if (run.time - since > goal) break } else since = -1f }
        r.start(st.scene.chair(seat, HW.toFloat() / HH), 0); room(r, false); shoot("expedition $id, by itself after ${"%.0f".format(since)} s, flat ${run.cue?.flat}", r, root)
    }
    // The open palm on 3 and 7 as the rules ask for it, a whole round.
    if ("palm" in a[1]) for (id in listOf(3)) { val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = v(seat); val view = PeakView(ctx, root)
        runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(200) { view.draw(run, emptyList(), 1 / 60f, 1f) }; var since = -1f; val ev = ArrayList<Event>(); val at = listOf(.7f, 1.25f, 2.6f, 3.8f, 4.3f); var k = 0
        while (k < at.size) { run.step(1 / 60f); ev.clear(); run.drain(ev); view.draw(run, ev, 1 / 60f, 1f); if (run.cue?.flat == true && since < 0) since = run.time; if (since >= 0 && run.time - since > at[k]) { r.start(Eye(seat, FOOT + P3(-.05f, .2f, 0f), 44f), 0); room(r, false); shoot("expedition $id, %.1f s".format(at[k]), r, root); k++ } } }
    if ("camp" in a[1]) { val page = Pages.all[0]; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = v(seat); val camp = CampView(ctx, root); runBlocking { camp.build(page.level.sky, page.level) }; val tent = FOOT + P3(-.02f, .22f, .20f); var t = 0f
        for (s in listOf(1f, 2.2f, 3.0f, 3.6f, 5f, 15.2f)) { while (t < s) { camp.draw(tent, false, false, null, 1 / 60f, 1f, showPalm = tent - P3(0f, .06f, 0f)); t += 1 / 60f }; r.start(Eye(seat, tent + P3(.03f, 0f, 0f), 56f), 0); room(r, false); shoot("camp, %.1f s".format(s), r, root) } }
    val n = if (out.size > 6) 4 else 2.coerceAtMost(out.size); val im = BufferedImage(HW * n, (out.size + n - 1) / n * (HH + 26), 1); val g = im.createGraphics(); g.font = java.awt.Font("Arial", 1, 20)
    for ((i, p) in out.withIndex()) { val x = i % n * HW; val y = i / n * (HH + 26); g.drawImage(p.second, x, y + 26, null); g.drawString(p.first, x + 8, y + 20) }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
