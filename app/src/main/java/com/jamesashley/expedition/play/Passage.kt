package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.audio.Wayfare
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.ui.Say
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot

/** What [Passage] needs of the game. */
internal interface Voyage {
    val ctx: SceneContext
    /** Where the ways are reckoned: one thread, not the main one. */ val planner: CoroutineDispatcher
    val room: Furniture?; val flags: List<Flag>
    /** Goes up when a flag has come or gone. */ val version: Int
    /** The player cannot, or will not, get up. */ val seated: Boolean
    /** The expedition the trip is at, the one after it, and where the mountain stands. */
    val now: Int; val after: Int; var stand: Stand?
    /** No crossings: flag file `nocross`. */ val plain: Boolean
    /** A mountain is being climbed or has been; false in every other chapter. */ val climbing: Boolean
    /** The mountain of expedition [e], thought up if it must be. */ suspend fun level(e: Int): Level
    /** Begins what does not hang on the place; and all of it. */ fun ahead(e: Int, on: Base); fun prepare(e: Int, stand: Stand)
    /** The player has never tied this rope: the hand of light shows it. And: they have now. */ val teaches: Boolean; fun crossed()
    fun say(line: String?, at: P3?); fun hear(dt: Float, way: Wayfare, fresh: Boolean)
}

/**
 * The way from one mountain to the next, across the room (design/across-the-room.md, 2): [Crossing] with the player's hands and look, its flag, rope, words,
 * sounds and the six on it, and the change of mountain under it. Belongs to the game and not to a chapter, for it begins while one mountain stands and ends when
 * the next one has risen: [summit] in the frame of the result, [reached] a little later, [begin] when the player goes on, [draw] every frame, [landed] before the next mountain appears, [risen] when
 * it does, [end] when something else is wanted. Main thread. Flag file `nocross`: none of it, the mountains change on one place.
 */
internal class Passage(private val the: Voyage, private val sight: PassageSight) {
    private val ctx get() = the.ctx

    /** The rope is out: from the player's word to go on until the next mountain has risen. */
    val on get() = rope != null
    /** The rope across the room now, or null. For the autoplayer. */
    val crossing get() = rope
    /** The rope's end, and the flag it is to be tied to. */
    val end get() = rope?.let { P3(it.ex, it.ey, it.ez) } ?: P3.ZERO
    val goal get() = rope?.way?.end ?: P3.ZERO

    private var rope: Crossing? = null
    /** The mountain they are on: which summit it is, counted; where the rope begins there; its foot. */
    private var summit = 0; private var of = 0; private var open = false; private var from = P3.ZERO; private var foot = P3.ZERO
    /** The flag they came from last, so that they do not go back at once. */
    private var before: Flag? = null
    private var sink: (() -> Unit)? = null; private var sunk = false; private var fitted = false; private var ups = false
    private var there: CompletableDeferred<Unit>? = null
    private var landedAt = -1f; private var t = 0f; private var last = 0f; private var cord = 1f; private var gone = 0f; private var seen = -1; private var finding = false
    private var said = false; private var told = 0f; private var fresh = true; private var phase = Crossing.Phase.Waits
    private val did = Doing()
    /** The dots of light from the rope's end to the flag; and the flag's own call, until it has been seen. */
    internal val trail = Trail(); private var called = 0f; private var calls = false; private var saw = false
    /** The player has gone on from this summit: what [reached] would begin is made already. In Free Climb the number of the expedition does not tell. */
    private var away = false

    // ---- Before it.

    /** The summit [top] is reached, a ledge of the mountain that stands: from here the rope would go. Costs nothing. */
    fun summit(top: P3) { open = false; if (the.plain) return; foot = the.stand?.foot ?: return; from = top + P3(0f, OVER, 0f); open = true; near = true; away = false; summit++; of = the.now }
    /** While they cheer: chooses where the next mountain can stand and has it made ready but for its place. False when there is nowhere else to go. */
    suspend fun reached(): Boolean {
        if (!open) return false; if (the.now != of || away) return true; val e = the.after; val w = pick(e) ?: return false
        // The player has gone on already: [begin] does the rest.
        if (the.now != of || !open || away) return true
        Log.i(Kit.TAG, "crossing: expedition $e can stand on flag ${w.flag.number}, ${w.flag.piece.said(P3(ctx.eye.x, ctx.eye.y, ctx.eye.z))}")
        the.ahead(e, w.stand.on); return sight.build()
    }

