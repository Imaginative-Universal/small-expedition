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
    /** The small story Two Left: its name as it begins, and what the two ledges are about (play/Telling.kt). */
    const val TWO_LEFT = "Two Left: Evan lost a mitten."
    const val TWO_WAYS = "Knit one, or take the spare?"
    const val CORAS = "Cora's way"
    const val EVANS = "Evan's way"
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
