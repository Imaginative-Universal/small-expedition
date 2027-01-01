package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Hand
import com.jamesashley.expedition.figure.Worn
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.ui.NAMES
import com.jamesashley.expedition.ui.Person
import com.jamesashley.expedition.ui.dealLine
import com.jamesashley.expedition.ui.saysOf
import com.jamesashley.expedition.ui.storyLine
import com.jamesashley.expedition.ui.storyStamp
import com.jamesashley.expedition.ui.storyWay

/** The newest thing worth writing about a climber; the names are saved, so they stay as they are. */
enum class Deal { Fell, Caught, Flag, Rode }

/**
 * What the player's own climbs have done to each of the seven (design/story.md 3 and 4): kept across launches through [read] and [write], one short text each. From it come what
 * they wear ([worn]) and what the diary says of them. A climb is written down when it ends ([end]), so one that is broken off leaves nothing. No SDK.
 */
class Lives(private val read: (String) -> String, private val write: (String, String) -> Unit) {
    /** [looks]: how often the name has come up by a look; [deal] and [where]: the newest thing, and on which expedition, 0 for Free Climb; [times]: how many such things there have been. */
    data class Life(val named: Boolean = false, val looks: Int = 0, val caught: Int = 0, val falls: Int = 0, val flags: Int = 0, val deal: Deal? = null, val where: Int = 0, val times: Int = 0) {
        fun text() = listOf(if (named) 1 else 0, looks, caught, falls, flags, deal?.name ?: "-", where, times).joinToString(" ")
        companion object {
            /** What cannot be read is a climber nothing has happened to yet. */
            fun of(s: String): Life { val p = s.split(' '); if (p.size != 8) return Life(); fun n(i: Int) = p[i].toIntOrNull()?.coerceAtLeast(0) ?: 0
                return Life(n(0) > 0, n(1), n(2), n(3), n(4), Deal.entries.firstOrNull { it.name == p[5] }, n(6), n(7)) }
        }
    }
    private val lives = Array(N) { Life.of(read(KEY + it)) }
    operator fun get(id: Int): Life = lives.getOrElse(id) { Life() }
    private fun put(id: Int, l: Life) { if (id in 0 until N && lives[id] != l) { lives[id] = l; write(KEY + id, l.text()) } }

    fun worn(id: Int): Worn = this[id].let { Worn(it.caught >= BELT, it.falls.coerceAtMost(2), if (id != Figure.EVAN) Hand.Own else when (way(Figure.CORA)) { 1 -> Hand.Knitted; 2 -> Hand.Left; else -> Hand.Own }, strap = id == Figure.BRAM && way(Figure.BRAM) == 1, roll = id == Figure.DOT && way(Figure.BRAM) == 2, pencil = id == Figure.ADA && way(Figure.ADA) == 1, ring = id == Figure.ADA && way(Figure.ADA) == 2, front = id == Figure.DOT && way(Figure.DOT) == 1, lamp = id == Figure.DOT && way(Figure.DOT) == 2, knot = id < Figure.HOB && way(Figure.EVAN) == 1, high = id == Figure.EVAN && way(Figure.EVAN) == 2) }

    // ---- the small stories (design/small-stories.md)

    /** One digit a story, by its climber: 0 not told yet, 1 the way that leads, 2 the other. What cannot be read is not told yet. */
    private val ways = read(WAYS).let { s -> IntArray(N) { i -> s.getOrNull(i)?.digitToIntOrNull()?.takeIf { it <= 2 } ?: 0 } }
    /** How climber [id]'s story went. */
    fun way(id: Int): Int = ways.getOrElse(id) { 0 }
    /** The story the player wants once more ([forget]), until it has been told; -1 none. Kept, or one that is left half way would lose its turn to another. */
    private var again = read(AGAIN).toIntOrNull()?.takeIf { it in TOLD && ways[it] == 0 } ?: -1
    /** Whose story the next mountain with a choice tells, by the climber who leads it; -1: all of them are told. */
    val due: Int get() { if (again >= 0) return again; for (i in TOLD) if (ways[i] == 0) return i; return -1 }
    /** The story climber [id]'s page plays again, by who leads it: their own once it is told, else the latest of those they are the other in; -1 none. */
    fun tale(id: Int): Int { if (id in TOLD && way(id) != 0) return id; return TOLD.lastOrNull { MATES[it] == id && ways[it] != 0 } ?: -1 }
    /** What the climb just ended has told, for its card; empty when nothing. */
    var told = ""; private set
    /** Its stamp on that card, 0: none. */
    var stamp = 0; private set
    /** Whose way was taken, for the same card. */
    var took = ""; private set
    /** The climb was won with [way] taken in climber [id]'s story, 0: there was none. Only the first time counts. True when that is new. */
    fun chose(id: Int, way: Int): Boolean { if (way !in 1..2 || id !in 0 until N || ways[id] != 0) return false; ways[id] = way; write(WAYS, ways.joinToString("")); if (again == id) { again = -1; write(AGAIN, "") }; told = storyLine(id, way); stamp = storyStamp(id, way); took = storyWay(id, way); return true }
    /** The player wants climber [id]'s story once more: it is as if it had never been told, and may end the other way. */
    fun forget(id: Int) { if (id in TOLD && ways[id] != 0) { ways[id] = 0; write(WAYS, ways.joinToString("")); again = id; write(AGAIN, "$id") } }

