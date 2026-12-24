package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlinx.coroutines.runBlocking

/** Plays level [id] through the real view; [each] is called every frame after it was drawn, [after] seconds on beyond the result. */
internal fun playThrough(id: Int, after: Float, each: (Stage, Bot, Entity, PeakView, Float) -> Unit) {
    val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val run = st.run
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = (FOOT + P3(0f, .45f, .75f)).let { Vector3(it.x, it.y, it.z) }
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(if (id == 5) 150 else 200) { view.draw(run, emptyList(), 1 / 60f, 1f) }
    var over = -1f; var last: Bot? = null
    st.play(false, Skill.careful, 1) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); view.draw(run, b.fresh, b.dt, 1f); if (run.result != null) { if (over < 0) over = 0f else over += b.dt }; last = b; each(st, b, root, view, over) }
    val b = last ?: return; val rest = ArrayList<Event>()
    while (over in 0f..after) { run.step(b.dt); rest.clear(); run.drain(rest); view.draw(run, rest, b.dt, 1f); over += b.dt; each(st, b, root, view, over) }
}

/** The last scene of every expedition from the chair: a picture each, and who is hidden or out at the edge. */
fun main(a: Array<String>) {
    val w = 900; val h = 700; val ids = if (a.size > 1) a[1].split(',').map { it.toInt() } else (1..8).toList(); val im = BufferedImage(w * 4, h * ((ids.size + 3) / 4), 1); val r = Raster(w, h)
    for ((n, id) in ids.withIndex()) { var done = false
        playThrough(id, 1.6f) { st, b, root, _, over ->
            if (over < 1.5f || done) return@playThrough
            done = true; val run = st.run; val eye = FOOT + P3(0f, .45f, .75f); r.start(st.scene.chair(eye, w.toFloat() / h), 0xA7A096); paintAll(root, r); r.into(im, n % 4 * w, n / 4 * h)
            val solid = Massif(Pages.all.first { it.level.id == id }.level).placed(Stand(FOOT, 0f, Base.Top), NoSurfaces)
            fun hid(p: P3): Boolean { val d = p - eye; val s = solid.along(eye, d.unit(), d.len()); return s != null && s.at.to(eye) < d.len() - .008f }
            fun side(p: P3) = Math.toDegrees(atan2(p.x - eye.x, eye.z - p.z).toDouble())
            val ppl = run.climbers.filter { it.state != ClimberState.Tent }; val flag = run.anchors.filter { it.flag > 0 }.maxByOrNull { it.flag }
            val head = P3(0f, .022f, 0f); val out = ppl.count { hid(it.at + head) }; val gaze = ppl.map { side(it.at) }.average()
            println("$id: result ${run.result?.count}, party ${ppl.size}, $out hidden, stands %.0f degrees to the side; last flag %s".format(gaze, flag?.let { "%.0f degrees, ".format(side(it.at)) + if (hid(it.at + P3(0f, .06f, 0f))) "HIDDEN" else "seen" } ?: "-"))
        }
    }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
