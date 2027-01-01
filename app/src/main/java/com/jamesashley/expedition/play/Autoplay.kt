package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.audio.Vinyl
import com.jamesashley.expedition.figure.Story
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.BAR_WAKES
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.MENU_SCALE
import com.jamesashley.expedition.kit.Press
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Hang
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.ui.Places
import com.jamesashley.expedition.ui.Place as Button

/**
 * Plays the whole game with fake hands and fake gaze, for the emulator, when the flag file `autoplay` is there: the title,
 * the camp put down on a real surface, one expedition after another by the ways the levels say ([expedition]), the menu, the
 * result. Reads the run to choose its next move and never calls a simulation command. Logs "autoplay: step N (what)" when a
 * step came true and "autoplay: STUCK at step N (what, state)" when it did not come in time, and one line for each leg.
 *
 * More flag files: `gaze`: no hand comes near anything, only looks and pinches; `worn`: everybody has marks, the player knows all that the guide hand teaches, and three are looked at for their names; `only1`..`only8`: that expedition alone, `only0`: [ROW] mountains of Free Climb;
 * `fork2`: at a choice of two ways it takes the second one; `strap`, `page`, `front`, `knot`: the stories before that one have been told; `leg1`..`leg3`: begin at that leg; `linger`: stands at the camp for [LINGERS] seconds, for the music to go round, and has every recording played through at speed; `suggest`: the camp goes where the game itself suggests; `soak`, `leave`: tools/studio/extra.sh.
 */
class Autoplay(game: TheGame) : Actor(game) {
    private val gaze get() = ctx.flag("gaze")
    private val only get() = (0..Trip.LAST).firstOrNull { ctx.flag("only$it") }
    private var placer: CampPlacer? = null

    /** Each frame while the camp is being placed. */
    fun place(p: CampPlacer, dt: Float) { placer = p; if (done) return; tick(dt); show(dt) }

    /** The app is left from outside, by the home key and then by the headset's sleep (tools/studio/extra.sh). Flag file `leave`. */
    private suspend fun leaveSteps() {
        for (how in listOf("home", "sleep")) {
            val pump = pump()
            try {
                Log.i(Kit.TAG, "leave: ready for $how")
                if (!await(60f) { Kit.paused }) { Log.i(Kit.TAG, "leave: round $how NOT PAUSED"); continue }
                val said = closed(mark(), "menu/Resume", 6f) { await(60f) { !Kit.away }; pause(6f) }
                Log.i(Kit.TAG, "leave: round $how $said")
            } finally { pump.cancel() }
        }
    }

    // ---- The scripts.

    override suspend fun play() {
        if (leaving) { quitStep(); return }
        begin()
        val placing = placer
        if (ctx.flag("offers") && placing != null) offersOnTopAndWall(placing)
        else if (!ctx.flag("checks") || placing == null || !tentBySystemPinch(placing)) camp()
        // A mountain that could not be made hands the tent back (flag file `break`): put it down once more.
        for (again in 0..2) if (await(20f) { now != null || placer?.placed == null } && now == null) { note("the tent came back, no mountain"); camp() }
        if (!await(20f) { now != null }) { stuck(2, "the climb began"); return }
        settle(5)
        note("expedition ${game.trip.id} from leg ${run.leg}, ${if (gaze) "by looks and pinches alone" else "by hand"}")
        if (ctx.flag("worn")) names()
        if (ctx.flag("linger")) { Vinyl.check(ctx.context.assets); note("stands and listens"); pause(LINGERS) }
        if (ctx.flag("soak")) { soak(); return }
        if (ctx.flag("leave")) { leaveSteps(); return }
        if (ctx.flag("checks")) { checks(); return }
        var climbed = 0
        while (true) {
            val id = game.trip.id; val was = run
            val won = expedition(id)
            climbed++
            if (won && ctx.flag("diary")) { diaryAtSummit(); break }
            // A full run ends with one mountain of Free Climb.
            if (!won || if (only == null) id == 0 else climbed >= (if (only == 0) ROW else 1)) break
            look = { Boards.on(ctx, Boards.result(ctx), 0f, 0f) }; pause(3f)
            tap(Places.next, Boards.resultScale) { Boards.result(ctx) }
            cross(id)
            if (!await(45f) { run !== was }) { stuck(100 * id + 90, "on to the next expedition"); break }
        }
        if (only == null && run.result != null) endSteps()
        left.park(); right.park(); pause(1f)
    }

