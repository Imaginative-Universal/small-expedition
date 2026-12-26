package com.jamesashley.expedition.sim

import kotlin.math.cos
import kotlin.math.sin

/*
 * What an expedition is made of (docs/architecture/full-game.md). Frozen: changes go through the lead. A level is written in
 * the MOUNTAIN's frame: metres, origin at the middle of its foot on the surface it stands on, +y up, +z toward the player,
 * +x to the player's right. [Level.placed] turns it into the Stage root's frame, where the simulation runs. The same level
 * is the same climb in every room; the room only adds places to tie.
 */

/** Rock carries for ever; ice cracks some time after the first boot (Icefall); snow is a soft landing without a tie. */
enum class Ground { Rock, Ice, Snow }

/**
 * A ledge that is part of the rock. [out]: unit and level, away from the face. [at]: the middle of its top, where ropes tie
 * and climbers stand. Two ledges are at least 2 x Tuning.catchR apart.
 */
class LedgeSpec(val key: String, val at: P3, val out: P3 = P3(0f, 0f, 1f), val ground: Ground = Ground.Rock)

/** One idea per expedition, the ones before it mixed in. */
enum class Idea { Zip, Palm, Wind, Night, Ice, Haul }

/** The light the mountain carries by itself (the real room is never darkened). */
enum class Sky { Dawn, Noon, Dusk, Night, Storm }

/**
 * One stretch of a level: the party goes from where it stands to the ledge [goal] and plants flag number (index + 1) there.
 * [coil]: rope for it, metres; ropes left from the stretch before stay and are fixed unless [Idea.Ice] is in the level.
 * [way]: the intended ledges in order, the goal last, starting from the last goal: for hints, bots and the solver's proof.
 * [flag]: false for a stretch that ends without planting (the way home). [basket]: done only when the haul is up as well.
 * [sky]: the light changes to this when the stretch begins, and with it Night's rule; null: as before.
 * [fork]: a ledge that stands for the first of [way] just as well: where the player ties the rope is a choice in a story (design/small-stories.md, A).
 */
class Leg(val goal: String, val coil: Float, val way: List<String>, val flag: Boolean = true, val basket: Boolean = false, val sky: Sky? = null, val fork: String? = null) {
    /** The ways of this stretch: the intended one, and at a fork the other. */
    val ways: List<List<String>> get() = if (fork == null) listOf(way) else listOf(way, listOf(fork) + way.drop(1))
}

/** A thing found: [what] names a prop ("mitten", "campfire", "rope end", "lantern"), at a ledge, shown when its flag is planted. */
class Find(val what: String, val ledge: String)

/** Where the haul's pulley hangs and where its basket starts, by ledge. */
class Haul(val top: String, val bottom: String, val weight: Float = 1f)

/** Loose rock shapes that make up the massif besides the ledges: a cone-like peak from [foot] (y = 0) to [tip]. */
class Peak(val tip: P3, val footX: Float, val footZ: Float, val radius: Float)

class Level(
    /** 1..8; 0 for Free Climb. */
    val id: Int, val name: String, val ideas: Set<Idea>, val sky: Sky, val seed: Int,
    /** The first is the camp's. */
    val ledges: List<LedgeSpec>, val peaks: List<Peak>, val legs: List<Leg>,
    /** Seconds of day, or 0 for no clock. */
    val day: Float = 0f,
    val find: Find? = null, val haul: Haul? = null,
    /** Ada's line after the summit, twelve words at most. */
    val diary: String = "",
    /** The middle of its foot: zero in the mountain's frame, and where [placed] has put it. */
    val foot: P3 = P3.ZERO,
) {
    val camp get() = ledges[0]
    fun ledge(key: String) = ledges.first { it.key == key }

    /** This level standing with its foot at [foot], turned [yaw] about +y (positive to the left), in the root's frame. */
    fun placed(foot: P3, yaw: Float): Level {
        fun dir(p: P3): P3 { val c = cos(yaw); val s = sin(yaw); return P3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z) }
        fun put(p: P3) = foot + dir(p)
        return Level(id, name, ideas, sky, seed, ledges.map { LedgeSpec(it.key, put(it.at), dir(it.out), it.ground) },
            peaks.map { k -> val f = put(P3(k.footX, 0f, k.footZ)); Peak(put(k.tip), f.x, f.z, k.radius) }, legs, day, find, haul, diary, put(this.foot))
    }
}

/**
 * Where a mountain stands: its foot, the way it faces, and on what. On [Base.Rock] [drop] is the height of the rock under the foot, metres, and [rim] the outline of the
 * real top it stands on, x and z in turn, in the mountain's frame.
 */
class Stand(val foot: P3, val yaw: Float, val on: Base, val drop: Float = 0f, val rim: FloatArray? = null) {
    /** The foot of all that is drawn: on [Base.Rock] the place on the real top right under the mountain's own foot. */
    val ground: P3 get() = if (drop > 0f) P3(foot.x, foot.y - drop, foot.z) else foot
}
/** A real top; the foot of a real wall; when nothing real is in reach, a bank of cloud drawn on purpose; a real top that is too low for the hands, with a base of rock on it that lifts the mountain. */
enum class Base { Top, Wall, Cloud, Rock }
