package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Slide
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.glow
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Tones
import com.jamesashley.expedition.view.CrossingView
import com.jamesashley.expedition.view.Guide
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.Slim
import com.jamesashley.expedition.view.Tint
import com.jamesashley.expedition.view.face
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What is seen of a crossing, for [Passage]. */
internal interface PassageSight {
    /** Makes it once; false when it cannot be made. */ suspend fun build(): Boolean
    /** Another crossing, to the mountain of [level]. */ fun begin(level: Level)
    /** The six leave the mountain they are on. */ fun leave()
    /** Every frame. [sunk]: the old mountain goes, and the rope with it; [ups]: seconds since the new one rises, or below 0. */ fun draw(dt: Float, c: Crossing, sunk: Boolean, ups: Float)
    /** The dots that lead to the flag, before [draw]. */ fun lead(trail: Trail) {}
    /** Every frame without a crossing. */ fun rest() {}
    fun hide(); fun close()
}

/**
 * A crossing as it is seen: the rope, its flag and the hand of light ([CrossingView]), and the six on the rope ([Slide]) in a mesh of their own. Made once, before
 * the first crossing, and kept, for meshes made while the player looks on cost frames. [party]: the mountain's own six, and [left]: they are on the rope now, so
 * the mountain draws them no more; [back]: it draws them again. [load]: the bytes the mountain gave to the renderer in the last frame. It gives much in one frame and little in
 * the next, and what is large here goes in between. Main thread. [draw] or [rest] once a frame.
 */
internal class PassageView(private val ctx: SceneContext, private val party: () -> List<Figure>?, private val left: () -> Unit, private val load: () -> Int = { 0 }, private val back: () -> Unit = {}) : PassageSight {
    private val root = Entity().place(PARKED); private val crew = Entity().place(PARKED); private var dots: Slim? = null; private var trail: Trail? = null; private var strewn = 0; private var rope: CrossingView? = null; private var men: OneMesh? = null; private var slide: Slide? = null; private var making = false; private var closed = false
    private val tint = FloatArray(3) { 1f }; private val tintTo = FloatArray(3) { 1f }; private var cord = 1f; private var turn = 0; private var wiped = 0
    /** What the mountain sent in the last frame and in the one before it; frames the six have been held back; uploads of them in this crossing, and whether they are seen here. */
    private var last = 0; private var before = 0; private var kept = 0; private var came = 0; private var here = false
    /** Bytes given to the renderer in the last frame. */
    var sent = 0; private set

