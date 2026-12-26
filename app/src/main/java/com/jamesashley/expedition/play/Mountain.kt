package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.terrain.Plinth
import com.jamesashley.expedition.terrain.Tabletop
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

    suspend fun build(id: Int, wanted: Stand, which: String, quick: Boolean) {
        this.which = which
        if (ctx.flag("break") && made++ % 2 == 0) error("broken on purpose, flag file `break`")
        val t0 = System.nanoTime()
        val rock = the.trip.rock(ctx.scope, id).await()
        // The rock that lifts it over low furniture. Without it a cloud does.
        val under = if (wanted.on == Base.Rock) the.mountains.bases.make(wanted, id).await() else null
        val stand = if (wanted.on == Base.Rock && under == null) Stand(wanted.foot, wanted.yaw, Base.Cloud) else wanted; this.stand = stand
        // What is drawn on a cloud or a wall is cut when first asked for: not on the main thread.
        withContext(Dispatchers.Default) { rock.mesh(stand.on) }
        // On a real table, and on the rock under a lifted mountain, the snow of the foot spills over its edge. Whatever goes wrong there, the mountain stands as it was built.
        var table: Tabletop? = null
        val standing = if (stand.on != Base.Top && stand.on != Base.Rock) null else withContext(Dispatchers.Default) {
            try { val a = System.nanoTime(); val top = if (stand.on == Base.Rock) Plinth.rim(rock, stand.drop, Tabletop(stand.rim!!)) else the.surfaces.tabletop(stand).also { table = it }
                rock.standing(top).also { Log.i(Kit.TAG, "mountain: ${if (top == null) "no edge known" else if (stand.on == Base.Rock) "the edge of its base" else "the table's edge"}, %.0f ms".format((System.nanoTime() - a) / 1e6)) } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Log.w(Kit.TAG, "mountain: no snow over the edge, drawn as built", e); null }
        }
        val waited = (System.nanoTime() - t0) / 1e6
        val e = ctx.eye; val leg = (0..3).lastOrNull { ctx.flag("leg$it") } ?: 0
        val level = the.trip.levelOf(id).placed(stand.foot, stand.yaw); val placed = rock.placed(stand, the.surfaces).let { if (under == null) it else OnBase(it, under, stand) }
        again = { Trek(level, placed, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), startLeg = leg, stand = stand) }
        run = again()
        if (!::view.isInitialized) view = PeakView(ctx, root)
        view.quick = quick; view.stand(run, rock, stand, standing, table)
        drawn = (standing?.mesh ?: rock.mesh(stand.on)).pos.let { if (under == null) it else it + under }
        Log.i(Kit.TAG, "mountain: expedition $id ready ${Place.said(stand)}, from leg $leg, eye %.2f %.2f %.2f, room from ${the.surfaces.source}, waited %.0f ms for the rock, %.0f ms in all".format(e.x, e.y, e.z, waited, (System.nanoTime() - t0) / 1e6))
    }

    /** Brings it from out of sight to where it stands; the view then lets it rise. */
    fun appear() { shown = true; came = false; low = Float.NaN; the.mountains.shows(this); carry() }
    /** It stands on [s]. */
    internal fun sits(s: Stand) = ::stand.isInitialized && stand === s

    /** Out of sight again, whole, in case the same expedition is climbed once more. */
    fun hide() { shown = false; root.place(Vector3(0f, AWAY, 0f)) }
    /** It is in the room; and it has been there whole, so that what fades now is on its way out. */
    var shown = false; private set
    private var came = false; private var low = 0f
    /** How much of it is still there while its chapter fades by [fade], 1..0. */
    fun there(fade: Float): Float { if (fade >= 1f) came = true; return if (came) fade else 1f }
    /** On a base of rock that is still growing or already going it stands as much lower: it comes out of the furniture with it. */
    fun carry() { if (!shown) return; val y = if (stand.on == Base.Rock) -(1f - the.mountains.bases.high(stand)) * stand.drop else 0f; if (y != low) { low = y; root.move(Vector3(0f, y, 0f)) } }
    /** The sky it stands under now. */
    val sky: com.jamesashley.expedition.sim.Sky get() { val l = run.level!!; var s = l.sky; for (i in 0..run.leg.coerceAtMost(l.legs.size - 1)) l.legs[i].sky?.let { s = it }; return s }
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

    /** Made ahead for a place not yet chosen. */
    private var early: Mountain? = null
    /** Where the mountain in [next] is to stand. */
    private var wish: Stand? = null
    /** The rock under those that are lifted. */
    internal val bases = Bases(the)
    /** The place whose height was set to the player's eye when they arrived: once is enough. */
    private var set: Stand? = null
    /** Says that the mountain at [s] has been set to the player's eye; and whether it has. */
    internal fun settles(s: Stand) { set = s }
    internal fun settled(s: Stand) = set?.let { it.foot.to(s.foot) < 0.01f } == true

    /** Every frame of the game that is not held, also while no chapter is alive: the rock under a lifted mountain comes and goes with it. */
    fun draw(dt: Float) {
        val next = the.passage.crossing?.way?.stand?.takeIf { it.on == Base.Rock }; if (next != null) bases.make(next, the.trip.id)
        val up = shown?.takeIf { it.shown }
        bases.draw(dt, up, up?.there(the.fade) ?: 1f, next) { s -> s === wish || last?.sits(s) == true || up?.sits(s) == true }; up?.carry()
    }
    /** The mountain in the room. */
    private var shown: Mountain? = null
    internal fun shows(m: Mountain) { shown = m }

    private fun name(id: Int, s: Stand) = "${the.trip.nameOf(id)}/${s.foot.x}/${s.foot.z}/${s.yaw}"

    /** Begins expedition [id]'s mountain on [stand], if it is not begun already, there and as high but for a trifle. */
    fun prepare(id: Int, stand: Stand, quick: Boolean = false): Deferred<Mountain> = make(id, stand, quick, Lift.GOOD)
    private fun make(id: Int, stand: Stand, quick: Boolean, trifle: Float): Deferred<Mountain> {
        val which = name(id, stand)
        making?.let { if (begun == which && !it.isCancelled && kotlin.math.abs(wish!!.foot.y - stand.foot.y) <= trifle) return it }
        drop()
        val named = the.trip.nameOf(id); val ready = early?.takeIf { it.named == named && it.sound }
        if (ready == null) early?.dispose(); early = null
        val m = ready ?: Mountain(the, named); next = m; wish = stand; begun = which
        return the.ctx.scope.async { m.build(id, stand, which, quick); m }.also { making = it }
    }
    private var begun = ""
    /**
     * The mountain to climb now; it belongs to the caller from here on. The one climbed last only if it stood at that very height; the one that is being made for this place
     * whatever its height: that was fitted to the eye.
     */
    suspend fun take(id: Int, stand: Stand, quick: Boolean): Mountain {
        val old = last; last = null
        if (old != null && old.which == name(id, stand) && kotlin.math.abs(old.stand.foot.y - stand.foot.y) < 0.02f) { old.reset(); return old }
        old?.dispose()
        val m = make(id, stand, quick, 9f).await(); next = null; making = null
        return m
    }
    /** A climb is over: its mountain waits out of sight for a Restart. */
    fun keep(m: Mountain) { last?.dispose(); m.hide(); last = m }
    private fun drop() { making?.cancel(); making = null; next?.dispose(); next = null; wish = null }
    /** Begins expedition [id]'s mountain while the player still carries the camp: the old one, out of sight, makes room for it. */
    fun ahead(id: Int, on: Base = Base.Top) {
        val named = the.trip.nameOf(id); if (early?.named == named && early?.sound == true) return
        drop(); early?.dispose(); last?.dispose(); last = null
        early = Mountain(the, named).also { it.ahead(id, on) }
    }
    fun clear() { drop(); early?.dispose(); early = null; last?.dispose(); last = null; shown = null; bases.close() }
}
