package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.audio.Wayfare
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** What [Homecoming] needs of the game. */
internal interface Homely {
    val ctx: SceneContext
    /** Where the way is reckoned: not the main thread. */ val planner: CoroutineDispatcher
    val room: Furniture?; val flags: List<Flag>
    /** Goes up when a flag has come or gone. */ val version: Int
    /** The player cannot, or will not, get up. */ val seated: Boolean
    /** Where the tent first stood in this frame of the room ([Camps.mark] of the first stand), or null. */ val tent: P3?
    /** The player has never tied a rope across the room; and: they have now. */ val teaches: Boolean; fun crossed()
    fun say(line: String?, at: P3?); fun hear(dt: Float, way: Wayfare, fresh: Boolean)
}

/**
 * The rope home after the last summit (design/ending-across-the-room.md): [Homeward] with the player's hands and look, its words, sounds and log. In a
 * room without a home, or with the flag file `nohome`, it does nothing at all and the ending is the one on the mountain. Main thread. The climb calls [climbing] each frame until the result, [summit]
 * in the frame of the result, [draw] is called every frame of the game and [leave] when the climb goes; the card waits while [holds]. [known] tells the run that its last stretch, the zip line down to the tent, is
 * not needed. [catches]: an open hand under the rope's end catches them.
 */
internal class Homecoming(private val the: Homely, private val view: HomewardView, private val catches: Boolean) {
    private val ctx get() = the.ctx
    private var way: Way? = null; private var ways: Home.Ropes? = null; private var gone: Homeward? = null; private var out = 0f; private var asked = -1; private var thinking = false; private var from = P3.ZERO; private var foot = P3.ZERO; private var level: Level? = null
    private var h: Homeward? = null; private var ready = false; private var won = false; private var since = 0f; private var last = 0f; private var t = 0f; private var told = 0f; private var said = false; private var fresh = true; private var phase = Homeward.Phase.Carry
    private val did = Doing(); private val cup = Cup(); private val read = arrayOf(PalmRead(), PalmRead()); private val trail = Trail(); private var called = 0f; private var calls = false; private var overAt = -1f

    /** There is a way home now: the run ends at its last flag. */
    val known get() = way != null
    /** The rope is out: a hand takes nothing on the mountain, until all are home. */ val on get() = h != null && holds
    /** The card has to wait: the rope home is still to come, or under way. */
    val holds get() = won && !(h?.done ?: false)
    /** The rope across the room now, or null. For the autoplayer. */ val rope get() = h
    /** 1 while the mountain stands, 0 when it has sunk: what the climb draws it with. */
    val mountain get() = if (overAt < 0f) 1f else (1f - (t - overAt) / SINKS).coerceIn(0f, 1f)

