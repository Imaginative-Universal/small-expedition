package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One expedition's mountain made ready out of sight: its rock, its run and its view. The camp chapter makes it while the
 * tent unfolds, and the result makes the next one while the party cheers, so that nobody looks at an empty room.
 */
class Mountain(private val the: TheGame, /** Which mountain, wherever it will stand. */ val named: String) {
    private val ctx = the.ctx
    private val root = Entity().also { it.place(Vector3(0f, AWAY, 0f)); ctx.root.addChild(it) }
    /** [named] and where it stands, once that is known. */
    var which = ""; private set
    lateinit var stand: Stand; private set
    lateinit var run: Trek; private set
    lateinit var view: PeakView; private set
    /** The triangles that are drawn of the rock, in its own frame: the panels are placed by them. */
    lateinit var drawn: FloatArray; private set
    private var gone = false
    private lateinit var again: () -> Trek

    /** What is made while the player still looks for a place ([ahead]). */
    private var early: Job? = null
    /** False when that went wrong: then a new mountain is made from the start. */
    val sound get() = !gone && early?.isCancelled != true

    /** Makes all that does not depend on where expedition [id]'s mountain will stand, on the likeliest base, [on]. */
    fun ahead(id: Int, on: Base = Base.Top) {
        early = ctx.scope.launch {
            val a = System.nanoTime()
            try { val rock = the.trip.rock(ctx.scope, id).await(); withContext(Dispatchers.Default) { rock.mesh(on) }
                view = PeakView(ctx, root); view.prepare(rock, on)
                Log.i(Kit.TAG, "mountain: expedition $id made ahead in %.0f ms".format((System.nanoTime() - a) / 1e6)) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.e(Kit.TAG, "mountain: not made ahead", e); this@launch.cancel() }
        }
    }

    suspend fun build(id: Int, stand: Stand, which: String, quick: Boolean) {
        this.stand = stand; this.which = which
        if (ctx.flag("break") && made++ % 2 == 0) error("broken on purpose, flag file `break`")
        val t0 = System.nanoTime()
        val rock = the.trip.rock(ctx.scope, id).await()
        // What is drawn on a cloud or a wall is cut when first asked for: not on the main thread.
        withContext(Dispatchers.Default) { rock.mesh(stand.on) }
        // On a real table the snow of the foot spills over its edge. Whatever goes wrong there, the mountain stands as it was built.
        var table: com.jamesashley.expedition.terrain.Tabletop? = null
        val standing = if (stand.on != Base.Top) null else withContext(Dispatchers.Default) {
            try { val a = System.nanoTime(); val top = the.surfaces.tabletop(stand); table = top; rock.standing(top).also { Log.i(Kit.TAG, "mountain: ${if (top == null) "no edge known" else "the table's edge"}, %.0f ms".format((System.nanoTime() - a) / 1e6)) } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Log.w(Kit.TAG, "mountain: no snow over the edge, drawn as built", e); null }
        }
        val waited = (System.nanoTime() - t0) / 1e6
        val e = ctx.eye; val leg = (0..3).lastOrNull { ctx.flag("leg$it") } ?: 0
        val level = the.trip.levelOf(id).placed(stand.foot, stand.yaw); val placed = rock.placed(stand, the.surfaces)
        again = { Trek(level, placed, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), startLeg = leg) }
        run = again()
        if (!::view.isInitialized) view = PeakView(ctx, root)
        view.quick = quick; view.stand(run, rock, stand, standing, table)
        drawn = (standing?.mesh ?: rock.mesh(stand.on)).pos
        Log.i(Kit.TAG, "mountain: expedition $id ready ${Place.said(stand)}, from leg $leg, eye %.2f %.2f %.2f, room from ${the.surfaces.source}, waited %.0f ms for the rock, %.0f ms in all".format(e.x, e.y, e.z, waited, (System.nanoTime() - t0) / 1e6))
    }

    /** Brings it from out of sight to where it stands; the view then lets it rise. */
    fun appear() = root.place(Vector3(0f, 0f, 0f))

    /** Out of sight again, whole, in case the same expedition is climbed once more. */
    fun hide() = root.place(Vector3(0f, AWAY, 0f))
    /** The same mountain with nothing done on it yet: no mesh is made. */
    fun reset() { run = again(); view.reset(run) }

    fun dispose() { if (gone) return; gone = true; early?.cancel(); if (::view.isInitialized) view.dispose(); root.removeFromParent() }

    private companion object { /** Metres below the room while it is being made. */ const val AWAY = -60f; /** Mountains begun, for the flag file `break`: every other one fails. */ var made = 0 }
}

/** Keeps the mountain that is being made for later; a different wish drops it. */
class Mountains(private val the: TheGame) {
    private var next: Mountain? = null
    private var making: Deferred<Mountain>? = null
    /** The one climbed last. */
    private var last: Mountain? = null

    /** Its height is left out: that is fitted to the eye when the mountain is made. */
    /** Made ahead for a place not yet chosen. */
    private var early: Mountain? = null
    private fun name(id: Int, s: Stand) = "${the.trip.nameOf(id)}/${s.foot.x}/${s.foot.z}/${s.yaw}"

    /** Begins expedition [id]'s mountain on [stand], if it is not begun already. */
    fun prepare(id: Int, stand: Stand, quick: Boolean = false): Deferred<Mountain> {
        val which = name(id, stand)
        making?.let { if (next?.which == which && !it.isCancelled) return it }
        drop()
        val named = the.trip.nameOf(id); val ready = early?.takeIf { it.named == named && it.sound }
        if (ready == null) early?.dispose(); early = null
        val m = ready ?: Mountain(the, named); next = m
        return the.ctx.scope.async { m.build(id, stand, which, quick); m }.also { making = it }
    }
    /** The mountain to climb now; it belongs to the caller from here on. */
    suspend fun take(id: Int, stand: Stand, quick: Boolean): Mountain {
        val old = last; last = null
        if (old?.which == name(id, stand)) { old.reset(); return old }
        old?.dispose()
        val m = prepare(id, stand, quick).await(); next = null; making = null
        return m
    }
    /** A climb is over: its mountain waits out of sight for a Restart. */
    fun keep(m: Mountain) { last?.dispose(); m.hide(); last = m }
    private fun drop() { making?.cancel(); making = null; next?.dispose(); next = null }
    /** Begins expedition [id]'s mountain while the player still carries the camp: the old one, out of sight, makes room for it. */
    fun ahead(id: Int, on: Base = Base.Top) {
        val named = the.trip.nameOf(id); if (early?.named == named && early?.sound == true) return
        drop(); early?.dispose(); last?.dispose(); last = null
        early = Mountain(the, named).also { it.ahead(id, on) }
    }
    fun clear() { drop(); early?.dispose(); early = null; last?.dispose(); last = null }
}
