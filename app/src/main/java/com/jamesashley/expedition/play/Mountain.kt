package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * One expedition's mountain made ready out of sight: its rock, its run and its view. The camp chapter makes it while the
 * tent unfolds, and the result makes the next one while the party cheers, so that nobody looks at an empty room.
 */
class Mountain(private val the: TheGame, val which: String, val stand: Stand) {
    private val ctx = the.ctx
    private val root = Entity()
    lateinit var run: Trek; private set
    lateinit var view: PeakView; private set
    private var gone = false

    suspend fun build(id: Int, quick: Boolean) {
        root.place(Vector3(0f, AWAY, 0f)); ctx.root.addChild(root)
        val t0 = System.nanoTime()
        val rock = the.trip.rock(ctx.scope, id).await()
        val waited = (System.nanoTime() - t0) / 1e6
        val e = ctx.eye; val leg = (0..3).lastOrNull { ctx.flag("leg$it") } ?: 0
        run = Trek(the.trip.levelOf(id).placed(stand.foot, stand.yaw), rock.placed(stand, the.surfaces), P3(e.x, e.y, e.z), startLeg = leg)
        view = PeakView(ctx, root); view.quick = quick
        view.build(run, rock, stand)
        Log.i(Kit.TAG, "mountain: expedition $id ready ${Place.said(stand)}, from leg $leg, eye %.2f %.2f %.2f, room from ${the.surfaces.source}, waited %.0f ms for the rock, %.0f ms in all".format(e.x, e.y, e.z, waited, (System.nanoTime() - t0) / 1e6))
    }

    /** Brings it from out of sight to where it stands; the view then lets it rise. */
    fun appear() = root.place(Vector3(0f, 0f, 0f))

    fun dispose() { if (gone) return; gone = true; if (::view.isInitialized) view.dispose(); root.removeFromParent() }

    private companion object { /** Metres below the room while it is being made. */ const val AWAY = -60f }
}

/** Keeps the mountain that is being made for later; a different wish drops it. */
class Mountains(private val the: TheGame) {
    private var next: Mountain? = null
    private var making: Deferred<Mountain>? = null

    private fun name(id: Int, s: Stand) = "$id/${the.trip.stageOf(id)}/${s.foot.x}/${s.foot.z}/${s.yaw}"

    /** Begins expedition [id]'s mountain on [stand], if it is not begun already. */
    fun prepare(id: Int, stand: Stand, quick: Boolean = false): Deferred<Mountain> {
        val which = name(id, stand)
        making?.let { if (next?.which == which && !it.isCancelled) return it }
        drop()
        val m = Mountain(the, which, stand); next = m
        return the.ctx.scope.async { m.build(id, quick); m }.also { making = it }
    }
    /** The mountain to climb now; it belongs to the caller from here on. */
    suspend fun take(id: Int, stand: Stand, quick: Boolean): Mountain {
        val m = prepare(id, stand, quick).await(); next = null; making = null
        return m
    }
    fun drop() { making?.cancel(); making = null; next?.dispose(); next = null }
}