    /** Flag file `worn`: looks at three of them in turn, each long enough for the name. */
    private suspend fun names() {
        if (!await(12f) { run.climbers.count { it.state == com.jamesashley.expedition.sim.ClimberState.Wait } >= 3 }) { note("nobody to look at"); return }
        for (c in run.climbers.filter { it.state == com.jamesashley.expedition.sim.ClimberState.Wait }.take(3)) { look = { game.stands?.cast?.figures?.firstOrNull { it.id == c.id }?.let { P3(it.x, it.y + 0.021f * it.big, it.z) } ?: c.at }; looked(); note("looks at ${c.id}, ${c.state}"); pause(3.2f) }
        look = null; note("looked at three of them")
    }

    /** The rope across the room after expedition [id]: by hand after the even ones, by look and pinch after the odd ones, and always so with `gaze`. Step [id]95. */
    private suspend fun cross(id: Int) {
        val p = game.passage; if (!await(4f) { p.on }) { note("no crossing after expedition $id"); return }
        val c = p.crossing ?: return; val far = gaze || id % 2 == 1; val how = if (far) "by looks and pinches" else "by hand"; val t0 = clock
        for (go in 0..2) {
            if (c.phase > Crossing.Phase.Back) break
            look = { p.end }; right.want = 0f; right.send { if (far) freeSpot(1) else p.end }; arrive(right); looked(); pause(0.5f); shut(right)
            if (!await(0.8f) { c.phase == Crossing.Phase.Held }) { note("the pinch did not take the long rope ($how): hand at ${right.at}, end at ${p.end}"); loosen(right); pause(0.5f); continue }
            look = { p.goal }; if (!far) right.send(1.6f) { reach(p.goal) }
            arrive(right); await(5f) { c.hot }; pause(0.5f); loosen(right)
            if (await(1f) { c.phase > Crossing.Phase.Back }) break
            note("the long rope was not tied ($how): hand at ${right.at}, flag at ${p.goal}")
        }
        val what = "the rope across the room after expedition $id $how"; right.park()
        if (await(12f) { c.across }) pass(100 * id + 95, "$what, tied by ${c.by}, all six across %.1f s after it was there".format(clock - t0)) else stuck(100 * id + 95, "$what, ${c.phase}")
    }

    /** The rope home after the last expedition: by hand to a flag in reach, then an open palm under its end; else, and always with `gaze`, by look and pinch. Step [id]96. */
    private suspend fun wayHome(id: Int) {
        if (!await(14f) { game.home.rope != null }) { stuck(100 * id + 96, "the rope home never came"); return }
        val h = game.home.rope!!; val t0 = clock; val e = eye(); val far = gaze || kotlin.math.hypot(h.way.end.x - e.x, h.way.end.z - e.z) > 0.62f; val how = if (far) "by looks and pinches" else "by hand"
        fun end() = P3(h.rope.ex, h.rope.ey, h.rope.ez)
        for (go in 0..2) {
            if (h.phase != Homeward.Phase.Carry) break
            look = { end() }; right.want = 0f; right.send { if (far) freeSpot(1) else end() }; arrive(right); looked(); pause(0.4f); shut(right)
            if (!await(0.8f) { h.rope.phase == Crossing.Phase.Held }) { note("the pinch did not take the rope home ($how): hand at ${right.at}, end at ${end()}"); loosen(right); pause(0.4f); continue }
            look = { h.way.end }; if (!far) right.send(1.4f) { reach(h.way.end) }
            arrive(right); await(4f) { h.rope.hot }; pause(0.4f); loosen(right)
            if (await(1f) { h.phase != Homeward.Phase.Carry }) break
            note("the rope home was not tied ($how): hand at ${right.at}, flag at ${h.way.end}")
        }
        look = { h.spot }; if (far) right.park() else { right.flat = true; right.send(0.5f) { reach(h.spot) } }
        val what = "the rope home $how"
        if (await(18f) { h.done }) pass(100 * id + 96, "$what, tied by ${h.by}, all seven on ${h.on.toSet().joinToString()}, %.1f s after it was there".format(clock - t0)) else stuck(100 * id + 96, "$what, ${h.phase}, ${h.on.toList()}")
    }

