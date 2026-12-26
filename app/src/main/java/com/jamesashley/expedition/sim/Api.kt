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
    fun to(o: P3): Float { val a = o.x - x; val b = o.y - y; val c = o.z - z; return sqrt(a * a + b * b + c * c) }
    companion object { val UP = P3(0f, 1f, 0f); val ZERO = P3(0f, 0f, 0f) }
}

/** A place on a surface. [normal] is unit and turned toward the eye. [room]: on the real room, not on the mountain's own rock. */
class Spot(val at: P3, val normal: P3, val room: Boolean = true)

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
    /** Metres from [p] to the rock, negative inside it; far away where there is no rock. Cheap: asked along ropes every frame. */
    fun depth(p: P3): Float = Float.MAX_VALUE
}

/** An empty room. */
object NoSurfaces : Surfaces {
    override val source = "none"
    override fun near(p: P3, r: Float): Spot? = null
    override fun along(eye: P3, look: P3, max: Float): Spot? = null
}

/** First, Second and Third are the slice's; a [Level] runs Camp, Climb, Done, and [Run.leg] says how far. */
enum class Phase { Camp, First, Second, Third, Climb, Done }
/** Stone: any ledge of the mountain. Catch: a hold on the real room. Peg: a hold in bare rock. Palm: the player's hand. */
enum class AnchorKind { Camp, Stone, Flag, Catch, Peg, Palm }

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
    /** The ledge of the [Level] this is, or "". */
    val key: String get() = ""
    /** An ice ledge: 0 whole .. 1 falls. */
    val crack: Float get() = 0f
    /** Night: the light on it now, 0..1. Always 1 where it is not night. */
    val lit: Float get() = 1f
    /** The flag of this leg, while no rope and no palm gets there yet from where they gather: to be drawn dimmer, so that the eye goes to [Run.mark]. */
    val distant: Boolean get() = false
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
    /** Ends so much lower than it starts that they ride it down from [a] to [b] (or from b to a). */
    val zip: Boolean get() = false
    /** The rope to take back: with it out, no goal can be reached. Pulses; at 1 it comes off by itself. */
    val wasted: Float get() = 0f
}

/** Zip: riding down a rope. Fly: shot past its end. Ride: on the palm. Freeze: out of the lantern's light. */
enum class ClimberState { Tent, Wait, Walk, Tug, Crouch, Dangle, Held, Fall, Cheer, Zip, Fly, Ride, Freeze }

/** One of the party (rule 16): 0 Ada, 1 Bram, 2 Cora, 3 Dot, 4 Evan, 5 Fitz; 6 Hob, from where he is found. */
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
    /** Fall and Fly: seconds since they came down on something, where they now sit still at [at]; 0 as long as they are in the air. */
    val landed: Float get() = 0f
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
    /** Runs down from [from] steeply enough that they would ride it: never painted as too steep. */
    val zip: Boolean get() = false
}

/** [Basket]: the handle of the haul; its id is 0. */
enum class Target { Anchor, Rope, Climber, Basket }
/** What a pinch now would grab: it swells (rule 2). [id] is the anchor's, rope's or climber's. */
class Hover(val hand: Int, val target: Target, val id: Int, val at: P3)

/** [Look]: at night, "look here": the light is wanted at [Cue.at], no hand. */
enum class CueKind { Coil, Anchor, Rope, GhostHand, Look }
/**
 * The "hand here" pulse (rule 13). GhostHand plays pinch, pull and release from [at] to [to]. So does Anchor where it has a [to]: straight up
 * for somebody who hangs (pinch and lift, no rope), and with [flat] for those the palm is to fetch from [at].
 * A Rope with a [to] is to be taken back: pinch it at [at], pull to [to], toward the party, and let go. Without one it is only to be held (a gust).
 */
class Cue(val kind: CueKind, val at: P3, val to: P3? = null, /** GhostHand: an open palm that carries them from [at] to [to], instead of a pinch. */ val flat: Boolean = false) {
    /**
     * How strongly it is to be drawn, 0..1. It rises with time and with every try that comes to nothing, and never falls while the leg is
     * unsolved, but it is 0 for as long as the player is doing the right thing (an open palm comes near, the right ring is lit).
     */
    var strength = 1f; internal set
}