    /** Each frame of the last climb, before the run's step. [l]: the level where it stands, [foot] its foot. Reckons the way once, and anew when a flag has come or gone. */
    fun climbing(l: Level, foot: P3) {
        if (l !== level) { stop(); level = l; asked = -1 }
        if (won) return; if (!Home.wanted(off, l)) { way = null; return }
        if (thinking || asked == the.version) return
        val room = the.room ?: return; asked = the.version; thinking = true; this.foot = foot; from = l.ledge(l.legs[l.legs.size - 2].goal).at + P3(0f, OVER, 0f)
        val flags = the.flags.toList(); val eye = eye(); val sits = the.seated; val tent = the.tent; val a = from
        ctx.scope.launch {
            val t0 = System.nanoTime(); val found = try { ctx.scope.async(the.planner) { Home.find(room, flags, tent, a, foot, eye, sits)?.let { it to Home.Ropes(room, a, it.land) } }.await() } catch (x: CancellationException) { thinking = false; throw x } catch (x: Exception) { Log.w(Kit.TAG, "home: no way reckoned ($x)"); null }
            thinking = false; if (level !== l || won) return@launch; ways = found?.second; val w = found?.first
            way = w; Log.i(Kit.TAG, "home: ${if (w == null) "none in this room, the ending stays on the mountain" else "${w.flag.piece.said(eye)}, rope %.2f m, its end %.2f m under the eye%s".format(w.length, eye.y - w.end.y, if (w.peg != null) ", over a peg" else "")}, ${if (sits) "from the chair" else "on foot"}, %.0f ms".format((System.nanoTime() - t0) / 1e6))
        }
    }
    private val off by lazy { ctx.flag("nohome") }
    private fun eye() = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z)

    /** The last summit is reached, all seven are there: while they have their scene, what is seen of the rope is made. */
    fun summit() {
        if (way == null || won) return; won = true; since = 0f; ready = false
        ctx.scope.launch { val ok = view.build(); if (!won) return@launch; if (ok) ready = true else { Log.w(Kit.TAG, "home: it cannot be drawn, the card comes"); stop() } }
    }
    /** The player asks for the card before its time: the rope comes now. */
    fun hurry() { if (won && h == null) since = SCENE }

    /** Each frame after [summit] that is not held. */
    fun draw(dt: Float) {
        gone?.let { g -> out -= dt / GOES; if (out <= 0f || won && h != null) { gone = null; view.hide() } else view.draw(dt, g, trail, true, out) }
        if (!won) return; since += dt; val c = h ?: run { if (since < SCENE || !ready) { if (since > LATEST) { Log.w(Kit.TAG, "home: not ready after $LATEST s, the card comes"); stop() }; return }; start() }; t += dt
        if (ctx.time - last > PAUSED) c.hold(); last = ctx.time; val eye = eye(); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        hands(c, dt); val was = c.who; val wood = c.wood != null; c.step(dt, eye, look, did, cup)
        if (c.rope.taken && c.phase == Homeward.Phase.Carry) Log.i(Kit.TAG, "home: the rope's end is taken by ${c.rope.by} after %.1f s".format(t))
        if (c.rope.missed && c.phase == Homeward.Phase.Carry) Log.i(Kit.TAG, "home: let go elsewhere, it springs back")
        if (c.tied && c.by != Crossing.By.Six) the.crossed()
        if (c.tied) Log.i(Kit.TAG, "home: tied by ${c.by} after %.1f s, the player %.2f m from the flag".format(t, hypot(eye.x - c.way.land.x, eye.z - c.way.land.z)))
        if (c.landed >= 0) Log.i(Kit.TAG, "home: number ${c.landed + 1} is off the rope at %.1f s, onto ${c.on[c.landed].name.lowercase()}".format(t))
        if (c.stepped >= 0) Log.i(Kit.TAG, "home: number ${c.stepped + 1} steps onto ${c.on[c.stepped].name.lowercase()} at %.1f s".format(t))
        if (c.who != was) Log.i(Kit.TAG, "home: ${if (c.who < 0) "no hand has them now" else "hand ${c.who} is under the rope's end"} at %.1f s".format(t)); if ((c.wood != null) != wood) Log.i(Kit.TAG, "home: the carved hand ${if (wood) "goes" else "comes"} at %.1f s".format(t))
        if (c.phase != phase) { phase = c.phase; Log.i(Kit.TAG, "home: ${phase.name.lowercase()} at %.1f s".format(t)) }
        if (overAt < 0f && c.phase > Homeward.Phase.Rides) overAt = t
        val end = P3(c.rope.ex, c.rope.ey, c.rope.ez); val loose = c.phase == Homeward.Phase.Carry
        trail.step(dt, eye, look, end, P3(c.way.land.x, (c.way.land.y + c.way.end.y) / 2, c.way.land.z), loose); called += dt; calls = loose && !trail.found && called >= CALLS; if (calls) called = 0f
        // One line, from the start: it is the only one of the ending.
        if (loose != said) { said = loose; the.say(if (loose) LINE else null, if (loose) Home.line(end, eye) else null) }
        view.draw(dt, c, trail, overAt >= 0f); the.hear(dt, heard, fresh); fresh = false
        told += dt; if (told >= 1f) { told = 0f; note(c, eye, look) }
    }
    private fun start(): Homeward {
        val w = way!!; val room = the.room; val a = from; val sits = the.seated; val ropes = ways; val c = Homeward(w, catches, sits) { e -> ropes?.best(e, !sits) }; c.taught = !the.teaches
        h = c; t = 0f; told = 0f; fresh = true; said = false; overAt = -1f; phase = Homeward.Phase.Carry; called = CALLS; last = ctx.time; trail.begin(); view.begin(room?.let { r -> Home.tent(r, w, P3(the.ctx.eye.x, the.ctx.eye.y, the.ctx.eye.z)) }); Log.i(Kit.TAG, "home: the rope waits at the summit, for the flag at %.2f %.2f %.2f, %.2f m".format(w.end.x, w.end.y, w.end.z, w.length)); return c
    }

    private fun hands(c: Homeward, dt: Float) {
        did.head = !ctx.lookFromEyes; val carry = c.phase == Homeward.Phase.Carry
        for (k in 0..1) {
            val p = ctx.pinches[k]; did.seen[k] = p != null; if (p != null) { did.closed[k] = p.closed; did.x[k] = p.point.x; did.y[k] = p.point.y; did.z[k] = p.point.z; if (carry && hypot(hypot(p.point.x - c.rope.ex, p.point.y - c.rope.ey), p.point.z - c.rope.ez) < Across.TAKE * 1.5f) ctx.atThing[k] = true }
            // An open hand where the palm of light is counts as open sooner, as on the mountain.
            val r = read[k]; val q = c.cup; if (r.update(ctx.poses[k], dt, q != null && !r.on && ctx.poses[k].tracked && r.normal.y >= PalmRead.LEANS && ctx.pinches[k]?.closed != true && r.at.to(q) <= Palms.UNDER)) Log.i(Kit.TAG, Palms.met(k, ctx.poses[k]))
            cup.at[k] = if (r.on) r.at else null; cup.flat[k] = if (r.on) r.flat else 0f
        }
        did.closed[2] = carry && ctx.pinch.down && ctx.pinch.key === END; if (carry) ctx.targets.put(END, c.rope.ex, c.rope.ey, c.rope.ez, BALL)
    }

    /** Where the middle of the result card stands, [w] x [h] metres ([Home.card]). Null: they are not home, and it stands beside the mountain. */
    fun card(w: Float, h: Float): P3? { val c = this.h?.takeIf { it.done } ?: return null; val p = Home.card(the.room, eye(), c.wood ?: c.spot, w, h, Kit.leftHanded); Log.i(Kit.TAG, "home: the card at %.2f %.2f %.2f".format(p.x, p.y, p.z)); return p }

    /** The climb goes, and another one comes: the seven, their flag and the tent shrink away in [GOES] s. */
    fun leave() { val c = h?.takeIf { it.done }; if (c != null) { gone = c; out = 1f; h = null }; stop() }
    /** Something else is wanted: all of it goes at once. */
    fun stop() { if (said) { said = false; the.say(null, null) }; if (h != null) view.hide(); h = null; won = false; ready = false; way = null; ways = null; overAt = -1f; level = null }
    /** Frees everything. */ fun close() { stop(); gone = null; view.close() }

    /** For the sounds, as every crossing has it (Passage.kt). */
    private val heard = object : Wayfare {
        private val out = FloatArray(3)
        override val places get() = 1 - (if (calls) 1 else 0)
        override val placeAt get() = h?.way?.land
        override val ropeAt: P3? get() { val c = h ?: return null; return if (c.phase == Homeward.Phase.Flies || c.phase == Homeward.Phase.Carry && c.rope.phase != Crossing.Phase.Waits) end(c) else null }
        override val ropeLong get() = h?.let { c -> end(c).to(P3(c.line[0], c.line[1], c.line[2])) } ?: 0f
        override val tight get() = h?.let { c -> (ropeLong / c.way.length).coerceIn(0f, 1f) } ?: 0f
        override val tied get() = h?.let { it.phase >= Homeward.Phase.Rides } ?: false
        override fun slides(who: Int): P3? { val c = h ?: return null; if (who >= Homing.SEVEN || c.on[who] != Homeward.On.Rope) return null; c.at(who, out); return P3(out[0], out[1], out[2]) }
        private fun end(c: Homeward) = P3(c.line[c.line.size - 3], c.line[c.line.size - 2], c.line[c.line.size - 1])
    }

    /** What the distances of the rope and of the hand under it are tuned from in a headset session. */
    private fun note(c: Homeward, eye: P3, look: P3) {
        val e = P3(c.rope.ex, c.rope.ey, c.rope.ez); val g = c.way.end; val s = c.spot
        val by = (0..1).filter { ctx.poses[it].tracked }.joinToString { k -> val q = P3(did.x[k], did.y[k], did.z[k]); if (c.phase == Homeward.Phase.Carry) "hand $k ${if (did.closed[k]) "closed" else "open"} %.2f m from the end, %.2f m from the flag".format(q.to(e), q.to(g))
            else read[k].let { r -> "palm $k ${if (r.on) "OPEN" else "no"} flat %.2f, up %.2f, %.2f m beside the line down from the rope's end, %.2f m under it".format(r.flat, r.normal.y, hypot(r.at.x - g.x, r.at.z - g.z), g.y - r.at.y) } }
        Log.i(Kit.TAG, "pose: home ${c.phase.name.lowercase()}; look %.0f deg from the end, %.0f from the flag, %.0f from the hand's place; ${by.ifEmpty { "no hand seen" }}".format(Tour.angle(eye, look, e), Tour.angle(eye, look, g), Tour.angle(eye, look, s)))
    }

    private companion object {
        /** The only words of it. */ const val LINE = "Carry the rope home."
        val END = Any(); const val BALL = 0.09f
        /** Metres over the summit's ledge: at the top of its flag, as on every crossing. */ const val OVER = 0.12f
        /** They shrink away with the climb, seconds. */ const val GOES = 0.45f
        /** The scene at the summit; so long the card waits for the rope at the most; the mountain sinks in; and a gap in the clock that was a pause: seconds. */ const val SCENE = 5.0f; const val LATEST = 12f; const val SINKS = 0.6f; const val PAUSED = 0.15f; const val CALLS = 3f
    }
}
