@file:JvmName("RoomPicKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.figure.Scouts
import com.jamesashley.expedition.figure.Slide
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.sin
import kotlinx.coroutines.runBlocking

/** A made-up living room round the table [FOOT] stands on: its triangles for the lines and for the picture, which is blurred a little and gets grain, like a photograph. */
internal class LivingRoom(val dark: Boolean) {
    val floor = FOOT.y - .74f; private val tris = ArrayList<Float>(); private val tint = ArrayList<Int>()
    val sofa = P3(-1.62f, floor + .45f, -1.95f); val shelf = P3(1.42f, floor + .92f, -2.05f)
    private fun shade(c: Int, k: Float): Int { val n = if (dark) k * .20f else k; fun q(s: Int): Int { return ((c shr s and 255) * n * (if (dark && s == 0) 1.25f else 1f)).toInt().coerceIn(0, 255) shl s }; return q(16) or q(8) or q(0) }
    private fun quad(p: P3, q: P3, s: P3, t: P3, c: Int) { for (v in listOf(p, q, s, p, s, t)) { tris += v.x; tris += v.y; tris += v.z }; tint += c; tint += c }
    private fun box(x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float, c: Int) { val a = floor + y0; val b = floor + y1
        quad(P3(x0, b, z0), P3(x0, b, z1), P3(x1, b, z1), P3(x1, b, z0), shade(c, 1.06f)); quad(P3(x0, a, z1), P3(x1, a, z1), P3(x1, b, z1), P3(x0, b, z1), shade(c, .80f)); quad(P3(x0, a, z0), P3(x0, a, z1), P3(x0, b, z1), P3(x0, b, z0), shade(c, .68f)); quad(P3(x1, a, z1), P3(x1, a, z0), P3(x1, b, z0), P3(x1, b, z1), shade(c, .90f)); quad(P3(x1, a, z0), P3(x0, a, z0), P3(x0, b, z0), P3(x1, b, z0), shade(c, .6f)) }
    val scan: FloatArray; private val all: FloatArray
    init {
        val w = 2.6f; val back = -2.75f; val front = 2.4f
        quad(P3(-w, floor, back), P3(-w, floor, front), P3(w, floor, front), P3(w, floor, back), 0)
        fun planks() { for (i in 0 until 26) { val x = -w + i * .2f; quad(P3(x, floor, back), P3(x, floor, front), P3(x + .2f, floor, front), P3(x + .2f, floor, back), shade(if (i % 3 == 0) 0xB08A62 else if (i % 3 == 1) 0xA9835B else 0xB59068, 1f)) } }
        quad(P3(-w, floor, back), P3(w, floor, back), P3(w, floor + 2.6f, back), P3(-w, floor + 2.6f, back), shade(0xDCD6CA, 1f)); quad(P3(-w, floor, front), P3(-w, floor, back), P3(-w, floor + 2.6f, back), P3(-w, floor + 2.6f, front), shade(0xDCD6CA, .86f)); quad(P3(w, floor, back), P3(w, floor, front), P3(w, floor + 2.6f, front), P3(w, floor + 2.6f, back), shade(0xDCD6CA, .92f))
        box(-.58f, .58f, .69f, .74f, FOOT.z - .40f, FOOT.z + .34f, 0x8A5A36); for (x in listOf(-.54f, .49f)) for (z in listOf(-.36f, .25f)) box(x, x + .05f, 0f, .69f, FOOT.z + z, FOOT.z + z + .05f, 0x70482B)
        box(-2.5f, -.75f, .08f, .45f, -2.45f, -1.55f, 0x55708A); box(-2.5f, -.75f, .45f, .86f, -2.65f, -2.42f, 0x5E7A95); box(-2.56f, -2.42f, .08f, .62f, -2.5f, -1.55f, 0x4E6880); box(-.86f, -.72f, .08f, .62f, -2.5f, -1.55f, 0x4E6880)
        box(.95f, 1.95f, 0f, .92f, -2.35f, -1.80f, 0xEDEAE2)
        scan = tris.toFloatArray()
        tris.subList(0, 18).clear(); tint.removeAt(0); tint.removeAt(0); planks()
        // What a scan does not know: things on the walls, cushions, a rug.
        val z = back + .01f; fun wall(x0: Float, x1: Float, y0: Float, y1: Float, c: Int, k: Float = 1f, d: Float = 0f) = quad(P3(x0, floor + y0, z + d), P3(x1, floor + y0, z + d), P3(x1, floor + y1, z + d), P3(x0, floor + y1, z + d), if (k < 0) c else shade(c, k))
        wall(-.45f, .62f, .95f, 2.25f, 0xF4F1EA); wall(-.38f, .06f, 1.02f, 2.18f, if (dark) 0x141C2C else 0xE4F0FA, -1f, .005f); wall(.11f, .55f, 1.02f, 2.18f, if (dark) 0x141C2C else 0xDCEBF8, -1f, .005f)
        wall(-2.0f, -1.3f, 1.25f, 1.80f, 0x4A4038); wall(-1.95f, -1.35f, 1.30f, 1.75f, 0xD9A46A, 1f, .005f); wall(-1.8f, -1.5f, 1.38f, 1.58f, 0x7F9C8A, 1f, .01f)
        box(-2.35f, -2.0f, .45f, .78f, -2.42f, -2.25f, 0xD0764A); box(1.05f, 1.45f, .10f, .44f, -1.80f, -1.79f, 0xD8D3C8); box(1.50f, 1.90f, .10f, .44f, -1.80f, -1.79f, 0xD8D3C8); box(1.05f, 1.45f, .50f, .84f, -1.80f, -1.79f, 0xD8D3C8); box(1.50f, 1.90f, .50f, .84f, -1.80f, -1.79f, 0xD8D3C8)
        box(1.75f, 1.90f, .92f, 1.06f, -2.25f, -2.10f, 0xB4633F); box(1.72f, 1.93f, 1.06f, 1.34f, -2.28f, -2.07f, 0x5E8A54)
        quad(P3(-1.5f, floor + .004f, -1.5f), P3(-1.5f, floor + .004f, .9f), P3(1.3f, floor + .004f, .9f), P3(1.3f, floor + .004f, -1.5f), shade(0xC9C2B4, 1f))
        all = tris.toFloatArray()
    }
    fun paint(r: Raster, e: Eye) {
        r.start(e, shade(0xEDE9E0, 1f)); for (i in tint.indices) { val o = i * 9; r.tri(all[o], all[o + 1], all[o + 2], all[o + 3], all[o + 4], all[o + 5], all[o + 6], all[o + 7], all[o + 8], tint[i], true) }
        val f = Raster::class.java.getDeclaredField("c"); f.isAccessible = true; val a = f.get(r) as IntArray; val w = r.w * 2; val h = r.h * 2; val rnd = java.util.Random(3)
        fun soft(step: Int, len: Int, lines: Int, off: Int) { val t = IntArray(len); for (l in 0 until lines) { val o = l * off; for (i in 0 until len) { var x = 0; var y = 0; var z = 0; for (k in -3..3) { val p = a[o + (i + k).coerceIn(0, len - 1) * step]; x += p shr 16 and 255; y += p shr 8 and 255; z += p and 255 }; t[i] = (x / 7 shl 16) or (y / 7 shl 8) or z / 7 }; for (i in 0 until len) a[o + i * step] = t[i] } }
        repeat(2) { soft(1, w, h, w); soft(w, h, w, 1) }
        for (i in a.indices) { val y = i / w; val x = i % w; val q = rnd.nextGaussian() * 4; val g = 1.04 - .16 * (Math.pow((x - w * .45) / w, 2.0) + Math.pow((y - h * .4) / h, 2.0)) * 2; val p = a[i]; fun m(s: Int): Int { return ((p shr s and 255) * g + q).toInt().coerceIn(0, 255) shl s }; a[i] = m(16) or m(8) or m(0) }
    }
}
private const val RW = 960; private const val RH = 640
private val E0 = FOOT + P3(0f, .45f, .75f); private fun v(p: P3) = Vector3(p.x, p.y, p.z)
private fun hang(a: P3, b: P3, sag: Float) = FloatArray(99).also { val deep = 4 * sag * a.to(b); for (i in 0..32) { val k = i / 32f; it[i * 3] = a.x + (b.x - a.x) * k; it[i * 3 + 1] = a.y + (b.y - a.y) * k - deep * k * (1 - k); it[i * 3 + 2] = a.z + (b.z - a.z) * k } }
private class Hand2(root: Entity) { val m = com.jamesashley.expedition.kit.scene.Solids(900, Vector3(0f, 1f, 0f), Vector3(3f, 3f, 3f), "glove").also { root.addChild(ModelEntity(it.mesh, flat())) }
    fun at(ctx: SceneContext, k: Int, p: P3, yaw: Float, up: Boolean) { joints(ctx.jointPos, k, p, yaw, up, if (up) 0f else .9f, if (up) null else p); m.begin(); m.pen.eye(ctx.eye); Mitts.hand(m.pen, ctx.jointPos, k); m.pen.reset(); m.send() } }

/** <png> light|dark [some picks]: the whole opening and the first crossing in one living room, from the player's eyes. */
fun main(a: Array<String>) {
    val dark = "dark" in a[1]; val room = LivingRoom(dark); val pics = ArrayList<Pair<String, BufferedImage>>(); val dt = 1 / 60f; Guide.warmed(); val flags = listOf(FOOT, P3(room.sofa.x, room.sofa.y, room.sofa.z), P3(room.shelf.x, room.shelf.y, room.shelf.z))
    val r = Raster(RW, RH); fun shot(n: String, root: Entity, e: Eye) { room.paint(r, e); paintAll(root, r); val im = BufferedImage(RW, RH, 1); r.into(im, 0, 0); pics += n to im }
    fun ctxOf(root: Entity) = SceneContext(android.content.Context(), root).also { it.eye = v(E0) }
    // The look round.
    val root = Entity(); val ctx = ctxOf(root); val rigs = Models.rigs(ctx.context.assets); val six = Scouts(rigs); val people = OneMesh(root, 9000, v(FOOT), Vector3(5f, 4f, 5f)); val tour = TourView(ctx, root); runBlocking { tour.build() }; tour.show(Contours(room.scan, room.floor, E0))
    val own = Entity(); root.addChild(own); val raft = Slim(700, v(FOOT), Vector3(5f, 4f, 5f), "raft"); own.addChild(ModelEntity(raft.mesh, flat())); raft.begin(); raft.pen.let { p -> val tone = Looks.snow(1, Sky.Dawn); p.shade = false; p.reset(); p.frame(0f, 0f, 0f, 0f, 1f, 1f); Bank.lobe(p, tone, Sky.Dawn, 0f, 0f, Scouts.RAFT_U, Scouts.RAFT_V, 0f, .2f, .016f)
        for (i in 0 until 7) { val u = (i - 3) / 3.4f; Bank.lobe(p, tone, Sky.Dawn, u * Scouts.RAFT_U, Scouts.RAFT_V * (if (i % 2 == 0) .55f else .35f), .040f + .008f * (i * .6f % 1f), .026f, -.004f, i * .9f, .026f) } }; repeat(5) { raft.send() }
    val ups = floatArrayOf(2.4f, 4.6f, 6.6f); var t = 0f; var look = P3(0f, -.34f, -1f)
    fun looks(s: Float): P3 { val yaw = when { s < 3.4f -> 0f; s < 5.4f -> -.55f; s < 7.4f -> .55f; else -> 0f }; return P3(sin(yaw), -.34f, -kotlin.math.cos(yaw)) }
    fun go(to: Float) { while (t < to) { t += dt; Hold.reset(); val w = looks(t); look = (look + (w - look) * .07f); val f = ups.indices.firstOrNull { t - ups[it] in 0f..(dt * .999f) }; six.step(dt, E0, look, f?.let { flags[it] }, t > 8.4f); people.begin(v(E0)); for (q in six.figures) if (q.visible) people.add(q); people.end()
        own.move(Vector3(six.middleX, six.middleY, six.middleZ), yawQuat(six.turn)); for (i in flags.indices) tour.flag(i, flags[i].x, flags[i].y, flags[i].z, t - ups[i], .3f); tour.draw(dt, look, t < 8.4f, true) } }
    fun ahead(wide: Float = 84f) = Eye(E0, E0 + look, wide)
    val scan = "scan" in a[1] || "all" in a[1]
    if (scan) { for ((n, s) in listOf("1  Look around the room." to 1.3f, "2  Their first place" to 3.1f, "3  The next, on the sofa" to 5.5f, "4  3 places to climb." to 8.0f)) { go(s); shot(n, root, ahead()) } }
    if ("scan" in a[1]) { write(a[0], pics, 2); return }
    // Their place on the hand. The flags of the look round stay on the other pieces.
    val l1 = Pages.all[0]; val side = Entity(); val c2 = ctxOf(side); val keep = TourView(c2, side); runBlocking { keep.build() }
    var first: TourView? = null; fun others(only: List<Int>) { Hold.reset(); for (i in listOf(1, 2)) keep.flag(i, flags[i].x, flags[i].y, flags[i].z, 9f, .3f); keep.draw(dt, P3(0f, 0f, -1f), false, true); first?.let { it.flag(0, FOOT.x, FOOT.y, FOOT.z, if (0 in only) 9f else -1f, .3f); it.draw(dt, P3(0f, 0f, -1f), false, true) } }
    val campRoot = Entity(); side.addChild(campRoot); val camp = CampView(c2, campRoot); runBlocking { camp.build(l1.level.sky, l1.level) }; val keep1 = TourView(c2, side); runBlocking { keep1.build() }; var tent = FOOT + P3(-.03f, .20f, .26f)
    first = keep1; repeat(222) { others(listOf(0, 1, 2)); camp.draw(tent, false, false, null, dt, 1f, showPalm = tent - P3(0f, .06f, 0f)) }; shot("5  The open hand is shown", side, Eye(E0, FOOT + P3(0f, .10f, -.1f), 78f))
    val gRoot = Entity(); side.addChild(gRoot); val glove = Hand2(gRoot); val s = Stand(FOOT, 0f, Base.Top)
    fun palm(n: Int, firm: Float) = repeat(n) { others(listOf(1, 2)); val p = tent - P3(0f, .03f, 0f); glove.at(c2, 1, p, -.35f, true); camp.draw(tent, true, false, s, dt, 1f, null, l1.level.camp, p, null, firm, ahead = P3(-.34f, 0f, -.94f)) }
    palm(70, 0f); tent = FOOT + P3(-.10f, .13f, .16f); palm(70, .9f); shot("6  Carried to the first place", side, Eye(E0, FOOT + P3(0f, .20f, -.1f), 92f))
    gRoot.move(PARKED); repeat(80) { others(listOf(1, 2)); camp.draw(tent, false, false, s, dt, 1f, s, l1.level.camp) }; campRoot.move(PARKED)
    val e9 = Eye(E0, FOOT + P3(0f, .22f, -.1f), 82f); val rock = Massif(l1.level); val st = Stage(l1, rock, Base.Top); val run = st.run; val mRoot = Entity(); side.addChild(mRoot); val view = PeakView(c2, mRoot); runBlocking { view.build(run, rock, s); view.finish() }
    if ("rise" in a[1]) { pics.clear(); var f = 0; for (n in listOf(8, 16, 24, 34, 46, 62, 84, 110, 130)) { while (f < n) { f++; Hold.reset(); others(listOf(1, 2)); view.draw(run, emptyList(), dt, 1f) }; shot("rise ${n / 60f}", side, e9) }; write(a[0], pics, 3); return }
    repeat(62) { Hold.reset(); others(listOf(1, 2)); view.draw(run, emptyList(), dt, 1f) }; shot("7  The mountain rises", side, e9)
    val ev = ArrayList<Event>(); repeat(140) { Hold.reset(); view.draw(run, emptyList(), dt, 1f) }; repeat(330) { Hold.reset(); others(listOf(1, 2)); run.step(dt); ev.clear(); run.drain(ev); view.draw(run, ev, dt, 1f) }; shot("8  The first rope", side, e9)
    // The summit, and the rope to the shelf.
    var done = false
    try { playThrough(1, 3.4f) { st2, _, top, v2, over -> if (over > 3.2f && !done) { done = true; val c3 = ctxOf(top); val run2 = st2.run; val sum = run2.anchors.filter { it.flag > 0 }.maxByOrNull { it.at.y }!!.at; val from = sum + P3(0f, .12f, 0f); val land = flags[2]; val pole = land + P3(0f, .25f, 0f)
        fun ctxIn(p: PeakView): SceneContext { val f = PeakView::class.java.getDeclaredField("ctx"); f.isAccessible = true; return f.get(p) as SceneContext }; ctxIn(v2).eye = v(E0)
        val cross = Entity(); top.addChild(cross); val cv = CrossingView(c3, cross); cv.build(); val k2 = TourView(c3, cross); runBlocking { k2.build() }; val e = Eye(E0 + P3(-.10f, .05f, .10f), FOOT + P3(.42f, .24f, -.5f), 84f); c3.eye = v(e.at)
        fun both(n: Int, end: P3, sag: Float, waits: Boolean, hot: Boolean, help: Boolean, tied: Boolean, fade: Float = 1f, rope: Float = 1f): FloatArray { val line = hang(from, end, sag); repeat(n) { Hold.reset(); k2.flag(0, flags[1].x, flags[1].y, flags[1].z, 9f, 0f); k2.draw(dt, P3(0f, 0f, -1f), false, true); v2.draw(run2, emptyList(), dt, fade); cv.draw(dt, line, end, waits, hot, help, land, .25f, false, null, rope, tied) }; return line }
        both(90, from, .1f, true, false, false, false); both(168, from, .1f, true, false, true, false); shot("9  The next flag calls", top, e)
        val h2 = Entity(); top.addChild(h2); val g2 = Hand2(h2); val tip = P3(.44f, FOOT.y + .30f, -.42f); g2.at(c3, 1, tip, -.2f, false); both(40, tip, .1f, false, false, false, false); shot("10  The rope in the hand", top, e); h2.move(PARKED)
        val line = both(40, pole, .05f, false, false, false, true); val pf = PeakView::class.java.getDeclaredField("party"); pf.isAccessible = true; (pf.get(v2) as Entity?)?.move(PARKED)
        val slide = Slide(Models.rigs(c3.context.assets)); val men = OneMesh(cross, 9000, v(FOOT), Vector3(5f, 4f, 5f)); slide.begin(v2.cast.figures); var clock = 0f
        fun ride(n: Int, fade: Float = 1f) = repeat(n) { clock += dt; slide.step(dt, e.at, line, 33, land, clock, 1.6f, .55f); men.begin(v(e.at)); for (q in slide.figures) if (q.visible) men.add(q); men.end(); both(1, pole, .05f, false, false, false, true, fade, if (slide.home) 0f else 1f); (pf.get(v2) as Entity?)?.move(PARKED) }
        ride(150); shot("11  Over the real gap", top, e)
        ride(170, .55f); val l2 = Pages.all[1]; val s2 = Stand(P3(land.x - .02f, land.y, land.z), -.62f, Base.Top); val rock2 = Massif(l2.level); val stage2 = Run2(l2, rock2, s2); val nRoot = Entity(); top.addChild(nRoot); val next = PeakView(ctxOf(nRoot).also { it.eye = v(e.at) }, nRoot); runBlocking { next.build(stage2, rock2, s2); next.finish() }
        repeat(74) { Hold.reset(); next.draw(stage2, emptyList(), dt, 1f) }; slide.home = true; ride(40, .3f); shot("12  The next mountain rises", top, e); ride(100, .0f); repeat(240) { Hold.reset(); next.draw(stage2, emptyList(), dt, 1f) }; shot("13  The next mountain stands", top, e); shot("14  seen near", top, Eye(land + P3(-.35f, .50f, .85f), land + P3(0f, .25f, 0f), 60f)); val low = P3(flags[1].x + .1f, flags[1].y, flags[1].z); val s3 = Stand(low, .55f, Base.Top); val rock3 = Massif(l2.level); val st3 = Run2(l2, rock3, s3); val oRoot = Entity(); top.addChild(oRoot); val third = PeakView(ctxOf(oRoot).also { it.eye = v(E0) }, oRoot); runBlocking { third.build(st3, rock3, s3); third.finish() }; repeat(74) { Hold.reset(); third.draw(st3, emptyList(), dt, 1f) }; shot("15  the same, rising on the sofa", top, Eye(E0, low + P3(.5f, .2f, 0f), 84f)); throw IllegalStateException("done") } } } catch (x: IllegalStateException) { if (x.message != "done") throw x }
    write(a[0], pics, 3)
}
/** A run of [p] at [s], as the film's own [Stage] makes them only at [FOOT]. */
private fun Run2(p: com.jamesashley.expedition.levels.Page, rock: Massif, s: Stand): Run = Trek(p.level.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), E0, Tuning(), 0)
private fun write(to: String, pics: List<Pair<String, BufferedImage>>, n: Int) { val im = BufferedImage(RW * n, (pics.size + n - 1) / n * (RH + 34), 1); val g = im.createGraphics(); g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.font = java.awt.Font("Arial", 1, 24)
    for ((i, p) in pics.withIndex()) { val x = i % n * RW; val y = i / n * (RH + 34); g.drawImage(p.second, x, y + 34, null); g.drawString(p.first, x + 10, y + 26) }; javax.imageio.ImageIO.write(im, "png", File(to)) }