enum class GustStage { None, Warn, Blow }
/** [clock]: seconds into the stage. [side] -1 from the player's left, 1 from the right. [strength] 0..1. */
class Gust(val stage: GustStage, val clock: Float, val side: Int, val strength: Float)

/** [flag]: the highest planted. [there]: which climbers reached it. */
class Result(val flag: Int, val there: BooleanArray, val ropeLeft: Float, val seconds: Float, val dusk: Boolean) {
    val count get() = there.count { it }
}

/** Why a rope that was let go did not hold: the coil is too short for it, or rock is in the way. One that is too steep is tied, tried and comes off ([Event.TooSteep]). */
enum class Refused { TooLong, Rock }

/** One per thing a player can see or hear happen. Drained once a frame. */
sealed class Event(val at: P3) {
    class Grabbed(at: P3, val target: Target) : Event(at)
    class DryClick(at: P3) : Event(at)
    class Tied(at: P3, val rope: Int, val tie: Tie, val steep: Boolean) : Event(at)
    /**
     * A rope sprang back. [why] is null where nothing was refused: thought better of, or it came off by itself. Else [to] is the ledge it was meant for, if one was,
     * and [climber] who may try it and shake his head, or -1. For the picture only: the rules wait for nobody, and [Run.mark] is lit from this moment.
     */
    class Recoiled(at: P3, val why: Refused? = null, val to: P3? = null, val climber: Int = -1) : Event(at)
    /** A climber tries a rope that is too steep, at its foot ([ClimberState.Tug]); [at]: where it gets too steep. After [Tuning.tryTime] it comes off by itself. */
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
    /** A climber lets go down a zip line; [last]: the one who will not brake. */
    class Zipped(at: P3, val climber: Int, val last: Boolean) : Event(at)
    /** A flier or a faller was caught by a pinch or the palm. */
    class Caught(at: P3, val climber: Int) : Event(at)
    class SteppedOnPalm(at: P3, val climber: Int) : Event(at)
    class SteppedOffPalm(at: P3, val climber: Int) : Event(at)
    /** An ice ledge groans (0), cracks (1), falls (2). */
    class Ice(at: P3, val stage: Int) : Event(at)
    /** The basket passed a notch going up, or slipped back one. */
    class Hauled(at: P3, val up: Boolean) : Event(at)
    /** A rope is in the way of every goal: it will come off by itself unless it is taken back. */
    class Wasted(at: P3, val rope: Int) : Event(at)
    /** The level's find comes to light. */
    class Found(at: P3, val what: String) : Event(at)
    /** They are with Hob, who sits at [at]: the still moment begins, and [Run.still] runs down from now. Not in a run that starts after it. */
    class HobFound(at: P3) : Event(at)
}

/** The hand they stand on (rule Palm). [at]: the middle of the palm; [normal]: out of it; [steady] 1 still and flat .. 0 they sit and hold on. [wooden]: the carved hand of the gaze way. */
class Palm(val hand: Int, val at: P3, val normal: P3, val steady: Float, val aboard: Int, val wooden: Boolean)

/** The haul (rule Haul): the basket's way up 0..1, where it and the pulley hang, and the notch it slips back to. */
class Basket(val up: Float, val at: P3, val pulley: P3, val handle: P3, val notch: Float, val held: Boolean)

/**
 * The lantern's light (rule Night): from the eye along [look], [wide] degrees across half. In the first seconds of a night [look] runs from the camp to
 * where the player looks, and something small is to answer there: [answer] is the place, [since] the seconds since it began (it lasts [Tuning.nightAnswer]). Else null.
 */
class Lantern(val eye: P3, val look: P3, val wide: Float, val answer: P3? = null, val since: Float = 0f)

/** What a pinch took hold of. */
enum class Grab { Nothing, Pull, Hold, Lift, Greet }

/**
 * A choice by the rope ([Leg.fork]): from [from] the way goes over [one] or over [two], and both are as good. [taken]: 0 while neither is tied,
 * else 1 or 2, and 0 again when that rope comes off. While it is 0 no hint shows a way and no ledge is lit ([Run.mark]).
 */