    /** The climb started again [SOAK] times, for the memory reading of tools/studio/extra.sh. Flag file `soak`. */
    private suspend fun soak() {
        for (n in 0..SOAK) {
            pause(1f)
            Log.i(Kit.TAG, "soak: round $n")
            if (n == 0 || n == SOAK / 2 || n == SOAK) pause(8f) // the memory is read here
            if (n == SOAK) { Log.i(Kit.TAG, "soak: done"); return }
            val was = now
            game.go(TheGame.CLIMB)
            while (now === was) frame()
        }
    }

    /** Presses [b], a button of the panel whose middle is [at], drawn at [scale]. */
    private suspend fun tap(b: Button, scale: Float = 1f, at: () -> com.pico.spatial.core.math.Vector3) {
        await(5f) { Press.has(b.name) }
        press(right, b.name, Boards.on(ctx, at(), b.dx * scale * ctx.mPerDp, b.up * scale * ctx.mPerDp))
    }

    /** 33: a press on the bar right after the launch, as untracked hands make one, opens nothing (Host.BAR_WAKES). */
    private suspend fun earlyPressStep() {
        val what = "Restart pressed right after the launch opened nothing"
        await(1f) { Press.has("restart") }
        val t = ctx.time
        if (t > BAR_WAKES - 0.2f || !Press.button("restart")) { note("33 not tried: %.2f s after the build".format(t)); return }
        // Opened, the menu stops this script: then the step is missing and the run ends paused.
        pause(1f)
        if (!Kit.paused) pass(33, "$what: %.2f s after the build".format(t)) else stuck(33, what)
    }

    /** The climbers on the title, for a call. */ internal var greeting: Greeting? = null
    /** 40 to 43, flag file `diary`: Evan is called on the title, the pages are turned, and the first one plays Two Left again. */
    private suspend fun diaryFromTitle() {
        val evan = com.jamesashley.expedition.figure.Figure.EVAN; val cora = com.jamesashley.expedition.figure.Figure.CORA
        look = { greeting?.at(evan) ?: P3(0f, ctx.eyeHeight - 0.4f, -0.64f) }; pause(3f)
        if (greeting?.who == evan) pass(40, "Evan is looked at and waves") else stuck(40, "Evan is looked at, but ${greeting?.who}")
        greeting?.play(evan)
        if (await(2f) { game.reading && game.page.intValue == evan }) pass(41, "a pinch on Evan opens his page") else stuck(41, "a pinch on Evan opens his page")
        pause(2.5f); pages(cora) { Boards.journal(ctx) }
        retold(43, "on the first page", 1f) { Boards.journal(ctx) }
    }
    private suspend fun turn(b: Button, scale: Float, at: () -> com.pico.spatial.core.math.Vector3) { look = { Boards.on(ctx, at(), b.dx * scale * ctx.mPerDp, b.up * scale * ctx.mPerDp) }; tap(b, scale, at) }
    /** All seven, climber [id]'s page, and back to the first. */
    private suspend fun pages(id: Int, scale: Float = 1f, at: () -> com.pico.spatial.core.math.Vector3) {
        turn(Places.climbers, scale, at); val a = await(2f) { game.page.intValue == com.jamesashley.expedition.ui.SEVEN }; pause(2f)
        turn(Places.people[id], scale, at); val b = await(2f) { game.page.intValue == id }; pause(2.5f)
        turn(Places.mountains, scale, at); val c = await(2f) { game.page.intValue == com.jamesashley.expedition.ui.MOUNTAINS }; pause(2.5f)
        if (a && b && c) pass(42, "the seven, climber $id and back to the mountains") else stuck(42, "pages: the seven $a, climber $id $b, back $c")
    }
    /** 44 to 46: the diary from the summit card, closed and opened again, and a climb chosen in it. */
    private suspend fun diaryAtSummit() {
        val at = { Boards.diary ?: Boards.result(ctx) }; val s = Boards.diaryScale
        turn(Places.diary, Boards.resultScale) { Boards.result(ctx) }
        if (await(4f) { Boards.diary != null }) pass(44, "the diary opens from the summit card") else { stuck(44, "the diary opens from the summit card"); return }
        pause(3f); pages(com.jamesashley.expedition.figure.Figure.CORA, s, at)
        turn(Places.close, s, at); if (await(3f) { !game.reading }) pass(45, "closed, the summit card is back") else stuck(45, "closed")
        pause(2.5f); turn(Places.diary, Boards.resultScale) { Boards.result(ctx) }; await(4f) { Boards.diary != null }; pause(1f)
        retold(46, "at the summit", s, at)
    }
    /** Presses Play Two Left again: another mountain must come, and one with the choice in it. */
    private suspend fun retold(step: Int, where: String, scale: Float, at: () -> com.pico.spatial.core.math.Vector3) {
        val was = game.trip.seed; placer = null; turn(Places.retell, scale, at); val tent = await(8f) { placer != null }
        val two = game.trip.id == 0 && game.trip.levelOf(0).legs.any { it.fork != null }
        if (tent && two && game.trip.seed != was) pass(step, "Play Two Left again, pressed $where: the tent, row ${game.trip.seed}, with two ways") else stuck(step, "Play Two Left again, $where: tent $tent, row $was then ${game.trip.seed}, two ways $two")
    }