    override suspend fun build(): Boolean {
        while (making) delay(16); if (slide != null) return true; if (closed) return false; making = true
        try {
            val rigs = withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) }; if (closed) return false
            ctx.root.addChild(root); root.addChild(crew); val e = ctx.eye; rope = CrossingView(ctx, root).also { it.build() }; delay(60); if (closed) return false
            dots = Slim(Trail.MOST * 6, Vector3(e.x, e.y - 0.5f, e.z), Vector3(6f, 3f, 6f), "trail").also { root.addChild(ModelEntity(it.mesh, glow(Color4(1f, 1f, 1f, 1f), Guide.EDGE))) }; delay(30); if (closed) return false
            men = OneMesh(crew, QUADS, Vector3(e.x, e.y - 0.5f, e.z), Vector3(6f, 3f, 6f)); slide = Slide(rigs); return true
        } catch (x: CancellationException) { throw x } catch (x: Exception) { Log.e(Kit.TAG, "crossing: not made", x); return false } finally { making = false }
    }
    override fun begin(level: Level) { Tint.props(level.sky).copyInto(tintTo); val s = Tones.toward(level.sky); men?.light?.from(s.x, s.y, s.z); cord = 1f; turn = 0; came = 0; here = false; crew.move(PARKED) }
    override fun leave() {
        val all = party() ?: return; slide?.begin(all)
        // In the light of the mountain they leave; that of the next comes over them on the way.
        val f = all.firstOrNull { it.visible } ?: all[0]; tint[0] = f.tintR; tint[1] = f.tintG; tint[2] = f.tintB
    }

    /** The mountain's uploads go in turn, so now comes what came two frames ago. */
    private fun next() { before = last; last = load(); sent = 0 }
    /** The mountain sends little in this frame; or it has sent much for so long that nobody can wait. */
    private fun free(): Boolean { if (before > HEAVY && kept < KEEPS) { kept++; return false }; kept = 0; return true }
    /** Blanks what the six's mesh holds of the crossing before, and the first time all of it: some 160 KB, in the mountain's light frames, while they still cheer. */
    override fun rest() { next(); val m = men ?: return; if (wiped >= WIPES || !free() || !Hold.open()) return; m.begin(ctx.eye); val ok = m.end(); if (ok) wiped++; sent += m.bytes; if (m.callNs > 0L) Hold.after(m.callNs, ok) }
    override fun lead(trail: Trail) { this.trail = trail }
    /** A dot is an eight-sided disc, three quads each: an ink edge, for a light wall, and the guide hand's violet, which turns pale where the light runs. */
    private fun strew() {
        val m = dots ?: return; val t = trail ?: return; if (t.n == 0 && strewn == 0) return; val p = m.pen; m.begin(); p.reset(); val was = p.shade; p.shade = false
        for (i in 0 until t.n) { val o = i * 3; val r = t.size[i]; if (r < 1e-4f) continue; p.face(ctx.eye, t.at[o], t.at[o + 1], t.at[o + 2]); p.color(INK[0], INK[1], INK[2]); eight(p, r, 0f); val l = t.lit[i]; p.color(DEEP[0] + (PALE[0] - DEEP[0]) * l, DEEP[1] + (PALE[1] - DEEP[1]) * l, DEEP[2] + (PALE[2] - DEEP[2]) * l); eight(p, r * 0.78f, r * 0.1f) }
        p.reset(); p.shade = was; if (m.send()) strewn = if (t.n > 0) WIPES else strewn - 1; sent += m.sent
    }
    private fun eight(p: Pen, r: Float, z: Float) { val a = r * 0.924f; val b = r * 0.383f
        p.quad(-b, -a, z, b, -a, z, a, -b, z, -a, -b, z, 0f, 0f, 1f); p.quad(-a, -b, z, a, -b, z, a, b, z, -a, b, z, 0f, 0f, 1f); p.quad(-a, b, z, a, b, z, b, a, z, -b, a, z, 0f, 0f, 1f) }

    override fun draw(dt: Float, c: Crossing, sunk: Boolean, ups: Float) {
        next(); val v = rope ?: return; val m = men ?: return; val s = slide ?: return; val w = c.way; val n = c.line.size
        if (sunk) cord = (cord - dt / SINKS).coerceAtLeast(0f)
        v.draw(dt, c.line, P3(c.line[n - 3], c.line[n - 2], c.line[n - 1]), c.phase == Crossing.Phase.Waits, c.hot, c.help, w.land, w.end.y - w.land.y, w.stand.on == Base.Cloud, w.peg, if (ups < 0f) 1f else 1f - smooth(ups / GOES), c.phase >= Crossing.Phase.Slides, cord); sent += v.sent; strew()
        // From the start they are here and not on the mountain: they turn to the flag and point at it.
        run {
            if (!here) party()?.let { s.begin(it) }
            if (c.phase >= Crossing.Phase.Flies) for (i in 0..2) tint[i] += (tintTo[i] - tint[i]) * (dt / 0.5f).coerceAtMost(1f)
            // They shrink to the mountain's own size, and are gone when the tent comes up among them.
            s.home = ups >= 0f; s.soft = w.stand.on == Base.Top && w.flag.piece.label.let { it == Label.Sofa || it == Label.Bed }; s.step(dt, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), if (c.phase < Crossing.Phase.Slides) w.line else c.line, Ways.POINTS, w.land, c.clocked, c.ride, Across.NEXT, if (ups < 0f) 1f else 1f - smooth((ups - 0.55f) / 0.35f))
            // While all of them stand, they let the mountain's large frames pass; and the first two of the next mountain, which are its largest.
            val rides = c.clocked > -dt && c.clocked < c.ride + (Crossing.SIX - 1) * Across.NEXT + Slide.OFF + dt
            if ((rides || ups !in 0f..FIRST && free()) && Hold.open()) { m.begin(ctx.eye); for (i in s.figures.indices) { val f = s.figures[i]; if (f.visible && f.fade > 0.02f) { f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]; m.add(f) } }; val ok = m.end(); sent += m.bytes; if (ok) came++; if (m.callNs > 0L) Hold.after(m.callNs, ok) }
            // Until all of the renderer's copies have them they stay the mountain's, and their mesh is out of sight.
            if (!here && turn >= SENDS && (came >= COMES || rides)) { here = true; crew.move(Vector3(0f, 0f, 0f)); left() }
        }
        // The rope is seen only when every copy of its mesh is of this crossing.
        if (turn < SENDS && v.sent > 0 && ++turn == SENDS) root.move(Vector3(0f, 0f, 0f))
    }
    override fun hide() { root.move(PARKED); crew.move(PARKED); wiped = 0; if (here) { here = false; back() } }
    override fun close() { closed = true; rope?.close(); rope = null; dots?.mesh?.close(); dots = null; men?.close(); men = null; slide = null; root.removeFromParent() }

    /** The six as they are drawn now, for pictures. */
    internal val figures get() = slide?.figures ?: emptyList()
    /** Quads of the six in the last upload, and those that found no room. */
    internal val quads get() = men?.quads ?: 0; internal val lost get() = men?.lost ?: 0

    private companion object {
        /** The guide hand's own two: its edge and its light (view/Guide.kt, DEEP and PALE). */
        private fun ink(hex: Int) = FloatArray(3) { Math.pow(((hex shr (16 - 8 * it)) and 255) / 255.0, 2.2).toFloat() }
        val INK = ink(0x152F4A); val DEEP = ink(0x7A5CF5); val PALE = ink(0xF1EBFF)
        /** The rope goes with the old mountain, the flag as the new one comes, seconds. */ const val SINKS = 0.45f; const val GOES = 0.9f
        /** Uploads until what is drawn may be seen, of the rope and of the six; and until the last crossing is forgotten. */ const val SENDS = 5; const val COMES = 4; const val WIPES = 4
        /** The six's quads at most; CrossPic.kt prints how many there were. */ const val QUADS = 2600
        /** More than this from the mountain, bytes, and the six wait a frame, so many in a row at most; and the first seconds of the next mountain. */ const val HEAVY = 60 * 1024; const val KEEPS = 3; const val FIRST = 0.03f
    }
}