class Fork(val from: Anchor, val one: Anchor, val two: Anchor, val taken: Int)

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
    /** The party, by id: six, or seven once Hob is found. */
    val climbers: List<Climber>
    val pull: Pull?
    val hover: Hover?
    val cue: Cue?
    val gust: Gust
    /** Seconds until the next [Event.GustWarn] once that is certain, a second before it; else 99. */
    val gustIn: Float get() = 99f
    /** The side that gust will come from, as in [Gust.side]; 0 while none is certain. */
    val gustSide: Int get() = 0
    /** Seconds left of the moment in which all stands still for Hob: no wind, no ice, no daylight lost, no haul; else 0.
     * It is there from when the first of them reaches him, but runs down only from [Event.HobFound], when all are there or 4 s later. */
    val still: Float get() = 0f
    /** Hob is being found or hauled up: no gust, no streaks, no ice that cracks. The picture is his. */
    val calm: Boolean get() = still > 0f
    /** The ledge the hint means, for the bright ring: with every [cue] that leads to a ledge, and from the moment a rope is refused or taken back until the next is tied. */
    val mark: Anchor? get() = null
    /** Metres of the rope just taken back that are still on their way in: the coil shows [meter] less this. It runs down in [Tuning.reelTime]. */
    val reel: Float get() = 0f
    val result: Result?
    /** The expedition being climbed, in the root's frame; null in the slice's run. */
    val level: Level? get() = null
    /** Which of the level's legs is being climbed, from 0. */
    val leg: Int get() = 0
    val palm: Palm? get() = null
    /** The choice of this leg, if it has one. */
    val fork: Fork? get() = null
    /** Which way they came at the last choice whose flag is planted, 1 or 2; 0 before that. */
    val chose: Int get() = 0
    val basket: Basket? get() = null
    /** The goal of a stretch without a flag, from its first moment until somebody is there: to be marked, as no flag marks it.
     * Not as a "hand here" pulse: whoever pinches there only puts off the ghost hand, which shows the way. */
    val home: Anchor? get() = null
    val lantern: Lantern? get() = null
    /** Set by the caller each frame: whether the look comes from the eyes. From the head alone the lantern's light is wider ([Lantern.wide]), for a face points
     * higher than its eyes. True until told otherwise. */
    var byEyes: Boolean get() = true; set(_) {}
    /** The flags shown so far, in order, and the solver's stones before each: `way(2)` is [stone, flag 2]. */
    fun way(flag: Int): List<Anchor>
    /** Moves the waiting events to [to], oldest first. */
    fun drain(to: MutableList<Event>)
}

/** The commands. Only play/Grabber.kt and tests call them. Hands: 0 left, 1 right. */
interface Hands {
    /** A pinch closed at [at] with the eye at [eye] looking along the unit vector [look]. */
    fun grab(hand: Int, at: P3, eye: P3, look: P3): Grab
    /**
     * The system's look-and-pinch on a thing it names: [at] is that thing's place, not the fingers'. As [grab], but taken for a look:
     * short and without a pull, on a ledge, it calls the carved hand.
     */
    fun point(hand: Int, at: P3, eye: P3, look: P3): Grab = grab(hand, at, eye, look)
    /** Every frame for both hands, pinching or not; [at] null while the hand is not tracked. */
    fun move(hand: Int, at: P3?, eye: P3, look: P3)
    /** A tracked hand was seen to open. Never called because a hand was lost. */
    fun release(hand: Int)
    /** Any pull recoils, any hold or lift lets go. */
    fun cancel()
    /** The menu opened or the player went away: as [cancel], and when the run goes on what is dangerous waits a moment (`breath`) for the hands to be back. */
    fun pause() = cancel()
    /** Every frame for both hands: an open palm at [at], [normal] out of it, [flat] 0..1 how open and level; null when there is none. */
    fun palm(hand: Int, at: P3?, normal: P3, flat: Float) {}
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
  *
 * The full game's run (sim/Trek.kt, rules lane), beside the slice's until the lead switches over:
 *
 * class Trek(level: Level (placed, root frame), surfaces: Surfaces (rock and room together), eye: P3, tuning: Tuning = Tuning(),
 *            startLeg: Int = 0) : Run, Hands { fun step(dt: Float) }
 */
