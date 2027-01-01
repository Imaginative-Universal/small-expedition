package com.jamesashley.expedition.ui

import com.jamesashley.expedition.figure.Hand
import com.jamesashley.expedition.play.Deal
import java.util.Locale

/* What the cards are told, and the words made from it. No Compose here, so the words are unit-tested. */

/** One expedition in the journal. [id] 1..8; [done]: climbed; [open]: can be started; [diary]: Ada's line, shown once done; [hob]: Hob's own under it, once he is home. */
data class JournalEntry(val id: Int, val name: String, val done: Boolean, val open: Boolean = true, val diary: String = "", val hob: String = "")

/**
 * One of the seven in Ada's diary, by climber [id]. [name] null: not met yet, and the diary shows an outline and nothing else.
 * [says]: what Ada thinks; [deal] and [where]: the newest thing that happened and the mountain's name; all three may be empty.
 * [belt], [patches] (0..2), what Evan has on his right [hand], Bram's [strap], Dot's bed[roll] and Ada's [pencil] are drawn on the portrait; so is the [ring] of tea: on Ada's diary, and on the page about Fitz; Dot in [front] of the others, or with her [lamp]; Evan's [knot] on each of the six, or Evan with his goggles [high] and his eyes open.
 */
data class Person(val id: Int, val name: String?, val says: String, val deal: String, val where: String, val belt: Boolean, val patches: Int, val hand: Hand = Hand.Own, val strap: Boolean = false, val roll: Boolean = false, val pencil: Boolean = false, val ring: Boolean = false, val front: Boolean = false, val lamp: Boolean = false, val knot: Boolean = false, val high: Boolean = false, /** The small story that has been told about them and can be played again, by the climber who leads it; -1 none. */ val tale: Int = -1)

/** The story the diary's first page plays again: of those that [people] tell of the one that comes last in the row ([com.jamesashley.expedition.play.Lives.TOLD]), -1 none. */
fun lastTale(people: List<Person>): Int = com.jamesashley.expedition.play.Lives.TOLD.lastOrNull { l -> people.any { it.tale == l } } ?: -1

/** Ada's line for each of the seven, by climber id. About herself she writes "I". */
val ADA_SAYS = listOf(
    "I count us at every camp. I keep getting six.",
    "Bram carries everything and says it weighs nothing.",
    "Cora wants everybody warm. Cora has a lot of wool.",
    "Dot is the smallest and would like to go first.",
    "Evan tests every rope twice. I am glad somebody does.",
    "Fitz likes to be asked. Ask Fitz about tea.",
    "Hob means well. Hob checks every pocket, then checks again.",
)

/** What Ada writes when a small story has been told (design/small-stories.md, B), by the climber whose story it is; the first of two for the way that leads. */
private val STORIES = mapOf(0 to listOf("Wrote it all down. The tea was cold, I hear.", "Nothing written. There is a ring on the page."), 1 to listOf("Bram mended the strap. It holds. So does he.", "Dot has the bedroll. From behind she is a bedroll."), 2 to listOf("Cora asked first, then knitted. It fits.", "Two left mittens. Evan says it is warmer."), 3 to listOf("Dot went to the edge alone. She liked it there.", "Dot has the lamp. We go where she points it."), 4 to listOf("We can all tie Evan's knot now. Even Bram.", "Evan crossed with his eyes open. He says it is high."))
fun storyLine(id: Int, way: Int): String = STORIES[id]?.getOrNull(way - 1) ?: ""
/** Under it, whose way the player took: by the same two. */
private val TAKEN = mapOf(0 to listOf("You took Ada's way.", "You took Fitz's way."), 1 to listOf("You took Bram's way.", "You took Dot's way."), 2 to listOf("You took Cora's way.", "You took Evan's way."), 3 to listOf("You took Dot's way.", "You took Evan's way."), 4 to listOf("You took Evan's way.", "You took Ada's way."))
fun storyWay(id: Int, way: Int): String = TAKEN[id]?.getOrNull(way - 1) ?: ""
/** The picture in [FindArt] that is stamped on the card of that mountain; 1 to 8 are what Hob left. */
fun storyStamp(id: Int, way: Int): Int = if (storyLine(id, way).isEmpty()) 0 else (when (id) { 0 -> 12; 1 -> 10; 3 -> 14; 4 -> 16; else -> 8 }) + way
/** Who leads The Knot. */
private const val KNOT = com.jamesashley.expedition.figure.Figure.EVAN
/** Ada's line for climber [id] once some stories are told; [way]: how a climber's story went. It is about whoever's way was taken: the one who leads the story, or the other; of two stories the latest. The Knot is about Evan either way. */
fun saysOf(id: Int, way: (Int) -> Int): String {
    if (way(id) == 1 || id == KNOT && way(id) == 2) return storyLine(id, way(id)).ifEmpty { ADA_SAYS[id] }
    for (lead in com.jamesashley.expedition.play.Lives.TOLD.reversed()) if (lead != KNOT && com.jamesashley.expedition.play.Lives.MATES[lead] == id && way(lead) == 2) return storyLine(lead, 2)
    return ADA_SAYS[id]
}

