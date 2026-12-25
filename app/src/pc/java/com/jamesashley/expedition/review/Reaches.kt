@file:JvmName("ReachesKt")
package com.jamesashley.expedition.film

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking

/*
 * The hand of light over every hint a simulated newcomer who knows nothing gets on a mountain: how much of it the rock hides, and how many climbers' faces it lies on. Each time
 * the rules want something else, the climb is held and the view draws the hint for a whole round. Measured on the hand as the view has put it, not on what Reach promised.
 *   ReachesKt <1,2,...> [<to>]       expeditions, one line for each hint; <to>.png: three moments of each
 *   ReachesKt free <first> <last>    Free Climb mountains, only the bad ones and the sum
 */
private val E0 = FOOT + P3(0f, .45f, .75f); private const val STEP = 1 / 30f
private fun <T> look(o: Any, name: String): T { val f = o.javaClass.getDeclaredField(name); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return f.get(o) as T }
private class Sum { var hints = 0; var hidden = 0; var many = 0; var one = 0; var never = 0; var off = 0f; var wide = 0; var aside = 0f; var palms = 0; val ms = ArrayList<Float>() }

private fun climb(name: String, page: com.jamesashley.expedition.levels.Page, seed: Int, sum: Sum, all: Boolean, pics: ArrayList<Pair<String, BufferedImage>>?) {
    val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eyeHeight = E0.y; ctx.eye = Vector3(E0.x, E0.y, E0.z)
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; while (!view.risen) { Hold.reset(); view.draw(run, emptyList(), STEP, 1f) }
    val live: PeakLive = look(view, "live"); val cast: Cast = look(live, "cast"); val pos = rock.mesh(Base.Top).pos; val r = Raster(640, 480); val done = HashSet<String>()
    fun p(i: Int) = P3(pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]) + FOOT
    fun inspect(q: Cue, key: String) {
        val g = live.guide!!; val hand: Entity = look(g, "hand"); val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); r.start(Eye(e, FOOT + P3(0f, .22f, 0f), 84f), 0)
        for (i in 0 until pos.size / 9) { val a = p(i * 3); val b = p(i * 3 + 1); val c = p(i * 3 + 2); r.tri(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z, 0x808080, true) }
        var seen = 0; var behind = 0; var most = 0; var worst = 0f; var n = 0; val was = q.strength; var shot = 0; var flat = false; var off = 0f; var float = 0f; var aside = 0f
        val setter = Cue::class.java.methods.first { it.name.startsWith("setStrength") }; setter.invoke(q, 1f)
        while (n++ < 270) { Hold.reset(); view.draw(run, emptyList(), STEP, 1f); val t = hand.components.t; if (t.p.y < -10f) { if (seen > 0) break; continue }
            val act: Act? = look(g, "act"); val clock: Float = look(g, "clock"); if (act == null || n % 5 != 0) continue; seen++; flat = act == Act.Carry || act == Act.Bring || act == Act.Fetch
            val bones = Guide.shape(flat); val s = t.s.x; val qx = t.quaternion.x; val qy = t.quaternion.y; val qz = t.quaternion.z; val qw = t.quaternion.w
            fun turn(x: Float, y: Float): P3 { val tx = -2 * qz * y; val ty = 2 * qz * x; val tz = 2 * (qx * y - qy * x); return P3(x + qw * tx + qy * tz - qz * ty, y + qw * ty + qz * tx - qx * tz, qw * tz + qx * ty - qy * tx) }
            // How far the fingertips are from the thing while the hand stays at either end: from the edge that is drawn, not from what Reach was told.
            val pl: Reach.Plan? = look(g, "plan"); val c = clock % floatArrayOf(3.9f, 4.7f, 3.7f, 3.4f, 3.6f, 3.2f, 9f)[act.ordinal]; val go = if (act == Act.Hold || c < .75f) 0f else if (c > 3.45f || act == Act.Tie && c > 2.65f || act == Act.Pull && c > 2.25f) 1f else -1f; val here = P3(t.p.x, t.p.y, t.p.z)
            if (pl != null && go >= 0f) { val o = Reach.Pose(); Reach.pose(o, pl, flat, go, 0f, e, Guide.HAND); val tipAt = if (flat) here - P3(o.ax, o.ay, o.az) * (Reach.TIP * s) else here; val th = if (go == 0f) pl.a else pl.b; val way = if (th.wide) pl.from + pl.spin else pl.from; val on = th.edge(o, kotlin.math.cos(way), kotlin.math.sin(way), e.y < th.at.y)
                val by = if (go == 0f) (look<P3>(g, "at") - th.at) else (look<P3>(g, "to") - th.at); if (c > .5f) off = max(off, tipAt.to(on + by)); float = max(float, 1f - pl.pull(go)) }
            for (i in bones.indices step 6) { val w = here + (turn(1f, 0f) * bones[i] + turn(0f, 1f) * bones[i + 1]) * s; aside = max(aside, Math.toDegrees(kotlin.math.atan2(kotlin.math.abs(w.x - e.x), e.z - w.z).toDouble()).toFloat()) }
            var hid = 0; var points = 0; val ax = turn(1f, 0f); val ay = turn(0f, 1f); val at = P3(t.p.x, t.p.y, t.p.z)
            fun inside(x: Float, y: Float): Boolean { for (i in bones.indices step 6) { val ex = bones[i + 2] - bones[i]; val ey = bones[i + 3] - bones[i + 1]; val k = (((x - bones[i]) * ex + (y - bones[i + 1]) * ey) / (ex * ex + ey * ey).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)
                val dx = x - bones[i] - ex * k; val dy = y - bones[i + 1] - ey * k; if (sqrt(dx * dx + dy * dy) < bones[i + 4] + (bones[i + 5] - bones[i + 4]) * k + .003f) return true }; return false }
            var x = -.13f; while (x < .15f) { var y = -.13f; while (y < .14f) { if (inside(x, y)) { val w = at + (ax * x + ay * y) * s; val o = r.spot(w); if (o != null && o[0] > 1 && o[0] < 639 && o[1] > 1 && o[1] < 479) { points++; if (!r.open(w, 0f)) hid++ } }; y += .004f }; x += .004f }
            if (points > 0) { val h = 100f * hid / points; if (h > 0f) behind++; worst = max(worst, h) }
            // The faces behind it.
            val out = ax.cross(ay); var faces = 0; for (f in cast.figures) { val d = P3(f.x, f.y + .026f, f.z) - e; val k = ((at - e) dot out) / (d dot out); if (k > 1f || k <= 0f) continue; val h = e + d * k - at; if (inside((h dot ax) / s, (h dot ay) / s)) faces++ }
            most = max(most, faces)
            if (pics != null && shot < 3 && clock > floatArrayOf(.7f, 2.1f, 2.9f)[shot]) { shot++; val v = Raster(640, 480); v.start(Eye(e, FOOT + P3(0f, .22f, 0f), 62f), 0xA7A096); paintAll(root, v); val im = BufferedImage(640, 480, 1); v.into(im, 0, 0); pics += "$name $key $act ${"%.1f".format(clock)}" to im }
        }
        setter.invoke(q, was); val plan: Reach.Plan? = live.thought; sum.hints++; sum.ms += live.took; if (seen == 0) sum.never++; if (worst > 0f) sum.hidden++; if (most > 1) sum.many++; if (most == 1) sum.one++; sum.off = max(sum.off, off); sum.aside = max(sum.aside, aside); if (off > .01f) sum.wide++; if (flat) sum.palms++
        if (all || worst > 0f || most > 1 || seen == 0 || off > .01f || flat) println("$name $key: " + (if (seen == 0) "never seen" else "rock hides ${"%.1f".format(worst)}% at worst, $most covered") + (plan?.let { ", from ${Math.toDegrees(it.from.toDouble()).roundToInt()} degrees, ${if (it.left) "left" else "right"}, ${if (flat) "PALM" else "pinch"}, tips off ${"%.1f".format(off * 1000)} mm, ${aside.roundToInt()} degrees aside, leans ${Math.toDegrees(it.lean.toDouble()).roundToInt()}, nearest on the way ${"%.2f".format(it.pulls.minOrNull())}, cost ${"%.1f".format(it.cost)}" } ?: ""))
        while (hand.components.t.p.y > -10f) { val k = view.draw(run, emptyList(), STEP, 1f); n++; if (n > 700) break }
    }
    st.meet(Learnt(), false, seed, 420f) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); Hold.reset(); view.draw(run, b.fresh, b.dt, 1f)
        val q = run.cue; if (q != null && run.result == null) { fun c(p: P3?): String { return if (p == null) "-" else "${((p.x - FOOT.x) * 40).roundToInt()},${((p.y - FOOT.y) * 40).roundToInt()},${((p.z - FOOT.z) * 40).roundToInt()}" }; val at = "${q.kind} ${q.flat} ${c(q.at)} ${c(q.to)}"; val riding = (run.palm?.aboard ?: 0) > 0; val ledge = run.anchors.any { it.at.to(q.at) < .03f }
            if (Signs.act(q, riding, ledge) != null && done.add("$at $riding ${run.leg}")) inspect(q, "leg ${run.leg + 1}") } }
    view.dispose()
}

