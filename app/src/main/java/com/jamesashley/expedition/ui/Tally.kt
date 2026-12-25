package com.jamesashley.expedition.ui

import com.jamesashley.expedition.sim.Event

/**
 * What happened in one climb, for the one line a result card says about it. Feed it every [Event] of the run, then ask for
 * [line] once. Only things the events prove are said, in eight words at most. Each expedition ends its lines in its own way
 * ("in the dark", "on mountain 3"), so two cards of a journey cannot say the same; an expedition climbed again takes the
 * next true thing that has not been said.
 */
class Tally {
    private var tied = 0
    private var wasted = 0
    private var catches = 0
    private var slips = 0
    private var gusts = 0
    private var hauled = false
    private var caught = -1
    private var fell = -1
    private var palm = -1

    fun saw(e: Event) {
        when (e) {
            is Event.Tied -> tied++
            is Event.TakenBack, is Event.Recoiled -> wasted++
            is Event.Caught -> { catches++; if (caught < 0) caught = e.climber }
            is Event.Rescued -> { catches++; if (caught < 0) caught = e.climber }
            is Event.Slipped -> slips++
            is Event.Fell -> if (fell < 0) fell = e.climber
            is Event.GustBlow -> gusts++
            is Event.SteppedOnPalm -> if (palm < 0) palm = e.climber
            is Event.Hauled -> if (e.up) hauled = true
            else -> {}
        }
    }

    /**
     * Every true line for [card], the one most worth saying first. A tied rope that was taken back, or came off by itself,
     * counts as wasted. A recoiled pull counts too, so "not one wasted rope" is only said when nothing came back at all.
     */
    internal fun lines(card: ResultCard): List<String> {
        // Not all up: the card names who is below in this place, and the heading says the rest.
        if (card.lost != null || below(card.there) != null) return listOf("")
        val at = tail(card)
        val up = card.there.count { it }
        val out = ArrayList<String>()
        if (catches == 1) out += "You caught ${name(caught)} $at."
        if (catches > 1) out += "${count(catches)} good catches $at."
        if (fell >= 0 && catches == 0) out += "${name(fell)} fell $at. Be ready."
        val steady = slips == 0 && fell < 0
        if (gusts > 0 && steady) out += "${count(gusts)} ${if (gusts == 1) "gust" else "gusts"}, nobody slipped $at."
        if (palm >= 0) out += "${name(palm)} rode your hand $at."
        if (hauled && card.level == 7) out += "You hauled the basket all the way."
        if (hauled && card.level == LAST) out += "You hauled the basket in a storm."
        if (steady && wasted == 0 && tied > 0) out += "Not one wasted rope $at."
        if (card.ropeLeft < 0.05f) out += "Not a centimetre spare $at."
        out += if (tied > 0) "${count(tied)} ${ropes(tied)} tied $at." else "${count(up)} at the flag $at."
        return out
    }

    /** The line for [card]: the best one not yet in [told], which it is then added to. */
    fun line(card: ResultCard, told: MutableSet<String> = TOLD): String {
        val all = lines(card)
        return (all.firstOrNull { it !in told } ?: all.first()).also { told += it }
    }

    private fun name(id: Int) = NAMES.getOrElse(id) { "somebody" }
    private fun ropes(n: Int) = if (n == 1) "rope" else "ropes"
    private fun count(n: Int) = WORDS.getOrElse(n) { n.toString() }

    private companion object {
        /** The lines said since the game was started. */
        val TOLD = HashSet<String>()
        val WORDS = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

        /** The words that make a line this expedition's own; each is true of its mountain. */
        fun tail(card: ResultCard): String = when (card.level) {
            1 -> "at dawn"
            2 -> "on the way down"
            3 -> "at dusk"
            4 -> "on the ridge"
            5 -> "in the dark"
            6 -> "on the ice"
            7 -> "before nightfall"
            LAST -> "in the storm"
            else -> "on mountain ${card.free?.number ?: 1}"
        }
    }
}
