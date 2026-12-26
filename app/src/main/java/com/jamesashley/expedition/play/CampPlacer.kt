package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.TipLesson
import com.jamesashley.expedition.kit.platform.Face
import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.levels.summit
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.view.Bank
import com.jamesashley.expedition.view.PeakView
import com.jamesashley.expedition.terrain.Tabletop
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The folded tent in the hand: it waits in front of the player; pinched at the fingers, or by looking at it and pinching
 * (the hand's own pinch, or the system's when no hand is seen), it is carried, and let go it puts the mountain where [offer]
 * showed it. Or it rides on an open palm held under it ([palm]) until that is lowered to the place and stays, or is turned over
 * or closed there; turned away in mid-air it goes back to where it waited. Also picks the mountain up again ([lift]). Reads the hands, the eyes and the system's pinch from [ctx] itself.
 * The hand chooses where the CAMP is, and with it the tent and the six ([campOf]); the mountain stands round that, turned so that it fits.
 * Not to be updated while the game is held, so nothing is placed while the player is away. [level]: the expedition to be
 * climbed; its last flag says how high a cloud or a wall carries the mountain ([Camps.under]).
 */
class CampPlacer(private val ctx: SceneContext, private val room: RoomSurfaces, level: Level? = null) {
    private val asks = Camps.Asks(level)
    /** Where the folded tent is now. */
    var tent = P3.ZERO
        private set
    var held = false
        private set
    /** An open palm as the ground they stand on: which hand (0 left, 1 right), the middle of its skin, the way out of it, the way its fingers point. */
    class Palm internal constructor() {
        var hand = 0; internal set
        var at = P3.ZERO; internal set
        var normal = P3.UP; internal set
        var ahead = P3(0f, 0f, -1f); internal set
    }
    private val ride = Palm()
    /** The palm that carries the tent and the six, else null: [held] is true too then. Moves each frame; the same object while it lasts. */
    val palm: Palm? get() = if (held && by == By.Palm) ride else null
    /** Where a ghost hand should show itself OPEN, palm up, middle of the palm here: under the waiting tent. Null once it is taken or a hand comes. */
    var showPalm: P3? = null
        private set
    /** 0..1: how nearly the palm has stood still long enough over [offer] to set it down, for the view to show. */
    val settling get() = if (palm == null) 0f else (calm / SETTLE).coerceIn(0f, 1f)
    /** A pinch now would take the tent: show it so. */
    var hot = false
        private set
    /** Where the mountain would stand if the tent were let go now; null for a frame or two after the tent appears, and while [nowhere]. */
    var offer: Stand? = null
        private set
    /** The hand carries the tent where no mountain fits within a hop of [Camps.HOP]: nothing is offered, and let go there the tent waits on. For the view to say so. */
    var nowhere = false
        private set
    /** Where the tent and the six stand for a mountain at [s]: the outline's camp mark, which is right under the hand. */
    fun campOf(s: Stand): P3 = Camps.mark(asks, s)
    /** Set once let go. */
    var placed: Stand? = null
        private set

    private enum class By { Hand, Look, System, Palm }
    private var by = By.Hand
    private var hand = -1
    private var lost = 0f
    private val reads = arrayOf(PalmRead(), PalmRead())
    /** Seconds each palm has been open under the tent; since the palm took it; that it has stood still low over the offer, and where. */
    private val under0 = FloatArray(2); private var rode = 0f; private var calm = 0f; private var stay = P3.ZERO
    /** Where the palm took them, and whether it has gone from there since. */
    private var from = P3.ZERO; private var moved = false
    /** Where it was low over the offer when last seen open: turned or closed there it is set down. */
    private var over = false
    /** From the pinch to the tent as it was taken; melts away as it is carried. */
    private var grip = P3.ZERO
    private val shut = BooleanArray(2) { true }
    /** A pinch already closed when the placer came, or closed on something else: means nothing until it opens. */
    private val stale = BooleanArray(2) { true }
    private var home: P3? = null
    private var astray = 0f
    /** Seconds the tent has been in the player's view. */
    private var met = 0f
    private var seenPinch = ctx.pinch.count
    private var last = Float.NEGATIVE_INFINITY
    private var said = 0f; private var told: Base? = null
    private class Answer(val turn: Int, val stand: Stand?)
    /** Goes up when the tent is taken or starts over: an answer to an earlier question is no longer wanted. */
    private var turn = 0; private var asked = -1
    @Volatile private var answer: Answer? = null
    @Volatile private var asking = false
    private var askedAt = P3.ZERO; private var askedOf: Ground? = null; private var askIn = 0f
    /** The offers of the last moments with their times: opening the fingers jerks the hand, so what counts is just before. */
    private val past = ArrayDeque<Pair<Float, Stand>>()

    /** Folds the camp standing at [from] again: the tent is back, at its foot, to be carried elsewhere. */
    fun lift(from: Stand) { reset(); tent = toward(from, 0.2f, 0.12f); home = tent; Log.i(Kit.TAG, "camp: picked up from ${say(from)}") }

    /** Starts over with the tent in front of the player. */
    fun reset() { turn++; held = false; hot = false; placed = null; offer = null; nowhere = false; home = null; past.clear(); hand = -1; stale.fill(true); seenPinch = ctx.pinch.count; astray = 0f; met = 0f; under0.fill(0f); showPalm = null }

    fun update(dt: Float) {
        if (placed != null) return
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        // Held a while (the menu, or away): a pinch from before does not count, and what was carried stays where it is.
        if (ctx.time - last > 0.15f) { stale.fill(true); seenPinch = ctx.pinch.count; if (palm != null) back("the game was held") else if (held) drop("the game was held") }
        last = ctx.time
        for (k in 0..1) if (reads[k].update(ctx.poses[k], dt, !held && ctx.pinches[k]?.closed != true && reads[k].at.to(tent) <= OFFERS)) Log.i(Kit.TAG, Palms.met(k, ctx.poses[k]))
        val h = home ?: rest(eye).also { home = it; tent = it }
        for (k in 0..1) { val p = ctx.pinches[k]; if (p != null && !p.closed) stale[k] = false }
        if (!held) wait(h, eye, look, dt)
        if (held) carry(eye, look, dt)
        for (k in 0..1) ctx.pinches[k].let { if (it != null) shut[k] = it.closed }
        showPalm = if (held || placed != null || reads.any { it.on } || ctx.pinches.any { it != null && at(it.point).to(tent) <= HAND }) null else tent - P3(0f, REST, 0f)
        if (placed != null) return
        askIn -= dt
        val g = room.ground
        answer?.let { a ->
            answer = null
            if (a.turn == turn) {
                val s = a.stand; offer = s; val none = s == null && held; if (s == null) past.clear()
                if (s != null && s.on != told) { told = s.on; Log.i(Kit.TAG, "camp: would stand on ${say(s)} (${room.source})") }
                if (none != nowhere) { nowhere = none; if (none) { told = null; Log.i(Kit.TAG, "camp: no mountain fits where the hand is, %.2f %.2f %.2f".format(tent.x, tent.y, tent.z)) } }
            }
        }
        // In a full room the best place takes some milliseconds to find, up to 25 times a second: on a worker, shown a frame or two later.
        if (!asking && (asked != turn || g !== askedOf || (askIn <= 0f && askedAt.to(tent) > 0.004f))) {
            asked = turn; askedOf = g; askedAt = tent; askIn = 0.04f; asking = true
            val at = tent; val reached = held && (by == By.Hand || by == By.Palm); val was = offer; val now = turn
            WORKER.execute { try { answer = Answer(now, Camps.near(g, eye, at, reached, was, asks)?.stand) } catch (t: Throwable) { Log.w(Kit.TAG, "camp: no offer ($t)") } finally { asking = false } }
        }
        offer?.let { past.addLast(ctx.time to it); while (past.size > 1 && ctx.time - past.first().first > BEFORE) past.removeFirst() }
        keepSuggesting(eye, dt)
        said += dt
        if (said >= 1f) {
            said = 0f
            val f = ctx.pinches.withIndex().joinToString { (k, p) -> if (p == null) "hand $k none" else "hand $k ${if (p.closed) "closed" else "open"} %.2f m from the tent".format(at(p.point).to(tent)) }
            Log.i(Kit.TAG, "pose: tent %.2f %.2f %.2f ${if (held) "held by $by" else if (hot) "hot" else "waiting"}, $f, gaze %.1f deg off, offer ${if (nowhere) "nowhere" else offer?.let { say(it) }}${palms()}".format(tent.x, tent.y, tent.z, off(eye, look, tent)))
        }
    }