fun main(a: Array<String>) {
    Guide.warmed(); PeakLive.atOnce = true; val sum = Sum()
    if (a[0] == "free") for (n in a[1].toInt()..a[2].toInt()) climb("free $n", Free.page(7, n), 1, sum, false, null)
    else { val pics = if (a.size > 1) ArrayList<Pair<String, BufferedImage>>() else null; for (id in a[0].split(',').map { it.toInt() }) climb("$id", Pages.all.first { it.level.id == id }, 1, sum, true, pics)
        if (pics != null && pics.size > 0) { val im = BufferedImage(640 * 3, (pics.size + 2) / 3 * 504, 1); val g = im.createGraphics(); g.font = java.awt.Font("Arial", 1, 18); for ((i, q) in pics.withIndex()) { g.drawImage(q.second, i % 3 * 640, i / 3 * 504 + 24, null); g.drawString(q.first, i % 3 * 640 + 6, i / 3 * 504 + 18) }; javax.imageio.ImageIO.write(im, "png", File("${a[1]}.png")) } }
    println("${sum.hints} hints: rock before some of the hand in ${sum.hidden}, one climber covered in ${sum.one}, more in ${sum.many}, never seen ${sum.never}; open palm in ${sum.palms}; fingertips off by ${"%.1f".format(sum.off * 1000)} mm at most, over 10 in ${sum.wide}; ${sum.aside.roundToInt()} degrees aside at most"); if (sum.ms.size > 0) println("one search: first ${"%.0f".format(sum.ms[0])} ms, then ${sum.ms.drop(3).sorted().let { m -> if (m.isEmpty()) "-" else "%.0f at the median, %.0f at 95 of 100, %.0f at most".format(m[m.size / 2], m[m.size * 95 / 100], m.last()) }}")
}