    /** One search and what it was asked for: with the same question it is joined, not begun again. */
    private class Thought(val hunt: Hunt, val level: Level, val room: Furniture, val from: P3, val foot: P3, val eye: P3, val sits: Boolean, val job: kotlinx.coroutines.Deferred<Way?>) {
        fun fits(l: Level, r: Furniture, a: P3, f: P3, e: P3, s: Boolean) = level === l && room === r && from.to(a) < 0.02f && foot.to(f) < 0.02f && eye.to(e) < MOVED && sits == s
    }
    private var thought: Thought? = null
    /** The search that somebody waits for now; a new one stops it. */
    private var hunt: Hunt? = null
    /** The last rope of a mountain is tied or its summit reached: the room is worth looking at again. */
    var near = false; private set

    /** The last rope toward the summit [top] is tied: a slow machine begins to look for the next place now, some ten seconds before anybody asks. */
    fun soon(top: P3) {
        if (the.plain || rope != null) return; near = true; val f = the.stand?.foot ?: return; val e = the.after; val id = the.now
        ctx.scope.launch { val l = the.level(e); if (rope == null && near && the.now == id) think(l, top + P3(0f, OVER, 0f), f) }
    }
    /** Asks for the next place from the summit's coil at [a], over the mountain at [f], and stops what was asked before. Null: no room is known. */
    private fun think(level: Level, a: P3, f: P3): Thought? {
        // Always the room that was read last: nobody waits here for one that is still being read.
        val room = the.room ?: return null; val flags = the.flags.toList(); val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z); val sits = the.seated; val b = before
        hunt?.stop(); val h = Hunt(); hunt = h
        val d = ctx.scope.async(the.planner) { runCatching { Ways.pick(room, flags, a, f, b, eye, look, sits, Camps.Asks(level), h) }.onFailure { Log.w(Kit.TAG, "crossing: no way reckoned ($it)") }.getOrNull() }
        return Thought(h, level, room, a, f, eye, sits, d).also { thought = it }
    }

    private suspend fun pick(e: Int): Way? {
        val level = the.level(e); val room = the.room ?: return null; val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val t0 = System.nanoTime()
        val was = thought?.takeIf { it.fits(level, room, from, foot, eye, the.seated) }
        // Found before: asked once more for where the player looks now, but only for a moment. Still being thought: joined.
        val early = was?.hunt?.takeIf { it.over }?.best; val joined = was != null && !was.hunt.over && !was.hunt.stopped && !was.job.isCompleted
        val th = (if (joined) was else think(level, from, foot)) ?: return early; val h = th.hunt; val d = th.job
        withTimeoutOrNull(if (early != null) MOMENT else LONGEST_THOUGHT) { d.join() }
        // Time is up: the best way so far. None yet is not none at all: then it is worth waiting longer.
        if (!d.isCompleted && h.best == null && early == null) { Log.i(Kit.TAG, "crossing: not finished after $LONGEST_THOUGHT ms, waits on: it waited %.0f ms for its thread and has thought for %.0f".format(h.waited, h.thought)); withTimeoutOrNull(PATIENCE) { while (!d.isCompleted && h.best == null) delay(30) } }
        val done = h.over; val w = if (done) h.best else early ?: h.best; if (!done) h.stop(); for (n in h.notes()) Log.i(Kit.TAG, "crossing: $n")
        Log.i(Kit.TAG, "crossing: ${if (w == null) (if (done) "no other place for expedition $e, all tried" else if (h.ended > 0L) "BROKEN OFF for expedition $e" else "NOT FINISHED for expedition $e") else (if (done) "" else if (early != null) "found before: " else "the best so far: ") + "flag ${w.flag.number}, rope %.2f m%s".format(w.length, if (w.peg != null) " over a peg" else "")}, of ${the.flags.size} flags, ${if (th.sits) "from the chair" else "on foot"}${if (w != null && !Ways.reaches(w.stand, eye)) ", to walk over to" else ""}; waited for %.0f ms${if (joined) ", begun %.1f s before".format((t0 - h.asked) / 1e9) else ""}; the search: %.0f ms until its thread began, then %.0f".format((System.nanoTime() - t0) / 1e6, h.waited, h.thought))
        return w
    }

    // ---- The crossing.

    /**
     * The player goes on; the trip is already at the next expedition. [sink]: lets the old mountain go and the next chapter begin, called once, when all six are
     * across and the trip stands at the new place. False: no crossing, nothing has changed.
     */
    suspend fun begin(sink: () -> Unit): Boolean {
        if (!open || rope != null) return false; away = true; val at = summit; val e = the.now; if (!sight.build()) return false
        val level = the.level(e); val w = pick(e) ?: return false; if (!open || summit != at || the.now != e || !the.climbing) return false
        the.ahead(e, w.stand.on); sight.begin(level)
        this.sink = sink; rope = Crossing(w).also { it.taught = !the.teaches }; sunk = false; fitted = false; ups = false; there = CompletableDeferred(); landedAt = -1f; t = 0f; cord = 1f; gone = 0f; seen = the.version; said = false; fresh = true; phase = Crossing.Phase.Waits; last = ctx.time; trail.begin(); called = CALLS - FIRST_CALL; saw = false; sight.leave()
        Log.i(Kit.TAG, "crossing: the rope waits at the summit, for flag ${w.flag.number} %s, %.2f m".format("at %.2f %.2f %.2f".format(w.end.x, w.end.y, w.end.z), w.length)); return true
    }

    /** Every frame of the game that is not held, also while no chapter is alive. */
    fun draw(dt: Float) {
        val c = rope ?: run { sight.rest(); return }; t += dt
        if (ctx.time - last > PAUSED) c.hold(); last = ctx.time
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        if (c.phase < Crossing.Phase.Flies) { hands(c); lost(c) }
        c.step(dt, eye, look, did)
        if (c.taken) Log.i(Kit.TAG, "crossing: the rope's end is taken by ${c.by} after %.1f s".format(t))
        if (c.missed) Log.i(Kit.TAG, "crossing: let go elsewhere, it springs back")
        if (c.tied) tied(c, eye)
        if (c.phase != phase) { phase = c.phase; Log.i(Kit.TAG, "crossing: ${phase.name.lowercase()} at %.1f s".format(t)) }
        if (c.landed >= 0) Log.i(Kit.TAG, "crossing: number ${c.landed + 1} is across at %.1f s".format(t))
        if (c.across && landedAt < 0f) landedAt = t
        if (c.across && fitted && !sunk) { sunk = true; the.stand = c.way.stand; Log.i(Kit.TAG, "crossing: all across, the old mountain sinks"); sink?.invoke(); sink = null }
        if (c.done) there?.complete(Unit)
        lead(dt, c, eye, look); if (ups) gone += dt; words(c); sight.draw(dt, c, sunk, if (ups) gone else -1f); the.hear(dt, way, fresh); fresh = false
        told += dt; if (told >= 1f) { told = 0f; if (c.phase < Crossing.Phase.Flies) note(c, eye, look) }
        if (ups) { if (gone > LEAVES) stop() }
        else if (landedAt >= 0f && t - landedAt > LATEST) { Log.w(Kit.TAG, "crossing: no mountain came"); stop() }
    }

    private fun hands(c: Crossing) {
        did.head = !ctx.lookFromEyes
        for (k in 0..1) { val p = ctx.pinches[k]; did.seen[k] = p != null; if (p == null) continue; did.closed[k] = p.closed; did.x[k] = p.point.x; did.y[k] = p.point.y; did.z[k] = p.point.z
            if (hypot(hypot(p.point.x - c.ex, p.point.y - c.ey), p.point.z - c.ez) < Across.TAKE * 1.5f) ctx.atThing[k] = true }
        did.closed[2] = ctx.pinch.down && ctx.pinch.key === END
        // Fingers that are seen tell of themselves; the system's word counts when they do not close.
        ctx.targets.put(END, c.ex, c.ey, c.ez, BALL)
    }

    /** A new room has taken the flag away: the next best place, last of all the one they are on. */
    private fun lost(c: Crossing) {
        if (finding || the.version == seen) return; seen = the.version; if (c.way.flag.number == Ways.BARE || the.flags.any { it === c.way.flag }) return
        finding = true; Log.i(Kit.TAG, "crossing: flag ${c.way.flag.number} is lost, another place is looked for")
        ctx.scope.launch {
            val w = pick(the.now); finding = false; if (rope !== c || c.phase >= Crossing.Phase.Flies) return@launch
            if (w != null) { c.replace(w); trail.begin(); saw = false; Log.i(Kit.TAG, "crossing: now for flag ${w.flag.number}") } else {
                Log.i(Kit.TAG, "crossing: no other place is left, the next mountain comes where this one stands"); val s = sink; stop()
                the.stand?.let { the.prepare(the.now, Camps.fit(it, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), the.level(the.now))) }; s?.invoke()
            }
        }
    }

    /** Tied: the mountain is fitted to where the player stands now, and made while the six slide. */
    private fun tied(c: Crossing, eye: P3) {
        if (c.by != Crossing.By.Six) the.crossed()
        Log.i(Kit.TAG, "crossing: tied by ${c.by} after %.1f s, the player %.2f m from the flag".format(t, hypot(eye.x - c.way.flag.at.x, eye.z - c.way.flag.at.z)))
        val id = the.now; val room = the.room; val was = c.way; val a = from; val f = foot
        ctx.scope.launch {
            val level = the.level(id)
            hunt?.stop(); val h = Hunt(); hunt = h; var over = room == null
            val w = if (room == null) null else withTimeoutOrNull(LONGEST_THOUGHT) { ctx.scope.async(the.planner) { runCatching { Ways.way(room, was.flag, a, f, eye, Camps.Asks(level), hunt = h) }.getOrNull() }.await().also { over = true } }
            h.stop(); if (w == null) Log.i(Kit.TAG, "crossing: the place stays as it was: " + if (over) h.why.ifEmpty { "no room is known" } else "not finished in $LONGEST_THOUGHT ms")
            if (rope !== c || the.now != id) return@launch
            val new = w != null && w.stand.foot.to(was.stand.foot) > SAME && c.settle(w)
            the.prepare(id, c.way.stand); fitted = true
            Log.i(Kit.TAG, "crossing: expedition $id will stand ${Place.said(c.way.stand)}${if (new) ", fitted to where the player is now" else ""}")
        }
    }

    /** Waits until the six are across and the old mountain has had time to sink; at once when no rope is out. For the next chapter, before its mountain appears. */
    suspend fun landed() { val w = there ?: return; if (withTimeoutOrNull(20_000L) { w.await() } == null) Log.w(Kit.TAG, "crossing: nobody landed") }
    /** The next mountain has been drawn for the first time: the flag goes, and the six go into the tent that comes up among them. */
    fun risen() {
        near = false; thought = null; val c = rope ?: return; if (ups) return; ups = true; before = here(foot)
        Log.i(Kit.TAG, "crossing: the mountain rises %.1f s after the last one landed".format(if (landedAt < 0f) 0f else t - landedAt))
        if (c.phase != Crossing.Phase.Done) Log.w(Kit.TAG, "crossing: it rises before they are across")
    }
    /** The flag of the mountain at [p]. */
    private fun here(p: P3): Flag? = the.flags.minByOrNull { hypot(it.at.x - p.x, it.at.z - p.z) }?.takeIf { hypot(it.at.x - p.x, it.at.z - p.z) < Across.APART }

    /** Something else is wanted, or it is over: all of it goes at once. */
    fun end() { if (rope != null) Log.i(Kit.TAG, "crossing: broken off"); stop() }
    private fun stop() { if (said) { said = false; the.say(null, null) }; hunt?.stop(); thought = null; near = false; rope = null; sink = null; there?.complete(Unit); there = null; open = false; sight.hide() }
    /** Frees everything. */
    fun close() { stop(); sight.close() }

    // ---- Said and heard.

    /** Nobody knows yet where the flag is, and mostly it is out of view: dots of light run there, and it calls, until it has been in view for a second. */
    private fun lead(dt: Float, c: Crossing, eye: P3, look: P3) {
        val w = c.way; val loose = c.phase < Crossing.Phase.Flies
        trail.step(dt, eye, look, P3(c.ex, c.ey, c.ez), P3(w.land.x, (w.land.y + w.end.y) / 2, w.land.z), loose); sight.lead(trail)
        if (trail.found && !saw) { saw = true; Log.i(Kit.TAG, "crossing: the flag has been in view for a second, %.1f s after the rope appeared".format(t)) }
        called += dt; calls = loose && !trail.found && called >= CALLS; if (calls) called = 0f
    }

    private fun words(c: Crossing) {
        val want = c.help; if (want == said) return; said = want
        the.say(if (want) Say.CARRY else null, if (want) P3(c.ex, c.ey, c.ez) else null); if (want) Log.i(Kit.TAG, "crossing: the hand of light shows it after %.1f s".format(t))
    }

    /** For the sounds; as the sound lane asks for it (decision log, 2026-12-25). */
    private val way = object : Wayfare {
        private val out = FloatArray(3)
        // One less for a frame: the flag then sounds as if it had just gone up, its knock, its note and two small voices, from where it stands.
        override val places get() = the.flags.size - (if (calls) 1 else 0)
        override val placeAt get() = rope?.way?.flag?.at
        // Not "looked": the whole row of notes would be heard after each call.
        override val looked get() = false
        override val ropeAt: P3? get() { val c = rope ?: return null; return if (c.phase == Crossing.Phase.Held || c.phase == Crossing.Phase.Back || c.phase == Crossing.Phase.Flies) P3(c.ex, c.ey, c.ez) else null }
        override val ropeLong get() = rope?.let { c -> hypot(hypot(c.ex - c.line[0], c.ey - c.line[1]), c.ez - c.line[2]) } ?: 0f
        override val tight get() = rope?.let { c -> (ropeLong / c.way.length).coerceIn(0f, 1f) } ?: 0f
        override val tied get() = rope?.let { it.phase >= Crossing.Phase.Slides } ?: false
        override fun slides(who: Int): P3? { val c = rope ?: return null; if (who >= Crossing.SIX) return null; val k = c.t(who); if (k <= 0f || k > 1f) return null; c.at(who, out); return P3(out[0], out[1], out[2]) }
    }

    /** What the distances and angles of the rope are tuned from in a headset session. */
    private fun note(c: Crossing, eye: P3, look: P3) {
        val g = c.way.end; val e = P3(c.ex, c.ey, c.ez)
        val by = (0..1).filter { did.seen[it] }.joinToString { k -> "hand $k ${if (did.closed[k]) "closed" else "open"} %.2f m from the end, %.2f m from the flag".format(P3(did.x[k], did.y[k], did.z[k]).to(e), P3(did.x[k], did.y[k], did.z[k]).to(g)) }
        Log.i(Kit.TAG, "pose: rope ${c.phase.name.lowercase()}${if (c.hot) ", over the flag" else ""}; look %.0f deg from the end, %.0f from the flag (${if (did.head) "head" else "eyes"}); ${by.ifEmpty { "no hand seen" }}".format(Tour.angle(eye, look, e), Tour.angle(eye, look, g)))
    }

    private companion object {
        /** The key of the rope's end for the system's look-and-pinch, and how large that is: nothing else can be taken now. */
        val END = Any(); const val BALL = 0.09f
        /** Metres over the summit's ledge: at the top of its flag. */ const val OVER = 0.12f
        /** A place nearer than this to the one chosen before is the same, metres. */ const val SAME = 0.03f
        /** So long a search may take before the best way so far is good enough; and so much longer when there is none yet, ms. */ const val LONGEST_THOUGHT = 1500L; const val PATIENCE = 6000L; /** For a look at whether a place found before is still the best, ms. */ const val MOMENT = 250L; /** The player has moved so little that the same search counts, metres. */ const val MOVED = 0.35f
        /** The flag calls so often, and first so soon, seconds. */ const val CALLS = 3f; const val FIRST_CALL = 0.3f
        /** The kit's clock runs on under the menu while nothing is drawn: a longer gap than this, s. */ const val PAUSED = 0.15f
        /** The six and the flag have made room for the mountain, s; and so long they wait for one that does not come. */ const val LEAVES = 1.05f; const val LATEST = 20f
    }
}