    /**
     * The guided look round goes on (play/LookRound.kt): the tent, not seen yet, waits at [at] where the six stand, and an open hand anywhere under them takes them
     * after [EASY_TAKES] seconds with the eyes on them, a pinch right at them at once. A pinch from afar does not, while hands are seen: nobody knows yet that there is
     * something to take, everybody looks at the six, and a fist in the lap closes often enough (LookStart: 39 of 100 were taken that way who wanted nothing). Each frame before [update]; null when it is over: the tent then waits where it was last.
     */
    fun rests(at: P3?) { easy = at != null; if (at != null && !held && placed == null) { home = at; tent = at } }
    private var easy = false
    /** Then their raft, 0.37 m wide, may be held anywhere, metres from the palm; and how long, s. */
    private val EASY = 0.20f; private val EASY_TAKES = 1.0f
    /** A hand is held out to them, or pinches at them, by who looks at them, within so many degrees; palms turn up in talk too. */
    private val EASY_LOOK = 25f
    /** Said once per pinch from afar that was not heard, for the log. */
    private val unheard = BooleanArray(2)
    /** This closing was refused so far, and may still become a pinch; it was called a fist. */
    private val late = BooleanArray(2); private val fist = BooleanArray(2); private val doubt = FloatArray(2)

    /** How far apart the tips of each hand were lately, metres. */
    private val wide = FloatArray(2)

    /** The tent waits: is it taken? */
    private fun wait(h: P3, eye: P3, look: P3, dt: Float) {
        // Left behind by a player who has moved or turned away, it comes along.
        val e = tent - eye; val flat = hypot(e.x, e.z); val ahead = P3(-sin(ctx.yaw), 0f, -cos(ctx.yaw))
        val side = if (flat < 0.05f) 0f else acos(((e.x * ahead.x + e.z * ahead.z) / flat).coerceIn(-1f, 1f))
        // Never seen yet, it comes to wherever the player looks: the first thing in the first view, in the middle.
        val aside = off(eye, look, tent); if (aside < IN_VIEW) met += dt
        astray = if (flat > 0.85f || flat < 0.25f || side > 1.2f || e.y < -0.45f || e.y > 0.25f || met < 0.5f && aside > IN_VIEW) astray + dt else 0f
        if (astray > (if (met < 0.5f) 0.4f else 1.5f)) { home = rest(eye); astray = 0f }
        // An open palm held out lower than it waits (nobody holds one up at the height of the eyes for long): it comes down to that.
        val lean = reads.filter { it.on && it.at.to(tent) <= LEAN }.minByOrNull { it.at.to(tent) }
        tent = tent + ((lean?.let { it.at + P3(0f, REST, 0f) } ?: h) - tent) * (1f - exp(-dt / 0.25f))
        ctx.targets.put(KEY, tent.x, tent.y, tent.z, BALL)
        val away = off(eye, look, tent); val seen = away <= LOOK
        hot = false
        for (k in 0..1) ctx.pinches[k]?.let { wide[k] = maxOf(it.gap, wide[k] - dt * NARROWS) }
        for (k in 0..1) {
            val p = ctx.pinches[k] ?: continue
            val near = at(p.point).to(tent) <= HAND
            if (near || seen && !easy) { ctx.atThing[k] = true; hot = true }
            if (!p.closed) { unheard[k] = false; late[k] = false; fist[k] = false; doubt[k] = 0f }
            if (!p.closed || shut[k] && !late[k] || stale[k]) continue
            // In the first frame of a closing the tips are always still apart: what is not one yet may become one before the hand opens again.
            val came = wide[k] - p.gap >= TipLesson.DEEP
            late[k] = !came
            if (easy && (!near || away > EASY_LOOK || !came)) { if (!near || away > EASY_LOOK) stale[k] = true; if (seen && !unheard[k]) { unheard[k] = true; Log.i(Kit.TAG, "camp: hand $k pinched while they look round, %.2f m away, eyes %.0f deg off, came together by %.0f mm: not heard".format(at(p.point).to(tent), away, (wide[k] - p.gap) * 1000)) }; continue }
            // A fist that closes beside the tent is no pinch, unless its tips touch before it opens: 5 of 100 idle people took it so.
            if (p.gap > TOUCHES && (fist[k] || ctx.poses[k].curl.all { it >= FIST })) { late[k] = true; if (near && !fist[k]) Log.i(Kit.TAG, "camp: hand $k closed to a fist %.2f m from the tent, tips %.0f mm: not heard unless they touch".format(at(p.point).to(tent), p.gap * 1000)); fist[k] = true; continue }
            // A fist on its way shut or open looks like the owner's pinch for a moment, both are well curled then: a short wait shows which it is. Tips that touch need none.
            if (p.gap > TOUCHES && doubt[k] < DOUBT && (doubt[k] > 0f || ctx.poses[k].curl.all { it >= CURLED })) { doubt[k] += dt; late[k] = true; continue }
            // From afar only fingers that truly came together: a loose fist in the lap reads as closed now and then, and took the tent the eyes were on.
            if (!near && seen && !came) continue
            if (near || seen) { hand = k; take(if (near) By.Hand else By.Look, if (near) tent - at(p.point) else P3.ZERO); return }
            stale[k] = true
        }
        for (k in 0..1) {
            if (!(reads[k].on && beside(reads[k].at)) || easy && away > EASY_LOOK) { under0[k] = 0f; continue }
            hot = true; under0[k] += dt
            if (under0[k] >= (if (easy) EASY_TAKES else TAKES)) { hand = k; under0.fill(0f); rode = 0f; calm = 0f; over = false; moved = false; stay = reads[k].at; from = stay; first = null; carried = false; held0 = stay; still0 = 0f; follow(k); take(By.Palm, tent - reads[k].at); return }
        }
        if (!ctx.handsLive && seen) hot = true
        val s = ctx.pinch
        if (s.down && s.count != seenPinch) {
            seenPinch = s.count
            if (s.key === KEY && !(easy && ctx.handsLive) && ctx.pinches.none { it != null && it.closed }) { hand = -1; take(By.System, tent) }
        }
    }

    private fun take(how: By, from: P3) {
        held = true; hot = false; by = how; grip = from; lost = 0f; past.clear(); told = null; turn++
        Log.i(Kit.TAG, "camp: tent taken by $how" + (ctx.pinches.getOrNull(hand)?.let { " of hand $hand, tips %.0f mm, %.2f m away".format(it.gap * 1000, at(it.point).to(tent)) } ?: ""))
    }

