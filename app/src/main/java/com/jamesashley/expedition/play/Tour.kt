package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot

/** A flag on a piece of furniture: [at] where it stands. It keeps its place while the scan of the same piece trembles. */
class Flag(val number: Int, val at: P3, piece: Piece) {
    var piece = piece; internal set
    /** The player has seen it go up; seconds since. */
    var up = false; internal set
    var age = 0f; internal set
    internal var missed = 0
}

/**
 * The flags of the room, from one [Furniture] after another: the headset tells a new room every second or two, and no two are the same. A piece found again
 * keeps its flag; one that is not found any more loses it only after [LOST] rooms in a row. Main thread only.
 */
class Flags {
    val all = ArrayList<Flag>()
    private var count = 0
    /** The latest room; null while nothing real is known. */
    var room: Furniture? = null; private set

    /** Takes a new room. True when a flag has come or gone. */
    fun take(f: Furniture): Boolean {
        room = f; val left = ArrayList(f.offers); var changed = false
        for (g in all) {
            val p = left.minByOrNull { far(it, g.at) }?.takeIf { far(it, g.at) < SAME && abs(it.y - g.piece.y) < LEVEL }
            if (p != null) { left -= p; g.piece = p; g.missed = 0 } else g.missed++
        }
        if (all.removeAll { it.missed >= LOST }) changed = true
        for (p in left) { val at = p.flag; if (all.none { hypot(it.at.x - at.x, it.at.z - at.z) < Across.APART }) { all += Flag(count++, at, p); changed = true } }
        return changed
    }
    /** The player looks round again: every flag is to be found once more. */
    fun forget() { for (f in all) { f.up = false; f.age = 0f } }
    /** From a flag to the nearest part of a piece's top. */
    private fun far(p: Piece, at: P3): Float { var m = 99f; for (i in 0 until p.spots.size / 2) m = minOf(m, hypot(p.spots[i * 2] - at.x, p.spots[i * 2 + 1] - at.z)); return m }

    private companion object { const val SAME = 0.25f; const val LEVEL = 0.12f; const val LOST = 3 }
}

/**
 * The course of the guided look round the room (design/across-the-room.md, 1): what the player's eyes come to gets its flag, one after another; it ends when two
 * places are found and the player has looked round, when every flag there is has been seen, after [Across.TOUR_LONGEST], or at once on "Start". Knows no SDK. Call [step] once a frame while the game is
 * not held. Example: `tour.step(dt, eye, look, flags, start); tour.risen?.let { sound(it) }; line = tour.line; if (tour.done) go()`.
 */
class Tour {
    /** Why it ended, for the log. */
    enum class End { Found, Time, Start, Nothing, Taken }
    var end: End? = null; private set
    val done get() = end != null
    /** Seconds since it began. */
    var time = 0f; private set
    /** The flag that went up in this frame, or null: a sound and a cheer. */
    var risen: Flag? = null; private set
    /** How many flags the player has been shown. */
    var found = 0; private set
    /** How far the player has looked round so far, degrees. */
    val swept get() = high - low
    /** The one line of text. */
    val line get() = if (found == 0) LOOK else if (found == 1) "1 place to climb." else "$found places to climb."

    private var low = 0f; private var high = 0f; private var turned = 0f; private var before = Float.NaN
    private var last = -9f; private var on: Flag? = null; private var rest = 0f

    /** [start]: the player has pinched "Start". [led]: the six have led the player to this one and are looked at there ([Lead.shown]): it gets its flag, though it lies lower or higher than the look. */
    fun step(dt: Float, eye: P3, look: P3, flags: Flags, start: Boolean, led: Flag? = null) {
        risen = null; if (done) return
        time += dt; for (f in flags.all) if (f.up) f.age += dt
        val yaw = Math.toDegrees(atan2(-look.x, -look.z).toDouble()).toFloat()
        if (!before.isNaN() && hypot(look.x, look.z) > 0.2f) { var d = yaw - before; if (d > 180f) d -= 360f; if (d < -180f) d += 360f; turned += d; low = minOf(low, turned); high = maxOf(high, turned) }
        before = yaw
        // The lines run over the floor first; then what is looked at gets its flag, the nearest to the look first, one at a time.
        if (time >= Across.TOUR_FLOOR && time - last >= Across.TOUR_APART) {
            var best: Flag? = null; var least = Across.TOUR_SEEN
            for (f in flags.all) { if (f.up) continue; val a = angle(eye, look, f.at); if (a < least) { least = a; best = f } }
            if (led != null && !led.up) { best = led; on = led; rest = Across.TOUR_DWELL }
            if (best == null || best !== on) { on = best; rest = 0f } else rest += dt
            if (best != null && rest >= Across.TOUR_DWELL) { up(best); last = time }
        }
        end = if (start) End.Start else if (time >= Across.TOUR_LONGEST) End.Time
            // No room at all (no permission, or the headset tells nothing): nobody looks round for twenty seconds for that.
            else if (flags.room == null && time >= Across.TOUR_NOTHING) End.Nothing
            else if (found >= Across.TOUR_ENOUGH && swept >= Across.TOUR_ROUND && time >= Across.TOUR_SOONEST && time - last >= Across.TOUR_REST) End.Found
            // Every flag there is has been seen: whoever has little behind them is not kept looking.
            else if (found > 0 && flags.all.all { it.up } && time >= Across.TOUR_SOONEST && time - last >= Across.TOUR_ALL) End.Found else null
        // Those behind the player's back stand there too, when they turn round later: without a sound.
        if (done) for (f in flags.all) if (!f.up) f.up = true
    }
    /** A hand has taken the six, or a pinch the tent: that is what all this leads to, so it is over at once. */
    fun take(flags: Flags) { if (done) return; risen = null; end = End.Taken; for (f in flags.all) f.up = true }
    private fun up(f: Flag) { f.up = true; f.age = 0f; found++; risen = f; on = null; rest = 0f }

    companion object {
        const val LOOK = "Help us find Hob's tracks."
        /** Degrees between the line [look] from [eye] and [p]. */
        internal fun angle(eye: P3, look: P3, p: P3): Float { val d = p - eye; val l = d.len() * look.len(); return if (l < 1e-5f) 180f else (acos(((d dot look) / l).coerceIn(-1f, 1f)) * 180f / PI.toFloat()) }
    }
}