    /** 0: the title's Begin. */
    private suspend fun begin() {
        yaw0 = 0f // panels stand by the launch frame
        if (titles == 0) return
        earlyPressStep()
        only?.let { game.trip.choose(it) }
        if (ctx.flag("diary")) { diaryFromTitle(); return }
        for (go in 0..1) {
            look = { Boards.on(ctx, Boards.title(ctx), 0f, 0f) }; pause(1.5f)
            tap(if (game.reads) Places.beginBesideJournal else Places.begin) { Boards.title(ctx) }
            if (await(6f) { placer != null }) { pass(0, "begin pressed"); return }
            stuck(0, "begin pressed")
        }
    }

    /** 1: the folded tent is taken and put down where the game would put it, or some way off with `aside`. */
    private suspend fun camp() {
        val p = placer ?: return
        val what = "the camp put down"
        look = { p.tent }; pause(3f)
        if (ctx.flag("suggest")) { p.place(p.suggest()); pass(1, "$what where the game suggests"); return }
        if (!gaze && !ctx.flag("pinch") && onTheHand(p)) return
        for (go in 0..2) {
            val to = p.suggest()
            val foot = p.campOf(to) + P3(0f, 0.06f, 0f)
            val spot = if (gaze) freePlace() else p.tent
            look = { p.tent }; right.want = 0f; right.send { spot }; arrive(right); looked(); pause(0.4f)
            shut(right)
            if (!await(0.6f) { p.held }) { note("the pinch did not take the tent"); loosen(right); continue }
            look = { foot }
            if (!gaze) right.send(1.6f) { reach(foot) }
            arrive(right); looked(); pause(1.2f)
            loosen(right)
            if (await(1f) { p.placed != null }) {
                val s = p.placed!!
                pass(1, "$what ${if (gaze) "by looking" else "by hand"} ${Place.said(s)}, %.2f m from where the game would put it".format(s.foot.to(to.foot))); right.park(); return
            }
        }
        stuck(1, what); p.place(p.suggest())
    }
    /** The way the game asks for: an open hand under the waiting tent, a look at the six on it, and down to the place offered. */
    private suspend fun onTheHand(p: CampPlacer): Boolean {
        val under = p.showPalm ?: return false
        look = { p.tent }; right.flat = true; right.want = 0f
        right.send { under + P3(0.10f, -0.16f, 0.08f) }; arrive(right); right.send(0.8f) { p.showPalm ?: under }; arrive(right)
        if (!await(3f) { p.palm != null }) { note("nobody steps on the open hand: tent at ${p.tent}, hand at ${right.at}"); right.flat = false; return false }
        look = { right.at }; right.send(1.6f) { local(-0.03f, -0.15f, -0.30f) }; arrive(right); pause(2.5f)
        val pick = p.suggest(); val to = p.campOf(pick)
        look = { to }; right.send(1.8f) { reach(to + P3(0f, 0.16f, 0f)) }; arrive(right)
        // Straight down from here: the offer moves with the hand, so a hand that followed it would run away with it.
        val over = right.at; right.send(0.8f) { reach(P3(over.x, to.y + 0.07f, over.z)) }; arrive(right)
        val ok = await(4f) { p.placed != null }
        if (ok) { val s = p.placed!!; pass(1, "the camp put down from the open hand ${Place.said(s)}, %.2f m from where the game would put it".format(s.foot.to(pick.foot))) }
        else note("not set down from the open hand: hand at ${right.at}, offer ${p.offer?.foot}, settling ${p.settling}")
        right.park(); return ok
    }
    private fun freePlace() = local(0.34f, -0.42f, -0.24f)
    /** As far toward [p] as an arm goes: a tent let go above a surface falls to it. */
    private fun reach(p: P3): P3 { val s = shoulder(1); val d = p - s; val l = d.len(); return if (l <= REACHES) p else s + d * (REACHES / l) }

