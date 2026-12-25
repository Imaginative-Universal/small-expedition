@file:JvmName("HeroKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Joints of a hand as the kit has them (after the figures lane's scene): the palm's middle at [at] or the forefinger's tip at [tipAt], fingers along (sin yaw, -cos yaw), open upward when [up]; [curl] of the three outer fingers. */
internal fun joints(out: Array<Vector3?>, k: Int, at: P3, yaw: Float, up: Boolean, curl: Float = 0f, tipAt: P3? = null) {
    val meta = arrayOf(P3(-.010f, 0f, -.018f), P3(0f, .002f, -.020f), P3(.010f, 0f, -.019f), P3(.019f, -.003f, -.017f)); val prox = arrayOf(P3(-.024f, 0f, -.088f), P3(-.002f, .002f, -.092f), P3(.018f, 0f, -.087f), P3(.036f, -.004f, -.077f))
    val bones = arrayOf(floatArrayOf(.040f, .024f, .021f), floatArrayOf(.044f, .028f, .023f), floatArrayOf(.041f, .026f, .022f), floatArrayOf(.032f, .019f, .019f)); val spread = floatArrayOf(-.10f, -.02f, .06f, .15f); val flex = floatArrayOf(1.35f, 1.6f, 1f)
    val v = arrayOfNulls<P3>(26); v[1] = P3(0f, 0f, 0f); v[0] = P3(.004f, -.002f, -.050f); v[2] = P3(-.018f, -.008f, -.012f); v[3] = P3(-.040f, -.012f, -.040f); v[4] = P3(-.055f, -.016f, -.070f); v[5] = P3(-.064f, -.018f, -.094f)
    if (curl > .5f) { v[3] = P3(-.032f, -.022f, -.048f); v[4] = P3(-.030f, -.040f, -.090f); v[5] = P3(-.030f, -.034f, -.118f) }
    for (f in 0..3) { v[Joint.meta(f)] = meta[f]; var p = prox[f]; v[Joint.prox(f)] = p; var th = 0f
        for (s in 0..2) { th += (if (f == 0) curl * .32f else curl) * flex[s]; p += P3(sin(spread[f]) * cos(th), -sin(th), -cos(spread[f]) * cos(th)) * bones[f][s]; v[Joint.prox(f) + 1 + s] = p } }
    fun turn(q: P3): P3 { var a = if (k == 0) P3(-q.x, q.y, q.z) else q; if (up) a = P3(-a.x, -a.y, a.z); val c = cos(yaw); val s = sin(yaw); return P3(a.x * c - a.z * s, a.y, a.x * s + a.z * c) }
    val off = if (tipAt != null) tipAt - turn(v[Joint.tip(0)]!!) else at - P3(0f, .015f, 0f) - turn(v[0]!!)
    for (i in 0 until 26) { val p = turn(v[i]!!) + off; out[k * 26 + i] = Vector3(p.x, p.y, p.z) }
}
/** The player's hand: at the headset their own is seen, in the autoplay this one. */
private class Glove(root: Entity, name: String) { private val m = com.jamesashley.expedition.kit.scene.Solids(900, Vector3(0f, 1f, 0f), Vector3(3f, 3f, 3f), name)
    init { root.addChild(com.pico.spatial.core.ecs.ModelEntity(m.mesh, com.jamesashley.expedition.kit.scene.flat())) }
    fun draw(ctx: SceneContext, k: Int) { m.begin(); m.pen.eye(ctx.eye); com.jamesashley.expedition.view.Mitts.hand(m.pen, ctx.jointPos, k); m.pen.reset(); m.send() } }
private class Cut : RuntimeException()

/** A take: the eye and what it looks at, both from the mountain's foot; the picture's width, degrees; [palm]: the open hand's place from the eye. */
private class Take(val name: String, val level: Int, val eye: P3, val at: P3, val wide: Float, val palm: P3? = null, val leg: Int = 1, val yaw: Float = -.35f, val stay: Float = 1.3f)

private val TAKES = listOf(
    Take("hand-3", 3, P3(.03f, .50f, .98f), P3(.03f, .38f, 0f), 70f, P3(-.07f, -.115f, -.25f)), Take("hand-4", 4, P3(-.02f, .50f, .98f), P3(-.02f, .37f, 0f), 70f, P3(-.065f, -.100f, -.25f), 2),
    Take("hand-6", 6, P3(0f, .50f, .98f), P3(0f, .36f, 0f), 70f, P3(-.06f, -.115f, -.25f)), Take("hand-7", 7, P3(0f, .50f, .98f), P3(0f, .38f, 0f), 70f, P3(.07f, -.115f, -.25f)),
    Take("home-8", 8, P3(0f, .50f, .98f), P3(0f, .38f, 0f), 70f, P3(-.07f, -.115f, -.25f), 3), Take("home-8-near", 8, P3(.04f, .44f, .80f), P3(.04f, .36f, 0f), 74f, P3(-.05f, -.10f, -.24f), 3),
    Take("rope-4", 4, P3(.0f, .48f, .90f), P3(.0f, .37f, 0f), 70f, leg = 2), Take("rope-1", 1, P3(.02f, .44f, .80f), P3(.02f, .30f, 0f), 62f), Take("rope-5", 5, P3(.02f, .46f, .80f), P3(.02f, .33f, 0f), 66f, leg = 2),
    Take("zip-2", 2, P3(.02f, .40f, .78f), P3(.0f, .30f, 0f), 66f, leg = 0), Take("top-4", 4, P3(.06f, .62f, .52f), P3(.13f, .58f, 0f), 58f), Take("top-5", 5, P3(-.10f, .56f, .56f), P3(-.02f, .60f, 0f), 64f))

/** <folder> small | <names...>: the takes at 640 x 360 on one sheet, or the named ones at 1920 x 1080. */
fun main(a: Array<String>) {
    val small = a[1] == "small"; val w = if (small) 640 else 1920; val h = w * 9 / 16; val list = if (small) TAKES else a.drop(1).map { n -> TAKES.first { it.name == n } }; val sheet = ArrayList<BufferedImage>()
    for (t in list) { var got: BufferedImage? = null
        fun shot(root: Entity, what: String, run: Run) { val r = Raster(w * 2, h * 2); r.start(Eye(FOOT + t.eye, FOOT + t.at, t.wide), 0xCFC6B8); paintAll(root, r); val big = BufferedImage(w * 2, h * 2, 1); r.into(big, 0, 0)
            val im = BufferedImage(w, h, 1); val g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(big, 0, 0, w, h, null); got = im; println("${t.name}: level ${t.level}, leg ${run.leg + 1}, %.1f s, $what".format(run.time)); throw Cut() }
        try { playThrough(t.level, 14f) { st, b, root, view, over -> val run = st.run; val ctx = view.scene(); val eye = FOOT + t.eye
            if (t.name.startsWith("top")) { if (over > 1.4f) { ctx.eye = Vector3(eye.x, eye.y, eye.z); shot(root, "%.1f s after the last flag".format(over), run) } }
            else if (t.palm != null) hold(t, st, b, root, view, ctx, over, eye) { shot(root, it, run) }
            else if (run.leg >= t.leg) { val pull = run.pull; val zip = run.climbers.count { it.state == ClimberState.Zip && it.ropeT in .1f..(.9f) }
                if (t.name.startsWith("zip")) { if (zip >= 3) { ctx.eye = Vector3(eye.x, eye.y, eye.z); view.draw(run, emptyList(), 0f, 1f); shot(root, "$zip ride down the rope", run) } }
                else if (pull != null) { val k = if (b.closed[1]) 1 else 0; val tip = b.at[k]; if (pull.length > .16f && pull.length > .6f * pull.from.at.to(b.mark)) { ctx.eye = Vector3(eye.x, eye.y, eye.z); joints(ctx.jointPos, k, tip, if (k == 1) -.5f else .5f, false, .9f, tip); Glove(root, "rope hand").draw(ctx, k); view.draw(run, emptyList(), 0f, 1f); shot(root, "a rope pulled from ${pull.from.key}, %.2f m".format(pull.length), run) } } }
        } } catch (e: Cut) {}
        got?.let { if (small) { it.createGraphics().apply { color = java.awt.Color.BLACK; font = java.awt.Font("Arial", 1, 18); drawString(t.name, 8, 22) }; sheet += it } else javax.imageio.ImageIO.write(it, "png", File(a[0], "${t.name}.png")) } ?: println("${t.name}: never came")
    }
    if (small) { val im = BufferedImage(w * 4, h * ((sheet.size + 3) / 4), 1); val g = im.createGraphics(); for ((i, s) in sheet.withIndex()) g.drawImage(s, i % 4 * w, i / 4 * h, null); javax.imageio.ImageIO.write(im, "png", File(a[0], "takes.png")) }
}
private fun PeakView.scene(): SceneContext { val f = PeakView::class.java.getDeclaredField("ctx"); f.isAccessible = true; return f.get(this) as SceneContext }

/** The run is taken over as soon as all wait on one ledge: the open hand comes, they step on, it goes up before the face, and they greet. */
private fun hold(t: Take, st: Stage, b: Bot, root: Entity, view: PeakView, ctx: SceneContext, over: Float, eye: P3, shot: (String) -> Unit) {
    val run = st.run; val last = t.level == 8; val dt = 1 / 60f
    if (last) { if (over < 0f || run.palm == null) return } else if (run.leg < t.leg || run.pull != null || run.climbers.any { it.id < 6 && (it.state != ClimberState.Wait || it.rope >= 0) }) return
    val hand = if (last) run.palm!!.hand else if (t.palm!!.x < 0f) 0 else 1; val side = if (last && (hand == 0) != (t.palm!!.x < 0f)) -1f else 1f; val yaw = if (hand == 1) t.yaw else -t.yaw; val glove = Glove(root, "open hand"); val c = run.climbers[0].at; val led = run.anchors.minByOrNull { it.at.to(c) }!!; val from = if (last) run.palm!!.at else led.at + P3(eye.x - led.at.x, 0f, eye.z - led.at.z).unit() * .085f
    var at = from; val ev = ArrayList<Event>(); 
    fun frame() { val e = b.eye + (eye - b.eye); ctx.eye = Vector3(e.x, e.y, e.z); val l = (at - e).unit(); ctx.look = Vector3(l.x, l.y, l.z); joints(ctx.jointPos, hand, at, yaw, true); glove.draw(ctx, hand); val q = ctx.poses[hand]; q.tracked = true; q.wrist = ctx.jointPos[hand * 26 + 1]!!; q.thumbTip = ctx.jointPos[hand * 26 + 5]; q.indexTip = ctx.jointPos[hand * 26 + Joint.tip(0)]; q.forward = Vector3(sin(yaw), 0f, -cos(yaw))
        run.move(0, null, e, l); run.move(1, null, e, l); run.palm(hand, at, P3.UP, .9f); run.palm(1 - hand, null, P3.UP, 0f); run.step(dt); ev.clear(); run.drain(ev); view.draw(run, ev, dt, 1f) }
    var s = 0f; if (!last) while (s < 12f && (run.palm?.aboard ?: 0) < 6) { s += dt; frame() }
    if (run.palm == null) { println("${t.name}: nobody steps on at ${led.key}"); throw Cut() }
    val to = eye + P3(t.palm!!.x * side, t.palm.y, t.palm.z); s = 0f; while (s < 2.2f + t.stay) { s += dt; val k = min(1f, s / 2f).let { it * it * (3 - 2 * it) }; at = from + (to - from) * k; frame() }
    shot("${run.palm?.aboard} on the ${if (hand == 0) "left" else "right"} hand from ${led.key}, ${view.cast.aboard}")
}
