package com.jamesashley.expedition.ui

/*
 * The short lines that stand in the room by themselves (design/across-the-room.md, and the guide hand's words). The card is
 * SayCard in Panels.kt; who says a line and where it stands is the caller's. No Compose here.
 */
object Say {
    const val LOOK = "Help us find Hob's tracks."
    const val START = "Start"
    /** On the button until there is a choice of places. */
    const val SKIP = "Skip"
    const val WALK = "Walk over, or bring it here."
    const val BRING = "Bring it here"
    const val CARRY = "Carry the rope to the far flag."
    const val PALM = "Hold out your open hand."
    /** By the climber who leads the story: its name when it begins, the question at the fork, and what the diary calls it. */
    fun opens(lead: Int) = when (lead) { 0 -> PAGE; 3 -> FRONT; 4 -> KNOT; 1 -> STRAP; else -> TWO_LEFT }
    fun asks(lead: Int) = when (lead) { 0 -> PAGE_WAYS; 3 -> FRONT_WAYS; 4 -> KNOT_WAYS; 1 -> STRAP_WAYS; else -> TWO_WAYS }
    fun tale(lead: Int) = when (lead) { 0 -> "The Page"; 3 -> "In Front"; 4 -> "The Knot"; 1 -> "The Strap"; else -> "Two Left" }
    /** On the button that plays climber [lead]'s story once more. */
    fun again(lead: Int) = "Play ${tale(lead)} again"
    /** Over the ledge of climber [id]. */
    fun way(id: Int) = "${NAMES[id]}'s way"
    const val PAGE = "The Page: Ada isn't done."
    const val PAGE_WAYS = "Finish it, or have tea?"
    const val FRONT = "In Front: Dot goes first."
    const val FRONT_WAYS = "Alone, or with a light?"
    const val KNOT = "The Knot: Evan pulls it twice."
    const val KNOT_WAYS = "Learn his knot, or go on?"
    const val STRAP = "The Strap: Bram's snapped."
    const val STRAP_WAYS = "Mend it, or let Dot help?"
    const val TWO_LEFT = "Two Left: Evan lost a mitten."
    const val TWO_WAYS = "Knit one, or take the spare?"
    fun places(n: Int): String = if (n == 1) "1 place to climb." else "$n places to climb."
}

/** A line that stands now; [start] non-null puts a button under it, with [button] on it. */
data class Spoken(val line: String, val start: (() -> Unit)? = null, val button: String = Say.START)

/**
 * Words for a hint that alone has not worked: true once [step] has had its hint shown for [after] seconds in which
 * nothing got further. A change of [progress], or the hint going away, begins the wait anew.
 */
class LateLine(private val after: Float = 10f) {
    private var waited = 0f
    private var mark: Any? = null

    fun step(dt: Float, hinting: Boolean, progress: Any?): Boolean {
        if (!hinting || progress != mark) { waited = 0f; mark = progress } else waited += dt
        return hinting && waited >= after
    }
}
