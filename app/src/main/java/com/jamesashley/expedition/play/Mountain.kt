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
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * One expedition's mountain made ready out of sight: its rock, its run and its view. The camp chapter makes it while the
 * tent unfolds, and the result makes the next one while the party cheers, so that nobody looks at an empty room.
 */
class Mountain(private val the: TheGame, val which: String, val stand: Stand) {
    private val ctx = the.ctx
    private val root = Entity()
    lateinit var run: Trek; private set
    lateinit var view: PeakView; private set
    /** The triangles that are drawn of the rock, in its own frame: the panels are placed by them. */
    lateinit var drawn: FloatArray; private set
    private var gone = false
    private lateinit var again: () -> Trek

    suspend fun build(id: Int, quick: Boolean) {
        root.place(Vector3(0f, AWAY, 0f)); ctx.root.addChild(root)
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
        view = PeakView(ctx, root); view.quick = quick
        view.build(run, rock, stand, standing, table)
        drawn = (standing?.mesh ?: rock.mesh(stand.on)).pos
        Log.i(Kit.TAG, "mountain: expedition $id ready ${Place.said(stand)}, from leg $leg, eye %.2f %.2f %.2f, room from ${the.surfaces.source}, waited %.0f ms for the rock, %.0f ms in all".format(e.x, e.y, e.z, waited, (System.nanoTime() - t0) / 1e6))
    }

    /** Brings it from out of sight to where it stands; the view then lets it rise. */
    fun appear() = root.place(Vector3(0f, 0f, 0f))

    /** Out of sight again, whole, in case the same expedition is climbed once more. */
    fun hide() = root.place(Vector3(0f, AWAY, 0f))
    /** The same mountain with nothing done on it yet: no mesh is made. */
    fun reset() { run = again(); view.reset(run) }

    fun dispose() { if (gone) return; gone = true; if (::view.isInitialized) view.dispose(); root.removeFromParent() }

    private companion object { /** Metres below the room while it is being made. */ const val AWAY = -60f; /** Mountains begun, for the flag file `break`: every other one fails. */ var made = 0 }
}

/** Keeps the mountain that is being made for later; a different wish drops it. */
class Mountains(private val the: TheGame) {
    private var next: Mountain? = null
    private var making: Deferred<Mountain>? = null
    /** The one climbed last. */
    private var last: Mountain? = null

    /** Its height is left out: that is fitted to the eye when the mountain is made. */
    private fun name(id: Int, s: Stand) = "${the.trip.nameOf(id)}/${s.foot.x}/${s.foot.z}/${s.yaw}"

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
        val old = last; last = null
        if (old?.which == name(id, stand)) { old.reset(); return old }
        old?.dispose()
        val m = prepare(id, stand, quick).await(); next = null; making = null
        return m
    }
    /** A climb is over: its mountain waits out of sight for a Restart. */
    fun keep(m: Mountain) { last?.dispose(); m.hide(); last = m }
    private fun drop() { making?.cancel(); making = null; next?.dispose(); next = null }
    fun clear() { drop(); last?.dispose(); last = null }
}
