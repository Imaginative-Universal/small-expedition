package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Expedition
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.view.ClimbView

/**
 * The climb: wires the pinch and the gaze to the simulation, and its state and events to the view, the sounds and the
 * result panel (architecture.md, "Frame order"). Holds no rule of its own.
 */
class Climb(private val the: TheGame) : Chapter() {
    override val name get() = "climb"
    private lateinit var run: Expedition
    private lateinit var view: ClimbView
    private lateinit var grabber: Grabber
    private val events = ArrayList<Event>()
    private var simNs = 0L; private var drawNs = 0L; private var worstNs = 0L; private var frames = 0; private var clock = 0f

    override suspend fun build() {
        TheGame.begun = true
        // The scan mesh arrives 1.3-5 s after the room starts (again after the menu's Restart): a camp placed before it hangs in the air.
        the.surfaces.settle()
        val startAt = when { ctx.flag("start3") || ctx.flag("dusk") -> Phase.Third; ctx.flag("start2") -> Phase.Second; else -> Phase.Camp }
        // Heading 0, the launch heading, as the panels use: after the result panel's Restart the head is still turned to it.
        val e = ctx.eye
        run = Expedition(the.surfaces, P3(e.x, e.y, e.z), 0f, SEED, startAt = startAt)
        grabber = Grabber(ctx)
        view = ClimbView(ctx, root)
        view.build(run)
        the.result.value = null
        Log.i(Kit.TAG, "climb: from $startAt, eye %.2f %.2f %.2f, surfaces from ${the.surfaces.source}".format(e.x, e.y, e.z))
    }

    override fun hand(i: Int, p: Pinch?) = grabber.pinch(i, p)
    override fun autoplay(t: Float, dt: Float) = the.auto.climb(run, dt)
    override fun paused() = run.cancel()

    override fun update(dt: Float) {
        val t0 = System.nanoTime()
        grabber.feed(run)
        run.step(dt)
        val t1 = System.nanoTime()
        events.clear(); run.drain(events)
        for (e in events) say(e)
        view.draw(run, events, dt, game.fade)
        val t2 = System.nanoTime()
        the.sounds.climb(run, events, dt)
        if (ctx.autoplay) the.auto.saw(run, events)
        run.result?.let { if (the.result.value !== it) the.showResult(it) }
        simNs += t1 - t0; drawNs += t2 - t1; frames++; worstNs = maxOf(worstNs, t2 - t0); clock += dt
        if (clock >= 10f) {
            Log.i(Kit.TAG, "climb cost: sim %.2f ms, writing %.2f ms, uploads %.2f ms (means), worst together %.1f".format(simNs / 1e6 / frames, (drawNs - view.uploadNs) / 1e6 / frames, view.uploadNs / 1e6 / frames, worstNs / 1e6)); view.uploadNs = 0L
            clock = 0f; simNs = 0; drawNs = 0; worstNs = 0; frames = 0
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
        the.sounds.quiet(); if (::view.isInitialized) view.dispose(); the.hideResult()
        ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null
    }

    private companion object { const val SEED = 7 }
}
