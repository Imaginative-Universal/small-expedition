package com.jamesashley.expedition.ui

import java.util.Locale

/* What the cards are told, and the words made from it. No Compose here, so the words are unit-tested. */

/** One expedition in the journal. [id] 1..8; [done]: climbed; [open]: can be started; [diary]: Ada's line, shown once done. */
data class JournalEntry(val id: Int, val name: String, val done: Boolean, val open: Boolean = true, val diary: String = "")

/** The expedition the journal points at: the first not yet climbed that can be started; null when all are done. */
fun nextToClimb(entries: List<JournalEntry>): Int? = entries.firstOrNull { !it.done && it.open }?.id

/** Why an expedition was lost. */
enum class Lost { Dusk, Storm }

/**
 * The end of an expedition. [level] 1..8, or 0 for Free Climb. [there]: by climber id, who reached the last flag; six of
 * them, or seven with Hob. [lost] null: it was won.
 */
data class ResultCard(
    val level: Int, val there: List<Boolean>, val ropeLeft: Float, val seconds: Float, val diary: String = "", val lost: Lost? = null,
    val free: FreeClimb? = null,
    /** The one thing that happened in this climb worth saying ([Tally.line]). */
    val line: String = "",
)

/**
 * What a won Free Climb mountain has of its own. [number]: which in this row, from 1. [metres]: its summit, a centimetre of
 * the room being a metre of theirs ([metres]). [best]: the highest climbed before this one, 0 for none. [won]: how many Free
 * Climb mountains were ever won before this one, which picks Ada's line.
 */
data class FreeClimb(val number: Int, val metres: Int, val best: Int, val won: Int)

/** A summit [y] metres above the mountain's foot, in the small world's metres. */
fun metres(y: Float): Int = (y * 100f + 0.5f).toInt().coerceAtLeast(1)

/** Under the photograph of a Free Climb: the height, and whether it beats what was there. */
fun heightLine(f: FreeClimb): String = when {
    f.best <= 0 -> "${f.metres} meters up. Your first."
    f.metres > f.best -> "${f.metres} meters up. Your highest yet."
    f.metres == f.best -> "${f.metres} meters up. That ties your highest."
    else -> "${f.metres} meters up. Your highest is ${f.best}."
}

/**
 * Ada's lines for Free Climb, taken in turn by [FreeClimb.won], so that none comes back before all of them have been read:
 * a row's seed would not promise that, since a new row could open with the line the last one closed with.
 */
internal val FREE_LINES = listOf(
    "Bram made pancakes at the top. One got away.",
    "Cora knitted the whole way. It is a very long scarf now.",
    "Dot threw the first snowball. Nobody will admit to the rest.",
    "Evan looked over the edge. He wishes he had not.",
    "Fitz had tea ready. Then Fitz took a nap.",
    "I wrote this sitting on Bram. He said it was fine.",
    "The ledges were good enough for Fitz to sleep on.",
    "Evan says he could see the ocean from the top.",
    "Dot climbed the last part upside down.",
    "Bram carried a frying pan all the way up.",
    "Cora says one of us needs a new hat. She means Evan.",
    "Dot practiced falling, but only a very short way.",
    "I left my axe somewhere lower down.",
    "Fitz poured six cups and Bram drank two of them.",
    "Cold at the top. Cora had spare mittens. Just one pair.",
    "Evan's goggles fogged up, so he missed the view.",
    "Bram sat on his pack and would not get off it.",
    "Dot built a little climber from snow. It ties better knots.",
    "Cora did a twirl on the summit. Then another, to be sure.",
    "Everyone except Fitz thought it was higher than it looked.",
    "I counted six people at the top, so everybody made it.",
    "Fitz asked if we were there yet just as we arrived.",
    "Bram tried to toss a pancake to the next mountain.",
    "Evan held the rope and looked brave for almost a minute.",
    "Cora named the mountain. It is called Dennis.",
    "Dot wants to climb it again today.",
    "Quiet at the top. Somebody was eating the cookies.",
    "My diary got wet, so I am writing this from memory.",
    "We all had tea and nobody complained.",
    "Fitz woke up at the summit and took the credit.",
)

/** By climber id; Hob is the seventh. */
internal val NAMES = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob")
private val COUNTS = arrayOf("NO ONE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN")
internal const val LAST = 8

/** The card's heading, the line under the middle, and the main button's label. */
data class CardWords(val heading: String, val figures: String, val main: String, val story: String)

/**
 * Who is where, when not everybody reached the last flag: the fewer of the two lists by name. Null when all are up: the
 * heading says so, and six names would say it again.
 */
fun below(there: List<Boolean>): String? {
    val here = there.take(NAMES.size)
    val up = here.indices.filter { here[it] }.map { NAMES[it] }
    val down = here.indices.filter { !here[it] }.map { NAMES[it] }
    fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString() + " and " + l.last()
    return when {
        down.isEmpty() -> null
        up.isEmpty() -> "Nobody reached the top."
        up.size < down.size -> "At the top: ${list(up)}."
        else -> "Still below: ${list(down)}."
    }
}

/** The journal's line under Free Climb. */
fun freeRecord(metres: Int, inARow: Int): String =
    if (inARow > 1) "Highest $metres m. $inARow in a row." else "Highest $metres m."

fun cardWords(c: ResultCard): CardWords {
    when (c.lost) {
        Lost.Dusk -> return CardWords("IT GOT DARK", c.line, "Try again", "Everyone is safe at camp.")
        Lost.Storm -> return CardWords("STOPPED BY THE STORM", c.line, "Try again", "Everyone is safe in the tent.")
        null -> {}
    }
    val f = c.free
    if (c.level == 0 && f != null) return CardWords("MOUNTAIN ${f.number}", c.line, "Next mountain", FREE_LINES[f.won.mod(FREE_LINES.size)])
    if (c.level == LAST) return CardWords("SEVEN COME HOME", "Thank you for the ropes.", "Free Climb", c.diary)
    val n = c.there.count { it }.coerceIn(0, COUNTS.lastIndex)
    val heading = if (n == c.there.size) "ALL ${COUNTS[n]} ARE UP" else if (n == 1) "ONE IS UP" else if (n == 0) "NO ONE IS UP" else "${COUNTS[n]} ARE UP"
    return CardWords(heading, c.line, if (c.level == 0) "Next mountain" else "Next expedition", c.diary)
}