    /** The player has learned who this is; [looked]: by a look, not by a hand. */
    fun named(id: Int, looked: Boolean) = put(id, this[id].let { it.copy(named = true, looks = it.looks + if (looked) 1 else 0) })

    // ---- one climb

    private class Now { var caught = 0; var fell = 0; var flags = 0; var rode = false }
    private var now = Array(N) { Now() }; private var lifts = false
    fun begin() { now = Array(N) { Now() }; lifts = false; told = ""; stamp = 0; took = "" }
    fun saw(e: Event) {
        fun of(id: Int) = now.getOrNull(id)
        when (e) {
            is Event.Grabbed -> if (e.target == Target.Climber) lifts = true
            is Event.Caught -> of(e.climber)?.let { it.caught++ }
            // Only the player's own hand counts, as in [Learned].
            is Event.Rescued -> if (lifts) { lifts = false; of(e.climber)?.let { it.caught++ } }
            is Event.Fell -> of(e.climber)?.let { it.fell++ }
            is Event.FlagPlanted -> of(e.climber)?.let { it.flags++ }
            is Event.SteppedOnPalm -> of(e.climber)?.let { it.rode = true }
            else -> {}
        }
    }
    /** The climb of expedition [where] has ended. Who has changed what they wear by it. */
    fun end(where: Int): List<Int> {
        val out = ArrayList<Int>()
        for (i in 0 until N) {
            val n = now[i]; val l = this[i]; val was = worn(i)
            // The rarest first: a fall is told before a catch, a catch before a flag, a flag before a ride.
            val deal = if (n.fell > 0) Deal.Fell else if (n.caught > 0) Deal.Caught else if (n.flags > 0) Deal.Flag else if (n.rode && l.deal == null) Deal.Rode else null
            put(i, l.copy(caught = l.caught + n.caught, falls = l.falls + n.fell, flags = l.flags + n.flags, deal = deal ?: l.deal, where = if (deal != null) where else l.where, times = l.times + if (deal != null) 1 else 0))
            if (worn(i) != was) out += i
        }
        begin(); return out
    }

    companion object { const val N = 7; private const val KEY = "life."; private const val WAYS = "ways"; private const val AGAIN = "again"; /** So many catches by the player's hand, and a climber wears the belt. */ const val BELT = 2
        /** The stories that are built, by the climber who leads each, in the order they come; and by that climber, who wants the other thing. */
        val TOLD = intArrayOf(Figure.CORA, Figure.BRAM, Figure.ADA, Figure.DOT, Figure.EVAN); val MATES = intArrayOf(Figure.FITZ, Figure.DOT, Figure.EVAN, Figure.EVAN, Figure.ADA, -1, -1) }
}

/** The seven as Ada's diary has them; [title]: what an expedition is called. Whoever's name the player has not seen yet is an outline there. */
fun people(lives: Lives, title: (Int) -> String): List<Person> = List(Lives.N) { i ->
    val l = lives[i]; val w = lives.worn(i); val d = l.deal
    Person(i, if (l.named) NAMES[i] else null, if (l.named) saysOf(i, lives::way) else "", if (l.named && d != null) dealLine(d, i, l.times) else "", if (l.named && d != null) title(l.where) else "", w.belt, w.patches, w.hand, w.strap, w.roll, w.pencil, w.ring || i == Figure.FITZ && lives.way(Figure.ADA) == 2, w.front, w.lamp, w.knot, w.high, tale = if (l.named) lives.tale(i) else -1)
}

/**
 * Whose name stands beside them now (design/story.md 3): whoever the player's look rests on, brings a fingertip near or carries on the palm. One at a time, [SHOWN] seconds, and not
 * again for the same one until something else was meant. By look only until the player has seen it [KNOWN] times: after that they know who it is, and only the hand asks. No SDK.
 */
class Names(private val lives: Lives) {
    /** -1 nobody. */
    var who = -1; private set
    private var left = 0f; private var last = -1; private var gone = 0f

    /** [looked], [touched]: a climber's number or -1; [busy]: somebody hangs, a rope is being pulled or something is being taught: no name, at once. True in the frame in which a name comes up. */
    fun step(dt: Float, looked: Int, touched: Int, busy: Boolean): Boolean {
        if (busy) { who = -1; left = 0f; return false }
        if (who >= 0) { left -= dt; if (left <= 0f) who = -1 }
        val byLook = touched < 0; val wants = if (touched >= 0) touched else looked
        if (wants != last) { gone += dt; if (wants >= 0 || gone > FORGETS) { last = -1; gone = 0f } } else gone = 0f
        if (wants < 0 || wants == last) return false
        if (byLook && lives[wants].looks >= KNOWN) return false
        last = wants; who = wants; left = SHOWN; lives.named(wants, byLook); return true
    }
    companion object { const val SHOWN = 2.2f; const val KNOWN = 3; private const val FORGETS = 1.5f }
}