    private fun carry(eye: P3, look: P3, dt: Float) {
        if (by == By.System) {
            val s = ctx.pinch
            if (!s.down || s.count != seenPinch) { letGo(); return }
            ctx.targets.put(KEY, tent.x, tent.y, tent.z, BALL)
            tent = P3(grip.x + s.moved.x, grip.y + s.moved.y, grip.z + s.moved.z); return
        }
        if (by == By.Palm) { onPalm(dt); return }
        val p = ctx.pinches[hand]
        if (p == null) { lost += dt; if (lost > GRACE) drop("the hand is lost"); return }
        lost = 0f
        if (!p.closed) { letGo(); return }
        // On its way open: the tent stays where it was meant to go.
        if (!p.firm) return
        if (by == By.Hand) { grip = grip * exp(-dt / 0.3f); tent = at(p.point) + grip; return }
        val on = room.along(eye, look, FAR)?.at?.let { it + P3(0f, 0.03f, 0f) } ?: (eye + look * 0.8f)
        tent = tent + (on - tent) * (1f - exp(-dt / 0.12f))
    }

    /** Where they were first held still on the palm, and whether they went on from there. */
    private var first: P3? = null; private var carried = false; private var held0 = P3.ZERO; private var still0 = 0f

    /** They ride on the open palm. */
    private fun onPalm(dt: Float) {
        rode += dt
        val r = reads[hand]
        if (!r.on) {
            // Not seen for a moment: they wait in the air. Seen, and no longer open: turned over or closed.
            if (!ctx.poses[hand].tracked) { lost += dt; if (lost <= PALM_GRACE) return } else if (lost > 0f && lost < PALM_GRACE + BACK_OPEN) { lost += dt; return }
            val o = 1 - hand
            when {
                // Two palms held like a bowl, and one is taken away: they go over to the one that stays.
                reads[o].on && reads[o].at.to(tent) <= LEAN -> { hand = o; lost = 0f; calm = 0f; grip = tent - reads[o].at; stay = reads[o].at; Log.i(Kit.TAG, "camp: over to the other palm") }
                over && ctx.poses[hand].tracked && rode >= RIDES -> letGo()
                else -> back(if (ctx.poses[hand].tracked) "the palm was turned away or closed in mid-air" else "the palm is lost")
            }
            return
        }
        lost = 0f; grip = grip * exp(-dt / 0.15f); follow(hand); tent = r.at + grip
        // Taken right over a table and only looked at: not before they had time for that.
        if (r.at.to(from) > MOVED) moved = true
        // Taken while the hand still came up, that is soon said: carried is who held them still once and then went elsewhere.
        if (r.at.to(held0) > TREMBLE) { held0 = r.at; still0 = 0f } else still0 += dt
        if (first == null && still0 >= FIRST_REST) first = r.at
        if (first?.let { r.at.to(it) > MOVED } == true) carried = true
        over = offer?.let { low(it, r.at, if (carried) ABOVE else OVER) } == true
        // Still: within a hand's tremble of one spot, not by its speed, which a tremor has too.
        if (!over || rode < (if (moved) RIDES else LOOKS) || r.at.to(stay) > TREMBLE) { stay = r.at; calm = 0f } else calm += dt
        if (calm >= (if (offer?.let { low(it, r.at, OVER) } == true) SETTLE else SETTLE_ABOVE)) letGo()
    }

    private fun follow(k: Int) { val f = ctx.poses[k].forward; ride.hand = k; ride.at = reads[k].at; ride.normal = reads[k].normal; ride.ahead = P3(f.x, f.y, f.z) }

    /** Under or beside the tent: within [PALM], and a little lower still counts. */
    private fun beside(p: P3): Boolean { val d = p - tent; return P3(d.x, max(0f, abs(d.y + 0.03f) - 0.04f), d.z).len() <= (if (easy) EASY else PALM) }

    /** The palm at [p] is low over the place the camp would take. A cloud has nothing under it to stop the hand. */
    private fun low(s: Stand, p: P3, most: Float): Boolean {
        val m = campOf(s); val up = p.y - m.y
        return hypot(p.x - m.x, p.z - m.z) <= Camps.HOP + BEFORE_IT && up <= most && up >= (if (s.on == Base.Top) -0.05f else -0.25f)
    }

    /** From the palm back to where they waited: nothing is placed. */
    private fun back(why: String) { held = false; nowhere = false; astray = 0f; stale[hand] = true; past.clear(); turn++; Log.i(Kit.TAG, "camp: they float back to where they waited, $why") }

    private fun palms() = reads.withIndex().joinToString("") { (k, r) -> if (!ctx.poses[k].tracked) "" else ", palm $k ${if (r.on) "OPEN" else "no"} open %.2f level %.2f, %.2f m from the tent%s".format(r.open, r.level, r.at.to(tent),
        offer?.let { campOf(it).let { m -> ", %.2f aside, %.2f over the place".format(hypot(r.at.x - m.x, r.at.z - m.z), r.at.y - m.y) } } ?: "") } + (if (palm != null) ", rides %.1f s, still %.1f s, ${if (over) "low over the place" else "not over the place"}".format(rode, calm) else "")

