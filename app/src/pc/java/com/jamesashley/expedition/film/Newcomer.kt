package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.sim.*

/** What a new player has understood so far; it goes with them from one expedition to the next. */
internal class Learnt {
    /** Red ropes tied, ropes let go without a ring, pulses on a rope answered, palms held out, carved hands called, handles pulled, dark climbers lit. */
    var red = 0; var ring = 0; var pulse = 0; var palm = 0; var carved = false; var handle = 0; var light = 0; var coil = 0
}

/** Something that went wrong: [what] they did, [shown]: what the game showed at that moment, [cost]: seconds until they did the next thing or the party got on. */
internal class Slip(val leg: Int, val t: Float, val what: String, val shown: String) { var cost = 0f }

/**
 * Plays like somebody who has never seen the game and knows no page: they see the ledges in sight, the flag, the ring at a
 * rope's end, its colour, the cue and the cards, and nothing else. A model, made of assumptions:
 *  - they pull from where most climbers stand straight to the flag; when that fails, to the ledge in sight that lies best between;
 *  - they watch while somebody walks, and think 1.5 to 3.5 s before each try;
 *  - a red rope is let go until they have seen one come off, a rope without a ring twice; after that they try other ledges first;
 *  - they notice a cue after 1 to 2 s and copy it as it looks, nothing more.
 */
