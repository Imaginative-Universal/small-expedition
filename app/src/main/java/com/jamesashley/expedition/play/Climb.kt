package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.ui.Hint
import com.jamesashley.expedition.view.PeakView

/**
 * The climb: wires the pinch and the gaze to the simulation, and its state and events to the view, the sounds and the
 * result panel (architecture.md, "Frame order"). Holds no rule of its own.
 */
class Climb(private val the: TheGame) : Chapter() {
    override val name get() = "climb"
    private lateinit var run: Trek
    private lateinit var view: PeakView
    private lateinit var grabber: Grabber
    private lateinit var palms: Palms
    private val events = ArrayList<Event>()
    private var shown: com.jamesashley.expedition.sim.Result? = null
    private var simNs = 0L; private var drawNs = 0L; private var worstNs = 0L; private var frames = 0; private var clock = 0f

    override suspend fun build() {
        TheGame.begun = true
        the.result.value = null
        val stand: Stand = the.trip.stand ?: CampPlacer(ctx, the.surfaces).suggest().also { the.trip.stand = it }
        val which = "${the.trip.id}/${the.trip.stage}"
        val t0 = System.nanoTime()
        val rock = the.trip.rock(ctx.scope).await()
        val waited = (System.nanoTime() - t0) / 1e6
        val e = ctx.eye; val leg = (0..3).lastOrNull { ctx.flag("leg$it") } ?: 0
        run = Trek(the.trip.level.placed(stand.foot, stand.yaw), rock.placed(stand, the.surfaces), P3(e.x, e.y, e.z), startLeg = leg)
        Boards.mountain = stand.foot
        grabber = Grabber(ctx); palms = Palms(ctx)
        view = PeakView(ctx, root)
        view.quick = the.trip.seen == which
        view.build(run, rock, stand)
        the.trip.seen = which
        Log.i(Kit.TAG, "climb: from leg $leg of expedition ${the.trip.id} ${Place.said(stand)}, eye %.2f %.2f %.2f, room from ${the.surfaces.source}, waited %.0f ms for the rock".format(e.x, e.y, e.z, waited))
    }

    override fun hand(i: Int, p: Pinch?) = grabber.pinch(i, p)
    override fun autoplay(t: Float, dt: Float) = the.auto.climb(run, dt)
    override fun paused() = run.cancel()

    override fun update(dt: Float) {
        val t0 = System.nanoTime()
        // The mountain rises first; nobody walks on rock that is not there yet.
        if (view.risen) { grabber.feed(run); palms.feed(run, dt); run.step(dt) }
        val t1 = System.nanoTime()
        events.clear(); run.drain(events)
        for (e in events) say(e)
        view.draw(run, events, dt, game.fade)
        val t2 = System.nanoTime()
        the.sounds.climb(run, events, dt)
        if (ctx.autoplay) the.auto.saw(run, events)
        if (view.risen) hint(dt)
        run.result?.let { if (it !== shown) { shown = it; the.showResult(run, it) } }
        simNs += t1 - t0; drawNs += t2 - t1; frames++; worstNs = maxOf(worstNs, t2 - t0); clock += dt
        if (clock >= 10f) {
            Log.i(Kit.TAG, "climb cost: sim %.2f ms, writing %.2f ms, uploads %.2f ms (means), worst together %.1f".format(simNs / 1e6 / frames, (drawNs - view.uploadNs) / 1e6 / frames, view.uploadNs / 1e6 / frames, worstNs / 1e6)); view.uploadNs = 0L
            clock = 0f; simNs = 0; drawNs = 0; worstNs = 0; frames = 0
        }
    }

    // ---- The wordless card for a player who does nothing.

    private var quiet = 0f
    private var hinted = false
    /** After [HINT_AFTER] seconds in which the hands did nothing and nobody could go on, what this expedition is about is shown beside it. */
    private fun hint(dt: Float) {
        val busy = events.any { it is Event.Grabbed || it is Event.Tied || it is Event.TakenBack } || run.pull != null || run.result != null
        val going = run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent }
        quiet = if (busy || going) 0f else quiet + dt
        if (!hinted && quiet > HINT_AFTER) { hinted = true; the.showHint(hintFor(run)) }
        else if (hinted && (busy || going)) { hinted = false; the.hideHint() }
    }
    private fun hintFor(run: Trek): Hint {
        val i = the.trip.level.ideas
        return when {
            Idea.Night in i && run.level.sky == Sky.Night -> Hint.Lantern
            Idea.Palm in i && the.trip.id == 3 -> Hint.Palm
            Idea.Haul in i && the.trip.id == 7 -> Hint.Haul
            Idea.Ice in i && the.trip.id == 6 -> Hint.Ice
            Idea.Zip in i && the.trip.id == 2 -> Hint.Zip
            else -> Hint.Droop
        }
    }

    private fun say(e: Event) {
        val more = when (e) {
            is Event.Tied -> " rope ${e.rope} ${e.tie} steep=${e.steep} meter=%.3f".format(run.meter)
            is Event.TakenBack, is Event.Recoiled -> " meter=%.3f".format(run.meter)
            is Event.FlagShown -> " flag ${e.flag}: ${e.onReal} of ${e.anchors} anchors on real surfaces (${the.surfaces.source}), coil %.3f".format(run.coil)
            is Event.FlagPlanted -> " flag ${e.flag} by ${e.climber}"
            is Event.Slipped -> " ${e.climber}"
            is Event.Rescued -> " ${e.climber}"
            is Event.Fell -> " ${e.climber}"
            is Event.Done -> " flag ${e.result.flag}, ${e.result.count} there, rope left %.2f, dusk=${e.result.dusk}".format(e.result.ropeLeft)
            else -> ""
        }
        Log.i(Kit.TAG, "event %.1f ${e.javaClass.simpleName}$more".format(run.time))
    }

    override fun dispose() {
        the.hideHint(); the.sounds.quiet(); if (::view.isInitialized) view.dispose(); the.hideResult()
        ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null
    }


    private companion object { const val HINT_AFTER = 12f }
}