    private fun letGo() {
        val s = past.firstOrNull()?.second ?: Camps.near(room.ground, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), tent, by == By.Hand || by == By.Palm, offer, asks)?.stand
        if (s == null) { drop("no mountain fits here"); return }
        // The outline of a table ahead shows the way; the hand chooses the place, so it has to get there, as an open palm has.
        if (by == By.Hand) { val m = campOf(s); val d = hypot(m.x - tent.x, m.z - tent.z); if (d > Camps.HOP + BEFORE_IT) { drop("the place is %.2f m from the hand".format(d)); return } }
        held = false; nowhere = false; placed = s; offer = s; val m = campOf(s)
        Log.i(Kit.TAG, "camp: placed on ${say(s)}, by $by, the camp %.2f m aside and %.2f under the hand, foot %.2f under the eye, %.2f m away, the room from ${room.source}".format(hypot(m.x - tent.x, m.z - tent.z), tent.y - m.y, ctx.eye.y - s.foot.y, hypot(s.foot.x - ctx.eye.x, s.foot.z - ctx.eye.z)))
    }

    /** Not let go but lost: the tent waits where it is, nothing is placed. */
    private fun drop(why: String) { held = false; nowhere = false; home = tent; astray = 0f; if (hand >= 0) stale[hand] = true; past.clear(); Log.i(Kit.TAG, "camp: tent left waiting, $why") }

    /** In the middle of the view, a hand's reach away, clear of the furniture. */
    private fun rest(eye: P3): P3 = Camps.waiting(room.ground, eye, ctx.yaw, asin(ctx.look.y.coerceIn(-1f, 1f)))

    // ---- The best place, looked for ahead of time on a worker thread.

    private class Best(val pick: Camps.Pick, val ground: Ground?, val eye: P3, val yaw: Float) {
        fun fits(g: Ground?, e: P3, y: Float) = g === ground && e.to(eye) < 0.12f && abs(sin((y - yaw) / 2)) < 0.15f
    }
    @Volatile private var best: Best? = null
    @Volatile private var busy = false
    private var lookIn = 0f

    private fun keepSuggesting(eye: P3, dt: Float) {
        lookIn -= dt
        val g = room.ground; val yaw = ctx.yaw
        if (busy || lookIn > 0f || best?.fits(g, eye, yaw) == true) return
        lookIn = 0.5f; busy = true
        Thread { try { best = Best(Camps.suggest(g, eye, yaw, asks), g, eye, yaw) } catch (t: Throwable) { Log.w(Kit.TAG, "camp: no suggestion ($t)") } finally { busy = false } }
            .apply { priority = Thread.MIN_PRIORITY; name = "camp" }.start()
    }

    /** The best place without asking: for autoplay, Restart and impatient players; a hand goes to its [campOf]. Ready at once while [update] is called; else some milliseconds. */
    fun suggest(): Stand {
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val g = room.ground
        val b = best?.takeIf { it.fits(g, eye, ctx.yaw) } ?: run {
            val t0 = System.nanoTime()
            Best(Camps.suggest(g, eye, ctx.yaw, asks), g, eye, ctx.yaw).also { best = it; Log.i(Kit.TAG, "camp: suggestion made on the spot in %.1f ms".format((System.nanoTime() - t0) / 1e6)) }
        }
        Log.i(Kit.TAG, "camp: suggests ${b.pick} (${room.source})")
        return b.pick.stand
    }

    /** Puts the mountain on [stand] without a hand: for [suggest]. */
    fun place(stand: Stand) { held = false; nowhere = false; offer = stand; placed = stand; Log.i(Kit.TAG, "camp: placed on ${say(stand)}, by suggestion") }

    private fun toward(s: Stand, out: Float, up: Float) = P3(s.foot.x + sin(s.yaw) * out, s.foot.y + up, s.foot.z + cos(s.yaw) * out)
    private fun at(v: Vector3) = P3(v.x, v.y, v.z)
    private fun off(eye: P3, look: P3, p: P3) = Math.toDegrees(acos((look.unit() dot (p - eye).unit()).coerceIn(-1f, 1f)).toDouble()).toFloat()

    companion object {
        /** The key of the tent among the kit's pick targets, for autoplay's system pinch. */
        const val KEY = "tent"
        /** Looks for the places; its thread ends when nothing has been asked for a while. */
        private val WORKER = java.util.concurrent.ThreadPoolExecutor(1, 1, 3L, java.util.concurrent.TimeUnit.SECONDS, java.util.concurrent.LinkedBlockingQueue()) { r -> Thread(r, "camp offer").apply { isDaemon = true } }.apply { allowCoreThreadTimeOut(true) }
        /** Degrees from where the player looks within which the waiting tent counts as seen. */
        const val IN_VIEW = 26f
        /** How near the fingers must be, how far off the gaze may be (degrees), the ball the system's gaze must meet. */
        /** How fast [wide] forgets, metres a second. */
        const val NARROWS = 0.01f
        /** All four fingers curled at least so far are a fist, with the tips further apart than this, metres. In the owner's 44 logged pinches (12-24) the least curled of the four read 0.62, at most 0.79. */
        const val FIST = 0.80f; const val TOUCHES = 0.012f
        /** From this curl of every finger on it may be a fist on its way: so long, s, it is watched. */
        const val CURLED = 0.60f; const val DOUBT = 0.15f
        const val HAND = 0.12f; const val LOOK = 9f; const val BALL = 0.09f
        /** An open palm: how far from the tent it may be (metres) and for how long (seconds) until it takes it; how near one must be for the tent to come down to it. */
        const val PALM = 0.12f; const val TAKES = 0.3f; const val LEAN = 0.35f; /** So near the waiting tent a palm is held out for it, read as open or not. */ const val OFFERS = 0.20f
        /** The tent waits and comes this far over a palm, metres. */
        const val REST = 0.06f
        /** Set down: this low over the camp mark, this far beyond a hop from it, within this much tremble (metres) for this long; not before they have ridden so long (seconds). */
        /** Higher over it than [OVER], up to [ABOVE], once it was carried somewhere it takes a longer stillness: over a bed people stop short of it. */
        const val ABOVE = 0.18f; const val SETTLE_ABOVE = 1.2f; const val FIRST_REST = 0.4f
        const val OVER = 0.12f; const val BEFORE_IT = 0.03f; const val TREMBLE = 0.035f; const val SETTLE = 0.5f; const val RIDES = 1.2f
        /** The palm has not gone this far (metres) from where it took them: not before this long. */
        const val MOVED = 0.08f; const val LOOKS = 3.5f
        /** Seconds a lost palm keeps them in the air; and what a hand seen again has to read as open once more. */
        const val PALM_GRACE = 0.8f; const val BACK_OPEN = 0.4f
        /** Seconds a lost hand keeps the tent; how far a look carries it; how long before the opening the offer counts. */
        const val GRACE = 0.5f; const val FAR = 1.7f; const val BEFORE = 0.12f
        internal fun say(s: Stand) = "${s.on} at %.2f %.2f %.2f turned %.0f deg".format(s.foot.x, s.foot.y, s.foot.z, Math.toDegrees(s.yaw.toDouble()))
    }
}

/**
 * Where a mountain can stand, as arithmetic on a [Ground]: no SDK, no state. The foot is 0.9 x 0.5 m; what is wanted is
 * its ledges (0.05 to 0.60 m up) between 0.40 m under the eye and 0.15 m over it, in reach, and its front to the player, give or take [TURN].
 */
internal object Camps {
    /** The less [cost] the better; [why] says what it is made of. */
    class Pick(val stand: Stand, val cost: Float, val why: String, internal val bare: Float = 0f) {
        override fun toString() = CampPlacer.say(stand) + " (cost %.2f: ".format(cost) + why + ")"
    }

    /**
     * How far under the eye the foot of [level]'s mountain should be: its last flag ends [SEEN] under the eye. So nobody up there is behind the
     * rim, and the arms stay low: of what the levels allow (levels/Check.kt, `below`: 8 to 15 cm) this is the lowest. On a real top the top
     * decides instead, but of two tops the one nearer to this is suggested.
     */
    fun under(level: Level?): Float = level?.let { v -> max(v.summit.at.y + SEEN, v.legs.maxOf { v.ledge(it.goal).at.y } + 0.03f).coerceIn(IDEAL, DEEPEST) } ?: IDEAL

    /** What a level's mountain asks of its place, in its own frame: how far [under] the eye its foot is to be, and by how much more it may be lower; where its tent stands; the ledges the hand must reach. */
    class Asks(level: Level? = null) {
        val under = under(level); val low = min(under + LOWER, max(under, DEEPEST))
        val x: Float; val z: Float; internal val ledges: List<P3>
        init {
            // As view/CampView.kt puts it: beside the middle of the camp's ledge.
            val c = level?.camp; val o = if (c != null) atan2(c.out.x, c.out.z) else 0f; val u = PeakView.TENT_U; val v = PeakView.TENT_V
            x = (c?.at?.x ?: -0.30f) + cos(o) * u + sin(o) * v; z = (c?.at?.z ?: 0.19f) - sin(o) * u + cos(o) * v
            ledges = level?.run { (listOf(camp.key) + legs.flatMap { it.way + it.goal }).distinct().map { ledge(it).at } } ?: emptyList()
        }
    }
    /** Where the tent stands for a mountain at [s], until it is lifted with it: on the ground, and on a cloud a little over its foot. */
    fun mark(a: Asks, s: Stand): P3 { val c = cos(s.yaw); val n = sin(s.yaw); return P3(s.foot.x + c * a.x + n * a.z, s.foot.y + raft(s.on), s.foot.z - n * a.x + c * a.z) }
    private fun hypot(a: P3, b: P3) = hypot(a.x - b.x, a.z - b.z)
    private fun raft(on: Base) = if (on == Base.Cloud) Bank.CAMP else 0f
    /** A cloud and a wall come down this far to a hand held lower. */
    const val LOWER = 0.07f
    /** How far the six hop at most from the hand to a place that is better than the one right under it; further off nothing is offered to a hand. */
    const val HOP = 0.15f
    /** How far (radians) the mountain's front may be turned from the player: no rock hides a ledge up to 40 degrees, but the far side gets out of reach (20 degrees: 2 to 5 cm). */
    const val TURN = 0.61f
    private val TURNS = FloatArray(15) { val k = (it + 1) / 2; (if (it % 2 == 0) -1 else 1) * k * TURN / 7 }
    /** An arm of a seated player and the zone round a pinch (CampsTest); further than this off a cloud is not put, or its ledges wider to the side. */
    private const val ARMS = 0.75f; private const val STRETCH = 0.02f; private const val WIDEST = 0.65f; private const val WIDE_AT = 0.56f
    /** Nearer than [NEAR] when it is turned so that it is no wider to the side than this. */
    private const val CLOSE = 0.63f; private const val SLIM = 0.54f
    private val HOPS = FloatArray(66).also { for (i in 1 until 33) { val r = min(((i - 1) / 8 + 1) * 0.04f, HOP - 0.001f); val a = (i - 1) % 8 * (PI / 4).toFloat(); it[i * 2] = sin(a) * r; it[i * 2 + 1] = cos(a) * r } }