    /** What a normal run never does: hands out of view, the palm turned over, Settings, the mountain moved. Flag file `checks`. */
    private suspend fun checks() {
        await(8f) { run.climbers[0].state != ClimberState.Tent }
        settingsAndBack(Places.done.name)
        hop()?.let { (a, b) -> ropeBySystemPinch(a, b) }
        palmOnAndOff()
        moveCamp { placer }
        pause(3f); left.park(); right.park(); pause(1f)
    }

    // ---- An expedition.

    /**
     * Climbs expedition [id] to its end by the ways its legs name: strings the next missing rope, takes back what lies behind
     * when the coil is short, holds the gusts, lifts who dangles. Steps [id]01.. are its legs, [id]80 its end.
     */
    private suspend fun expedition(id: Int): Boolean {
        val start = run.time; var leg = run.leg; var legAt = start; var idle = 0f; val from = mark()
        ready()
        var firstTie = -1f; var tries = 0; var moved = run.time
        while (run.result == null) {
            if (run.leg != leg) {
                pass(100 * id + 1 + leg, "expedition $id leg $leg done in %.1f s, rope left %.2f".format(run.time - legAt, run.meter))
                leg = run.leg; legAt = run.time; moved = run.time; tries = 0
            }
            if (run.time - legAt > LEG_SECONDS) { stuck(100 * id + 1 + leg, "expedition $id leg $leg"); left.park(); right.park(); return false }
            when {
                warned() -> { holdGust(); ready() }
                dangling() -> { rescue(); ready() }
                !gaze && homeward() -> takeHome()
                clock < idle -> frame()
                else -> {
                    val load = run.level!!.legs[run.leg].basket && (run.basket?.up ?: 1f) < 1f
                    val did = nextRope() || load && hop() == null && haul() || run.time - moved > 14f && followHint()
                    if (did) moved = run.time
                    if (did) { if (firstTie < 0f) firstTie = run.time - start; tries = 0 } else if (++tries > 6) { idle = clock + 1f; tries = 0 }
                    if (!did) { watch(); idle = maxOf(idle, clock + 0.4f) } else ready()
                }
            }
        }
        val r = run.result!!; if (!r.dusk && game.home.holds) wayHome(id)
        val count = "${count<Event.Tied>(from)} ropes tied, ${count<Event.Recoiled>(from)} sprang back, ${count<Event.Slipped>(from)} slips"
        if (!r.dusk) pass(100 * id + 1 + leg, "expedition $id leg $leg done in %.1f s, rope left %.2f".format(run.time - legAt, run.meter))
        val up = await(11f) { game.result.value != null && Press.has(if (r.dusk) Places.tryAgain.name else Places.next.name) }
        val said = "expedition $id ${if (r.dusk) "LOST to the dark" else "climbed"} in %.0f s, first rope after %.1f s, ${r.count} there, rope left %.2f; $count; panel up=$up".format(r.seconds, firstTie, r.ropeLeft)
        if (r.dusk || !up) stuck(100 * id + 80, said) else pass(100 * id + 80, said)
        right.park(); look = { run.climbers[0].at }; pause(4f)
        return !r.dusk
    }

    // The way so far, as keys: the camp and every leg's ways up to this one (after the film studio's player, app/src/pc).

