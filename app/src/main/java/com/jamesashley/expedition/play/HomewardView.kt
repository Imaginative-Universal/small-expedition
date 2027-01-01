package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Deed
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Slide
import com.jamesashley.expedition.figure.Wake
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.glow
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.view.Act
import com.jamesashley.expedition.view.CrossingView
import com.jamesashley.expedition.view.Guide
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.Meshes
import com.jamesashley.expedition.view.Prop
import com.jamesashley.expedition.view.Shed
import com.jamesashley.expedition.view.Slim
import com.jamesashley.expedition.view.bake
import com.jamesashley.expedition.view.face
import com.jamesashley.expedition.view.model
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * The seven on the rope home, as [Homeward] says where each is: Hob last. They wait on the summit and point, ride with their scarves out and snow behind them, wave the next one
 * on from beside the pole, and cheer on the hand. Knows nothing of the SDK. `crew.begin(cast.figures)`, then once a frame `crew.step(dt, eye, h)` and draw [figures].
 */
internal class HomewardCrew(rigs: List<Rig>) {
    val figures: List<Figure> = rigs.take(Homing.SEVEN).map { Figure(it) }
    private val wakes = Array(Homing.SEVEN) { Wake(rigs[0].toys) }
    private val sx = FloatArray(Homing.SEVEN); private val sy = FloatArray(Homing.SEVEN); private val sz = FloatArray(Homing.SEVEN); private val big = FloatArray(Homing.SEVEN) { Figure.MAN }; private val out = FloatArray(3); private var t = 0f

    /** They set out from where the mountain's own seven stand now, and as large. */
    fun begin(from: List<Figure>) {
        val a = from.firstOrNull { it.visible } ?: from.first(); t = 0f
        for (i in figures.indices) { val f = from.firstOrNull { it.id == i && it.visible } ?: a; sx[i] = f.x; sy[i] = f.y; sz[i] = f.z; big[i] = f.big; wakes[i].clear(); figures[i].wake = wakes[i]; figures[i].worn = f.worn }
    }
    fun step(dt: Float, e: P3, h: Homeward, fade: Float = 1f) {
        t += dt; val land = h.way.land; val n = h.line.size; var wx = h.way.line[n - 3] - h.way.line[0]; var wz = h.way.line[n - 1] - h.way.line[2]; val w = sqrt(wx * wx + wz * wz).coerceAtLeast(0.01f); wx /= w; wz /= w; val all = h.phase >= Homeward.Phase.Rests
        for (q in ROW.indices) { val i = ROW[q]; val f = figures[i]; val on = h.on[q]; val c = h.clock(q)
            big[i] += ((if (on == Homeward.On.Summit) Figure.MAN else h.size[q]) - big[i]) * (dt / 0.25f).coerceAtMost(1f)
            f.tight = true; f.big = big[i]; f.fade = fade; f.clock = c; f.wave = 0f; f.cheer = 0f; f.deed = null; f.pointing = null; f.gazing = null; f.dread = false; f.left = 1f; f.onRope = false; f.steady = 1f; f.state = ClimberState.Wait
            h.at(q, out)
            when (on) {
                Homeward.On.Summit -> { f.place(sx[i], sy[i], sz[i]); f.faceX = wx; f.faceZ = wz; if (q % 2 == 1) f.pointing = land else { f.deed = Deed.Shade; f.deedT = t; f.deedN = i } }
                Homeward.On.Rope -> { f.faceX = wx; f.faceZ = wz; f.dread = i == Figure.EVAN && !f.worn.high; val k = (c / Slide.LEAP).coerceAtMost(1f); val m = k * k * (3 - 2 * k)
                    if (k < 1f) { f.cheer = 1f; f.place(sx[i] + (out[0] - sx[i]) * m, sy[i] + (out[1] - sy[i]) * m + 0.010f * big[i] * 4f * k * (1f - k), sz[i] + (out[2] - sz[i]) * m) }
                    else { val low = out[1] + Homing.HANGS * h.size[q]; f.state = ClimberState.Zip; f.onRope = true; f.ropeT = h.t(q); f.place(out[0], low, out[2]) } }
                Homeward.On.Pole -> { f.place(out[0], out[1], out[2]); val ex = e.x - out[0]; val ez = e.z - out[2]; val g = sqrt(ex * ex + ez * ez).coerceAtLeast(0.01f)
                    if (c < Homing.OFF) { f.faceX = -wx; f.faceZ = -wz; f.cheer = 1f } else if (all) { f.faceX = ex; f.faceZ = ez; f.gazing = e; f.cheer = 1f } else { f.faceX = -wx + 0.7f * ex / g; f.faceZ = -wz + 0.7f * ez / g; if (c < 1.8f) { f.deed = Deed.Come; f.deedT = c - Homing.OFF; f.deedN = i } else f.wave = 1f } }
                else -> { f.place(out[0], out[1], out[2]); f.faceX = e.x - out[0]; f.faceZ = e.z - out[2]; f.gazing = e
                    if (c < Homing.STEP) f.cheer = 1f else if (h.sits) { f.state = ClimberState.Ride; f.steady = 0f } else if (all) { if (q % 2 == 0) f.wave = 1f else f.cheer = 1f } else f.state = ClimberState.Ride }
            }
            wakes[i].step(dt, on == Homeward.On.Rope && c > Slide.LEAP, out[0], out[1], out[2], big[i], e.x, e.z)
        }
        for (f in figures) f.step(dt, e.x, e.y, e.z)
    }
    companion object { /** Who rides when: as on every crossing, and Hob last. */ val ROW = intArrayOf(Figure.DOT, Figure.ADA, Figure.CORA, Figure.FITZ, Figure.BRAM, Figure.EVAN, Figure.HOB) }
}