    /** The mountain whose tent stands at [hx], [hz], its front turned [turn] from the player: [x], [z], [yaw], [d] from the eye; false when it cannot be, or would be too near or too far. */
    private class Way { var x = 0f; var z = 0f; var yaw = 0f; var d = 0f }
    private fun Way.of(a: Asks, eye: P3, hx: Float, hz: Float, turn: Float): Boolean {
        val wx = hx - eye.x; val wz = hz - eye.z; val sx = sin(turn); val sz = cos(turn); val b = a.x * sx + a.z * sz
        val q = b * b - a.x * a.x - a.z * a.z + wx * wx + wz * wz; if (q < 0f) return false
        d = b + sqrt(q); if (d < CLOSE || d > FAR + 0.02f) return false
        yaw = atan2(wx, wz) - atan2(a.x - d * sx, a.z - d * sz); val c = cos(yaw); val n = sin(yaw)
        x = hx - c * a.x - n * a.z; z = hz + n * a.x - c * a.z; return true
    }
    /** What it costs that the mountain is turned and its ledges are far from the shoulder or wide to the side; over [NOT] when no hand gets there or the head must turn. */
    private fun fit(a: Asks, d: Float, turn: Float, below: Float): Float {
        val sx = sin(turn); val sz = cos(turn); var far = 0f; var wide = 0f
        for (p in a.ledges) {
            // Seen from the eye: to the side, and on.
            val side = abs(p.x * sz - p.z * sx); val on = d - p.x * sx - p.z * sz; val s = side - 0.18f; val up = p.y - below + 0.25f
            far = max(far, sqrt(s * s + on * on + up * up)); wide = max(wide, atan2(side, on))
        }
        val cost = 0.35f * (turn / 0.5f) * (turn / 0.5f) + 0.3f * distance(d) + 6f * max(0f, far - ARMS) + 2f * max(0f, wide - WIDE_AT)
        return if (far > ARMS + STRETCH || wide > (if (d < NEAR - 0.02f) SLIM else WIDEST)) cost + NOT else cost
    }
    private const val NOT = 100f
    /** [stand] for another expedition's mountain: a cloud, a wall and a base of rock take the height that one wants, a real top stays. */
    fun fit(stand: Stand, eye: P3, level: Level?): Stand = if (stand.on == Base.Top) stand else if (stand.on == Base.Rock) Lift.to(stand, eye.y - under(level)) else Stand(P3(stand.foot.x, eye.y - under(level), stand.foot.z), stand.yaw, stand.on)
    const val SEEN = 0.08f; const val DEEPEST = 0.72f

    /** The foot under the eye: best, lowest a suggestion goes, lowest where the hand itself has been, highest. */
    const val IDEAL = 0.45f; const val LOW = 0.80f; const val LOW_HAND = 0.95f; const val HIGH = 0.25f
    /**
     * From the eye to the middle of the foot, level: nearest, best, furthest. Nearer than the first the outer ledges leave the picture
     * (35 degrees to the side there, 43 on expedition 2). From both a seated arm of 0.60 m with the zone
     * round its pinch reaches every ledge a way needs; from 0.76 m it does not (CampsTest).
     */
    const val NEAR = 0.68f; const val WELL = 0.72f; const val FAR = 1.12f
    /** The level surface it needs under its middle, and how much of that must be there. */
    const val WIDE = 0.25f; const val DEEP = 0.20f; const val ENOUGH = 0.85f
    /** Half the foot's depth: the back against a wall. */
    const val BACK = 0.25f
    /** The turn (radians) between a wall's face and the player that still reads as facing them. */
    const val ASKEW = 0.7f
    /** How much of the mountain's room may be taken by real things; on a wall less, or it would stick through a desk. */
    const val CROWDED = 0.22f; const val CROWDED_WALL = 0.10f; const val FRONT = 0.10f
    /** What a wall and a cloud cost against a top. */
    /** How far a wall camp's rock reaches below its foot. */
    const val HANGS = 0.26f
    private const val WALL = 0.45f; private const val CLOUD = 3f
    /** How far over the tent a surface may be that still takes it (down there is no end but the arm's: LOW); and one that is only looked at for a wall, whose rock it goes to. */
    const val UP = 0.12f; const val TO_WALL = 0.30f
    private val SHIFTS = floatArrayOf(0f, -0.10f, 0.10f)

    /**
     * Where the folded tent waits for a player whose head is turned [yaw] and looks [pitch] up, radians: a little under the middle of the view, not
     * so low or so high that the arm would mind, and above what stands there.
     */
    fun waiting(g: Ground?, eye: P3, yaw: Float, pitch: Float): P3 {
        val up = (pitch - UNDER).coerceIn(-LOWEST, HIGHEST); val out = AWAY * cos(up); val x = eye.x - sin(yaw) * out; val z = eye.z - cos(yaw) * out
        var y = eye.y + AWAY * sin(up); var tries = 0
        while (g != null && tries++ < 8 && g.filled(x, y, z, yaw, -0.08f, 0.08f, -0.05f, 0.08f, -0.08f, 0.08f) > 0f) y += 0.04f
        return P3(x, y, z)
    }
    private const val AWAY = 0.5f; private const val UNDER = 0.21f; private const val LOWEST = 0.56f; private const val HIGHEST = 0.09f

    private fun height(below: Float, under: Float) = if (below > under) (below - under) / 0.30f else (under - below) / 0.20f
    private fun distance(d: Float) = abs(d - WELL) / 0.40f
    private fun facing(eye: P3, x: Float, z: Float) = atan2(eye.x - x, eye.z - z)

    /** What stands in the mountain's room above its foot, 0..1. */
    private fun crowd(g: Ground, x: Float, y: Float, z: Float, yaw: Float) = g.filled(x, y, z, yaw, -0.36f, 0.36f, 0.09f, 0.54f, -0.15f, 0.25f)

    /** A stand on the level surface at height [y] here, or null. [cost] so far without what is in the way. */
    private fun top(g: Ground, eye: P3, x: Float, z: Float, y: Float, yaw: Float, low: Float, mean: FloatArray, under: Float): Pick? {
        val below = eye.y - y; if (below > low || below < HIGH) return null
        val d = hypot(x - eye.x, z - eye.z); if (d < CLOSE || d > FAR + 0.02f) return null
        for (s in SHIFTS) {
            // The surface may lie a little to the front or the back of the middle: the rock overhangs the rest.
            if (g.cover(x + sin(yaw) * s, z + cos(yaw) * s, y, yaw, WIDE, DEEP, mean) < ENOUGH) continue
            val h = mean[0]; val all = g.cover(x, z, h, yaw, 0.84f, 0.44f)
            return Pick(Stand(P3(x, h, z), yaw, Base.Top), height(eye.y - h, under) + distance(d) + (1f - all) * 0.6f + abs(s), "%.2f under the eye, %.2f away, %.0f%% of the foot on it".format(eye.y - h, d, all * 100), 1f - all)
        }
        return null
    }

