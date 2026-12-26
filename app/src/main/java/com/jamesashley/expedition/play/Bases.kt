package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.view.BaseView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * The rock under lifted mountains ([Base.Rock]). It is there before its mountain: on it stand the flag at the far end of the rope and the six who land there. Then it carries the
 * mountain, and it goes with it. Belongs to [Mountains], which draws it every frame. Main thread.
 */
internal class Bases(private val the: TheGame) {
    private class One(val stand: Stand, val view: BaseView) { lateinit var mesh: Deferred<FloatArray?>; var k = 0f; var sky = Sky.Dawn; var late = 0f }
    private val all = ArrayList<One>()

    /** The rock under [stand] for expedition [id]'s mountain, made once: its triangles in the mountain's frame; null when none can be there. */
    fun make(stand: Stand, id: Int): Deferred<FloatArray?> {
        all.firstOrNull { it.stand === stand }?.let { return it.mesh }
        val one = One(stand, BaseView(the.ctx, stand)); all += one; one.sky = the.trip.levelOf(id).sky
        one.mesh = the.ctx.scope.async {
            val t = System.nanoTime()
            try { val m = one.view.build(the.trip.rock(the.ctx.scope, id).await()); Log.i(Kit.TAG, if (m == null) "base: no room for rock under it" else "base: %.2f m of rock, ${m.count} facets, %.0f ms".format(stand.drop, (System.nanoTime() - t) / 1e6)); m?.pos }
            catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e(Kit.TAG, "base: not made", e); null }
        }
        return one.mesh
    }

    /** How much of its height the rock under [stand] has now, 0..1; 1 where there is none. */
    fun high(stand: Stand): Float = all.firstOrNull { it.stand === stand }?.let { smooth(it.k) } ?: 1f

    /**
     * Once a frame. [up]: the mountain that stands, and [there], how much of it is still there while it goes, 1..0; [next]: the place at the other end of the rope;
     * [kept]: a mountain that may come back stands on it.
     */
    fun draw(dt: Float, up: Mountain?, there: Float, next: Stand?, kept: (Stand) -> Boolean) {
        var i = 0
        while (i < all.size) {
            val b = all[i]; val mine = up != null && up.stand === b.stand; val wanted = mine || b.stand === next
            if (wanted && !b.mesh.isCompleted) { i++; continue }
            b.k = (b.k + if (wanted) dt / RISES else -dt / SINKS).coerceIn(0f, 1f); if (mine && b.stand !== next) b.k = minOf(b.k, there)
            if (!wanted && b.k <= 0f && !kept(b.stand)) { b.mesh.cancel(); b.view.close(); all.removeAt(i); continue }
            // A new sky comes down over the mountain; the base is what it reaches last.
            if (mine) { val s = up!!.sky; if (s == b.sky) b.late = 0f else { b.late += dt; if (b.late > SKY) { b.sky = s; b.late = 0f } } }
            b.view.draw(smooth(b.k), b.sky, if (mine) up!!.view.lit else 1f); i++
        }
    }
    fun close() { for (b in all) { if (b.mesh.isActive) b.mesh.cancel(); b.view.close() }; all.clear() }

    private companion object {
        /** Seconds to grow, and to go when the rope goes elsewhere; and until a new sky has come down to it (PeakView: FIRST and SWEEP). */ const val RISES = 0.9f; const val SINKS = 0.6f; const val SKY = 3f
    }
}
