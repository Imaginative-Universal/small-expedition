package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.ui.Hint
import com.jamesashley.expedition.view.PeakView
import kotlinx.coroutines.launch

/**
 * The climb: wires the pinch and the gaze to the simulation, and its state and events to the view, the sounds and the
 * result panel (architecture.md, "Frame order"). Holds no rule of its own.
 */
class Climb(private val the: TheGame) : Chapter() {
    override val name get() = "climb"
    private lateinit var run: Trek
    private lateinit var view: PeakView
    private var mountain: Mountain? = null
    private var since = 0f
    private lateinit var grabber: Grabber
    private lateinit var palms: Palms
    private val events = ArrayList<Event>()
    private var drawn = false
    /** The mountain is not in reach from here: they are asked over, or have it brought. */
    private val walk = Walk(); private var asked = false
    /** Seconds since the mountain stood, and whether the rock of the next one has been begun. */
    private var up = 0f; private var early = false; /** The last rope is tied. */ private var near = false
    /** The card is up, or a pinch has asked for it before its time. */
    private var carded = false; private var hasty = false; private val closed = BooleanArray(2)
    private var shown: com.jamesashley.expedition.sim.Result? = null
    private var simNs = 0L; private var drawNs = 0L; private var worstNs = 0L; private var frames = 0; private var clock = 0f

