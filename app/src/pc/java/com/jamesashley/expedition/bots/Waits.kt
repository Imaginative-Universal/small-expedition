package com.jamesashley.expedition.bots

import com.jamesashley.expedition.sim.*
import java.util.EnumMap

/** Something a player can do for the party at a given moment, whether the bot knows of it or not. */
internal enum class Deed { String, Palm, TakeBack, Hold, Lift, Catch, Haul, /** Somebody was left behind and the palm is in play. */ Fetch, /** The eyes' work, not the hands': without the light they stop. */ Light }

/** A stretch of time: where, how long, what could be done in it (seconds each), and what the party did (seconds, summed over climbers). */
internal class Span(val leg: Int, val from: Float, val long: Float, val deeds: Map<Deed, Float>, val party: Map<String, Float>) {
    override fun toString() = "%.1f s from %.0f s in leg ${leg + 1}".format(long, from) + "; could " + (if (deeds.isEmpty()) "nothing" else deeds.entries.sortedByDescending { it.value }.joinToString { "${it.key} %.1f".format(it.value) }) +
        "; party " + party.entries.sortedByDescending { it.value }.take(4).joinToString { "${it.key} %.0f%%".format(it.value / (long * 6) * 100) }
}

/**
 * Watches a climb for waits. [idle]: the longest time the bot's hands did nothing. [empty]: the longest time there was nothing to
 * do, the rule of design/full-game-brief.md ("Nobody waits"); a chance of less than [BRIEF] seconds does not end it.
 * [blind]: the same if light in the dark, which is for the eyes, is not counted as something to do.
 */
internal class Waits(private val run: Trek, private val tu: Tuning) {
    private inner class Clock(private val all: Boolean) {
        var worst: Span? = null; private var from = 0f; private var leg = 0; private val deeds = EnumMap<Deed, Float>(Deed::class.java); private val party = HashMap<String, Float>()
        fun clear() { from = run.time; leg = run.leg; deeds.clear(); party.clear() }
        fun add(now: Set<Deed>, dt: Float) {
            for (d in now) deeds.merge(d, dt, Float::plus); for (c in run.climbers) party.merge(state(c), dt, Float::plus)
            val l = run.time - from; if (l > (worst?.long ?: 0f) + (if (all) 0f else .05f)) worst = Span(leg, from, l, HashMap(deeds), HashMap(party))
        }
    }
    private val a = Clock(false); private val b = Clock(false); private val c = Clock(false); private var some = 0f; private var hand = 0f; private var last = 0f
    private var ghost = false
    /** How often the ghost hand came. */
    var cues = 0; private set
    /** When the ghost hand first came, or below 0. */
    var cueAt = -1f; private set
    val idle get() = a.worst; val empty get() = b.worst; val blind get() = c.worst

    private fun state(c: Climber): String { c as Walker; return if (c.state == ClimberState.Walk && c.on != null) (if (c.queue) "queues" else "walks") + " ${c.last?.key?.ifEmpty { "peg" }}-${c.on!!.other(c.last!!).key.ifEmpty { "peg" }}" else c.state.name + " " + (c.ledge?.key?.ifEmpty { "peg" } ?: "") }

    fun now(): Set<Deed> {
        val out = java.util.EnumSet.noneOf(Deed::class.java); val todo = run.todo
        if (todo != null && !run.through) { if (run.byHand) { if (run.climbers.any { (it as Walker).ledge === todo.first }) out += Deed.Palm } else if (Hang.length(todo.first.at, todo.second.at, tu) <= run.meter + .002f) out += Deed.String }
        for (r in run.ropes) { if (r.wasted > 0f || !r.fixed && !r.climbable && !r.zip) out += Deed.TakeBack
            if (run.gust.stage != GustStage.None && r.exposure >= tu.swayMin && run.climbers.any { it.rope == r.id && it.state != ClimberState.Zip }) out += Deed.Hold }
        for (c in run.climbers) when (c.state) { ClimberState.Dangle -> out += Deed.Lift; ClimberState.Fly -> out += Deed.Catch; ClimberState.Freeze -> out += Deed.Light; ClimberState.Walk -> if (run.lantern != null) out += Deed.Light; else -> {} }
        if (run.palm != null) out += Deed.Palm
        if (run.carry.on && run.climbers.any { it as Walker; it.stray > 0f && it.ledge != null }) out += Deed.Fetch
        val g = run.cue?.kind == CueKind.GhostHand; if (g && !ghost) { cues++; if (cueAt < 0f) cueAt = run.time }; ghost = g
        if (run.hoist?.open == true) out += Deed.Haul
        return out
    }
    /** Once a frame, with the time the bot's hands were last in use. */
    fun step(busy: Float) {
        val dt = run.time - last; last = run.time; if (run.phase != Phase.Climb || dt <= 0f) { a.clear(); b.clear(); c.clear(); return }
        val now = now(); if (busy >= run.time) a.clear() else a.add(now, dt)
        some = if (now.isEmpty()) 0f else some + dt; if (some >= BRIEF) b.clear() else b.add(now, dt)
        hand = if (now.none { it != Deed.Light }) 0f else hand + dt; if (hand >= BRIEF) c.clear() else c.add(now, dt)
    }
    private companion object { const val BRIEF = 0.5f }
}