    /**
     * The real surface under the camp at [s], for the snow that spills over its edge (Massif.standing): the plane's own outline when the headset
     * found one there, else traced on the scan; null on a wall or a cloud, and where nothing is known. With it how high the highest thing under
     * the edge is. No main thread needed.
     */
    fun tabletop(g: Ground?, s: Stand): Tabletop? {
        if (g == null || s.on != Base.Top) return null
        val f = s.foot; val c = cos(s.yaw); val n = sin(s.yaw)
        val plane = g.tops.filter { abs(it.y - f.y) < SAME_TOP }.mapNotNull { t ->
            val own = FloatArray(t.rim.size); for (i in 0 until t.rim.size / 2) { val x = t.rim[i * 2] - f.x; val z = t.rim[i * 2 + 1] - f.z; own[i * 2] = c * x - n * z; own[i * 2 + 1] = n * x + c * z }
            Tabletop(own).takeIf { it.beyond(0f, 0f) < 0.05f }
        }.minByOrNull { it.beyond(0f, 0f) }
        val top = plane ?: Tabletop.trace { x, z -> !g.level(f.x + c * x + n * z, f.z - n * x + c * z, f.y, SAME_TOP).isNaN() } ?: return null
        // What is just outside the edge: the highest surface that is more than a speck.
        val under = ArrayList<Float>(); var x = -0.72f
        while (x < 0.721f) { var z = -0.72f
            while (z < 0.721f) { if (top.beyond(x, z) in 0.03f..0.15f) { var most = Float.NaN; g.eachLevel(f.x + c * x + n * z, f.z - n * x + c * z) { y -> if (y < f.y - 0.06f && !(y <= most)) most = y }; if (!most.isNaN()) under += most - f.y }; z += 0.03f }
            x += 0.03f }
        under.sortDescending()
        val below = under.indices.firstOrNull { it + 5 < under.size && under[it] - under[it + 5] < 0.04f }?.let { under[it] }
        return Tabletop(top.rim, below)
    }
    private const val SAME_TOP = 0.04f
    /** Further than [HOP] for a top alone: ahead of a hand that is not over it yet, and all round for one that has just left it. */
    private const val LEAVES = 0.30f
    private fun ring(from: Int, to: Int) = FloatArray((to - from + 1) * 4) { val n = it / 2; val a = (from + n % (to - from + 1)) * (PI / 4).toFloat(); val k = if (n < to - from + 1) 0.22f else LEAVES; if (it % 2 == 0) sin(a) * k else cos(a) * k }
    private val AHEAD = ring(-1, 1); private val AROUND = ring(-3, 4)