internal class Newcomer(run: Run, hands: Hands, step: (Float) -> Unit, foot: P3, gaze: Boolean, seed: Int, page: Page, each: (Bot) -> Unit, private val knows: Learnt, private val sees: (P3) -> Boolean) :
    Bot(run, hands, step, foot, gaze, Skill.average, seed, page, each) {
    val slips = ArrayList<Slip>()
    private var cueKey = ""; private var cueFor = 0f; private var quiet = 0f; private var card: String? = null
    private var last: Slip? = null; private var acted = 0f

    override fun saw() {
        val c = run.cue; val k = c?.let { "${it.kind}${it.flat}%.2f%.2f".format(it.at.x, it.at.y) } ?: ""; if (k != cueKey) { cueKey = k; cueFor = 0f } else cueFor += dt
        // The rule of play/Climb.kt for the wordless card.
        val busy = fresh.any { it is Event.Grabbed || it is Event.Tied || it is Event.TakenBack } || run.pull != null; val going = run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent }
        quiet = if (busy || going || run.phase != Phase.Climb) 0f else quiet + dt; if (busy || going) card = null else if (quiet > 12f && card == null) card = cardFor()
        for (e in fresh) when (e) {
            is Event.TooSteep -> { knows.red++ }
            is Event.Fell -> slip("somebody falls", "")
            is Event.Ice -> if (e.stage == 2 && run.climbers.any { it.state == ClimberState.Fall }) slip("the ice falls with somebody on it", "")
            is Event.Wasted -> slip(if (Idea.Ice in level.ideas) "a rope pulses, to be taken back (on ice that is part of the way)" else "a rope is in the way and is marked", "")
            is Event.FlagPlanted, is Event.SteppedOn -> settle()
            else -> {}
        }
    }
    private fun cardFor(): String { val i = level.ideas; return when { Idea.Night in i && level.legs.take(run.leg + 1).lastOrNull { it.sky != null }?.sky ?: level.sky == Sky.Night -> "lantern"; level.id == 3 -> "palm"; level.id == 7 -> "haul"; level.id == 6 -> "ice"; level.id == 2 -> "zip"; else -> "droop" } }
    /** Somebody is on the way; who stands on a palm or sits in the basket is not. */
    private fun going() = run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent && it.state != ClimberState.Cheer && it.state != ClimberState.Ride }
    /** For the notes only, never for what they do: why the game offers nothing. */
    private fun inside() = (run as? Trek)?.let { t -> "inside: carved hand busy ${t.carry.busy}, aboard ${run.palm?.aboard ?: 0}, at ${run.palm?.let { p -> name(run.anchors.minByOrNull { it.at.to(p.at) }!!) }}, idling ${t.idling}, ghost hand ${t.ghostHand}" } ?: ""
    private fun settle() { last?.let { it.cost = run.time - it.t }; last = null }
    private fun slip(what: String, more: String) {
        if (last?.what == what && run.time - last!!.t < 1f) return
        settle(); val c = run.cue
        val cue = when { c == null -> "no cue"; c.flat -> "ghost palm"; c.kind == CueKind.GhostHand && !ropeHint(c) -> "ghost hand at the basket's handle"; c.kind == CueKind.GhostHand -> "ghost hand"; c.kind == CueKind.Coil -> "coil pulses"; c.kind == CueKind.Rope -> "a rope pulses"; else -> "a ring pulses" }
        last = Slip(run.leg, run.time, what, listOf(more, cue, card?.let { "card: $it" } ?: "no card").filter { it.isNotEmpty() }.joinToString(", ")).also { slips += it; note("WRONG: ${it.what} (${it.shown})"); if ("does not know" in what) note(inside()) }
    }

    // ---- what they try by themselves ----

    private val tried = HashSet<Pair<Int, Int>>(); private var ropes = -1
    private fun goal() = run.anchors.firstOrNull { it.flag == run.leg + 1 && !it.planted && it.flag > 0 }
    private fun linked(a: Anchor, b: Anchor) = run.ropes.any { it.a === a && it.b === b || it.a === b && it.b === a }
    private fun ideas(here: Anchor, goal: Anchor): List<Anchor> {
        val free = run.anchors.filter { it !== here && it.id to here.id !in tried && here.id to it.id !in tried && !linked(here, it) && it.kind != AnchorKind.Palm }
        val rest = free.filter { it !== goal && sees(it.at) && it.at.to(goal.at) < here.at.to(goal.at) * 1.25f }.sortedBy { (here.at.to(it.at) + it.at.to(goal.at)) * (0.85f + 0.3f * rnd.nextFloat()) }
        return (if (goal in free) listOf(goal) else emptyList()) + rest
    }
    /** One pull from [a]: to the first of [to]; with what they know of rings and red, on to others while they hold it. */
    private fun pull(a: Anchor, to: List<Anchor>, copy: Boolean): Boolean {
        val h = if ((a.at.x + to[0].at.x) / 2 < foot.x - 0.12f) 0 else 1; val before = run.ropes.map { it.id }.toSet(); val told = ArrayList<String>(); settle(); acted = run.time
        aim = a.at; wait(0.4f); if (!gaze) { go(h, a.at + P3(0f, 0.012f, 0.012f) + off() * 0.6f); wait(0.1f) }
        val got = pinch(h); if (got != Grab.Pull) { wait(0.3f); open(h); slip("pinched for a rope at a ledge and got ${got.name.lowercase()}", ""); if (!gaze) go(h, rest[h]); return false }
        if (!copy && rnd.nextFloat() < 0.06f) { val m = a.at + (to[0].at - a.at) * 0.6f; aim = m; if (gaze) wait(0.5f) else go(h, m); open(h); frame(); if (!gaze) go(h, rest[h]); if (run.ropes.none { it.id !in before }) slip("let go half way", ""); return false }
        var end = to[0]; var p: Pull? = null; var red = false; var ring = false
        for ((i, b) in to.take(if (copy) 1 else 4).withIndex()) {
            end = b; aim = b.at; if (gaze) wait(0.8f) else { go(h, b.at + off(), bow = 0.03f); wait(0.3f) }
            p = run.pull; ring = p?.tie == Tie.Anchor && p.target != null; red = p != null && !p.zip && p.steepest > tu.climbLimit; tried += a.id to b.id; told += "${name(b)}${if (ring) " ring" else ""}${if (red) " red" else ""}${if (p?.taut == true) " taut" else ""}"
            if (copy || ring && !(red && knows.red > 0) || !ring && knows.ring < 2 || i == minOf(to.size, 4) - 1) break
            wait(0.4f)
        }
        val more = (if (ring) "ring lit" else "no ring") + (if (red) ", rope red" else "") + if (p?.taut == true) ", rope at its end" else ""
        val give = !copy && (red && knows.red > 0 || !ring && knows.ring >= 2)
        if (give) { aim = a.at; if (gaze) wait(0.6f) else go(h, a.at) }
        open(h); frame(); wait(0.2f); if (!gaze) go(h, rest[h], 0.8f)
        val ok = run.ropes.any { it.id !in before }; val way = "${name(a)} to ${name(end)}"
        if (give) slip("tried ledge after ledge, none was good", more) else if (!ok) { knows.ring++; slip(if (copy) "copied the ghost hand, and the rope came back" else if (end.flag > 0) "pulled straight to the flag, and the rope came back" else "pulled to a ledge, and the rope came back", more) }
        else if (red) slip(if (copy) "copied the ghost hand, and tied a red rope" else if (end.flag > 0) "tied a red rope straight to the flag" else "tied a red rope to a ledge", more)
        note("newcomer: $way, ${if (ok) "tied" else "nothing"}: ${told.joinToString()}"); return ok
    }

    // ---- what they copy ----

    private fun follow(c: Cue) {
        settle(); acted = run.time
        val near = { p: P3 -> run.anchors.minByOrNull { it.at.to(p) }!! }
        when {
            c.flat -> palm(near(c.at), near(c.to!!))
            c.kind == CueKind.GhostHand && !ropeHint(c) -> {
                // One stroke as long as the hand shows, give or take a fifth; as long as the basket rises, again.
                val from = run.basket?.up ?: 0f; var n = 0; var up = from; val way = c.to!! - c.at
                while (n++ < 12 && (run.basket?.up ?: 1f) < 1f) {
                    val k = run.basket!!.handle; aim = k; wait(0.25f); if (!gaze) { go(1, k + off() * 0.4f, 0.8f); go(1, (run.basket?.handle ?: k) + off() * 0.4f, 0.8f) } else { aim = run.basket?.handle ?: k; wait(0.1f) }; val was = run.basket?.up ?: 1f; pinch(1); frame(); go(1, at[1] + way * (0.8f + 0.4f * rnd.nextFloat())); val top = run.basket?.up ?: 1f; open(1); frame(); if (gaze) at[1] = rest[1]
                    if (top <= was + 0.01f) break; up = top
                }
                if (!gaze) go(1, rest[1]); val now = run.basket?.up ?: 1f; note("newcomer: ${n.coerceAtMost(12)} pulls at the handle, basket %.2f to %.2f".format(from, now))
                if (now < 1f) slip(if (up > from + 0.01f) "pulled at the handle, and the basket slipped back" else "pulled at the handle, and the basket stayed", ""); knows.handle++
            }
            c.kind == CueKind.GhostHand -> pull(near(c.at), listOf(near(c.to!!)), true)
            c.kind == CueKind.Rope -> {
                val gust = run.gust.stage != GustStage.None; aim = c.at; wait(0.35f); if (!gaze) go(1, c.at); val n = run.ropes.size; val got = pinch(1); frame()
                if (gust) { until(2.5f) { run.gust.stage == GustStage.None }; open(1) } else if (c.to != null) { knows.pulse++; go(1, at[1] + (c.to!! - c.at)); open(1); until(4f) { run.ropes.size < n } } else if (knows.pulse++ == 0) { wait(0.3f); open(1); frame(); if (run.ropes.size == n) slip("pinched the pulsing rope, and nothing came of it", got.name.lowercase()) }
                else { go(1, at[1] + P3(0f, 0.09f, 0.14f)); open(1); until(0.8f) { run.ropes.size < n }; if (run.ropes.size == n && run.cue?.kind == CueKind.Rope) slip("pulled at the pulsing rope, and it stayed", got.name.lowercase()) }
                if (!gaze) go(1, rest[1]) else at[1] = rest[1]
            }
            c.kind == CueKind.Coil -> { knows.coil++; val g = goal(); val a = run.coilOn; if (g == null || rnd.nextFloat() < 0.3f) { aim = c.at; wait(0.35f); if (!gaze) go(1, c.at); pinch(1); wait(0.3f); open(1); frame(); if (!gaze) go(1, rest[1]); slip("pinched the coil and let go", "") } else pull(a, listOf(g) + ideas(a, g).filter { it !== g }, false) }
            // A ring round somebody: they look there, and pinch.
            else -> { aim = c.at; wait(1.2f); val dark = run.climbers.any { it.state == ClimberState.Freeze }; knows.light++; if (!dark || run.cue != null) { if (!gaze) go(1, c.at); if (pinch(1) == Grab.Lift) go(1, at[1] + P3(0f, 0.05f, 0f)); open(1); frame(); if (!gaze) go(1, rest[1]) else at[1] = rest[1] } }
        }
    }
    /** As it looks: a hand goes from one ledge to the other. That they must wait for the climbers they see only at the second try. */
    private fun palm(a: Anchor, b: Anchor) {
        val n = knows.palm++; note("newcomer copies the ghost palm: ${name(a)} to ${name(b)}")
        if (gaze) {
            // Pinch and drag is what a pinch has done so far. The card shows the short pinch; without it they find it by chance.
            if (!knows.carved && card == "palm") { note("newcomer sees the card: look and pinch"); knows.carved = true }
            if (!knows.carved && rnd.nextFloat() < 0.75f) { aim = a.at; wait(0.4f); pinch(1); aim = b.at; wait(0.8f); open(1); frame(); slip("dragged from ledge to ledge instead of a short pinch on one", ""); return }
            tap(a); until(8f) { (run.palm?.aboard ?: 0) > 0 && standing(a) == 0 }; if ((run.palm?.aboard ?: 0) == 0) { slip("called the carved hand, and nobody stepped on", ""); return }
            knows.carved = true; tap(b); if (!until(9f) { (run.palm?.aboard ?: 0) == 0 }) slip("the carved hand did not set them down", ""); return
        }
        val h = if (a.at.x < foot.x - 0.12f) 0 else 1; val on = { run.palm?.aboard ?: 0 }; aim = a.at
        at[h] = beside(a) + P3(0f, -0.12f, 0.25f); palm[h] = at[h]; go(h, beside(a) + off(), 0.3f)
        if (n == 0) wait(1.5f) else until(8f) { on() > 0 && standing(a) == 0 }; val got = on()
        aim = b.at; go(h, beside(b) + off(), 0.3f, 0.05f); if (got > 0) until(8f) { on() == 0 } else wait(1f); val still = on(); palm[h] = null; frame(); go(h, rest[h], 0.8f)
        if (got == 0) slip("moved the palm before anybody had stepped on", "") else if (still > 0) slip("took the palm away with somebody on it", "")
    }

    // ---- the climb ----

    override fun play(most: Float) {
        aim = level.camp.at; while (run.phase == Phase.Camp && run.time < 8f) frame()
        var leg = -1; var think = 0f; var stuck = 0f; var talked = 0f
        while (run.result == null) {
            if (run.time > most) { stopped = "gave up after ${most.toInt()} s on leg ${run.leg + 1}"; break }
            if (run.time - talked > 30f) { talked = run.time; note("after 30 s: cue ${run.cue?.kind}${if (run.cue?.flat == true) " flat" else ""}, card $card, rope left %.2f, basket ${run.basket?.up}, ropes ${run.ropes.joinToString { name(it.a) + "-" + name(it.b) }}, ${run.climbers.joinToString { who(it.id) + " " + it.state + " " + name(by(it)) }}".format(run.meter)) }
            if (run.leg != leg) { talked = run.time; leg = run.leg; tried.clear(); note("newcomer sees ${run.anchors.filter { sees(it.at) }.joinToString { name(it) }}; hidden: ${run.anchors.filter { !sees(it.at) }.joinToString { name(it) }}"); think = 1.5f + 2f * rnd.nextFloat(); goal()?.let { aim = it.at } }
            if (run.ropes.size != ropes) { ropes = run.ropes.size; tried.removeAll { p -> run.anchors.none { it.id == p.first } } }
            val f = run.climbers.firstOrNull { it.state == ClimberState.Fly && it.clock > 0.8f }
            if (f != null && rnd.nextFloat() < 0.02f) { aim = f.at; wait(0.2f); if (!gaze) go(0, f.at, 0.9f); pinch(0); wait(0.3f); open(0); frame(); if (!gaze) go(0, rest[0]); continue }
            val c = run.cue; if (c != null && cueFor > 1f + rnd.nextFloat() && !(c.kind == CueKind.Coil && knows.coil > 1)) { follow(c); think = 1.5f + 2f * rnd.nextFloat(); continue }
            if (going()) {
                // They watch; in the dark they look where the flag is until they have seen that the light matters.
                aim = if (knows.light < 2 && goal() != null && (run.time.toInt() / 4) % 2 == 0) goal()!!.at else (run.climbers.firstOrNull { it.front } ?: run.climbers[0]).at + P3(0f, 0.02f, 0f); wait(0.1f); stuck = run.time
                // Whoever walks to and fro without end does not keep them from trying.
                if (run.time - acted < 15f) continue
            }
            val g = goal(); if (g != null) aim = g.at; wait(0.1f); think -= 0.1f; if (think > 0f || c != null && c.kind != CueKind.Coil) continue
            think = 1.5f + 2f * rnd.nextFloat(); val here = run.anchors.maxByOrNull { standing(it) }!!.let { if (standing(it) > 0) it else by(run.climbers[0]) }
            if (g == null) { if (run.time - acted > 6f) { slip("no flag to go to, and does not know what to do", ""); acted = run.time }; continue }
            val l = ideas(here, g)
            if (l.isEmpty()) { if (run.time - max(acted, stuck) > 6f) { slip("has tried everything in sight and does not know what to do", ""); acted = run.time
                    // They wait a while, for the game to show something; then they poke at things, or begin again.
                    until(10f) { run.cue.let { it != null && it.kind != CueKind.Coil } || going() }; if (run.cue.let { it != null && it.kind != CueKind.Coil } || going()) continue
                    if (rnd.nextFloat() < 0.5f) { val a = run.anchors.filter { sees(it.at) }.random(rnd); note("newcomer pokes at ${name(a)}"); aim = a.at; wait(0.35f); if (!gaze) go(1, a.at); pinch(1); wait(0.15f); open(1); frame(); if (!gaze) go(1, rest[1]) } else tried.clear() }; continue }
            pull(here, l, false)
        }
        settle(); val end = run.time; stopped?.let { said.add(end to "STOPPED: $it") }
    }
    private fun max(a: Float, b: Float) = if (a > b) a else b
}