    private val path get() = run.level!!.let { l -> listOf(l.camp.key) + l.legs.take(run.leg + 1).withIndex().flatMap { (i, g) -> if (g.fork != null && second(i)) g.ways[1] else g.way } }
    /** Whether the way of leg [i] goes, or went, over the second ledge of its choice. */
    private fun second(i: Int) = if (i < run.leg) run.chose == 2 else run.fork?.taken.let { if (it == null || it == 0) ctx.flag("fork2") else it == 2 }
    /** What was looked at of a story: 1 the scene in the camp, 2 the throw, 3 what comes of it on the ledge, 4 what they show at the flag. */
    private var watched = 0; private var watchedOf: Any? = null
    /** It waits like somebody who looks: at the camp and on the ledge until the scene is over, at the choice until the things are thrown. */
    private suspend fun story() {
        if (watchedOf !== run) { watchedOf = run; watched = 0 }; val two = game.stands?.cast?.story ?: return; val f = run.fork
        val now = if (two.part == Story.Part.Camp) 1 else if (f != null && f.taken == 0) 2 else if (f != null) 3 else if (run.chose > 0) 4 else 0; if (now <= watched) return; watched = now
        look = { (if (now == 1) run.anchors.first() else if (now == 2) f!!.from else if (now == 3) (if (f!!.taken == 1) f.one else f.two) else run.anchors.minBy { it.at.to(run.climbers[two.mate].at) }).at }
        await(14f) { two.plays || warned() || dangling() }; val t0 = clock; await(if (now == 2) 5f else 9f) { (now != 2 && !two.plays) || warned() || dangling() }; note("story: looked at part $now for %.1f s".format(clock - t0))
    }
    private val start get() = path.size - 1 - run.level!!.legs[run.leg].way.size
    private fun ledge(key: String) = run.anchors.firstOrNull { it.key == key }
    /** How far along [path] the last of them is. */
    private fun far(path: List<String>) = run.climbers.minOf { c ->
        val r = if (c.rope >= 0) run.ropes.firstOrNull { it.id == c.rope } else null
        if (r != null) minOf(path.lastIndexOf(r.a.key), path.lastIndexOf(r.b.key)) else path.lastIndexOf(run.anchors.minBy { it.at.to(c.at) }.key)
    }
    /** The first two ledges of the way still to be joined, or null. */
    private fun hop(): Pair<Anchor, Anchor>? {
        val way = path; val from = maxOf(start, far(way))
        for (i in from until way.size - 1) { val a = ledge(way[i]) ?: return null; val b = ledge(way[i + 1]) ?: return null; if (joined(a, b) == null) return a to b }
        return null
    }

    /** Strings the first rope missing on the leg's way, or carries them over; true when it is done. */
    private suspend fun nextRope(): Boolean {
        story()
        val (a, b) = hop() ?: return false
        val long = Hang.length(a.at, b.at, tun); val short = run.coil < long
        if (Idea.Palm in run.level!!.ideas && (short || !Hang.climbable(a.at, b.at, tun) && !zips(a, b))) {
            // The way goes over the player's hand; it waits until those who are coming have come.
            if (here(a) == 0 || run.climbers.any { it.rope >= 0 || it.state == ClimberState.Walk }) return false
            return carry(a, b)
        }
        if (run.meter < long + 0.002f) {
            val way = path; val last = far(way)
            val r = run.ropes.firstOrNull { r -> !r.fixed && riders(r.id) == 0 && maxOf(way.lastIndexOf(r.a.key), way.lastIndexOf(r.b.key)) in 0..last } ?: return false
            takeBack(r.id, gaze || !inReach(r.at(0.5f))); return false
        }
        val ok = if (gaze) tieFar(a, b) else tie(a, b)
        if (!ok) note("the rope ${a.key} to ${b.key} did not hold: ${state()}")
        return ok
    }
    /** Nothing has moved on for a while: does what the ghost hand shows. */
    private suspend fun followHint(): Boolean {
        val q = run.cue?.takeIf { it.kind == CueKind.GhostHand && it.to != null } ?: return false
        val a = run.anchors.minBy { it.at.to(q.at) }; val b = run.anchors.minBy { it.at.to(q.to!!) }
        note("the ghost hand shows ${a.key.ifEmpty { a.kind.name }} to ${b.key.ifEmpty { b.kind.name }}${if (q.flat) " on the palm" else ""}")
        return if (q.flat) carry(a, b) else if (gaze) tieFar(a, b) else tie(a, b)
    }
    private fun zips(a: Anchor, b: Anchor) = Idea.Zip in run.level!!.ideas && a.at.y - b.at.y >= tun.zipFall * Hang.run(a.at, b.at, tun)
    private fun here(a: Anchor) = run.climbers.count { it.rope < 0 && it.state != ClimberState.Ride && it.at.to(a.at) < 0.09f }
    /** Before the ledge, on the player's side. */
    private fun beside(a: Anchor): P3 { val e = eye(); return a.at + P3(e.x - a.at.x, 0f, e.z - a.at.z).unit() * 0.085f }

