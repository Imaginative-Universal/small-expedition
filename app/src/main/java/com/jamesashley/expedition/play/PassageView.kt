package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Slide
import com.jamesashley.expedition.figure.sdk.Models
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Tones
import com.jamesashley.expedition.view.CrossingView
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.Tint
import com.pico.spatial.core.ecs.Entity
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
    fun hide(); fun close()
}

/**
 * A crossing as it is seen: the rope, its flag and the hand of light ([CrossingView]), and the six on the rope ([Slide]) in a mesh of their own. Made once, before
 * the first crossing, and kept, for meshes made while the player looks on cost frames. [party]: the mountain's own six, and [left]: they are on the rope now, so
 * the mountain draws them no more. Main thread. [draw] once a frame.
 */
internal class PassageView(private val ctx: SceneContext, private val party: () -> List<Figure>?, private val left: () -> Unit) : PassageSight {
    private val root = Entity().place(PARKED); private var rope: CrossingView? = null; private var men: OneMesh? = null; private var slide: Slide? = null; private var making = false; private var closed = false
    private val tint = FloatArray(3) { 1f }; private val tintTo = FloatArray(3) { 1f }; private var cord = 1f; private var turn = 0; private var wiped = 0
    /** Bytes given to the renderer in the last frame. */
    var sent = 0; private set

    override suspend fun build(): Boolean {
        while (making) delay(16); if (slide != null) return true; if (closed) return false; making = true
        try {
            val rigs = withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) }; if (closed) return false
            ctx.root.addChild(root); val e = ctx.eye; rope = CrossingView(ctx, root).also { it.build() }; delay(60); if (closed) return false
            men = OneMesh(root, QUADS, Vector3(e.x, e.y - 0.5f, e.z), Vector3(6f, 3f, 6f)); slide = Slide(rigs); return true
        } catch (x: CancellationException) { throw x } catch (x: Exception) { Log.e(Kit.TAG, "crossing: not made", x); return false } finally { making = false }
    }
    override fun begin(level: Level) { Tint.props(level.sky).copyInto(tintTo); val s = Tones.toward(level.sky); men?.light?.from(s.x, s.y, s.z); cord = 1f; turn = 0; wiped = 0 }
    override fun leave() {
        val all = party() ?: return; slide?.begin(all); left()
        // In the light of the mountain they leave; that of the next comes over them on the way.
        val f = all.firstOrNull { it.visible } ?: all[0]; tint[0] = f.tintR; tint[1] = f.tintG; tint[2] = f.tintB
    }

    override fun draw(dt: Float, c: Crossing, sunk: Boolean, ups: Float) {
        sent = 0; val v = rope ?: return; val m = men ?: return; val s = slide ?: return; val w = c.way; val n = c.line.size
        // What the six's mesh holds of the crossing before is blanked first, and alone: the first time it is sent whole, 210 KB.
        if (wiped < WIPES) { if (Hold.open()) { m.begin(ctx.eye); if (m.end()) wiped++; sent = m.bytes }; return }
        if (sunk) cord = (cord - dt / SINKS).coerceAtLeast(0f)
        v.draw(dt, c.line, P3(c.line[n - 3], c.line[n - 2], c.line[n - 1]), c.phase == Crossing.Phase.Waits, c.hot, c.help, w.land, w.end.y - w.land.y, w.stand.on == Base.Cloud, w.peg, if (ups < 0f) 1f else 1f - smooth(ups / GOES), c.phase >= Crossing.Phase.Slides, cord); sent += v.sent
        if (c.phase >= Crossing.Phase.Flies) {
            for (i in 0..2) tint[i] += (tintTo[i] - tint[i]) * (dt / 0.5f).coerceAtMost(1f)
            // They shrink to the mountain's own size, and are gone when the tent comes up among them.
            s.home = ups >= 0f; s.step(dt, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), c.line, Ways.POINTS, w.land, c.clocked, c.ride, Across.NEXT, if (ups < 0f) 1f else 1f - smooth((ups - 0.55f) / 0.35f))
            if (Hold.open()) { m.begin(ctx.eye); for (i in s.figures.indices) { val f = s.figures[i]; if (f.visible && f.fade > 0.02f) { f.tintR = tint[0]; f.tintG = tint[1]; f.tintB = tint[2]; m.add(f) } }; val ok = m.end(); sent += m.bytes; if (m.callNs > 0L) Hold.after(m.callNs, ok) }
        }
        // The rope is seen only when every copy of its mesh is of this crossing.
        if (turn < SENDS && v.sent > 0 && ++turn == SENDS) root.move(Vector3(0f, 0f, 0f))
    }
    override fun hide() { root.move(PARKED) }
    override fun close() { closed = true; rope?.close(); rope = null; men?.close(); men = null; slide = null; root.removeFromParent() }

    /** The six as they are drawn now, for pictures. */
    internal val figures get() = slide?.figures ?: emptyList()

    private companion object {
        /** The rope goes with the old mountain, the flag as the new one comes, seconds. */ const val SINKS = 0.45f; const val GOES = 0.9f
        /** Uploads until what is drawn may be seen, of the rope and of the six; the six's quads at most, as on the mountain. */ const val SENDS = 5; const val WIPES = 4; const val QUADS = 3400
    }
}
