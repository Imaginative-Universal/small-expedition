@file:JvmName("StripsKt")

package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.*
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

internal fun paintAll(root: Entity, r: Raster) {
    val o = FloatArray(3); val p = FloatArray(12); val c = FloatArray(12)
    fun go(e: Entity, ups: List<TransformComponent>) {
        val all = ups + e.components.t
        if (e is ModelEntity && all.none { it.p.y < -50f }) { val m = e.mesh.raw; val st = m.d.stride / 4; val f = m.vb.duplicate().order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer(); val t = (e.mat as UnlitMaterial).c
            for (q in 0 until m.d.v / 4) { for (k in 0..3) { val i = (q * 4 + k) * st; o[0] = f.get(i); o[1] = f.get(i + 1); o[2] = f.get(i + 2)
                    for (x in all.asReversed()) { x.quaternion.turn(o[0] * x.s.x, o[1] * x.s.y, o[2] * x.s.z, o); o[0] += x.p.x; o[1] += x.p.y; o[2] += x.p.z }
                    p[k * 3] = o[0]; p[k * 3 + 1] = o[1]; p[k * 3 + 2] = o[2]
                    if (m.d.bytes) { val b = f.get(i + 3).toRawBits(); for (j in 0..2) c[k * 3 + j] = (b ushr (8 * j) and 255) / 255f } else for (j in 0..2) c[k * 3 + j] = f.get(i + 3 + j) }
                fun ch(j: Int, a: Int, b: Int, d: Int) = (c[a * 3 + j] + c[b * 3 + j] + c[d * 3 + j]) / 3 * (if (j == 0) t.red else if (j == 1) t.green else t.blue)
                r.tri(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], Ink.pack(ch(0, 0, 1, 2), ch(1, 0, 1, 2), ch(2, 0, 1, 2)), true)
                if (p[9] != p[6] || p[10] != p[7] || p[11] != p[8]) r.tri(p[0], p[1], p[2], p[6], p[7], p[8], p[9], p[10], p[11], Ink.pack(ch(0, 0, 2, 3), ch(1, 0, 2, 3), ch(2, 0, 2, 3)), true) }
        }
        for (k in e.kids) go(k, all)
    }
    go(root, emptyList())
}
internal const val PW = 796; internal const val PH = 560
fun main(a: Array<String>) {
    val out = a[0]; val id = a[1].toInt(); val on = Base.valueOf(a.getOrElse(2) { "Top" }); val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, on); val run = st.run; val level = st.level
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = (FOOT + P3(0f, .45f, .75f)).let { Vector3(it.x, it.y, it.z) }
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, on)); view.finish() }
    repeat(200) { view.draw(run, emptyList(), 1 / 60f, 1f) }
    val pics = ArrayList<Pair<String, BufferedImage>>(); val done = HashSet<String>(); val r = Raster(PW, PH); val crack = HashMap<String, Float>(); var legAt = 0f; var leg = 0; var over = -1f; var hobAt = -1f; var zips = 0f; var lastZip = -9f
    st.play(false, Skill.careful, 1) { b ->
        ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); view.draw(run, b.fresh, b.dt, 1f); val t = run.time
        if (run.leg != leg) { leg = run.leg; legAt = t }; if (run.result != null && over < 0) over = t
        fun chair() = st.scene.chair(b.eye, PW.toFloat() / PH)
        fun close(p: P3, far: Float = .30f): Eye { val c = p + P3(0f, .016f, 0f)
            return Eye(c + ((b.eye - c).unit() + P3(0f, -.05f, 0f)).unit() * far, c, 50f) }
        fun once(n: String, on: Boolean, e: () -> Eye) { if (on && done.add(n)) { r.start(e(), 0xA7A096); paintAll(root, r); val im = BufferedImage(PW, PH, 1); r.into(im, 0, 0); pics += "%.1f $n".format(t) to im } }
        val ppl = run.climbers.filter { it.state != ClimberState.Tent }; fun mid(l: List<Climber>) = l.fold(P3.ZERO) { s, c -> s + c.at }*(1f / l.size)
        val sky = st.scene.sky(run.leg)
        val walk = ppl.filter { it.rope >= 0 && it.state == ClimberState.Walk }
        once("start", t > 4f) { chair() }
        if (sky == Sky.Night) { once("change half", t - legAt in .8f..(1.2f) && leg > 0) { chair() }; once("night walkers", walk.size > 2) { chair() }; once("night walkers close", walk.size > 2 && walk.any { it.ropeT in .3f..(.7f) }) { close(mid(walk)) }
            val fz = ppl.filter { it.state == ClimberState.Freeze }; once("frozen", fz.isNotEmpty()) { close(fz[0].at) }; once("tent lit", b.look.let { l -> (level.camp.at - b.eye).unit() dot l > .999f }) { close(level.camp.at, .35f) } }
        for (x in run.anchors) if (level.ledges.any { it.key == x.key && it.ground == Ground.Ice }) { once("crack .3 " , x.crack in .3f..(.6f)) { close(x.at) }; once("crack .8", x.crack in .8f..(.98f)) { close(x.at) }; if (x.crack >= 1f) crack.merge(x.key, b.dt, Float::plus); once("falling", crack[x.key].let { it != null && it > .15f }) { close(x.at, .4f) }; once("gone", crack[x.key].let { it != null && it > .8f }) { close(x.at, .4f) } }
        run.basket?.let { k -> once("basket low", k.up > .03f) { chair() }; once("basket half", k.up > .45f && k.up < .9f) { chair() }; once("basket half close", k.up > .5f && k.up < .9f) { close(k.at) }; once("pulley", k.up > .55f && k.up < .9f) { close(k.pulley, .25f) } }
        ppl.firstOrNull { it.id == 6 }?.let { h -> once("hob", true) { close(h.at, .2f) }; if (hobAt < 0) hobAt = t; once("hob +.3", t - hobAt > .3f) { close(h.at, .3f) }; once("hob +1", t - hobAt > 1f) { close(h.at, .3f) }; once("hob +2.5", t - hobAt > 2.5f) { close(h.at, .3f) }; once("hob later", h.state == ClimberState.Wait) { close(h.at, .2f) } }
        run.palm?.let { p -> once("palm", p.aboard >= minOf(3, ppl.size)) { close(p.at) }; once("palm seven", p.aboard >= 7) { close(p.at, .28f) }; once("wood", p.wooden) { close(p.at) } }
        val zip = ppl.filter { it.state == ClimberState.Zip }; once("zip", zip.isNotEmpty() && zip.any { it.ropeT in .3f..(.7f) }) { close(mid(zip)) }; once("zip home", over > 0 && zip.isNotEmpty()) { chair() }; once("zip leg last", zip.isNotEmpty() && leg == level.legs.size - 1) { chair() }
        if (leg == level.legs.size - 1 && zip.isNotEmpty()) { zips += b.dt; for (q in 1..4) once("ride $q", zips > q * 1.2f) { close(mid(zip), .45f) }; once("ride far", zips > 2.5f) { chair() } }
        once("dusk or late", leg == level.legs.size - 1 && t - legAt > 3f) { chair() }; once("end", over > 0 && t - over > 1.2f) { chair() }; once("end close", over > 0 && t - over > 1.3f) { close(mid(ppl), .3f) }
    }
    val n = pics.size; val im = BufferedImage(PW * 3, (n + 2) / 3 * (PH + 22), 1); val g = im.createGraphics(); g.font = java.awt.Font("Arial", 1, 18)
    for ((i, p) in pics.withIndex()) { val x = i % 3 * PW; val y = i / 3 * (PH + 22); g.drawImage(p.second, x, y + 22, null); g.drawString(p.first, x + 6, y + 17) }
    javax.imageio.ImageIO.write(im, "png", File(out)); println("stopped ${st.bot.stopped}, result ${run.result?.count}, ${n} pictures: ${pics.map { it.first }}")
}
