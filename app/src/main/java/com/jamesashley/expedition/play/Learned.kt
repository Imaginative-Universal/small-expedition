package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs

/** What the hand of light teaches; [times]: how often the player must have done it before it counts as learned. */
enum class Skill(val times: Int) { Tie(2), Carry(1), Steady(1), Lift(1), Haul(3), TakeBack(1), Cross(1), Place(1) }

/**
 * The hand of light is a teacher: it shows what the player has not done yet, and once they have done it, it stays away (design/gdd/full-game-rules.md, "The guide hand").
 * Kept across launches through [read] and [write]. [done]: whether an expedition has been climbed; whoever climbed before this was counted knows what those teach.
 * Only the picture of the hand and the hint cards ask here: the rules, and the climbers' own asking, go on as they are. No SDK.
 */
class Learned(private val read: (String) -> Int, private val write: (String, Int) -> Unit, done: (Int) -> Boolean) {
    private val count = IntArray(Skill.entries.size) { i -> val s = Skill.entries[i]; if (TAUGHT[s]?.let(done) == true) s.times else read(KEY + s.name) }

    fun knows(s: Skill) = count[s.ordinal] >= s.times
    /** The player has done it once more; true when it is learned with this. */
    fun did(s: Skill): Boolean { if (knows(s)) return false; write(KEY + s.name, ++count[s.ordinal]); return knows(s) }

    /**
     * Whether the hand shows [s]; null: nothing that is learned once and for all, so it always does. What is known it shows again only after [still] seconds in which nothing got on at all:
     * [Teach.AGAIN], and on the first expedition [Teach.AGAIN_FIRST], where somebody else may have put the headset on.
     */
    fun shows(s: Skill?, still: Float, first: Boolean) = s == null || !knows(s) || still >= if (first) Teach.AGAIN_FIRST else Teach.AGAIN

    // ---- what the events of a climb prove

    private var from: P3? = null; private var held = false; private var lifted = -1; private var slipped = false
    /** A new climb. */
    fun begin() { from = null; held = false; lifted = -1; slipped = false }
    /** An event of the climb; [aboard]: how many are on the player's palm now; [gust]: the wind now. The skill that is learned with it, or null. */
    fun saw(e: Event, aboard: Int, gust: GustStage): Skill? {
        val s = when (e) {
            is Event.Tied -> Skill.Tie
            is Event.TakenBack -> Skill.TakeBack
            is Event.Hauled -> if (e.up) Skill.Haul else null
            is Event.Grabbed -> { if (e.target == Target.Rope && gust != GustStage.None) held = true; if (e.target == Target.Climber) lifted = 0; null }
            is Event.Slipped -> { slipped = true; null }
            is Event.Rescued -> if (lifted == 0) { lifted = -1; Skill.Lift } else null
            // Held through a gust, and nobody lost their grip in it.
            is Event.GustEnd -> { val well = held && !slipped; held = false; slipped = false; if (well) Skill.Steady else null }
            is Event.SteppedOnPalm -> { if (from == null) from = e.at; null }
            // All have got off somewhere else than where they got on.
            is Event.SteppedOffPalm -> if (aboard > 0) null else { val f = from; from = null; if (f != null && f.to(e.at) > Teach.ELSEWHERE) Skill.Carry else null }
            else -> null
        }
        return s?.takeIf { did(it) }
    }

    companion object {
        private const val KEY = "can."
        /** The expedition that cannot be climbed without it. */
        private val TAUGHT = mapOf(Skill.Tie to 1, Skill.Place to 1, Skill.Cross to 3, Skill.Carry to 3, Skill.Steady to 4, Skill.Lift to 4, Skill.TakeBack to 6, Skill.Haul to 7)

        /** What the hand shows with [c]. Null: nothing that is learned once ([farewell]: the six ask for the hand at the very end), or no hand at all. */
        fun of(c: Cue, farewell: Boolean): Skill? {
            val to = c.to
            return when (c.kind) {
                CueKind.Rope -> if (to != null) Skill.TakeBack else Skill.Steady
                CueKind.Anchor -> if (c.flat) Skill.Carry else if (to != null) Skill.Lift else null
                CueKind.GhostHand -> if (farewell) null else if (c.flat) Skill.Carry else if (to != null && abs(to.x - c.at.x) < 0.01f && abs(to.z - c.at.z) < 0.01f && to.y < c.at.y) Skill.Haul else Skill.Tie
                CueKind.Coil, CueKind.Look -> null
            }
        }
    }
}

/** Tuning of [Learned]. */
object Teach {
    /** Seconds without any progress until the hand shows once more what the player knows; and on the first expedition. */
    const val AGAIN = 60f; const val AGAIN_FIRST = 15f
    /** So far from where they got on, metres, they must get off for a ride to count. */
    const val ELSEWHERE = 0.08f
}