private val FELL = listOf(
    "Fell off. Blamed the rock. The rock said nothing.",
    "Landed in the snow and stayed there a while, thinking.",
    "Slipped. Calls it a shortcut.",
    "Fell, swung about, and asked what was for lunch.",
)
private val CAUGHT = listOf(
    "Slipped and was caught. Very quiet afterward.",
    "A hand was there just in time. Thank you.",
    "Nearly went. Is still holding on a little.",
    "Got caught in midair. Asked if anybody saw.",
)
private val FLAG = listOf(
    "Planted the flag and stood beside it longer than needed.",
    "Got the flag in on the third push.",
    "Carried the flag up and would not hand it over.",
    "Put up the flag, then checked it was straight.",
)
private val RODE = listOf(
    "Rode on the big hand. Would like to go again.",
    "Stood on a palm all the way and did not look.",
    "Got a lift. Still calls it climbing.",
    "Rode across on a hand, waving at everybody.",
)

/** What happened to climber [id], for the diary. [times]: how many such things there have been, so that the next one reads differently. */
fun dealLine(deal: Deal, id: Int, times: Int): String {
    val l = when (deal) { Deal.Fell -> FELL; Deal.Caught -> CAUGHT; Deal.Flag -> FLAG; Deal.Rode -> RODE }
    return l[(times.mod(l.size) + id.mod(l.size)) % l.size]
}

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
    /** A small story that was told on this mountain: Ada writes about it instead of anything else ([storyLine]). */
    val story: String = "",
    /** The stamp for that story on the picture ([storyStamp]), 0: none. */
    val stamp: Int = 0,
    /** Whose way was taken in that story ([storyWay]). */
    val took: String = "",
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

/** On the page of a climber the player has not met. */
internal const val NOT_MET = "Not met yet."

/** By climber id; Hob is the seventh. */
val NAMES = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob")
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
    if (c.level == 0 && f != null) return CardWords("FREE CLIMB: MOUNTAIN ${f.number}", if (c.story.isEmpty()) c.line else c.took, "Next mountain", c.story.ifEmpty { FREE_LINES[f.won.mod(FREE_LINES.size)] })
    if (c.level == LAST) return CardWords("SEVEN COME HOME", "Thank you for the ropes.", "Free Climb", c.diary)
    val n = c.there.count { it }.coerceIn(0, COUNTS.lastIndex)
    val heading = if (n == c.there.size) "ALL ${COUNTS[n]} ARE UP" else if (n == 1) "ONE IS UP" else if (n == 0) "NO ONE IS UP" else "${COUNTS[n]} ARE UP"
    return CardWords(heading, c.line, if (c.level == 0) "Next mountain" else "Next expedition", c.diary)
}

/** What the climb without an end is called. */
const val FREE = "Free Climb"