    /** An open palm at [a], over to [b] when all are aboard, and still until they are off. By gaze: the carved hand, called by a look and a pinch. */
    private suspend fun carry(a: Anchor, b: Anchor): Boolean {
        val aboard = { run.palm?.aboard ?: 0 }; val from = mark(); val wait = here(a)
        look = { a.at }
        if (gaze) call(a) else { left.park(); right.flat = true; right.send { beside(a) + P3(0f, -0.12f, 0.15f) }; arrive(right); right.send(0.6f) { beside(a) }; arrive(right) }
        await(10f) { aboard() > 0 && here(a) == 0 }
        val got = aboard(); if (got == 0) { note("nobody steps on the palm at ${a.key} ($wait there): ${state()}"); right.park(); return false }
        // What a person does the first time: up to the face with them, to look at them and be looked at.
        if (!gaze && !met) { met = true; look = { right.at }; right.send(1.8f) { local(-0.03f, -0.13f, -0.27f) }; arrive(right); note("$got of them held near the face"); pause(7f) }
        look = { b.at }
        if (gaze) call(b) else { right.send(a.at.to(b.at) / CARRY + 0.4f) { beside(b) }; arrive(right) }
        val off = await(10f) { aboard() == 0 }
        note("palm ${a.key} to ${b.key}: $got of $wait carried, ${count<Event.SteppedOffPalm>(from)} stepped off" + if (off) "" else ", ${aboard()} still on it")
        right.park()
        return off
    }
    private var met = false
    /** The last mountain is climbed and all stand at its goal: the game asks for a hand to carry them home on. */
    private fun homeward() = run.leg == run.level!!.legs.lastIndex && run.cue.let { q -> q != null && q.flat && q.to != null && q.at.to(q.to!!) < 0.25f }
    /** An open palm at the goal until all are aboard, then up to the face with them, and held there while they say goodbye. */
    private suspend fun takeHome() {
        val a = run.anchors.minBy { it.at.to(run.cue!!.at) }; look = { a.at }
        left.park(); right.flat = true; right.send { beside(a) + P3(0f, -0.12f, 0.15f) }; arrive(right); right.send(0.6f) { beside(a) }; arrive(right)
        val all = await(20f) { run.result != null }
        note("home on the hand: ${run.palm?.aboard ?: 0} of ${run.climbers.size} aboard, " + if (all) "the end" else "not ended")
        if (all) { look = { right.at }; right.send(1.8f) { local(-0.03f, -0.13f, -0.27f) }; arrive(right); pause(5f) }
    }
    /** A look at [a] and a short pinch: the carved hand goes there. */
    private suspend fun call(a: Anchor) { look = { a.at }; right.send { freeSpot(1) }; arrive(right); looked(); pause(0.25f); shut(right); pause(0.12f); loosen(right) }

    /** Pulls the basket's handle down, hand over hand (by gaze with the one hand, in strokes). */
    private suspend fun haul(): Boolean {
        val was = run.basket?.up ?: return false; var h = right; var n = 0
        while ((run.basket?.up ?: 1f) < 1f && n++ < 16 && run.result == null) {
            look = { run.basket?.handle ?: eye() }
            h.want = 0f; h.send { if (gaze) freeSpot(h.k) else run.basket?.handle ?: rest(h.k) }; arrive(h); looked(); shut(h)
            val top = h.at; h.send(0.6f) { top + P3(0f, -0.24f, 0.03f) }; arrive(h)
            if (gaze) loosen(h) else {
                val o = if (h === right) left else right
                o.want = 0f; o.send(0.4f) { run.basket?.handle ?: rest(o.k) }; arrive(o); shut(o); loosen(h); h = o
            }
        }
        left.park(); right.park()
        val now = run.basket?.up ?: 1f; note("hauled in $n strokes: %.2f to %.2f".format(was, now))
        return now > was + 0.01f
    }

