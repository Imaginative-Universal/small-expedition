package com.jamesashley.expedition.sim

import kotlin.math.sqrt

/*
 * The frozen contract between the simulation and everything that shows, sounds or plays it (architecture.md, "The
 * contract"; rules in design/gdd/rope-and-party.md). Nothing here imports the SDK, Android or the kit. Changes go
 * through the lead. All places are in the Stage root's frame: metres, +y up, -z ahead at launch.
 */

/** A point or direction. */
data class P3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: P3) = P3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: P3) = P3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = P3(x * k, y * k, z * k)
    infix fun dot(o: P3) = x * o.x + y * o.y + z * o.z
    fun cross(o: P3) = P3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(x * x + y * y + z * z)
    fun unit(): P3 = len().let { if (it < 1e-6f) this else this * (1f / it) }
    fun to(o: P3) = (o - this).len()
    companion object { val UP = P3(0f, 1f, 0f); val ZERO = P3(0f, 0f, 0f) }
}

/** A place on a real surface. [normal] is unit and turned toward the eye. */
class Spot(val at: P3, val normal: P3)

/** What the simulation may ask about the real room. "None" is always a legal answer. */
interface Surfaces {
    /** Where the answers come from, for the log: "scan mesh", "wall planes", "virtual room", "none". */
    val source: String
    /** The nearest surface point within [r] of [p]. */
    fun near(p: P3, r: Float): Spot?
    /** Up to [n] surface points within [r] of [p], nearest first, spread apart. For the solver, not for every frame. */
    fun several(p: P3, r: Float, n: Int): List<Spot> = listOfNotNull(near(p, r))
    /** The first surface point along the unit line [look] from [eye], no further than [max]. */
    fun along(eye: P3, look: P3, max: Float): Spot?
}

/** An empty room. */
object NoSurfaces : Surfaces {
    override val source = "none"
    override fun near(p: P3, r: Float): Spot? = null
    override fun along(eye: P3, look: P3, max: Float): Spot? = null
}

enum class Phase { Camp, First, Second, Third, Done }
enum class AnchorKind { Camp, Stone, Flag, Catch, Peg }

/** A ledge where ropes tie and climbers stand (rule 1). */
interface Anchor {
    val id: Int
    val kind: AnchorKind
    /** The point ropes tie to and climbers stand round: the middle of the ledge's top. */
    val at: P3
    /** The surface it sits on, or straight up in the air. */
    val normal: P3
    /** On a real surface, not in the air. */
    val real: Boolean
    /** 1, 2 or 3 for a flag, else 0. */
    val flag: Int
    /** A flag that has been planted. */
    val planted: Boolean
}

/** Anything that hangs like a rope: [t] runs 0..1 along the horizontal distance from its start. */
interface Line {
    val length: Float
    /** The steepest slope anywhere on it (rise over run). */
    val steepest: Float
    val climbable: Boolean
    /** The point at [t] with sway and any pull of a holding hand, written to out[o], out[o+1], out[o+2]. No allocation. */
    fun point(t: Float, out: FloatArray, o: Int = 0)
    /** Signed slope at [t], rise over run toward the end. Too steep where |slope| > Tuning.climbLimit. */
    fun slope(t: Float): Float
    fun at(t: Float): P3 { val f = FloatArray(3); point(t, f); return P3(f[0], f[1], f[2]) }
}

interface Rope : Line {
    val id: Int
    val a: Anchor
    val b: Anchor
    /** Cannot be taken back (rule 5). */
    val fixed: Boolean
    /** A pinch is on it. */
    val held: Boolean
    /** Pulled far enough to come off when let go (rule 7). */
    val loose: Boolean
    /** 0..1, how much of the wind it takes. */
    val exposure: Float
    /** Sideways sway at the middle now, signed metres. */
    val sway: Float
    /** 0..1, shaken by a climber's tug. */
    val tug: Float
}

enum class ClimberState { Tent, Wait, Walk, Tug, Crouch, Dangle, Held, Fall, Cheer }

/** One of the six (rule 16): 0 Ada, 1 Bram, 2 Cora, 3 Dot, 4 Evan, 5 Fitz. */
interface Climber {
    val id: Int
    val state: ClimberState
    /** Seconds in [state]. */
    val clock: Float
    /** Feet on the ledge or rope. Dangle and Held: the point of the rope they hang from. Fall: the body. */
    val at: P3
    /** Unit, level: the way they face. */
    val facing: P3
    /** Slope under them, rise over run in the way they face. */
    val slope: Float
    /** Metres walked so far: drives the step and the bob. */
    val walked: Float
    /** The rope they are on, or -1, and where on it. */
    val rope: Int
    val ropeT: Float
    /** 1 firm .. 0 slipping. */
    val grip: Float
    /** Dangle and Held: 1 just slipped .. 0 falls. */
    val left: Float
    /** Seconds of cheering left (also set while walking). */
    val cheer: Float
    /** Seconds of waving left. */
    val wave: Float
    /** What they point at, if anything. */
    val pointing: P3?
    /** Where they look, if something has caught their eye (a hand, rule 16). */
    val gazing: P3?
    /** The one with the least way left (rule 8). */
    val front: Boolean
}

/** What letting go now would do. */
enum class Tie { Recoil, Anchor, Catch, Peg }