    override suspend fun build() {
        TheGame.begun = true
        the.result.value = null; the.photo.value = null
        val stand: Stand = the.trip.stand ?: CampPlacer(ctx, the.surfaces, the.trip.level).suggest().also { the.trip.stand = it }
        the.trip.begin(); the.trip.think(); mine = the.trip.id; climbed = the.trip.done(mine)
        val which = the.trip.nameOf(the.trip.id)
        val m = the.mountains.take(the.trip.id, stand, the.trip.seen == which).also { mountain = it; the.trip.stand = it.stand }
        // They are still on the long rope: nothing rises under their feet, and the old mountain goes first.
        the.passage.landed()
        run = m.run; view = m.view
        the.lives.begin(); the.learned.begin(); view.teaches = { shows(Learned.of(it, run.farewell)) }; view.worn = the.lives::worn; view.due = { the.lives.due }
        Boards.stands(m.stand, m.drawn, run.level!!)
        grabber = Grabber(ctx); palms = Palms(ctx)
        the.trip.seen = which; if (the.tent == null) the.tent = Camps.mark(Camps.Asks(run.level!!), m.stand)
        m.appear(); the.climbing.value = true; walk.begin(m.stand, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), crossed = the.passage.on, settled = the.mountains.settled(m.stand)); if (walk.on) Log.i(Kit.TAG, "walk: the mountain is out of reach, the dusk waits")
        Log.i(Kit.TAG, "climb: expedition ${the.trip.id} ${Place.said(stand)}")
    }

    override fun hand(i: Int, p: Pinch?) { if (shown != null && p != null && since > CARD_SOONEST && !closed[i]) hasty = true; closed[i] = p != null; grabber.pinch(i, p) }
    /** Whoever plays by itself cannot get up: it has the mountain brought. */
    override fun autoplay(t: Float, dt: Float) { if (!walk.on) the.auto.climb(run, dt) else if (walk.time > AUTO_BRINGS) bring() }
    override fun paused() = run.pause()

    /** What the display shows a second: fewer frames than that for long, and the view draws less ([com.jamesashley.expedition.view.Thrift]). */
    private val hertz by lazy { (ctx.context.getSystemService(android.hardware.display.DisplayManager::class.java)?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.refreshRate ?: 0f).also { Log.i(Kit.TAG, "climb: the display says %.0f frames a second".format(it)) } }

    override fun update(dt: Float) {
        val t0 = System.nanoTime()
        // The mountain rises first; nobody walks on rock that is not there yet.
        com.jamesashley.expedition.view.Thrift.tick(rate = hertz)
        run.byEyes = ctx.lookFromEyes // without eye tracking the light of 5 follows the face, and is wider
        // With a home in this room the last expedition ends at its last flag, and the way down to the tent is the rope home.
        if (run.result == null) { the.home.climbing(run.level!!, the.trip.stand!!.foot); run.homeward = the.home.known }
        if (view.risen) { walk.hold(run); if (!the.passage.on && !the.home.on) grabber.feed(run); if (!view.crossed && !view.homeward) palms.feed(run, dt); run.step(dt) } else grabber.wait(run)
        val t1 = System.nanoTime()
        events.clear(); run.drain(events)
        for (e in events) { say(e); tally.saw(e); the.lives.saw(e); the.learned.saw(e, run.palm?.aboard ?: 0, run.gust.stage)?.let { Log.i(Kit.TAG, "learned: $it") } }
        the.clear.step(dt, run)
        if (!near && events.any { it is Event.Tied }) run.level?.let { l -> if (run.leg == l.legs.lastIndex) run.anchors.firstOrNull { a -> a.key == l.legs.last().goal }?.let { near = true; the.passage.soon(it.at) } }
        view.draw(run, events, dt, game.fade * the.home.mountain)
        if (!drawn) { drawn = true; the.stands = view; the.between.end(); the.passage.risen() }
        over(dt)
        val t2 = System.nanoTime()
        the.sounds.climb(run, events, dt, view.cast)
        if (ctx.autoplay) the.auto.saw(run, events)
        if (view.risen) { hint(dt); words(dt); telling.step(dt, run, view.cast.story, asked); the.tag.step(dt, run, view.cast, run.cue?.let { it.strength > 0.1f && shows(Learned.of(it, run.farewell)) } == true); up += dt; if (!early && up > EARLY) { early = true; the.trip.ahead(ctx.scope, the.trip.stand!!.on) } }
        run.result?.let {
            if (it !== shown) { shown = it; since = 0f; the.lives.end(mine).let { l -> if (l.isNotEmpty()) Log.i(Kit.TAG, "lives: something new to wear for $l") }; if (!it.dusk && the.lives.chose(view.cast.story?.lead ?: -1, run.chose)) Log.i(Kit.TAG, "story: ${the.lives.told}"); if (!it.dusk) { the.crossed = view; if (run.homeward) { the.passage.end(); the.home.summit() } else run.level?.let { l -> run.anchors.firstOrNull { a -> a.key == l.legs.last().goal } }?.let { a -> the.passage.summit(a.at) } }; the.over(it); val e = the.trip.id; ctx.scope.launch { view.photograph(run, it)?.let { p -> the.photo.value = p; the.album.keep(e, p) } } }
            // The next mountain is made while they cheer.
            val was = since; since += dt
            // First what they do up there, alone; then the card, or sooner for whoever pinches.
            if (hasty) the.home.hurry()
            if (!carded && !the.home.holds && (since >= (if (it.dusk) CARD_DUSK else CARD_AFTER) || hasty && since > CARD_SOONEST)) { carded = true; the.showResult(run, it, tally) }
            if (was < NEXT_AFTER && since >= NEXT_AFTER && !it.dusk && the.trip.id == mine) ctx.scope.launch {
                // On another piece of furniture: what does not hang on the place is made now, the rest when the rope is tied.
                if (the.passage.reached()) return@launch
                val e = the.trip.after; the.trip.think(e)
                if (the.trip.id == mine) the.mountains.prepare(e, Camps.fit(the.trip.stand!!, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), the.trip.levelOf(e)))
            }
        }
        simNs += t1 - t0; drawNs += t2 - t1; frames++; worstNs = maxOf(worstNs, t2 - t0); clock += dt
        if (clock >= 10f) {
            Log.i(Kit.TAG, "climb cost: sim %.2f ms, writing %.2f ms, uploads %.2f ms (means), worst together %.1f".format(simNs / 1e6 / frames, (drawNs - view.uploadNs) / 1e6 / frames, view.uploadNs / 1e6 / frames, worstNs / 1e6)); view.uploadNs = 0L
            clock = 0f; simNs = 0; drawNs = 0; worstNs = 0; frames = 0
        }
    }

    /** The line that asks the player over, as long as it is wanted. */
    private fun over(dt: Float) {
        if (view.risen) {
            val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); walk.step(dt, eye, events.any { it is Event.Grabbed || it is Event.SteppedOnPalm })
            if (walk.arrived) { val to = the.trip.stand?.let { Lift.settled(the.places.room, it, eye, the.trip.level) }; if (to == null) walk.stays() else { walk.moves(); the.settle(to, { walk.free }) { walk.failed() } } }
        }
        val asks = walk.asks && view.risen; val at = the.trip.stand?.foot
        if (asks != asked) { asked = asks; if (asks) the.say(com.jamesashley.expedition.ui.Say.WALK, start = { bring() }, toward = at, button = com.jamesashley.expedition.ui.Say.BRING) else { the.say(null); if (!walk.on) Log.i(Kit.TAG, "walk: over after %.1f s".format(walk.time)) } }
        if (asks) the.sayBeside(at, dt)
    }
    private fun bring() { if (walk.bring()) the.bringHere({ walk.on }) { walk.failed() } }

    /** The words of a small story, where this mountain tells one. */
    private val telling by lazy { Telling(ctx, the.clear, { a, b -> the.lead.intValue = a; the.mate.intValue = b }) { line, at, rings -> the.say(line, at, rings = rings) } }

    // ---- Words, where the guide hand alone has not worked.

    private val palmLate = com.jamesashley.expedition.ui.LateLine()
    private var palmSaid = false
    /** Expedition 3: the hand showing an open palm for 10 s and nobody on the player's. Hands only: eyes hold nothing out. */
    private fun words(dt: Float) {
        val cue = run.cue
        val showing = mine == 3 && ctx.handsLive && run.result == null && cue != null && cue.flat && (run.palm?.aboard ?: 0) == 0 && shows(Skill.Carry)
        val late = palmLate.step(dt, showing, cue?.to)
        if (late != palmSaid) { palmSaid = late; the.say(if (late) com.jamesashley.expedition.ui.Say.PALM else null, cue?.at) }
    }

    // ---- The wordless card for a player who does nothing.

    /** What happened here, for the card's one line. */
    private val tally = com.jamesashley.expedition.ui.Tally()

    /** The expedition climbed here: once the card has been pressed the trip is already at the next. */
    private var mine = -1
    private var quiet = 0f
    /** The hand of light, the hint cards and the words teach what is new; what the player can do they show again only to somebody who is stuck for long. */
    private fun shows(s: Skill?) = the.learned.shows(s, quiet, mine == 1)
    private var hinted = false
    private var windTold = false; private var windy = 0f
    /** After [HINT_AFTER] seconds in which the hands did nothing and nobody could go on, what this expedition is about is shown beside it. */
    private fun hint(dt: Float) {
        if (walk.on) { quiet = 0f; return }
        // The first gust of the windy ridge says at once what a hand can do about it.
        if (!windTold && mine == 4 && run.gust.stage == GustStage.Warn && !the.learned.knows(Skill.Steady)) { windTold = true; windy = WIND_SHOWS; hinted = true; the.showHint(Hint.Gust) }
        if (windy > 0f) { windy -= dt; if (windy <= 0f || run.result != null) { windy = 0f; hinted = false; the.hideHint() }; return }
        // Only what gets on ends the wait: pulls that spring back do not, for whoever repeats them is the one who needs the card.
        val busy = events.any { it is Event.Tied || it is Event.TakenBack || it is Event.SteppedOnPalm } || run.result != null
        val going = run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent }
        quiet = if (busy || going) 0f else quiet + dt
        if (!hinted && quiet > HINT_AFTER) { val h = hintFor(run); if (quiet > Teach.AGAIN || !known(h)) { hinted = true; the.showHint(h) } }
        else if (hinted && (busy || going)) { hinted = false; the.hideHint() }
    }
    /** The player has done what [h] shows, or has climbed this mountain before. */
    private fun known(h: Hint) = climbed || when (h) { Hint.Droop -> Skill.Tie; Hint.Palm -> Skill.Carry; Hint.Gust -> Skill.Steady; Hint.Haul -> Skill.Haul; else -> null }?.let(the.learned::knows) == true
    /** This expedition had been climbed before this climb began. */
    private var climbed = false
    private fun hintFor(run: Trek): Hint {
        val i = the.trip.level.ideas
        return when {
            Idea.Night in i && run.level.sky == Sky.Night -> Hint.Lantern
            Idea.Palm in i && the.trip.id == 3 -> Hint.Palm
            Idea.Wind in i && the.trip.id == 4 -> Hint.Gust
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
        the.home.leave(); the.climbing.value = false; the.tag.hide(); telling.end(); the.hideHint(); the.say(null); the.sounds.quiet(); mountain?.let { the.mountains.keep(it) }; the.hideResult()
        ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null
    }

    private companion object { const val EARLY = 5f; const val HINT_AFTER = 9f; const val WIND_SHOWS = 7f; const val NEXT_AFTER = 2.5f; const val AUTO_BRINGS = 3f
        /** Seconds from the last flag to the card. The scenes at the summit begin at once, their parts at 1.4, and have told their story by 5 (figure/Finale.kt). */
        const val CARD_AFTER = 5.6f; const val CARD_DUSK = 1.2f; const val CARD_SOONEST = 2f }
}