    // ---- The rest of the game.

    /** After the last expedition: the menu, the questions it asks, Restart and Quit. */
    private suspend fun endSteps() {
        val was = run
        tap(Places.restart, Boards.resultScale) { Boards.result(ctx) }
        val what = "Restart pressed, a new run of the same mountain"
        if (await(8f) { run !== was }) pass(14, what) else { stuck(14, what); return }
        settle(5); ready(); pause(3f)
        dryStep(); menuStep()
        askStep("restart"); askStep("quit")
        restartStep()
    }

    /** 12: the menu changes nothing (AC10). */
    private suspend fun menuStep() {
        val what = "menu open 5 s, daylight and climbers unchanged"
        for (go in 0..1) {
            carry(12f) { run.gust.stage == GustStage.None && !dangling() }
            if (run.result != null) { stuck(12, "$what: the run had ended"); return }
            val said = menu(5f)
            if (said != null && said.startsWith("same")) { pass(12, "$what; $said"); return }
            stuck(12, "$what: ${said ?: "it did not open"}")
        }
    }

    /** 28: a pinch at nothing, looking at nothing, clicks dry and does nothing else (rule 2). */
    private suspend fun dryStep() {
        step(28, "a pinch in the empty air clicked dry", 1f, { find<Event.DryClick>(0) { true } != null && count<Event.Grabbed>(0) == 0 }, { "" }) {
            val up = local(0f, 0.8f, -0.8f); val spot = freeSpot(1); look = { up }
            right.want = 0f; right.send { spot }; arrive(right); looked(); shut(right); loosen(right)
        }
    }

    /** 29 and 30: the bar's Restart and Quit ask first, and "Keep playing" goes on with the same run. */
    private suspend fun askStep(which: String) {
        val n = if (which == "restart") 29 else 30; val what = "$which asked first, then kept playing"; val old = run
        val said = overlay(which, "menu/$which/Keep playing", -23f, 2f)
        if (said != null && said.startsWith("same") && run === old) pass(n, "$what; $said") else stuck(n, "$what: ${said ?: "it did not open"}")
    }

    /** 31: the bar's Restart, answered with Restart. The kit builds a new scene, whose own Autoplay goes on in [quitStep]. */
    private suspend fun restartStep() {
        leaving = true
        if (!leave("restart", "menu/restart/Restart")) { leaving = false; stuck(31, "the bar's Restart, answered with Restart") }
    }

    /** 31's proof and 32: the camp is asked for again, without the title; then the bar's Quit, answered with Quit. The app ending is Android's to log. */
    private suspend fun quitStep() {
        leaving = false
        val what = "the bar's Restart, answered with Restart: the camp asked for again, without the title"
        camp()
        if (await(20f) { now != null } && titles == 0) pass(31, what) else stuck(31, "$what: titles seen $titles")
        pause(2f)
        if (leave("quit", "menu/quit/Quit")) pass(32, "the bar's Quit, answered with Quit") else stuck(32, "the bar's Quit, answered with Quit")
    }

    /** Presses [open] on the bar, then the answer [yes]; true when both buttons were there. This script ends with it. */
    private suspend fun leave(open: String, yes: String): Boolean {
        val pump = pump()
        try {
            val dp = ctx.mPerDp
            press(aside, open, Boards.on(ctx, Boards.bar(ctx), Boards.barKey(ctx, open), 0f))
            if (!await(4f) { Kit.paused }) return false
            pause(1.5f)
            val there = press(aside, yes, Boards.on(ctx, Boards.menu(ctx), 0f, -115f * MENU_SCALE * dp))
            if (there) done = true
            return there
        } finally { pump.cancel() }
    }

    private companion object {
        const val SOAK = 40
        const val LINGERS = 150f
        const val ROW = 8
        /** Metres a second at which the palm carries them. */
        const val CARRY = 0.22f
        const val LEG_SECONDS = 150f
        /** From the shoulder to the pinching fingers, metres. */
        const val REACHES = 0.60f
        /** Restart was pressed on the bar: the next scene's script goes on from there. */
        var leaving = false
    }
}
