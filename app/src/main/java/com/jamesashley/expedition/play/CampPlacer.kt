package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Face
import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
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
import kotlin.math.tan

/**
 * The folded tent in the hand: it waits in front of the player; pinched at the fingers, or by looking at it and pinching
 * (the hand's own pinch, or the system's when no hand is seen), it is carried, and let go it puts the mountain where [offer]
 * showed it. Or it rides on an open palm held under it ([palm]) until that is lowered to the place and stays, or is turned over
 * or closed there; turned away in mid-air it goes back to where it waited. Also picks the mountain up again ([lift]). Reads the hands, the eyes and the system's pinch from [ctx] itself.
 * Not to be updated while the game is held, so nothing is placed while the player is away. [level]: the expedition to be
 * climbed; its tallest goal says how high a cloud or a wall carries the mountain ([Camps.under]).
 */
class CampPlacer(private val ctx: SceneContext, private val room: RoomSurfaces, level: Level? = null) {
    private val under = Camps.under(level)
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
    /** Where the mountain would stand if the tent were let go now; null for a frame or two after the tent appears. */
    var offer: Stand? = null
        private set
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
    private class Answer(val turn: Int, val stand: Stand)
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
    fun reset() { turn++; held = false; hot = false; placed = null; offer = null; home = null; past.clear(); hand = -1; stale.fill(true); seenPinch = ctx.pinch.count; astray = 0f; met = 0f; under0.fill(0f); showPalm = null }

