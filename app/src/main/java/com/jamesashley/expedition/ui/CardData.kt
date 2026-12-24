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
)

/** By climber id; Hob is the seventh. */
internal val NAMES = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob")
private val COUNTS = arrayOf("NO ONE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN")
internal const val LAST = 8

/** The card's heading, the line under the middle, and the main button's label. */
data class CardWords(val heading: String, val figures: String, val main: String, val story: String)

/** The line under the photograph: what was left over, and how long it took. */
fun figures(ropeLeft: Float, seconds: Float): String {
    val s = seconds.toInt().coerceAtLeast(0)
    val cm = (ropeLeft.coerceAtLeast(0f) * 100f + 0.5f).toInt()
    val rope = if (cm < 5) "Not an inch to spare." else "$cm cm of rope to spare."
    return String.format(Locale.US, "%s %d:%02d", rope, s / 60, s % 60)
}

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

fun cardWords(c: ResultCard): CardWords {
    when (c.lost) {
        Lost.Dusk -> return CardWords("THE LIGHT IS GONE", figures(c.ropeLeft, c.seconds), "Try again", "Everyone is safe at camp. The flag can wait.")
        Lost.Storm -> return CardWords("THE STORM WINS TODAY", figures(c.ropeLeft, c.seconds), "Try again", "Everyone is safe in the tent. We go again.")
        null -> {}
    }
    if (c.level == LAST) return CardWords("SEVEN COME HOME", "Nobody is missing. Thank you for the ropes.", "Free Climb", c.diary)
    val n = c.there.count { it }.coerceIn(0, COUNTS.lastIndex)
    val heading = if (n == c.there.size) "ALL ${COUNTS[n]} ARE UP" else if (n == 1) "ONE IS UP" else if (n == 0) "NO ONE IS UP" else "${COUNTS[n]} ARE UP"
    return CardWords(heading, figures(c.ropeLeft, c.seconds), if (c.level == 0) "Next mountain" else "Next expedition", c.diary)
}