/** A rope being pulled. The line runs from [from] to the end at the fingers (or, far, where the eyes are). */
interface Pull : Line {
    val hand: Int
    val far: Boolean
    val from: Anchor
    val end: P3
    /** No rope left to pull. */
    val taut: Boolean
    val tie: Tie
    /** The anchor it would tie to (lit), if [tie] is Anchor. */
    val target: Anchor?
    /** The ledge it would make: where, and the surface's normal, if [tie] is Catch or Peg. */
    val ledge: Spot?
    /** The ghost rope to a place looked at, if one is lit; letting go then ties at its end. */
    val ghost: Line?
}

enum class Target { Anchor, Rope, Climber }
/** What a pinch now would grab: it swells (rule 2). [id] is the anchor's, rope's or climber's. */
class Hover(val hand: Int, val target: Target, val id: Int, val at: P3)

enum class CueKind { Coil, Anchor, Rope, GhostHand }
/** The "hand here" pulse (rule 13). GhostHand plays pinch, pull and release from [at] to [to]. */
class Cue(val kind: CueKind, val at: P3, val to: P3? = null)

enum class GustStage { None, Warn, Blow }
/** [clock]: seconds into the stage. [side] -1 from the player's left, 1 from the right. [strength] 0..1. */
class Gust(val stage: GustStage, val clock: Float, val side: Int, val strength: Float)

/** [flag]: the highest planted. [there]: which climbers reached it. */
class Result(val flag: Int, val there: BooleanArray, val ropeLeft: Float, val seconds: Float, val dusk: Boolean) {
    val count get() = there.count { it }
}

/** One per thing a player can see or hear happen. Drained once a frame. */
sealed class Event(val at: P3) {
    class Grabbed(at: P3, val target: Target) : Event(at)
    class DryClick(at: P3) : Event(at)
    class Tied(at: P3, val rope: Int, val tie: Tie, val steep: Boolean) : Event(at)
    class Recoiled(at: P3) : Event(at)
    /** A climber tugs a rope that is too steep. */
    class TooSteep(at: P3, val climber: Int) : Event(at)
    class TakenBack(at: P3) : Event(at)
    /** A climber steps onto a rope. */
    class SteppedOn(at: P3, val climber: Int) : Event(at)
    class FlagShown(at: P3, val flag: Int, val onReal: Int, val anchors: Int) : Event(at)
    class FlagPlanted(at: P3, val flag: Int, val climber: Int) : Event(at)
    class GustWarn(at: P3, val side: Int) : Event(at)
    class GustBlow(at: P3, val side: Int) : Event(at)
    class GustEnd(at: P3) : Event(at)
    class Slipped(at: P3, val climber: Int) : Event(at)
    class Rescued(at: P3, val climber: Int) : Event(at)
    class Fell(at: P3, val climber: Int) : Event(at)
    /** A climber notices the player: a wave. */
    class Waved(at: P3, val climber: Int) : Event(at)
    class DuskWarn(at: P3) : Event(at)
    class Done(at: P3, val result: Result) : Event(at)
}

/** What a pinch took hold of. */
enum class Grab { Nothing, Pull, Hold, Lift, Greet }

/** All that view, sound, panels and autoplay may read. */
interface Run {
    val phase: Phase
    /** Seconds since the camp appeared. */
    val time: Float
    /** 1 full day .. 0 dusk; 1 until flag 2 appears. */
    val daylight: Float
    /** Rope left on the coil, a full coil, and the anchor it stands on. */
    val meter: Float
    val coil: Float
    val coilOn: Anchor
    /** Every anchor there is now, camp first. */
    val anchors: List<Anchor>
    val ropes: List<Rope>
    /** Always six, by id. */
    val climbers: List<Climber>
    val pull: Pull?
    val hover: Hover?
    val cue: Cue?
    val gust: Gust
    val result: Result?
    /** The flags shown so far, in order, and the solver's stones before each: `way(2)` is [stone, flag 2]. */
    fun way(flag: Int): List<Anchor>
    /** Moves the waiting events to [to], oldest first. */
    fun drain(to: MutableList<Event>)
}

/** The commands. Only play/Grabber.kt and tests call them. Hands: 0 left, 1 right. */
interface Hands {
    /** A pinch closed at [at] with the eye at [eye] looking along the unit vector [look]. */
    fun grab(hand: Int, at: P3, eye: P3, look: P3): Grab
    /** Every frame for both hands, pinching or not; [at] null while the hand is not tracked. */
    fun move(hand: Int, at: P3?, eye: P3, look: P3)
    /** A tracked hand was seen to open. Never called because a hand was lost. */
    fun release(hand: Int)
    /** The menu opened: any pull recoils, any hold or lift lets go. */
    fun cancel()
}

/*
 * The implementation (sim/Expedition.kt):
 *
 * class Expedition(surfaces: Surfaces, eye: P3, yaw: Float, seed: Int, tuning: Tuning = Tuning(),
 *                  startAt: Phase = Phase.Camp) : Run, Hands { fun step(dt: Float) }
 *
 * [eye] and [yaw] are the player's when the camp is placed (yaw 0 = -z ahead, positive turns left, as Vector rotation
 * about +y): the GDD's layout table is relative to them. [surfaces] may get better later: it is asked anew each time.
 * [startAt] Second or Third: the ways before it are already strung and fixed, the flags before it planted, and all six
 * stand at the last planted flag. Call order each frame: move for both hands (grab or release first where one
 * happened), then step(dt), then drain.
 */
