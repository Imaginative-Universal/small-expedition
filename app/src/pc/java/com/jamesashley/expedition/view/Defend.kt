@file:JvmName("DefendKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

private val SEAT = FOOT + P3(0f, .45f, .75f)
/** The eight, and as number 9 a Free Climb. */
private fun page(n: Int): Page = if (n < 9) Pages.all.first { it.level.id == n } else Free.page(7, 4)
private class Pic(val n: Int, val name: String, val im: BufferedImage)

/** Plays number [n] with the careful autoplay; [at]: seconds of the climb, 100 and more: so many seconds after its end + 100; a picture of each in each room. */
private fun play(n: Int, at: List<Float>, rooms: List<LivingRoom>, r: Raster, out: ArrayList<Pic>, wide: Float?, near: Boolean = false) {
    val p = page(n); val rock = Massif(p.level); val st = Stage(p, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(SEAT.x, SEAT.y, SEAT.z)
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(220) { Hold.reset(); view.draw(run, emptyList(), 1 / 60f, 1f) }
    val top = run.anchors.maxByOrNull { it.at.y }!!.at; val camp = st.level.camp.at - SEAT; println("camp $n: %.0f degrees under the eye's level, %.0f to the side".format(Math.toDegrees(kotlin.math.atan2(-camp.y, -camp.z).toDouble()), Math.toDegrees(kotlin.math.atan2(camp.x, -camp.z).toDouble())))
    val glove = com.jamesashley.expedition.kit.scene.Solids(1800, Vector3(0f, 1f, 0f), Vector3(3f, 3f, 3f), "glove").also { root.addChild(com.pico.spatial.core.ecs.ModelEntity(it.mesh, com.jamesashley.expedition.kit.scene.flat())) }
    fun hands(b: Bot?) { glove.begin(); glove.pen.eye(ctx.eye); if (b != null) for (k in 0..1) { val p = b.palm[k]; val yaw = if (k == 1) -.35f else .35f; if (p != null) joints(ctx.jointPos, k, p, yaw, true) else if (b.closed[k]) joints(ctx.jointPos, k, b.at[k], yaw, false, .9f, b.at[k]) else continue; com.jamesashley.expedition.view.Mitts.hand(glove.pen, ctx.jointPos, k) }; glove.pen.reset(); glove.send() }
    val left = at.sorted().toMutableList(); var end = -1f; var t = 0f; var dt = 1 / 60f
    fun look() { val now = if (end < 0f) t else 100f + end; while (left.isNotEmpty() && now >= left[0]) { val s = left.removeAt(0); if (end >= 0f && s < 100f) continue
        val who = run.climbers.filter { it.state != ClimberState.Tent }; val c = if (who.isEmpty()) FOOT else P3(who.map { it.at.x }.average().toFloat(), who.map { it.at.y }.average().toFloat() + .03f, who.map { it.at.z }.average().toFloat())
        val spot = if (n == 8 && end < 0f) st.level.find?.let { f -> run.anchors.firstOrNull { it.key == f.ledge } }?.at?.plus(P3(.03f, .03f, 0f)) else null
        val e = if (near) Eye(SEAT, spot ?: c, 26f) else if (wide != null) Eye(SEAT, st.scene.chair(SEAT, r.w.toFloat() / r.h).let { FOOT + P3(0f, .27f, 0f) }, wide) else st.scene.chair(SEAT, r.w.toFloat() / r.h, null, top + P3(0f, .10f, 0f))
        for ((i, m) in rooms.withIndex()) { m.paint(r, e); paintAll(root, r); val im = BufferedImage(r.w, r.h, 1); r.into(im, 0, 0); out += Pic(n, "${if (n < 9) "$n ${p.level.name}" else "Free Climb"}, ${if (s < 100f) "%.0f s, leg %d".format(t, run.leg + 1) else "%.1f s after the end".format(end)}${if (rooms.size > 1) if (i == 0) ", light" else ", dark" else ""}", im) } } }
    st.play(false, Skill.careful, 1) { b -> dt = b.dt; t += b.dt; Hold.reset(); ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); view.draw(run, b.fresh, b.dt, 1f); if (run.result != null) end = if (end < 0f) 0f else end + b.dt; hands(b); look() }; hands(null)
    val rest = ArrayList<Event>(); if (end < 0f) end = 0f; println("$n ended at $t")
    while (left.isNotEmpty() && end < 20f) { run.step(dt); rest.clear(); run.drain(rest); Hold.reset(); view.draw(run, rest, dt, 1f); end += dt; look() }; view.dispose()
}

/** <png> scout <numbers>: a picture every 4 s, small. <png> <n:s,n:s,...> [columns] [near]: those moments in the light and the dark room; s from 100 on: after the end. */
fun main(a: Array<String>) {
    val out = ArrayList<Pic>(); val scout = a[1] == "scout"; val near = "near" in a; val r = if (scout) Raster(480, 360) else Raster(720, 540); val rooms = if (scout) listOf(LivingRoom(false)) else listOf(LivingRoom(false), LivingRoom(true)); var cols = 6
    if (scout) for (n in a[2].split(',').map { it.toInt() }) { play(n, (1..60).map { it * 4f }.filter { it < 100f } + listOf(101.5f, 103f, 105f, 108f), rooms, r, out, null); while (out.size % cols != 0) out += Pic(n, "", BufferedImage(r.w, r.h, 1)) }
    else { cols = a.getOrNull(2)?.toIntOrNull() ?: 6; for ((n, l) in a[1].split(',').map { it.split(':') }.groupBy({ it[0].toInt() }, { it[1].toFloat() })) play(n, l, rooms, r, out, null, near) }
    val bar = 26; val im = BufferedImage(r.w * cols, (out.size + cols - 1) / cols * (r.h + bar), 1); val g = im.createGraphics(); g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.font = java.awt.Font("Arial", 1, 18)
    for ((i, p) in out.withIndex()) { val x = i % cols * r.w; val y = i / cols * (r.h + bar); g.drawImage(p.im, x, y + bar, null); g.drawString(p.name, x + 8, y + 19) }; javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
