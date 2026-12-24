package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.TheGame
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.BAR_WAKES
import com.jamesashley.expedition.kit.MENU_SCALE
import com.jamesashley.expedition.kit.Press
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Plays the game by fake hands and fake gaze through the real input path. Only sets `ctx.fake` and `ctx.fakeLook`, and
 * reads the run to choose its next move; it never calls a simulation command. Logs "autoplay: step N (what)" when the
 * run shows that the step came true, and "autoplay: STUCK at step N (what, state)" when it did not come in time.
 *
 * The script ([play]) is one coroutine that runs a frame at a time: each [frame] waits for the next call of [title] or
 * [climb]. It lives through the title, the climb and the climb after Restart. The flag file "start3" plays [outcomes]
 * instead of [slice], and "dusk" plays [nightfall].
 */
class Autoplay(game: TheGame) : Actor(game) {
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
        if (now == null) begin()
        while (now == null) frame()
        note("playing from ${run.phase}, ${if (ctx.flag("dusk")) "nightfall" else if (run.phase == Phase.Third) "the other outcomes" else "the slice"}")
        settle(5)
        if (ctx.flag("soak")) { soak(); return }
        if (ctx.flag("leave")) { leaveSteps(); return }
        if (ctx.flag("dusk")) nightfall() else if (run.phase == Phase.Third) outcomes() else slice()
        left.park(); right.park(); pause(1f)
    }

    /** The climb started again [SOAK] times, for the memory reading of tools/studio/extra.sh. Flag file `soak`. */
    private suspend fun soak() {
        for (n in 0..SOAK) {
            pause(1f)
            Log.i(Kit.TAG, "soak: round $n")
            if (n == 0 || n == SOAK / 2 || n == SOAK) pause(8f) // the memory is read here
            if (n == SOAK) return
            val was = now
            game.go(TheGame.CLIMB)
            while (now === was) frame()
        }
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

    /** 0: the title's Begin. */
    private suspend fun begin() {
        yaw0 = 0f // panels stand by the launch frame
        earlyPressStep()
        for (go in 0..1) {
            look = { Boards.on(ctx, Boards.title(ctx), 0f, 0f) }
            await(5f) { Press.has("begin") }; pause(1.5f)
            press(right, "begin", Boards.on(ctx, Boards.title(ctx), 0f, -114f * ctx.mPerDp))
            // The title stops calling when the climb is on its way, and the climb calls once it is built.
            if (await(5f) { now != null }) { pass(0, "begin pressed"); return }
            stuck(0, "begin pressed")
        }
    }

    private suspend fun slice() {
        if (run.phase == Phase.Camp || run.phase == Phase.First) lesson()
        await(20f) { shown(2) }
        if (shown(2)) steepAndZigzag()
        if (await(60f) { shown(3) && run.phase >= Phase.Third }) farAndWind()
        menuStep()
        val over = carry(170f) { run.result != null }
        endStep(13, over)
        againStep()
        restartStep()
    }

    /** 1 and 2: one rope by hand to flag 1 (AC1). */
    private suspend fun lesson() {
        watch()
        await(15f) { run.phase == Phase.First && shown(1) }
        val (camp, flag) = chain(1).let { it.first() to it.last() }
        val m = mark(); val before = run.meter
        step(1, "first rope tied, meter as AC1", 2f, { joined(camp, flag) != null && abs(run.meter - 0.31f) <= 0.01f },
            { ": %.3f to %.3f, climbable=${joined(camp, flag)?.climbable}".format(before, run.meter) }) { if (joined(camp, flag) == null) tie(camp, flag) }
        val tied = find<Event.Tied>(m) { true }
        right.park(); watch()
        step(2, "flag 1 planted", 16f, { find<Event.FlagPlanted>(0) { it.flag == 1 } != null },
            { find<Event.FlagPlanted>(0) { it.flag == 1 }.let { p -> ": by ${(p?.e as? Event.FlagPlanted)?.climber}, %.1f s after the tie (AC1: 12)".format((p?.time ?: 0f) - (tied?.time ?: 0f)) } }) { }
    }

    /** 3 to 6: the rope that is too steep, taking it back, the way by the stone. */
    private suspend fun steepAndZigzag() {
        val c = chain(2); val a = c.first(); val b = c.last()
        if (joined(a, b) == null && !shown(3)) {
            val before = run.meter; var m = mark(); var red = false; var steep = false
            fun crossed() = find<Event.FlagPlanted>(0) { it.flag == 2 } != null || run.climbers.any { it.at.to(b.at) < 0.05f }
            step(3, "steep rope from flag 1 to flag 2 tied and tugged, nobody crossed", 24f,
                { steep && joined(a, b)?.climbable == false && find<Event.TooSteep>(m) { true } != null && !crossed() },
                { ": red while pulled=$red, tugged by ${(find<Event.TooSteep>(m) { true }?.e as? Event.TooSteep)?.climber}" }) {
                if (joined(a, b) == null) {
                    m = mark()
                    tie(a, b); red = wasRed
                    steep = find<Event.Tied>(m) { it.steep } != null
                    right.park(); watch()
                }
            }
            val tugger = (find<Event.TooSteep>(m) { true }?.e as? Event.TooSteep)?.climber
            // AC2: they come back by themselves, the rope still tied.
            if (tugger != null) {
                val home = await(12f) { run.climbers[tugger].let { it.rope == -1 && it.at.to(a.at) < 0.08f } } && joined(a, b) != null
                note("climber $tugger ${if (home) "walked back to flag 1, the steep rope still tied" else "did NOT come back to flag 1 by themselves"}")
            }
            val taken = mark()
            step(4, "steep rope taken back, meter restored", 2f,
                { joined(a, b) == null && find<Event.TakenBack>(taken) { true } != null && abs(run.meter - before) <= 0.001f },
                { ": meter %.4f, was %.4f, climber ${tugger ?: "?"} %.2f m from flag 1".format(run.meter, before, tugger?.let { run.climbers[it].at.to(a.at) } ?: -1f) }) {
                joined(a, b)?.let { r -> takeBack(r.id, !inReach(r.at(0.5f))) }
            }
        }
        val from = mark()
        step(5, "both hops by the stone tied, flag 3 shown", 2f,
            {
                hops(c).all { (p, q) -> joined(p, q)?.fixed == true } && shown(3) &&
                    (run.anchors.any { it.real } || abs(run.coil - 1.25f) <= 0.01f)
            },
            {
                val t = seen.lastOrNull { it.e is Event.Tied }; val f = find<Event.FlagShown>(0) { it.flag == 3 }
                ": coil %.3f, ${(f?.frame ?: 0) - (t?.frame ?: 0)} frames after the tie, ropes fixed, ${run.anchors.count { it.real }} anchors on real surfaces".format(run.coil)
            }) { for ((p, q) in hops(c)) if (joined(p, q) == null) tie(p, q) }
        val tied = seen.lastOrNull { it.e is Event.Tied }?.time ?: run.time
        right.park(); watch()
        step(6, "flag 2 planted", 40f, { find<Event.FlagPlanted>(from) { it.flag == 2 } != null },
            { ": %.1f s after the way was tied (AC4: 35)".format((find<Event.FlagPlanted>(from) { it.flag == 2 }?.time ?: 0f) - tied) }) { }
    }

    /** 7 to 11: the far ends, the first gust, a rescue, a gust held. */
    private suspend fun farAndWind() {
        val c = chain(3); val ways = hops(c)
        val (a, b) = ways.first()
        ghostAtFingers = false
        step(7, "ghost rope from flag 2 to the far stone, tied by letting go", 1f, { joined(a, b) != null && ghostAtFingers },
            { ": the end stayed at the fingers, %.2f m, e %.2f".format(joined(a, b)?.length ?: 0f, joined(a, b)?.exposure ?: 0f) }) { if (joined(a, b) == null) tieGhost(a, b) }
        if (joined(a, b) == null) tieFar(a, b)
        val (p, q) = ways.last()
        var byGaze = false
        step(8, "tied to flag 3 by gaze alone", 1f, { byGaze && ways.all { (x, y) -> joined(x, y) != null } },
            { ": hand %.2f m from everything, %.2f m of rope, meter %.3f".format(clearance(right.at), joined(p, q)?.length ?: 0f, run.meter) }) {
            for ((x, y) in ways.drop(1)) if (joined(x, y) == null) byGaze = tieFar(x, y)
        }
        right.park()
        look = { (joined(a, b) ?: run.ropes.last()).at(0.5f) }

        fun ended() = find<Event.GustEnd>(0) { true }
        fun slips(): Int { val e = ended() ?: return -1; return count<Event.Slipped>(0, seen.indexOf(e)) }
        val nine = "first gust not held, exactly one slipped"
        if (!await(tun.gustForce + 25f) { ended() != null }) { stuck(9, nine); await(20f) { ended() != null } }
        if (slips() == 1) pass(9, nine) else stuck(9, "$nine: ${slips()} slipped")

        val who = (find<Event.Slipped>(0) { true }?.e as? Event.Slipped)?.climber
        step(10, "that climber pinched, lifted and back on the rope", 1f,
            { who != null && find<Event.Rescued>(0) { it.climber == who } != null && run.climbers[who].state !in HANGING },
            { ": climber $who ${run.climbers[who ?: 0].state}" }) { if (dangling()) rescue() }

        for (go in 0..1) {
            val h = if (nextWarning(45f)) holdGust() else null
            val what = "a gust held from its warning to its end, nobody slipped on that rope"
            if (h != null && h.ropes.isNotEmpty() && h.ridden && h.slips == 0) { pass(11, "$what: ropes ${h.ropes}, ${h.all} slipped elsewhere"); break }
            stuck(11, "$what: held ${h?.ropes}, ridden ${h?.ridden}, slips ${h?.slips}")
            if (run.result != null) break
        }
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

    /** 13 or 24: the run is over and its panel is up. */
    private suspend fun endStep(n: Int, over: Boolean) {
        val what = "result shown"
        val up = over && await(4f) { game.result.value === run.result && Press.has("again") }
        val r = run.result
        if (!up || r == null) { stuck(n, "$what: over=$over, panel up=${Press.has("again")}"); return }
        pass(n, "$what: flag ${r.flag}, ${r.count} there, rope left %.2f, %.0f s, dusk=${r.dusk}".format(r.ropeLeft, r.seconds))
        if (n == 13 && (r.flag != 3 || r.count != 6)) note("AC9 NOT met: it asks for all six at flag 3")
        look = { Boards.on(ctx, Boards.result(ctx), 0f, 0f) }
        pause(2f)
    }

    /** 14: the panel's Restart (AC9). Never its Quit: that ends the app before the log is read. */
    private suspend fun againStep() {
        val what = "Restart pressed, new run in Camp without the title"
        val old = run; val at = titles
        for (go in 0..1) {
            press(left, "again", Boards.on(ctx, Boards.result(ctx), 0f, -57f * Boards.RESULT_SCALE * ctx.mPerDp))
            if (await(6f) { run !== old }) {
                if (run.phase == Phase.Camp && titles == at) { pass(14, "$what; ${run.climbers.count { it.state == ClimberState.Tent }} in the tent"); return }
                stuck(14, "$what: titles seen ${titles - at}"); return
            }
            stuck(14, what)
        }
    }

    /** 20 to 26, from flag 2 with the ways before it strung: what [slice] does not show. */
    private suspend fun outcomes() {
        await(5f) { shown(3) }
        if (!shown(3)) { stuck(20, "flag 3 shown"); return }
        val c = chain(3); val ways = hops(c)
        // The last hop first: the party, and with it the wind, starts when the first hop is there, and the hand must be free.
        step(20, "rope to flag 3 strung", 1f, { ways.all { (p, q) -> joined(p, q)?.climbable == true } },
            { ": meter %.3f".format(run.meter) }) { for ((p, q) in ways.reversed()) if (joined(p, q) == null) tieFar(p, q) }

        val first = "first gust held from its warning, nobody slipped"
        val h = if (nextWarning(tun.gustForce + 25f)) holdGust() else null
        if (h != null && h.ropes.isNotEmpty() && h.ridden && h.all == 0 && count<Event.GustWarn>(0) == 1) pass(21, "$first: ropes ${h.ropes}")
        else stuck(21, "$first: held ${h?.ropes}, ridden ${h?.ridden}, slips ${h?.all}, gusts ${count<Event.GustWarn>(0)}")

        right.park(); watch()
        fallStep()
        shortenStep(ways.first().first, ways.first().second)
        recoilStep(ways.first().first)
        windMenuStep()
        endStep(24, carry(170f) { run.result != null })
    }

    /** 27: nobody ties a rope to flag 3, so the light runs out (rule 14): the gentle end, reached flags kept. */
    private suspend fun nightfall() {
        dryStep()
        askStep("restart", 0f); askStep("quit", -212f)
        right.park(); watch()
        val over = await(tun.daylight + 15f) { run.result != null }
        if (over && run.result?.dusk != true) stuck(27, "the light ran out: the run ended another way")
        else endStep(27, over)
    }

    /** 28: a pinch at nothing, looking at nothing, clicks dry and does nothing else (rule 2). */
    private suspend fun dryStep() {
        step(28, "a pinch in the empty air clicked dry", 1f, { find<Event.DryClick>(0) { true } != null && count<Event.Grabbed>(0) == 0 }, { "" }) {
            val up = local(0f, 0.8f, -0.8f); val spot = freeSpot(1); look = { up }
            right.want = 0f; right.send { spot }; arrive(right); looked(); shut(right); loosen(right)
        }
    }

    /** 29 and 30: the bar's Restart and Quit ask first, and "Keep playing" goes on with the same run. [x]: the button's place on the bar, dp. */
    private suspend fun askStep(which: String, x: Float) {
        val n = if (which == "restart") 29 else 30; val what = "$which asked first, then kept playing"; val old = run
        val said = overlay(which, x, "menu/$which/Keep playing", -23f, 2f)
        if (said != null && said.startsWith("same") && run === old) pass(n, "$what; $said") else stuck(n, "$what: ${said ?: "it did not open"}")
    }

    /** 31: the bar's Restart, answered with Restart. The kit builds a new scene, whose own Autoplay goes on in [quitStep]. */
    private suspend fun restartStep() {
        leaving = true
        if (!leave("restart", 0f, "menu/restart/Restart")) { leaving = false; stuck(31, "the bar's Restart, answered with Restart") }
    }

    /** 31's proof and 32: a new run at the camp without the title; then the bar's Quit, answered with Quit. The app ending is Android's to log. */
    private suspend fun quitStep() {
        leaving = false
        val what = "the bar's Restart, answered with Restart: a new run at the camp without the title"
        if (now != null && await(12f) { run.phase == Phase.Camp || run.phase == Phase.First } && titles == 0) pass(31, what) else stuck(31, "$what: titles seen $titles")
        pause(2f)
        if (leave("quit", -212f, "menu/quit/Quit")) pass(32, "the bar's Quit, answered with Quit") else stuck(32, "the bar's Quit, answered with Quit")
    }

    /** Presses [open] on the bar, then the answer [yes]; true when both buttons were there. This script ends with it. */
    private suspend fun leave(open: String, x: Float, yes: String): Boolean {
        val pump = pump()
        try {
            val dp = ctx.mPerDp
            press(left, open, Boards.on(ctx, Boards.bar(ctx), x * dp, 0f))
            if (!await(4f) { Kit.paused }) return false
            pause(1.5f)
            val there = press(left, yes, Boards.on(ctx, Boards.menu(ctx), 0f, -115f * MENU_SCALE * dp))
            if (there) done = true
            return there
        } finally { pump.cancel() }
    }

    /** 25: a rope let go of where it began springs back to the coil (rule 3); its sound is heard nowhere else in the script. */
    private suspend fun recoilStep(from: Anchor) {
        val what = "a rope let go of at its start sprang back"
        for (go in 0..1) {
            if (!carry(40f) { run.gust.stage == GustStage.None && !dangling() }) { stuck(25, "$what: never calm"); if (run.result != null) return; continue }
            val m = mark(); val had = run.meter; val ropes = run.ropes.size
            if (take(right, from, true)) { pause(0.4f); letGo(right) }
            if (await(1f) { find<Event.Recoiled>(m) { true } != null } && run.ropes.size == ropes && abs(run.meter - had) < 0.001f) {
                pass(25, "$what: meter %.3f, was %.3f".format(run.meter, had)); right.park(); return
            }
            stuck(25, "$what: ${state()}")
        }
    }

    /** 26: the menu opened while the wind blows or rises. The kit pauses every sound with it; the gust waits. */
    private suspend fun windMenuStep() {
        val what = "menu opened in the wind, the gust waited"
        for (go in 0..1) {
            if (!nextWarning(20f)) { stuck(26, "$what: no warning came"); continue }
            val said = menu(2f)
            // menu() returns before the run's next step: the gust is as it was when the menu opened.
            val g = run.gust
            if (said != null && said.startsWith("same") && g.stage != GustStage.None) { pass(26, "$what: ${g.stage}, %.2f s in; $said".format(g.clock)); return }
            stuck(26, "$what: ${g.stage}, ${said ?: "it did not open"}")
        }
    }

    /** 22: nobody holds, nobody lifts (AC8, second run). */
    private suspend fun fallStep() {
        val what = "a gust not held, a climber left dangling fell and walked out of the tent"
        for (go in 0..1) {
            val m = mark()
            if (!await(50f) { find<Event.Slipped>(m) { true } != null }) { stuck(22, "$what: nobody slipped"); continue }
            val slip = find<Event.Slipped>(m) { true }!!; val id = (slip.e as Event.Slipped).climber
            look = { run.climbers[id].at }
            if (!await(tun.dangleFirst + 3f) { find<Event.Fell>(m) { it.climber == id } != null }) { stuck(22, "$what: climber $id did not fall"); continue }
            val fell = find<Event.Fell>(m) { it.climber == id }!!
            val camp = run.anchors.first { it.kind == AnchorKind.Camp }
            var tent = false
            val out = await(tun.respawn + 6f) {
                val s = run.climbers[id].state
                if (s == ClimberState.Tent) tent = true
                tent && s != ClimberState.Tent && s != ClimberState.Fall && run.climbers[id].at.to(camp.at) < 0.25f
            }
            if (out) { pass(22, "$what: climber $id, fell %.1f s after the slip, out %.1f s after the fall".format(fell.time - slip.time, run.time - fell.time)); return }
            stuck(22, "$what: climber $id fell and did not come out, in the tent=$tent")
        }
    }

    /** 23: the long rope from [a] to [b] comes back between gusts and goes up again as two short ones by a peg. */
    private suspend fun shortenStep(a: Anchor, b: Anchor) {
        val what = "an empty rope to flag 3 taken back and strung shorter by a peg"
        var peg: Anchor? = null; var kind: Tie? = null
        val long = joined(a, b)?.length ?: 0f
        for (go in 0..1) {
            val calm = {
                val warn = seen.lastOrNull { it.e is Event.GustWarn }?.time ?: 0f
                val r = joined(a, b)
                run.gust.stage == GustStage.None && (r == null || riders(r.id) == 0) && (run.time - warn < tun.gustGap - 3f || windy().isEmpty())
            }
            if (!carry(90f, calm)) { stuck(23, "$what: the rope was never empty in a calm"); if (run.result != null) return; continue }
            joined(a, b)?.let { takeBack(it.id, true) }
            if (joined(a, b) == null) {
                if (peg == null) { val made = placePeg(a, (a.at + b.at) * 0.5f, b); peg = made?.first; kind = made?.second }
                peg?.let { if (joined(it, b) == null) tieFar(it, b) }
            }
            val p = peg; val r1 = p?.let { joined(a, it) }; val r2 = p?.let { joined(it, b) }
            if (r1 != null && r2 != null && r1.climbable && r2.climbable && max(r1.length, r2.length) < long) {
                pass(23, "$what: %.2f m is now %.2f and %.2f by a $kind, e %.2f and %.2f, meter %.3f".format(long, r1.length, r2.length, r1.exposure, r2.exposure, run.meter))
                return
            }
            stuck(23, "$what: peg ${p?.id}")
        }
        // Whatever failed, leave the party a way on.
        if (joined(a, b) == null && peg?.let { joined(a, it) != null && joined(it, b) != null } != true) tieFar(a, b)
    }

    /** Pulls a rope from [from] by hand to [at], in the air or on a surface there, looking where no ghost rope lights. */
    private suspend fun placePeg(from: Anchor, at: P3, not: Anchor): Pair<Anchor, Tie>? {
        val m = mark()
        if (!take(right, from, false)) return null
        right.send { at }
        for (aside in asides(at, from.id)) {
            look = { aside }
            arrive(right); looked(); pause(tun.ghostDwell + 0.15f)
            val p = run.pull ?: break
            if (p.ghost == null && (p.tie == Tie.Peg || p.tie == Tie.Catch)) break
        }
        if (run.pull?.ghost != null) note("a ghost rope would not clear: ${state()}")
        letGo(right)
        await(0.5f) { find<Event.Tied>(m) { true } != null }
        val tied = find<Event.Tied>(m) { true }?.e as? Event.Tied ?: return null
        val r = rope(tied.rope) ?: return null
        val end = if (r.a.id == from.id) r.b else r.a
        return if (end.id == not.id || tied.tie == Tie.Anchor) null else end to tied.tie
    }

    /**
     * Points to look at while the fingers are at [p]: near enough to them that the wall behind lights no ghost rope, and
     * as far as may be from every anchor but [but] (rule 3, ghost rope).
     */
    private fun asides(p: P3, but: Int): List<P3> {
        val e = eye(); val d = (p - e).unit(); val r = d.cross(P3.UP).unit(); val u = r.cross(d)
        val off = Math.toRadians(tun.gazeWide - 1.0).toFloat()
        return (0 until 12).map { i -> val a = i * Math.PI.toFloat() / 6f; (d + (r * cos(a) + u * sin(a)) * off).unit() }
            .sortedByDescending { v -> run.anchors.filter { it.id != but }.minOfOrNull { angle(v, (it.at - e).unit()) } ?: 90f }
            .take(5).map { e + it }
    }

    private companion object {
        const val SOAK = 20
        /** Restart was pressed on the bar: the next scene's script goes on from there. */
        var leaving = false
        val HANGING = listOf(ClimberState.Dangle, ClimberState.Held, ClimberState.Fall)
    }
}