/**
 * The rope home as it is seen: the long rope, its flag, the dots of light to it, the hand of light that shows the carry and then the open palm under the pole, the seven, and
 * the carved hand. Made while they cheer at the summit of the last expedition, and only when the rope is wanted. [left]: the seven are drawn here from now on. Main thread; [draw] once a frame.
 */
internal class HomewardView(private val ctx: SceneContext, private val party: () -> List<Figure>?, private val load: () -> Int = { 0 }, private val left: () -> Unit) {
    private val root = Entity().place(PARKED); private val meshes = Meshes(); private var rope: CrossingView? = null; private var dots: Slim? = null; private var men: OneMesh? = null; private var crew: HomewardCrew? = null; private var palm: Guide? = null; private var wood: Prop? = null
    private var making = false; private var closed = false; private var turn = 0; private var here = false; private var strewn = 0; private var cord = 1f; private var tall = 0f; private val tint = FloatArray(3) { 1f }
    /** Bytes given to the renderer in the last frame. */ var sent = 0; private set
    internal val figures get() = crew?.figures ?: emptyList(); internal val quads get() = men?.quads ?: 0; internal val lost get() = men?.lost ?: 0

    /** Makes it once; false when it cannot be made. */
    suspend fun build(): Boolean {
        while (making) delay(16); if (crew != null) return true; if (closed) return false; making = true
        try {
            val rigs = withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) }; val shed = Shed(ctx.context); shed.load("hand_wood", "tent_open"); if (closed) return false
            ctx.root.addChild(root); val e = ctx.eye; val mid = Vector3(e.x, e.y - 0.5f, e.z); val half = Vector3(6f, 3f, 6f)
            rope = CrossingView(ctx, root).also { it.build() }; delay(60); if (closed) return false
            dots = Slim(Trail.MOST * 6, mid, half, "trail home").also { root.addChild(ModelEntity(meshes.keep(it.mesh), meshes.keep(glow(Color4(1f, 1f, 1f, 1f), Guide.EDGE)))) }; delay(30); if (closed) return false
            palm = Guide(root, meshes, palmOnly = true); wood = Prop(meshes.keep(bake("hand home") { it.model(shed["hand_wood"]) }), meshes.keep(flat()), root); delay(30); if (closed) return false
            tent = Prop(meshes.keep(bake("tent home") { it.model(shed["tent_open"]) }), meshes.keep(flat()), root); delay(30); if (closed) return false
            men = OneMesh(root, QUADS, mid, half); crew = HomewardCrew(rigs); return true
        } catch (x: CancellationException) { throw x } catch (x: Exception) { Log.e(Kit.TAG, "home: not made", x); return false } finally { making = false }
    }
    /** The seven leave the mountain they are on. [camp]: where the tent comes up when that mountain goes; null, nowhere. */
    fun begin(camp: P3?) { this.camp = camp; pitched = 0f; tent?.hide(); val all = party() ?: return; crew?.begin(all); val f = all.firstOrNull { it.visible } ?: all[0]; tint[0] = f.tintR; tint[1] = f.tintG; tint[2] = f.tintB; turn = 0; here = false; cord = 1f; tall = 0f; strewn = 0 }

    /** [sunk]: the mountain goes, and the rope with it; the flag stays, for this is home. [fade]: 1, and to 0 when the next climb comes and all of it shrinks away. */
    fun draw(dt: Float, h: Homeward, trail: Trail, sunk: Boolean, fade: Float = 1f) {
        val v = rope ?: return; val m = men ?: return; val c = crew ?: return; val w = h.way; val n = h.line.size; sent = 0; val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z)
        if (sunk) cord = (cord - dt / SINKS).coerceAtLeast(0f); val carry = h.phase == Homeward.Phase.Carry
        v.draw(dt, h.line, P3(h.line[n - 3], h.line[n - 2], h.line[n - 1]), carry && h.rope.phase == Crossing.Phase.Waits, carry && h.rope.hot, h.help, w.land, w.end.y - w.land.y, false, w.peg, smooth(fade), h.phase >= Homeward.Phase.Rides, cord); sent += v.sent
        strew(trail); val p = h.cup; val at = p ?: w.end; palm?.draw(if (p != null && h.time - tiedAt(h) > SHOWS) Act.Offer else null, at, at, ctx.eye, dt)
        val x = h.wood; tall = if (x == null) 0f else (tall + dt / 0.35f).coerceAtMost(1f); val k = smooth(tall) * smooth(fade); if (x != null && k > 0.02f) wood?.put(x.x, x.y, x.z, k, yawQuat(atan2(eye.x - x.x, eye.z - x.z))) else wood?.hide()
        val g = camp; if (g != null && sunk) { pitched = (pitched + dt / PITCH).coerceAtMost(1f); val u = smooth(pitched) * smooth(fade); val over = 0.18f * kotlin.math.sin(Math.PI.toFloat() * pitched) * (1f - pitched) * fade; tent?.grow(g.x, g.y, g.z, Homing.RIDES * u, Homing.RIDES * (u + over), yawQuat(atan2(eye.x - g.x, eye.z - g.z))) }
        c.step(dt, eye, h, smooth(fade))
        // While all of them stand, they let the mountain's large frames pass.
        before = last; last = load(); if ((h.phase == Homeward.Phase.Rides || free()) && Hold.open()) { m.begin(ctx.eye); for (f in c.figures) if (f.visible && f.fade > 0.02f) { f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]; m.add(f) }; val ok = m.end(); sent += m.bytes; if (m.callNs > 0L) Hold.after(m.callNs, ok)
            // Seen only when every copy of the meshes is of this crossing; until then the seven stay the mountain's.
            if (ok && turn < SENDS && ++turn == SENDS) { root.move(Vector3(0f, 0f, 0f)); here = true; left() } }
    }
    private var tied = -1f; private var tent: Prop? = null; private var camp: P3? = null; private var pitched = 0f
    /** What the mountain sent in the last frame and in the one before it, and how many frames the seven have been held back for it: as in [PassageView]. */
    private var last = 0; private var before = 0; private var kept = 0
    private fun free(): Boolean { if (before > HEAVY && kept < KEEPS) { kept++; return false }; kept = 0; return true }
    private fun tiedAt(h: Homeward): Float { if (h.phase == Homeward.Phase.Carry) tied = -1f else if (tied < 0f) tied = h.time; return if (tied < 0f) h.time else tied }
    private fun strew(t: Trail) { val m = dots ?: return; if (t.n == 0 && strewn == 0) return; val p = m.pen; m.begin(); p.reset(); val was = p.shade; p.shade = false
        for (i in 0 until t.n) { val o = i * 3; val r = t.size[i]; if (r < 1e-4f) continue; p.face(ctx.eye, t.at[o], t.at[o + 1], t.at[o + 2]); p.color(INK[0], INK[1], INK[2]); eight(p, r, 0f); val l = t.lit[i]; p.color(DEEP[0] + (PALE[0] - DEEP[0]) * l, DEEP[1] + (PALE[1] - DEEP[1]) * l, DEEP[2] + (PALE[2] - DEEP[2]) * l); eight(p, r * 0.78f, r * 0.1f) }
        p.reset(); p.shade = was; if (m.send()) strewn = if (t.n > 0) 4 else strewn - 1; sent += m.sent }
    /** An eight-sided disc of [r], lifted by [z]. */
    private fun eight(p: com.jamesashley.expedition.kit.scene.Pen, r: Float, z: Float) { val a = r * 0.924f; val b = r * 0.383f
        p.quad(-b, -a, z, b, -a, z, a, -b, z, -a, -b, z, 0f, 0f, 1f); p.quad(-a, -b, z, a, -b, z, a, b, z, -a, b, z, 0f, 0f, 1f); p.quad(-a, b, z, a, b, z, b, a, z, -b, a, z, 0f, 0f, 1f) }
    fun hide() { root.move(PARKED); here = false }
    fun close() { closed = true; rope?.close(); rope = null; men?.close(); men = null; crew = null; palm = null; wood = null; tent = null; dots = null; meshes.close(root) }

    private companion object {
        private fun ink(hex: Int) = FloatArray(3) { Math.pow(((hex shr (16 - 8 * it)) and 255) / 255.0, 2.2).toFloat() }
        /** The edge of a dot, for a light wall; and the guide hand's own two. */ val INK = ink(0x152F4A); val DEEP = ink(0x7A5CF5); val PALE = ink(0xF1EBFF); const val SINKS = 0.45f; const val PITCH = 0.8f; const val SENDS = 5; const val HEAVY = 60 * 1024; const val KEEPS = 3; const val QUADS = 3400
        /** The palm of light comes so long after the rope is tied, seconds. */ const val SHOWS = 0.3f
    }
}