    private fun clear(g: Ground, p: Pick): Pick? {
        val s = p.stand; val c = crowd(g, s.foot.x, s.foot.y, s.foot.z, s.yaw)
        if (c > (if (s.on == Base.Wall) CROWDED_WALL else CROWDED)) return null
        // The rock of a wall camp goes on under its foot: a desk or a sideboard there would have it stick through.
        if (s.on == Base.Wall && g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.30f, 0.30f, -HANGS, 0.09f, -0.15f, 0.12f) > CROWDED_WALL) return null
        // The front half is where the hands go: a monitor behind the rock does no harm, one before it does.
        val f = g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.36f, 0.36f, 0.09f, 0.54f, 0.04f, 0.32f)
        return if (f > FRONT) null else Pick(s, p.cost + 2f * c + 8f * f, p.why + ", %.0f%% taken, %.0f%% of the front".format(c * 100, f * 100), p.bare)
    }

    /** A stand with its back to wall [f], [u] along it (kept on the wall and facing the player), its foot [under] the eye; null when out of reach. */
    private fun wall(g: Ground, f: Face, eye: P3, u: Float, under: Float): Pick? {
        val y = eye.y - under
        val ex = eye.x - g.ex; val ez = eye.z - g.ez
        val away = f.away + ex * f.nx + ez * f.nz; val out = away - BACK
        if (out < NEAR - 0.05f || out > FAR) return null
        // u of the point opposite the player, who may have moved a little since the map was made.
        val mine = ex * f.nz - ez * f.nx; val half = min(0.36f, f.width / 2)
        val lo = max(f.u0 + half, mine - out * tan(ASKEW)); val hi = min(f.u1 - half, mine + out * tan(ASKEW)); if (lo > hi) return null
        val at = u.coerceIn(lo, hi); val d = hypot(at - mine, out); if (d > FAR) return null
        val foot = P3(eye.x - f.nx * out + f.nz * (at - mine), y, eye.z - f.nz * out - f.nx * (at - mine))
        return Pick(Stand(foot, atan2(f.nx, f.nz), Base.Wall), WALL + distance(d), "%.2f under the eye, %.2f away, a wall %.1f m wide".format(eye.y - y, d, f.width))
    }

    /**
     * How much higher a cloud here must stand to be [CLEAR] over every real thing below and in its room, metres; 0: it is. A thin top fills next to
     * nothing of the room, so [Ground.filled] does not find it. A few specks of a scan are not a thing.
     */
    private fun lift(g: Ground, x: Float, y: Float, z: Float, yaw: Float): Float {
        val c = cos(yaw); val s = sin(yaw); var most = -9f; var n = 0
        for (i in -6..6) for (j in -4..4) { val a = i * 0.067f; val b = j * 0.05f; var hit = -9f
            g.eachLevel(x + c * a + s * b, z - s * a + c * b) { h -> if (h > y - CLEAR && h < y + TALL && h > hit) hit = h }
            if (hit > -9f) { n++; most = max(most, hit) } }
        return if (n <= SPECKS) 0f else most + CLEAR - y
    }
    /** Between a real surface and a cloud over it; how high a mountain's room is; samples of 117 that are still nothing. */
    const val CLEAR = 0.15f; private const val TALL = 0.54f; private const val SPECKS = 2
    /** How far a cloud goes up for that, with a hand there and without. */
    private const val LIFTS = 0.10f

    private fun cloud(g: Ground?, eye: P3, x: Float, z: Float, y: Float, more: Float, yaw: Float = facing(eye, x, z)): Pick {
        val c = if (g == null) 0f else g.filled(x, y, z, yaw, -0.36f, 0.36f, -0.06f, 0.54f, -0.2f, 0.25f)
        return Pick(Stand(P3(x, y, z), yaw, Base.Cloud), CLOUD + more + 4f * c, "%.2f under the eye, %.0f%% taken".format(eye.y - y, c * 100))
    }

    /** A cloud nobody holds: over what is there if it can be, up to [HIGH] under the eye; dear where it cannot. */
    private fun free(g: Ground?, eye: P3, x: Float, z: Float, y: Float, more: Float): Pick {
        var h = y; var tries = 0
        while (g != null && tries++ < 4) { val up = lift(g, x, h, z, facing(eye, x, z)); if (up <= 0f) break; if (h + up > eye.y - HIGH) return cloud(g, eye, x, z, y, more + 20f); h += up + 0.001f }
        return cloud(g, eye, x, z, h, more + (h - y) * 4f)
    }

    /** The best place for a player with the eye at [eye] facing [yaw]; [g] null: nothing real is known. */
    fun suggest(g: Ground?, eye: P3, yaw: Float, asks: Asks = Asks()): Pick {
        val under = asks.under
        val found = ArrayList<Pick>()
        if (g != null) {
            val mean = FloatArray(1)
            for (i in -7..7) {
                val a = yaw + i * (PI / 18).toFloat(); val turn = abs(i) * 0.09f
                var d = NEAR
                while (d <= FAR + 0.001f) {
                    val x = eye.x - sin(a) * d; val z = eye.z - cos(a) * d
                    g.eachLevel(x, z) { y -> top(g, eye, x, z, y, facing(eye, x, z), LOW, mean, under)?.let { found += Pick(it.stand, it.cost + turn, it.why) } }
                    d += 0.04f
                }
            }
            for (f in g.faces) {
                val ex = eye.x - g.ex; val ez = eye.z - g.ez; val mine = ex * f.nz - ez * f.nx
                for (u in floatArrayOf(0f, -0.3f, 0.3f)) wall(g, f, eye, mine + u, under)?.let {
                    val s = it.stand.foot; val a = atan2(-(s.x - eye.x), -(s.z - eye.z)) - yaw; val turn = abs(atan2(sin(a), cos(a)))
                    if (turn < 1.25f) found += Pick(it.stand, it.cost + turn * 0.5f + abs(u) * 0.2f, it.why)
                }
            }
            found.sortBy { it.cost }
            var best: Pick? = null; var tried = 0
            for (p in found) { if (tried++ > 120 || (best != null && best.cost <= p.cost)) break; clear(g, p)?.let { if (best == null || it.cost < best!!.cost) best = it } }
            best?.let { return it }
        }
        var best: Pick? = null
        for (i in 0..9) for (d in floatArrayOf(WELL, 0.62f, 0.85f)) {
            val k = if (i % 2 == 0) i / 2 else -(i + 1) / 2
            val a = yaw + k * 0.25f; val p = free(g, eye, eye.x - sin(a) * d, eye.z - cos(a) * d, eye.y - under, abs(k) * 0.12f + distance(d))
            if (best == null || p.cost < best.cost - 1e-4f) best = p
        }
        return best!!
    }

    /**
     * Where the mountain would stand for a tent held at [tent], so that its camp is right there: on the nearest top, at a wall close by, or on a cloud.
     * The turn is free up to [TURN]: rather turned than over an edge, out of reach or off to the side, and rather that than a hop. [reached]: the hand
     * itself is there. Then a low surface it has come down to is in reach, a cloud or a wall comes down to it by [LOWER], and the camp is no further
     * from it than [HOP]: null when nothing fits there. Only looked at, or still waiting, there is always an answer. [was]: the last one, kept unless
     * another is clearly better.
     */
    fun near(g: Ground?, eye: P3, tent: P3, reached: Boolean, was: Stand? = null, asks: Asks = Asks()): Pick? {
        val far = out(g, eye, tent, reached, was, asks); if (far === tent) return at(g, eye, tent, reached, was, asks)
        val p = at(g, eye, far, reached, was, asks)?.takeIf { val hop = hypot(mark(asks, it.stand), tent); hop <= SLIDES + 0.02f || it.stand.on == Base.Top && was === it.stand || hop <= SLIDES + 0.05f && was != null && was.foot.to(it.stand.foot) < 0.04f }
        if (p != null && p.stand.on == Base.Top) return p
        // Not off the table for it, and nothing further out: where the hand is.
        val q = at(g, eye, tent, reached, was, asks); return if (p == null || q != null && q.stand.on == Base.Top) q else p
    }

    /**
     * Where the camp of a hand at [tent] is to be: right there, but no steeper under the eye than [EASY], or it lies at the lowest edge of the view with
     * the first rope's start; so it slides away from the player, by [SLIDES] at most, and no further than a seated arm gets with ease.
     */
    private fun out(g: Ground?, eye: P3, tent: P3, reached: Boolean, was: Stand?, asks: Asks): P3 {
        var y = Float.NaN
        if (was != null && was.on == Base.Top) y = was.foot.y else g?.eachLevel(tent.x, tent.z) { h -> if (h < tent.y + UP && eye.y - h in HIGH..LOW_HAND && !(h <= y)) y = h }
        val v = if (y.isNaN()) below(asks, eye, tent, reached, Base.Cloud) - Bank.CAMP else eye.y - y
        val up = v - 0.25f; val easy = min(v / EASY, sqrt(max(0f, HANDY * HANDY - up * up - 0.01f)))
        val dx = tent.x - eye.x; val dz = tent.z - eye.z; val d = hypot(dx, dz); if (d < 0.05f || d >= easy) return tent
        val k = min(easy - d, SLIDES) / d; return P3(tent.x + dx * k, tent.y, tent.z + dz * k)
    }
    /** The tangent of 40 degrees; from a shoulder to the camp, metres; how far it slides. */
    private const val EASY = 0.839f; private const val HANDY = 0.72f; const val SLIDES = HOP

    private fun at(g: Ground?, eye: P3, tent: P3, reached: Boolean, was: Stand?, asks: Asks): Pick? {
        if (g != null) onTop(g, eye, tent, reached, was, asks)?.let { return keep(it, was) }
        if (g != null && was != null && holds(g, eye, tent, was, asks)) return Pick(was, 0f, "as before")
        val wall = if (g != null) atWall(g, eye, tent, reached, asks) else null; val air = if (wall == null || reached) inAir(g, eye, tent, reached, was, asks) else null
        // A wall is better than a cloud, but not worth more of a hop than 5 cm when a cloud finds room right there.
        return (if (wall == null || air != null && air.cost - CLOUD < (hypot(mark(asks, wall.stand), tent) - 0.05f) * FAR_HOP - (if (was?.on == Base.Wall) KEEPS else if (was?.on == Base.Cloud) -KEEPS else 0f)) air else wall)?.let { keep(it, was) }
    }

    /**
     * A top or a wall offered until now, where a hair decides whether it still would be: it is, until the hand has clearly left it. So the offer does not go
     * to and fro between that and a cloud.
     */
    private fun holds(g: Ground, eye: P3, tent: P3, was: Stand, asks: Asks): Boolean {
        val f = was.foot; val d = hypot(f, eye); val hop = hypot(mark(asks, was), tent); if (d < CLOSE - 0.02f || d > FAR + 0.04f || eye.y - f.y !in HIGH - 0.02f..LOW_HAND + 0.02f) return false
        return when (was.on) {
            Base.Top -> hop <= LEAVES + 0.05f && tent.y > f.y - UP - 0.03f && g.cover(f.x, f.z, f.y, was.yaw, WIDE, DEEP) > ENOUGH - 0.15f
            Base.Wall -> hop <= 0.05f + KEEPS / FAR_HOP && abs(tent.y - f.y) < DOWN_WALL
            else -> false
        }
    }
    /** How far over or under a wall camp's foot a hand still means it. */
    private const val DOWN_WALL = 0.40f

    /** The height of a cloud's or a wall's foot under the eye for a hand that holds the tent [tent]. */
    private fun below(asks: Asks, eye: P3, tent: P3, reached: Boolean, on: Base) = if (reached) (eye.y - tent.y + raft(on)).coerceIn(asks.under, asks.low) else asks.under
    /** As it was but for a trifle: worth something, so that a trembling hand does not turn the mountain to and fro. */
    private fun stay(was: Stand?, on: Base, x: Float, y: Float, z: Float, yaw: Float) =
        if (was != null && was.on == on && abs(was.foot.y - y) < 0.05f && hypot(was.foot.x - x, was.foot.z - z) < 0.04f && abs(sin((was.yaw - yaw) / 2)) < 0.04f) 0.06f else 0f

    /** Under the tent, however high it is held; else ahead of it; and a top it was over just now is left only by [LEAVES]. */
    private fun onTop(g: Ground, eye: P3, tent: P3, reached: Boolean, was: Stand?, asks: Asks): Pick? {
        val on = was?.takeIf { it.on == Base.Top }
        onTop(g, eye, tent, reached, was, asks, HOPS, 0f, on)?.let { return it }
        return onTop(g, eye, tent, reached, was, asks, if (on != null) AROUND else AHEAD, atan2(tent.x - eye.x, tent.z - eye.z), on)
    }

    /** [hops]: pairs, to the side and on, from the tent; turned by [way]. [on]: the top it was offered on until now. */
    private fun onTop(g: Ground, eye: P3, tent: P3, reached: Boolean, was: Stand?, asks: Asks, hops: FloatArray, way: Float, on: Stand?): Pick? {
        val mean = FloatArray(1); val found = ArrayList<Pick>(); val w = Way(); val sw = sin(way); val cw = cos(way)
        for (i in 0 until hops.size / 2) for (turn in TURNS) {
            val ax = cw * hops[i * 2] + sw * hops[i * 2 + 1]; val az = cw * hops[i * 2 + 1] - sw * hops[i * 2]; if (!w.of(asks, eye, tent.x + ax, tent.z + az, turn)) continue
            if (w.d < NEAR - 0.02f && fit(asks, w.d, turn, asks.under) > NOT) continue
            g.eachLevel(w.x, w.z) { y ->
                val drop = tent.y - y
                // Cheap first: only what could still be the best is looked at closely below.
                if (drop > -UP && eye.y - y in HIGH..(if (reached && (drop < 0.25f || on != null && abs(on.foot.y - y) < SAME_TOP)) LOW_HAND else LOW))
                    found += Pick(Stand(P3(w.x, y, w.z), w.yaw, Base.Top), hypot(ax, az) * TOP_HOP + abs(drop) * 0.3f + fit(asks, w.d, turn, eye.y - y).let { if (it > NOT) it - NOT else it } - stay(was, Base.Top, w.x, y, w.z, w.yaw), "")
            }
        }
        found.sortBy { it.cost }
        var best: Pick? = null; var tried = 0
        for (p in found) {
            if (++tried > (if (hops === HOPS) 90 else 40) || (best != null && p.cost > best.cost)) break
            val f = p.stand.foot; val t = top(g, eye, f.x, f.z, f.y, p.stand.yaw, LOW_HAND, mean, asks.under) ?: continue
            val c = clear(g, t) ?: continue; val m = mark(asks, t.stand)
            val cost = p.cost + 0.25f * (c.cost - t.bare * 0.6f) + 0.8f * t.bare + (if (g.level(m.x, m.z, t.stand.foot.y, SAME_TOP).isNaN()) 0.25f else 0f)
            if (best == null || cost < best.cost) best = Pick(c.stand, cost, c.why)
        }
        return best
    }

    private fun atWall(g: Ground, eye: P3, tent: P3, reached: Boolean, asks: Asks): Pick? {
        var best: Pick? = null; val under = below(asks, eye, tent, reached, Base.Wall)
        for (f in g.faces) {
            val rx = tent.x - g.ex; val rz = tent.z - g.ez; val gap = f.away + rx * f.nx + rz * f.nz; val u = rx * f.nz - rz * f.nx
            if (abs(gap - BACK - asks.z) > (if (reached) HOP else TO_WALL) || u < f.u0 - 0.15f || u > f.u1 + 0.15f) continue
            val c = wall(g, f, eye, u - asks.x, under)?.let { clear(g, it) } ?: continue
            val m = mark(asks, c.stand); val hop = hypot(m, tent); if (hop > (if (reached) HOP else TO_WALL)) continue
            // Its turn is the wall's: a hand that would not get to every ledge there is better served by a cloud.
            val s = c.stand; if (reached && fit(asks, hypot(s.foot, eye), (facing(eye, s.foot.x, s.foot.z) - s.yaw).let { atan2(sin(it), cos(it)) }, under) > NOT) continue
            val cost = c.cost + hop; if (best == null || cost < best.cost) best = Pick(c.stand, cost, c.why)
        }
        return best
    }

    private fun inAir(g: Ground?, eye: P3, tent: P3, reached: Boolean, was: Stand?, asks: Asks): Pick? {
        var dx = tent.x - eye.x; var dz = tent.z - eye.z; val d = hypot(dx, dz)
        if (d < 0.05f) { dx = 0f; dz = -1f } else { dx /= d; dz /= d }
        val under = below(asks, eye, tent, reached, Base.Cloud); val w = Way(); var best: Pick? = null
        // Over a table that has no room for it, not on a cloud under that table either: no hand gets there.
        if (reached && g != null) g.eachLevel(tent.x, tent.z) { y -> if (y < tent.y + 0.02f && y > eye.y - under + Bank.CAMP + 0.03f) return null }
        // Nearer to the player or further off, by a hop at most; without a hand there as far as it takes.
        for (i in 0..(if (reached) 10 else 50)) {
            val more = (if (i % 2 == 0) -1 else 1) * ((i + 1) / 2) * 0.03f; if (d + more < 0.05f) continue
            if (best != null && abs(more) * FAR_HOP > best.cost - CLOUD) break
            for (turn in TURNS) {
                if (!w.of(asks, eye, eye.x + dx * (d + more), eye.z + dz * (d + more), turn)) continue
                val c = abs(more) * FAR_HOP + fit(asks, w.d, turn, under) - stay(was, Base.Cloud, w.x, eye.y - under, w.z, w.yaw)
                if (c > NOT / 2 || (best != null && c > best.cost - CLOUD)) continue
                var y = eye.y - under
                if (g != null) { val up = lift(g, w.x, y, w.z, w.yaw); if (up > 0f) { if (up > LIFTS || lift(g, w.x, y + up + 0.001f, w.z, w.yaw) > 0f) continue; y += up + 0.001f } }
                val more1 = c + (y - eye.y + under) * 4f; val p = cloud(g, eye, w.x, w.z, y, more1, w.yaw); if (reached && p.cost - CLOUD - more1 > 4f * THROUGH) continue; if (best == null || p.cost < best.cost) best = p
            }
        }
        if (best != null || reached) return best
        val far = min(d, WELL).coerceAtLeast(NEAR); val p = free(g, eye, eye.x + dx * far, eye.z + dz * far, eye.y - under, 1f)
        // Only looked at, and full of things right there: wherever there is room.
        return if (p.cost - CLOUD < 20f) p else suggest(g, eye, atan2(-dx, -dz), asks)
    }
    /** A cloud with more than this of its room taken stands in a table or a cupboard: not offered to a hand. */
    private const val THROUGH = 0.10f
    /** What a metre of hop costs: 5 cm as much as a turn of 30 degrees. */
    private const val FAR_HOP = 8f
    /** How much better a wall must be than the cloud offered until now, or a cloud than the wall: 4 cm of hop. */
    private const val KEEPS = 0.32f
    /** On a real top a little more: rather some of it over an edge, the snow spills over that, than elsewhere on the table. */
    private const val TOP_HOP = 10f

    /** The last answer again when the new one is the same place but for a centimetre: the footprint does not shiver. */
    private fun keep(p: Pick, was: Stand?): Pick =
        if (was != null && was.on == p.stand.on && was.foot.to(p.stand.foot) < 0.012f) Pick(was, p.cost, p.why) else p
}