    fun update(dt: Float) {
        if (placed != null) return
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        // Held a while (the menu, or away): a pinch from before does not count, and what was carried stays where it is.
        if (ctx.time - last > 0.15f) { stale.fill(true); seenPinch = ctx.pinch.count; if (palm != null) back("the game was held") else if (held) drop("the game was held") }
        last = ctx.time
        for (k in 0..1) reads[k].update(ctx.poses[k], dt)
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
            if (a.turn == turn) { offer = a.stand; if (a.stand.on != told) { told = a.stand.on; Log.i(Kit.TAG, "camp: would stand on ${say(a.stand)} (${room.source})") } }
        }
        // In a full room the best place takes some milliseconds to find, up to 25 times a second: on a worker, shown a frame or two later.
        if (!asking && (asked != turn || g !== askedOf || (askIn <= 0f && askedAt.to(tent) > 0.004f))) {
            asked = turn; askedOf = g; askedAt = tent; askIn = 0.04f; asking = true
            val at = tent; val reached = held && (by == By.Hand || by == By.Palm); val was = offer; val now = turn
            WORKER.execute { try { answer = Answer(now, Camps.near(g, eye, at, reached, was, under).stand) } catch (t: Throwable) { Log.w(Kit.TAG, "camp: no offer ($t)") } finally { asking = false } }
        }
        offer?.let { past.addLast(ctx.time to it); while (past.size > 1 && ctx.time - past.first().first > BEFORE) past.removeFirst() }
        keepSuggesting(eye, dt)
        said += dt
        if (said >= 1f) {
            said = 0f
            val f = ctx.pinches.withIndex().joinToString { (k, p) -> if (p == null) "hand $k none" else "hand $k ${if (p.closed) "closed" else "open"} %.2f m from the tent".format(at(p.point).to(tent)) }
            Log.i(Kit.TAG, "pose: tent %.2f %.2f %.2f ${if (held) "held by $by" else if (hot) "hot" else "waiting"}, $f, gaze %.1f deg off, offer ${offer?.let { say(it) }}${palms()}".format(tent.x, tent.y, tent.z, off(eye, look, tent)))
        }
    }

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
        val seen = off(eye, look, tent) <= LOOK
        hot = false
        for (k in 0..1) {
            val p = ctx.pinches[k] ?: continue
            val near = at(p.point).to(tent) <= HAND
            if (near || seen) { ctx.atThing[k] = true; hot = true }
            if (!p.closed || shut[k] || stale[k]) continue
            if (near || seen) { hand = k; take(if (near) By.Hand else By.Look, if (near) tent - at(p.point) else P3.ZERO); return }
            stale[k] = true
        }
        for (k in 0..1) {
            if (!(reads[k].on && beside(reads[k].at))) { under0[k] = 0f; continue }
            hot = true; under0[k] += dt
            if (under0[k] >= TAKES) { hand = k; under0.fill(0f); rode = 0f; calm = 0f; over = false; stay = reads[k].at; follow(k); take(By.Palm, tent - reads[k].at); return }
        }
        if (!ctx.handsLive && seen) hot = true
        val s = ctx.pinch
        if (s.down && s.count != seenPinch) {
            seenPinch = s.count
            if (s.key === KEY && ctx.pinches.none { it != null && it.closed }) { hand = -1; take(By.System, tent) }
        }
    }

    private fun take(how: By, from: P3) {
        held = true; hot = false; by = how; grip = from; lost = 0f; past.clear(); told = null; turn++
        Log.i(Kit.TAG, "camp: tent taken by $how")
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
        over = offer?.let { low(it, r.at) } == true
        // Still: within a hand's tremble of one spot, not by its speed, which a tremor has too.
        if (!over || rode < RIDES || r.at.to(stay) > TREMBLE) { stay = r.at; calm = 0f } else calm += dt
        if (calm >= SETTLE) letGo()
    }

    private fun follow(k: Int) { val f = ctx.poses[k].forward; ride.hand = k; ride.at = reads[k].at; ride.normal = reads[k].normal; ride.ahead = P3(f.x, f.y, f.z) }

    /** Under or beside the tent: within [PALM], and a little lower still counts. */
    private fun beside(p: P3): Boolean { val d = p - tent; return P3(d.x, max(0f, abs(d.y + 0.03f) - 0.04f), d.z).len() <= PALM }

    /** The palm at [p] is low over the place the mountain would take: above its foot or just before it. A cloud has nothing under it to stop the hand. */
    private fun low(s: Stand, p: P3): Boolean {
        val dx = p.x - s.foot.x; val dz = p.z - s.foot.z; val c = cos(s.yaw); val n = sin(s.yaw); val up = p.y - s.foot.y
        return abs(c * dx - n * dz) <= 0.45f && (n * dx + c * dz) in -0.25f..(0.25f + BEFORE_IT) && up <= OVER && up >= (if (s.on == Base.Top) -0.05f else -0.25f)
    }

    /** From the palm back to where they waited: nothing is placed. */
    private fun back(why: String) { held = false; astray = 0f; stale[hand] = true; past.clear(); turn++; Log.i(Kit.TAG, "camp: they float back to where they waited, $why") }

    private fun palms() = reads.withIndex().joinToString("") { (k, r) -> if (!ctx.poses[k].tracked) "" else ", palm $k ${if (r.on) "OPEN" else "no"} open %.2f level %.2f, %.2f m from the tent%s".format(r.open, r.level, r.at.to(tent),
        offer?.let { ", %.2f over the place".format(r.at.y - it.foot.y) } ?: "") } + (if (palm != null) ", rides %.1f s, still %.1f s, ${if (over) "low over the place" else "not over the place"}".format(rode, calm) else "")

    private fun letGo() {
        held = false
        val s = past.firstOrNull()?.second ?: Camps.near(room.ground, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), tent, by == By.Hand || by == By.Palm, offer, under).stand
        placed = s; offer = s
        Log.i(Kit.TAG, "camp: placed on ${say(s)}, by $by, foot %.2f under the eye, %.2f m away, the room from ${room.source}".format(ctx.eye.y - s.foot.y, hypot(s.foot.x - ctx.eye.x, s.foot.z - ctx.eye.z)))
    }

    /** Not let go but lost: the tent waits where it is, nothing is placed. */
    private fun drop(why: String) { held = false; home = tent; astray = 0f; if (hand >= 0) stale[hand] = true; past.clear(); Log.i(Kit.TAG, "camp: tent left waiting, $why") }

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
        Thread { try { best = Best(Camps.suggest(g, eye, yaw, under), g, eye, yaw) } catch (t: Throwable) { Log.w(Kit.TAG, "camp: no suggestion ($t)") } finally { busy = false } }
            .apply { priority = Thread.MIN_PRIORITY; name = "camp" }.start()
    }

    /** The best place without asking: for autoplay, Restart and impatient players. Ready at once while [update] is called; else some milliseconds. */
    fun suggest(): Stand {
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val g = room.ground
        val b = best?.takeIf { it.fits(g, eye, ctx.yaw) } ?: run {
            val t0 = System.nanoTime()
            Best(Camps.suggest(g, eye, ctx.yaw, under), g, eye, ctx.yaw).also { best = it; Log.i(Kit.TAG, "camp: suggestion made on the spot in %.1f ms".format((System.nanoTime() - t0) / 1e6)) }
        }
        Log.i(Kit.TAG, "camp: suggests ${b.pick} (${room.source})")
        return b.pick.stand
    }

    /** Puts the mountain on [stand] without a hand: for [suggest]. */
    fun place(stand: Stand) { held = false; offer = stand; placed = stand; Log.i(Kit.TAG, "camp: placed on ${say(stand)}, by suggestion") }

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
        const val HAND = 0.12f; const val LOOK = 9f; const val BALL = 0.09f
        /** An open palm: how far from the tent it may be (metres) and for how long (seconds) until it takes it; how near one must be for the tent to come down to it. */
        const val PALM = 0.12f; const val TAKES = 0.3f; const val LEAN = 0.35f
        /** The tent waits and comes this far over a palm, metres. */
        const val REST = 0.06f
        /** Set down: this low over the place, this far before the foot's edge, within this much tremble (metres) for this long; not before they have ridden so long (seconds). */
        const val OVER = 0.15f; const val BEFORE_IT = 0.08f; const val TREMBLE = 0.035f; const val SETTLE = 0.5f; const val RIDES = 1.2f
        /** Seconds a lost palm keeps them in the air; and what a hand seen again has to read as open once more. */
        const val PALM_GRACE = 0.8f; const val BACK_OPEN = 0.4f
        /** Seconds a lost hand keeps the tent; how far a look carries it; how long before the opening the offer counts. */
        const val GRACE = 0.5f; const val FAR = 1.7f; const val BEFORE = 0.12f
        internal fun say(s: Stand) = "${s.on} at %.2f %.2f %.2f turned %.0f deg".format(s.foot.x, s.foot.y, s.foot.z, Math.toDegrees(s.yaw.toDouble()))
    }
}

/**
 * Where a mountain can stand, as arithmetic on a [Ground]: no SDK, no state. The foot is 0.9 x 0.5 m; what is wanted is
 * its ledges (0.05 to 0.60 m up) between 0.40 m under the eye and 0.15 m over it, in reach, and facing the player.
 */
internal object Camps {
    /** The less [cost] the better; [why] says what it is made of. */
    class Pick(val stand: Stand, val cost: Float, val why: String) {
        override fun toString() = CampPlacer.say(stand) + " (cost %.2f: ".format(cost) + why + ")"
    }

    /**
     * How far under the eye the foot of [level]'s mountain should be: its highest goal ends [SEEN] under the eye, so that nobody up
     * there is behind the rim. On a real top the top decides instead, but of two tops the one nearer to this is suggested.
     */
    fun under(level: Level?): Float {
        val goals = level?.legs?.mapTo(HashSet()) { it.goal } ?: return IDEAL
        return ((level.ledges.filter { it.key in goals }.maxOfOrNull { it.at.y } ?: 0f) + SEEN).coerceIn(IDEAL, DEEPEST)
    }
    /** [stand] for another expedition's mountain: a cloud and a wall take the height that one wants, a real top stays. */
    fun fit(stand: Stand, eye: P3, level: Level?): Stand = if (stand.on == Base.Top) stand else Stand(P3(stand.foot.x, eye.y - under(level), stand.foot.z), stand.yaw, stand.on)
    const val SEEN = 0.03f; const val DEEPEST = 0.72f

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
    /** How far a let-go tent looks for a surface: aside, down, up. */
    const val ASIDE = 0.25f; const val DOWN = 0.40f; const val UP = 0.12f; const val TO_WALL = 0.30f
    /** From here on an arm counts as held out, and how much further on is looked at then. */
    const val HELD_OUT = 0.45f; private val BEYOND = floatArrayOf(0.20f, 0.40f)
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
    private fun top(g: Ground, eye: P3, x: Float, z: Float, y: Float, low: Float, mean: FloatArray, under: Float): Pick? {
        val below = eye.y - y; if (below > low || below < HIGH) return null
        val d = hypot(x - eye.x, z - eye.z); if (d < NEAR - 0.02f || d > FAR + 0.02f) return null
        val yaw = facing(eye, x, z)
        for (s in SHIFTS) {
            // The surface may lie a little to the front or the back of the middle: the rock overhangs the rest.
            if (g.cover(x + sin(yaw) * s, z + cos(yaw) * s, y, yaw, WIDE, DEEP, mean) < ENOUGH) continue
            val h = mean[0]; val all = g.cover(x, z, h, yaw, 0.84f, 0.44f)
            return Pick(Stand(P3(x, h, z), yaw, Base.Top), height(eye.y - h, under) + distance(d) + (1f - all) * 0.6f + abs(s), "%.2f under the eye, %.2f away, %.0f%% of the foot on it".format(eye.y - h, d, all * 100))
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

    private fun clear(g: Ground, p: Pick): Pick? {
        val s = p.stand; val c = crowd(g, s.foot.x, s.foot.y, s.foot.z, s.yaw)
        if (c > (if (s.on == Base.Wall) CROWDED_WALL else CROWDED)) return null
        // The rock of a wall camp goes on under its foot: a desk or a sideboard there would have it stick through.
        if (s.on == Base.Wall && g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.30f, 0.30f, -HANGS, 0.09f, -0.15f, 0.12f) > CROWDED_WALL) return null
        // The front half is where the hands go: a monitor behind the rock does no harm, one before it does.
        val f = g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.36f, 0.36f, 0.09f, 0.54f, 0.04f, 0.32f)
        return if (f > FRONT) null else Pick(s, p.cost + 2f * c + 8f * f, p.why + ", %.0f%% taken, %.0f%% of the front".format(c * 100, f * 100))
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

    private fun cloud(g: Ground?, eye: P3, x: Float, z: Float, y: Float, more: Float): Pick {
        val yaw = facing(eye, x, z); val c = if (g == null) 0f else g.filled(x, y, z, yaw, -0.36f, 0.36f, -0.06f, 0.54f, -0.2f, 0.25f)
        return Pick(Stand(P3(x, y, z), yaw, Base.Cloud), CLOUD + more + 4f * c, "%.2f under the eye, %.0f%% taken".format(eye.y - y, c * 100))
    }

    /** The best place for a player with the eye at [eye] facing [yaw]; [g] null: nothing real is known. */
    fun suggest(g: Ground?, eye: P3, yaw: Float, under: Float = IDEAL): Pick {
        val found = ArrayList<Pick>()
        if (g != null) {
            val mean = FloatArray(1)
            for (i in -7..7) {
                val a = yaw + i * (PI / 18).toFloat(); val turn = abs(i) * 0.09f
                var d = NEAR
                while (d <= FAR + 0.001f) {
                    val x = eye.x - sin(a) * d; val z = eye.z - cos(a) * d
                    g.eachLevel(x, z) { y -> top(g, eye, x, z, y, LOW, mean, under)?.let { found += Pick(it.stand, it.cost + turn, it.why) } }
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
            val a = yaw + k * 0.25f; val p = cloud(g, eye, eye.x - sin(a) * d, eye.z - cos(a) * d, eye.y - under, abs(k) * 0.12f + distance(d))
            if (best == null || p.cost < best.cost - 1e-4f) best = p
        }
        return best!!
    }

    /**
     * Where the mountain would stand for a tent held at [tent]: the nearest top, a wall close by, or a cloud right there. The hand chooses where a
     * cloud or a wall carries it, [under] how high.
     * [reached]: the hand itself is there, so a low surface it has come down to is in reach. [was]: the last answer, kept
     * unless another is clearly better. An arm held out that finds nothing there means what lies beyond the hand: an arm is shorter
     * than the way to many a table, so that is looked at before a cloud is offered.
     */
    fun near(g: Ground?, eye: P3, tent: P3, reached: Boolean, was: Stand? = null, under: Float = IDEAL): Pick {
        // Held too near or too far, the mountain stands as near to it as it may.
        var dx = tent.x - eye.x; var dz = tent.z - eye.z; val d = hypot(dx, dz)
        if (d < 0.05f) { dx = 0f; dz = -0.05f }
        val k = d.coerceIn(NEAR + 0.01f, FAR) / max(d, 0.05f); val wx = eye.x + dx * k; val wz = eye.z + dz * k
        if (g != null) {
            real(g, eye, tent, wx, wz, d, reached, was, under)?.let { return it }
            if (reached && d > HELD_OUT) for (more in BEYOND) {
                val out = d + more; if (out > FAR) break
                val x = eye.x + dx / d * out; val z = eye.z + dz / d * out
                real(g, eye, P3(x, tent.y, z), x, z, out, false, was, under)?.let { return it }
            }
        }
        return keep(cloud(g, eye, wx, wz, eye.y - under, 0f), was)
    }

    /** The nearest top or a wall for a tent at [tent], [d] from the eye, that puts the mountain at [wx], [wz]; null when there is neither. */
    private fun real(g: Ground, eye: P3, tent: P3, wx: Float, wz: Float, d: Float, reached: Boolean, was: Stand?, under: Float): Pick? {
        val mean = FloatArray(1); val found = ArrayList<Pick>()
        // Held far off, a tent means the place it is at, not one an arm nearer.
        val far = max(0f, d - FAR)
        if (far < 0.3f) {
            for (j in -5..5) for (i in -5..5) {
                val ax = i * ASIDE / 5; val az = j * ASIDE / 5; val aside = hypot(ax, az); if (aside > ASIDE + 0.001f) continue
                val x = wx + ax; val z = wz + az
                g.eachLevel(x, z) { y ->
                    val drop = tent.y - y
                    if (drop < DOWN && drop > -UP) {
                        val low = if (reached && drop < 0.25f) LOW_HAND else LOW
                        if (eye.y - y in HIGH..low) {
                            // Cheap first: only what could still be the best is looked at closely below.
                            found += Pick(Stand(P3(x, y, z), 0f, Base.Top), aside + abs(drop) * 0.3f, "")
                        }
                    }
                }
            }
            found.sortBy { it.cost }
        }
        var best: Pick? = null; var tried = 0
        for (p in found) {
            if (++tried > 40 || (best != null && p.cost > best.cost)) break
            val f = p.stand.foot; val t = top(g, eye, f.x, f.z, f.y, LOW_HAND, mean, under) ?: continue
            val c = clear(g, t) ?: continue
            val stay = if (was != null && was.on == Base.Top && abs(was.foot.y - f.y) < 0.05f && hypot(was.foot.x - f.x, was.foot.z - f.z) < 0.03f) 0.03f else 0f
            val cost = p.cost + 0.25f * t.cost - stay; if (best == null || cost < best.cost) best = Pick(c.stand, cost, c.why)
        }
        best?.let { return keep(it, was) }
        for (f in g.faces) {
            val rx = tent.x - g.ex; val rz = tent.z - g.ez; val gap = f.away + rx * f.nx + rz * f.nz; val u = rx * f.nz - rz * f.nx
            if (gap > BACK + TO_WALL || u < f.u0 - 0.15f || u > f.u1 + 0.15f) continue
            val c = wall(g, f, eye, u, under)?.let { clear(g, it) } ?: continue
            val cost = c.cost + abs(gap); if (best == null || cost < best!!.cost) best = Pick(c.stand, cost, c.why)
        }
        return best?.let { keep(it, was) }
    }

    /** The last answer again when the new one is the same place but for a centimetre: the footprint does not shiver. */
    private fun keep(p: Pick, was: Stand?): Pick =
        if (was != null && was.on == p.stand.on && was.foot.to(p.stand.foot) < 0.012f) Pick(was, p.cost, p.why) else p
}
