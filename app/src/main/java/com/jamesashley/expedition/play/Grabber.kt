package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.MENU_AHEAD
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.kit.platform.TipLesson
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.ui.PanelSize
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The one grab path (ADR-0002): the kit's pinch and gaze, real or fake, turned into the simulation's commands; and the
 * system's own look-and-pinch, which plays when the kit sees no hand or sees it open while the system sees it pinched. No
 * rule and no timer of the game lives here: what a pinch takes, and how long a lost hand is forgiven, is the simulation's.
 */
class Grabber(private val ctx: SceneContext) {
    private val now = arrayOfNulls<Pinch>(2)
    /** A grab was sent and its release was not. */
    private val down = BooleanArray(2)
    /** This pinch belongs to a panel or began under the menu: it does nothing until it opens. */
    private val spent = BooleanArray(2)
    private val lost = BooleanArray(2)
    /** What this hand took it took by the look, from afar; and where it closed. */
    private val afar = BooleanArray(2); private val began = arrayOf(P3.ZERO, P3.ZERO)
    /** How far apart the tips of each hand were lately, metres. */
    private val wide = FloatArray(2)
    /** This closing from afar has not brought the tips together yet: it counts from the frame in which it does. */
    private val apart = BooleanArray(2)
    private var last = Float.NEGATIVE_INFINITY
    private var said = 0f
    /** The hand the system's pinch plays, or -1; how many of its pinches have been dealt with; where it took hold. */
    private var stand = -1
    private var seen = ctx.pinch.count
    private var from = P3.ZERO
    /** The hand that plays more: the system's pinch is its, when neither or both are seen. */
    private val main get() = if (Kit.leftHanded) 0 else 1
    /** No hand is seen: [main] rests, open, so that what the gaze is on swells as it does before a far pinch. */
    private var resting = false

    /** From Chapter.hand(), each frame for both hands; null: not tracked. Only stores it. */
    fun pinch(hand: Int, p: Pinch?) { now[hand] = p }

    /**
     * In place of [feed] while the mountain still rises: takes nothing, but keeps an eye on the hands, so that a pinch made
     * now and held takes its rope as soon as the mountain stands. The press that began the climb stays spent until it opens.
     */
    fun wait(run: Run) {
        val back = ctx.time - last > PAUSED; last = ctx.time
        if (back) seen = ctx.pinch.count
        for (k in 0..1) { val p = now[k] ?: continue; if (!p.closed) spent[k] = false else if (back) spent[k] = true }
        targets(run, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z))
    }

    /** From Chapter.update(), before the simulation's step. */
    fun feed(to: Hands) {
        (to as? Run)?.let { Boards.think(ctx, it) }
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        // The kit's clock runs on under the menu while this is not called, and adds 0.1 s a frame at most.
        val back = ctx.time - last > PAUSED
        val before = last; last = ctx.time
        system(to, eye, look, back)
        for (k in 0..1) {
            val p = now[k]
            // One pinch, told by the system and by the fingers: the system's has it, until the fingers open.
            if (stand >= 0 && p != null) spent[k] = p.closed
            if (k == stand) continue
            if (p == null) {
                lost[k] = true
                if (k == main && !ctx.handsLive && stand < 0 && !down[k]) { resting = true; to.move(k, aside(eye), eye, look) } else to.move(k, null, eye, look)
                continue
            }
            if (k == main) resting = false
            wide[k] = maxOf(p.gap, wide[k] - (ctx.time - before).coerceIn(0f, 0.1f) * NARROWS)
            val at = P3(p.point.x, p.point.y, p.point.z)
            // While the other hand pulls nothing lights, so then the distance says it.
            val near = atSomething(to, k, at) || nearer(to, k) || down[1 - k] && afar[1 - k] && (to as? Run)?.anchors?.any { it.at.to(at) <= REACH } == true
            // From the lap it is the eyes that are at the thing.
            if (near || !down[1 - k] && (to as? Run)?.hover?.hand == k) ctx.atThing[k] = true
            if (p.closed) {
                // Still closed from pressing Begin, Restart or Resume: not meant for the mountain.
                if (back && !down[k]) spent[k] = true
                if (!down[k] && !spent[k]) {
                    if (!near && onPanel(to, p.point)) { spent[k] = true; Log.i(Kit.TAG, "grab: hand $k pinched on a panel, ignored") }
                    else if (!near && resting(to, k)) { spent[k] = true; Log.i(Kit.TAG, "grab: hand $k closed at rest while the other is at work, ignored") }
                    // From afar only fingers that truly came together (so too the tent, CampPlacer): a hand that relaxes in the lap reads as closed now and then.
                    else if (!near && wide[k] - p.gap < TipLesson.DEEP) { if (!apart[k]) Log.i(Kit.TAG, "grab: hand $k closed from afar without coming together so far (%.0f to %.0f mm), waits".format(wide[k] * 1000, p.gap * 1000)); apart[k] = true }
                    else {
                        // A hand at the thing itself wins over one that took something from afar and has gone nowhere with it.
                        if (near && down[1 - k] && afar[1 - k] && now[1 - k]?.point?.let { P3(it.x, it.y, it.z).to(began[1 - k]) < STAYED } == true) { to.cancel(); down[1 - k] = false; spent[1 - k] = true; Log.i(Kit.TAG, "grab: hand $k takes over") }
                        if (apart[k]) Log.i(Kit.TAG, "grab: hand $k has come together now, %.0f to %.0f mm".format(wide[k] * 1000, p.gap * 1000)); apart[k] = false
                        down[k] = true; afar[k] = !near; began[k] = at
                        val coil = if (near) null else (to as? Run)?.takeIf { vague(it) }?.let { (it.coilOn.at - eye).unit() }?.takeIf { (it dot look) > TOWARDS }
                        to.grab(k, (to as? Run)?.let { atEnd(it, at, eye, look) } ?: at, eye, coil ?: look)
                    }
                }
                to.move(k, at, eye, look)
            } else {
                spent[k] = false; apart[k] = false
                val letGo = down[k]; down[k] = false
                if (letGo && !lost[k]) to.release(k)
                to.move(k, at, eye, look)
                // Back from a loss with the pinch open: the simulation hears that the hand is back first.
                if (letGo && lost[k]) to.release(k)
            }
            lost[k] = false
        }
        (to as? Run)?.let { targets(it, eye) }
        if (ctx.time - said >= 1f || ctx.time < said) { said = ctx.time; note(to, eye, look) }
    }

    /**
     * The system's look-and-pinch as a hand: it closes on the very thing the system says it took, and goes where the system
     * carries it. On nothing in particular ([AROUND]) it closes well away from everything, so that the gaze decides.
     */
    private fun system(to: Hands, eye: P3, look: P3, back: Boolean) {
        val s = ctx.pinch
        if (stand >= 0) {
            val at = P3(from.x + s.moved.x, from.y + s.moved.y, from.z + s.moved.z)
            to.move(stand, at, eye, look)
            if (s.down && s.count == seen) return
            Log.i(Kit.TAG, "grab: the system's pinch opened after %.1f s, %.2f m from where it closed".format(s.held, at.to(from)))
            to.release(stand); lost[stand] = true; stand = -1
            return
        }
        if (!s.down || s.count == seen) return
        seen = s.count
        if (back) return
        var key = s.key as? Mark ?: return
        // The fingers have told of this pinch already, or it is another's.
        if (down[0] || down[1] || now.any { it != null && it.closed }) return
        val run = to as? Run ?: return
        if (key.what == AROUND && vague(run)) key = marks(ANCHOR, run.coilOn.id, 0)
        val at = (if (key.what == AROUND) aside(eye) else place(run, key)) ?: return
        // The hand that is not seen; with both in view, the main one gives way.
        val m = main; stand = if (now[m] != null && now[1 - m] == null) 1 - m else m; from = at; resting = false
        to.move(stand, at, eye, look)
        val took = to.point(stand, at, eye, look)
        Log.i(Kit.TAG, "grab: the system's pinch (${s.by}) on $key took $took, hands ${if (ctx.handsLive) "seen" else "not seen"}")
    }

    /**
     * They look at nothing that can be taken. Before the first rope, or while only the head tells where they look, a pinch then means the
     * rope on the coil.
     */
    private fun vague(run: Run) = run.hover == null && (!ctx.lookFromEyes || run.ropes.none { !it.fixed })

    /** Fingers at the rope's end that is held up to the player, but beyond the reach of its ring: the end itself, which is in the ring's reach, so that the pinch takes the rope. */
    private fun atEnd(run: Run, at: P3, eye: P3, look: P3): P3? = endFor(run, at, eye, look)?.also { Log.i(Kit.TAG, "grab: at the raised end of the rope") }

    /** A thing that can be taken, as the key of its pick target. */
    internal data class Mark(val what: Int, val id: Int, val part: Int = 0) {
        override fun toString() = arrayOf("climber", "anchor", "rope", "basket", "the mountain")[what] + (if (what == AROUND || what == BASKET) "" else " $id") + (if (what == ROPE) " part $part" else "")
    }

    private fun place(run: Run, m: Mark): P3? = when (m.what) {
        CLIMBER -> run.climbers.firstOrNull { it.id == m.id }?.at
        ANCHOR -> run.anchors.firstOrNull { it.id == m.id }?.at
        ROPE -> run.ropes.firstOrNull { it.id == m.id }?.at(PARTS[m.part])
        else -> run.basket?.handle
    }

    /** Says what the system's look-and-pinch can take: the same things a hand's can, and behind them the mountain as a whole. */
    private fun targets(run: Run, eye: P3) {
        val t = ctx.targets
        if (run.result != null) return
        fun put(m: Mark, p: P3, r: Float) = t.put(m, p.x, p.y, p.z, r)
        var x = 0f; var y = 0f; var z = 0f; var n = 0
        for (a in run.anchors) { put(marks(ANCHOR, a.id, 0), a.at, BALL); x += a.at.x; y += a.at.y; z += a.at.z; n++ }
        for (r in run.ropes) { put(marks(ROPE, r.id, 0), r.at(PARTS[0]), BALL); if (r.length > 0.26f) for (i in 1..2) put(marks(ROPE, r.id, i), r.at(PARTS[i]), BALL) }
        for (c in run.climbers) if (c.state == ClimberState.Dangle || c.state == ClimberState.Fly) put(marks(CLIMBER, c.id, 0), c.at, CLIMBER_BALL)
        run.basket?.let { put(marks(BASKET, 0, 0), it.handle, BALL) }
        // Behind everything, for a pinch that meets none of them: it takes what the gaze is on, as a far pinch does.
        if (n > 0) { val c = P3(x / n, y / n, z / n); val d = c - eye; val far = P3(d.x, d.y * 0.5f, d.z).unit(); put(WHOLE, c + far * 0.62f, 0.45f) }
        // The coil of rope lies beside its ring, three times as wide: who looks at the rope they see means that ring. And the look down at
        // the camp passes under the ball behind the whole mountain: a pinch a degree beside the first ring was told to nobody.
        val a = run.coilOn; val out = run.level?.ledges?.firstOrNull { it.key == a.key }?.out ?: P3(0f, 0f, 1f)
        val u = if (a.kind == AnchorKind.Camp) COIL_U else COIL_UP
        put(marks(ANCHOR, a.id, 1), P3(a.at.x + out.z * u + out.x * COIL_V, a.at.y + 0.01f, a.at.z - out.x * u + out.z * COIL_V), BALL)
        raised(run, eye)?.let { put(marks(ANCHOR, a.id, 2), it, BALL) }
        put(BELOW, a.at + (a.at - eye).unit() * 0.58f, 0.45f)
    }
    private val made = HashMap<Int, Mark>()
    /** One object a thing, so that saying them every frame makes none. */
    private fun marks(what: Int, id: Int, part: Int) = made.getOrPut((what * 8 + part) * 65536 + id) { Mark(what, id, part) }

    /** Where an unseen hand rests: low at its own side, away from everything. */
    private fun aside(eye: P3): P3 {
        val c = cos(ctx.yaw); val s = sin(ctx.yaw); val x = if (Kit.leftHanded) -0.38f else 0.38f
        return P3(eye.x + x * c - 0.12f * s, eye.y - 0.62f, eye.z - x * s - 0.12f * c)
    }

    /**
     * The hand that closed far from everything does nothing, for the other one is at work: at a ledge, or holding what it took there. So
     * a loose fist in the lap, which reads as a pinch, takes nothing. A hand that merely lies open beside the mountain does not count.
     */
    private fun resting(to: Hands, k: Int): Boolean {
        if (down[1 - k] && !afar[1 - k]) return true
        return off(to, 1 - k) <= REACH
    }
    /** How far the fingers of hand [k] are from the nearest ledge. */
    private fun off(to: Hands, k: Int): Float {
        val o = now[k]?.point ?: return 99f; val run = to as? Run ?: return 99f; val q = P3(o.x, o.y, o.z); var m = 99f
        for (a in run.anchors) { val d = a.at.to(q); if (d < m) m = d }; return m
    }
    /**
     * At a ledge, and nearer than the other hand is to one. What lights up belongs to one hand only, and that may be the one in the lap: the camp is
     * low, so a fist that rests there can be in its reach, and the hand that pinches at the ring was taken for the one at rest.
     */
    private fun nearer(to: Hands, k: Int): Boolean { val d = off(to, k); return d <= REACH && d < off(to, 1 - k) }

    /** The fingers are at something of the mountain: that wins over a panel the eyes happen to cross behind it. */
    private fun atSomething(to: Hands, k: Int, at: P3): Boolean {
        val h = (to as? Run)?.hover ?: return false
        return h.hand == k && h.at.to(at) <= REACH
    }

    /**
     * Whether a panel is under the pinch point or the gaze. The kit does not say which pinches the system gave to a panel,
     * so this goes by where the panels stand ([Boards]).
     */
    private fun onPanel(to: Hands, pinch: Vector3): Boolean =
        Boards.hit(ctx, Boards.bar(ctx), Boards.BAR_W * ctx.mPerDp, Boards.BAR_H * ctx.mPerDp, pinch) ||
            Boards.diary?.let { d -> Boards.diarySize(ctx.mPerDp).let { (w, h) -> Boards.hit(ctx, d, w, h, pinch) } } == true ||
            ((to as? Run)?.result != null && Boards.diary == null && Boards.hit(ctx, Boards.result(ctx), PanelSize.RESULT_W * Boards.resultScale * ctx.mPerDp,
                PanelSize.RESULT_H * Boards.resultScale * ctx.mPerDp, pinch))

    /** The values the grab radii and angles are tuned from in a headset session. */
    private fun note(to: Hands, eye: P3, look: P3) {
        val hover = (to as? Run)?.hover
        if (resting) Log.i(Kit.TAG, "pose: no hand seen, look and pinch plays; ${if (hover == null) "nothing" else "${hover.target} ${hover.id}"} lit (${if (ctx.lookFromEyes) "eyes" else "head"})")
        for (k in 0..1) {
            val p = now[k] ?: continue
            val at = P3(p.point.x, p.point.y, p.point.z)
            val near = if (hover != null && hover.hand == k) ", would take ${hover.target} ${hover.id}, %.3f m from the hand, %.1f deg from the gaze".format(hover.at.to(at), off(eye, look, hover.at)) else ""
            Log.i(Kit.TAG, "pose: hand $k pinch %.2f %s%s at %.2f %.2f %.2f, %.1f deg from the gaze (%s)%s".format(ctx.poses[k].pinch[0],
                if (p.closed) "closed" else "open", if (p.closed && !p.firm) " not firm" else "", at.x, at.y, at.z, off(eye, look, at), if (ctx.lookFromEyes) "eyes" else "head", near))
        }
    }

    private fun off(eye: P3, look: P3, at: P3) = Math.toDegrees(acos((look.unit() dot (at - eye).unit()).coerceIn(-1f, 1f)).toDouble())

    internal companion object {
        /**
         * Before the first rope is tied: where a climber holds the rope's end up to the player, over the coil and towards the eye at [eye]; the
         * figures draw it here. Null when there is no such end: a rope is tied, one is being pulled, or the climb is over.
         */
        /** The raised end, when fingers at [at] mean it. */
        internal fun endFor(run: Run, at: P3, eye: P3, look: P3): P3? {
            val end = raised(run, eye) ?: return null; val ring = run.coilOn.at
            if (at.to(end) > REACH || at.to(ring) <= REACH || run.anchors.any { it.at.to(at) <= REACH } || run.climbers.any { it.state == ClimberState.Dangle && it.at.to(at) <= REACH }) return null
            return if (atBall(run, at, at.to(end), eye, look)) null else end
        }
        /** Fingers that are nearer to the haul's red ball, or to the rope over it, than to the raised end ([far]) mean the ball, where a pinch would take it. */
        private fun atBall(run: Run, at: P3, far: Float, eye: P3, look: P3): Boolean {
            val b = run.basket ?: return false; val y = at.y.coerceIn(minOf(b.handle.y, b.pulley.y), maxOf(b.handle.y, b.pulley.y))
            return at.to(P3(b.handle.x, y, b.handle.z)) < far && (run as? com.jamesashley.expedition.sim.Trek)?.wants(at, eye, look) != null
        }
        fun raised(run: Run, eye: P3): P3? {
            if (run.result != null || run.pull != null || run.ropes.any { !it.fixed }) return null
            val a = run.coilOn.at; val d = P3(eye.x - a.x, 0f, eye.z - a.z); return a + P3(0f, END_UP, 0f) + (if (d.len() < 1e-3f) P3.ZERO else d.unit() * END_NEAR)
        }
        const val END_UP = 0.072f; const val END_NEAR = 0.03f
        private const val PAUSED = 0.15f; /** A hand that took from afar and has moved less than this since has not begun to pull, metres. */ private const val STAYED = 0.08f; private val REACH = com.jamesashley.expedition.sim.Tuning().handZone
        const val CLIMBER = 0; const val ANCHOR = 1; const val ROPE = 2; const val BASKET = 3; const val AROUND = 4
        private val WHOLE = Mark(AROUND, 0); private val BELOW = Mark(AROUND, 1)
        /** Where the view lays the coil from its anchor (PeakView): to the side at the camp, elsewhere, and back; metres. */
        private const val COIL_U = 0.062f; private const val COIL_UP = -0.050f; private const val COIL_V = -0.036f
        /** Cosine of how far beside the coil a look still is at the mountain: 18 degrees. */
        private const val TOWARDS = 0.951f
        /** Where along a rope it can be taken. */
        private val PARTS = floatArrayOf(0.5f, 0.3f, 0.7f)
        /** The unseen balls the system's gaze must meet: 4 to 5 degrees each way at arm's length. */
        /** How fast [wide] forgets, metres a second. */ private const val NARROWS = 0.01f
        private const val BALL = 0.045f; private const val CLIMBER_BALL = 0.055f
    }
}

/**
 * Where the panels stand in the root's frame, for telling a press on one from a grab and for autoplay's fake hand. A
 * copy of the places in TheGame.kt (title, result): change them together. All that stands to a side stands on the side of the hand
 * that plays less: the left, or for the left-handed the right.
 */
internal object Boards {
    const val BAR_W = 640; const val BAR_H = 80
    /** The foot of the mountain that stands now: the panels go beside it. */
    @Volatile var mountain: P3? = null
        set(v) { field = v; drawn = null; turned = 0f; card = null; thought = null; top = null }
    /** Its ledges and peaks, which no panel may stand among. */
    var outline: List<P3> = emptyList()
    /** The triangles that are drawn of it, in its own frame, and how it is turned: without them the [outline] alone keeps the panels away. */
    private var drawn: FloatArray? = null; private var turned = 0f
    /** The mountain on [stand], [pos] what is drawn of it (RockMesh.pos), its [level] in the root's frame. */
    fun stands(stand: Stand, pos: FloatArray, level: Level) { mountain = stand.foot; drawn = pos; turned = stand.yaw; this.level = level; outline = level.ledges.map { it.at } }

    // ---- Where the panels go is thought out on a worker while the climb goes on (CardSpot), so that a panel that is wanted has its place.

    private class Thought(val of: P3, val eye: P3, val side: Float, val menu: CardSpot.Spot?, val hint: CardSpot.Spot?, val card: CardSpot.Spot?, val party: List<P3>, val ropes: Int) {
        fun fits(m: P3?, e: P3, off: Float) = of === m && side == Boards.side && e.to(eye) < off
    }
    @Volatile private var thought: Thought? = null
    @Volatile private var busy = false
    private var asked = 0f
    /** The last leg's ledge: the last flag's, or home. */
    private var top: P3? = null
    @Volatile private var level: Level? = null

    /** Once a frame while a mountain stands: thinks again when the player has moved, or the party after the last flag. */
    fun think(ctx: SceneContext, run: Run) {
        val m = mountain ?: return; if (busy || abs(ctx.time - asked) < 0.4f) return
        if (top == null) top = run.level?.let { l -> l.ledges.firstOrNull { it.key == l.legs.lastOrNull()?.goal }?.at }
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val r = run.result; val party = if (r == null || card != null) emptyList() else run.climbers.map { it.at }
        val old = thought
        val ropes = strungBy(run)
        if (old != null && old.fits(m, e, 0.06f) && old.ropes == ropes && old.party.size == party.size && party.indices.all { party[it].to(old.party[it]) < 0.04f }) return
        busy = true; asked = ctx.time; val per = ctx.mPerDp; val summit = if (r?.dusk == true) null else top
        val way = (run.level?.let { way(it) } ?: emptyList()) + run.ropes.flatMap { hangs(it.a.at, it.b.at) }
        // The run is read here, on its own thread: the worker gets a copy.
        val things = if (party.isEmpty()) emptyList() else CardSpot.strung(run, e)
        Thread {
            try { val t = think(m, e, per, party, summit, way, ropes, things); if (mountain === m) thought = t }
            catch (t: Throwable) { Log.w(Kit.TAG, "panels: no place thought out ($t)") } finally { busy = false }
        }.apply { priority = Thread.MIN_PRIORITY; name = "panels" }.start()
    }
    private fun think(m: P3, e: P3, per: Float, party: List<P3>, summit: P3?, way: List<CardSpot.Ball>, ropes: Int, things: List<CardSpot.Ball>): Thought {
        val sight = Sight(drawn ?: FloatArray(0), m, turned, e, outline); val s = side; val middle = P3(m.x, e.y - 0.2f, m.z)
        return Thought(m, e, s, CardSpot.find(sight, MENU_W, MENU_H, middle, emptyList(), s), CardSpot.find(sight, PanelSize.HINT_W * per * HINT, PanelSize.HINT_H * per * HINT, middle, way, -s), if (party.isEmpty()) null else result(seen(m, e, things), per, party, summit, s, m.y), party, ropes)
    }
    /** What a card shown during the climb may not cover: every ledge with who stands there, and the ropes of the level's own way. */
    internal fun way(level: Level): List<CardSpot.Ball> {
        val at = level.ledges.associate { it.key to it.at }
        return level.ledges.map { CardSpot.Ball(it.at + P3(0f, 0.025f, 0f), 0.04f) } + level.legs.flatMapIndexed { i, l -> l.ways.flatMap { way -> (listOf(if (i == 0) level.camp.key else level.legs[i - 1].goal) + way).zipWithNext() }.distinct().flatMap { (a, b) -> val p = at[a]; val q = at[b]; if (p == null || q == null) emptyList() else hangs(p, q) } }
    }
    /** Along a rope from [a] to [b]: where it hangs and who walks on it. */
    private fun hangs(a: P3, b: P3) = (1..7).map { k -> val f = k / 8f; CardSpot.Ball(a + (b - a) * f + P3(0f, -0.12f * f * (1f - f), 0f), 0.03f) }
    /** Which ropes are up, as one number. */
    private fun strungBy(run: Run) = run.ropes.fold(run.ropes.size) { h, r -> h * 31 + r.id }
    /** The mountain with all that is drawn on it, for the result card: nothing of it may be before the card. */
    private fun seen(m: P3, e: P3, things: List<CardSpot.Ball>) = Sight(drawn ?: FloatArray(0), m, turned, e, outline, things)
    private fun result(sight: Sight, per: Float, party: List<P3>, summit: P3?, s: Float, floor: Float): CardSpot.Spot? {
        val size = resultSize(per); val n = party.size
        return CardSpot.card(sight, size.first, size.second, summit?.let { t -> level?.let { CardSpot.beside(it, t, sight.eye) } ?: t } ?: P3(party.sumOf { it.x.toDouble() }.toFloat() / n, party.sumOf { it.y.toDouble() }.toFloat() / n, party.sumOf { it.z.toDouble() }.toFloat() / n), guard(party, summit), s, floor)
    }
    /** The largest card of the menu, Settings, at the 0.8 mm per dp both devices report; the menu itself is lower. */
    internal const val MENU_W = 0.336f; internal const val MENU_H = 0.288f
    /** How near a panel's face a pinch must be to be on it, and the slack round its edge, metres. */
    private const val TOUCH = 0.06f; private const val EDGE = 0.01f

    /** 1: panels stand to the left; -1: to the right, for the left-handed. */
    val side get() = if (Kit.leftHanded) -1f else 1f
    fun bar(ctx: SceneContext) = ctx.barSpot()
    /** Metres from the bar's middle, to the right, of its [button]: "quit", "restart" or "menu". The inner one is always Menu. */
    fun barKey(ctx: SceneContext, button: String) = side * ctx.mPerDp * when (button) { "quit" -> -212f; "menu" -> 212f; else -> 0f }
    /** The title card a little under the eyes, and over the six on their mountain. */
    fun title(ctx: SceneContext) = ctx.ahead(0.75f, ctx.eyeHeight - 0.12f)
    /** The diary is nearly twice as high: its lower edge too ends above the mountain. */
    fun journal(ctx: SceneContext) = ctx.ahead(0.75f, ctx.eyeHeight + 0.02f)

    /** The diary's scale beside a mountain, a little nearer than the summit card; its width and height there in metres; and where it stands now, null: it is closed. */
    const val diaryScale = 0.60f
    internal fun diarySize(mPerDp: Float) = (PanelSize.JOURNAL_W * mPerDp * diaryScale) to (PanelSize.JOURNAL_H * mPerDp * diaryScale)
    @Volatile var diary: Vector3? = null
    /** Finds the diary a place with no rock before it. Who reads looks at nothing else, so it may cover the party. */
    internal fun diaryAnew(ctx: SceneContext): (Sight) -> P3? {
        val m = mountain ?: return { null }; val (w, h) = diarySize(ctx.mPerDp); val s = side; val summit = top ?: m
        return { sight -> diaryIn(sight, w, h, m, summit, s)?.at }
    }
    internal fun diaryIn(sight: Sight, w: Float, h: Float, m: P3, summit: P3, s: Float): CardSpot.Spot? =
        CardSpot.find(sight, w, h, P3(m.x, sight.eye.y - 0.2f, m.z), emptyList(), s) ?: CardSpot.card(sight, w, h, summit, emptyList(), s, m.y)
    /** The result card's width and height in metres. */
    internal fun resultSize(mPerDp: Float) = (PanelSize.RESULT_W * mPerDp * resultScale) to (PanelSize.RESULT_H * mPerDp * resultScale)
    /** [CardSpot.guard]. */
    internal fun guard(party: List<P3>, top: P3?): List<CardSpot.Ball> = CardSpot.guard(party, top)
    /** Where the result card stands since [settle]. */
    @Volatile private var card: Vector3? = null
    const val resultScale = PanelSize.RESULT_SCALE
    fun result(ctx: SceneContext): Vector3 = card ?: ctx.ahead(0.50f, ctx.eyeHeight - 0.15f, -0.35f * side)

    /**
     * The climb is over: the card stands beside the mountain, or low before it, with no rock, rope, flag or climber between it and the eye,
     * over nobody of the party nor the flag, and all of it within a comfortable turn of the head from them ([CardSpot.card]).
     */
    fun settle(ctx: SceneContext, run: Run) {
        val e = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); card = null
        val m = mountain ?: return; val party = run.climbers.map { it.at }; if (party.isEmpty()) return
        val ready = thought?.takeIf { it.fits(m, e, 0.12f) && it.ropes == strungBy(run) }?.card; val t0 = System.nanoTime()
        val s = ready ?: result(seen(m, e, CardSpot.strung(run, e)), ctx.mPerDp, party, if (run.result?.dusk == true) null else top, side, m.y) ?: return
        card = Vector3(s.at.x, s.at.y, s.at.z)
        Log.i(Kit.TAG, "card: %.2f %.2f %.2f, %.2f m from the eye, far corner %.0f degrees from the summit, rock behind %.0f%% of it, hides ${s.covers} of what must be seen, ${if (ready != null) "thought out before" else "found in %.1f ms".format((System.nanoTime() - t0) / 1e6)}, ${if (drawn == null) "from the ledges alone" else "from the rock as drawn"}"
            .format(s.at.x, s.at.y, s.at.z, s.at.to(e), Math.toDegrees(s.turn.toDouble()), s.over * 100))
    }
    /** What makes, on any thread, the picture of the mountain from [e] with [things] on it; null when none stands. */
    internal fun sight(e: P3, things: List<CardSpot.Ball>): (() -> Sight)? { val m = mountain ?: return null; val d = drawn ?: return null; val a = turned; val o = outline; return { Sight(d, m, a, e, o, things) } }
    /** For [Clear]: finds the result card another place while it stands. The run is read now, the place is thought out later. */
    internal fun resultAnew(ctx: SceneContext, run: Run): (Sight) -> P3? {
        val m = mountain ?: return { null }; val party = run.climbers.map { it.at }; val summit = if (run.result?.dusk == true) null else top; val per = ctx.mPerDp; val s = side
        return { sight -> result(sight, per, party, summit, s, m.y)?.at }
    }
    internal fun resultAt(p: P3) { card = Vector3(p.x, p.y, p.z) }
    /** The same for the hint card, [w] x [h] metres. */
    internal fun hintAnew(w: Float, h: Float): (Sight) -> P3? { val m = mountain ?: return { null }; val keep = level?.let { way(it) } ?: emptyList(); val s = side; return { sight -> CardSpot.find(sight, w, h, P3(m.x, sight.eye.y - 0.2f, m.z), keep, -s)?.at } }
    /** Where the menu opens while a mountain stands: beside it, on the result panel's side; null when none does. For FuiScene.menuSpot. */
    fun menuSpot(ctx: SceneContext): Vector3? = mountain?.let { m ->
        thought?.takeIf { it.fits(m, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), 0.15f) }?.menu?.let { return Vector3(it.at.x, it.at.y, it.at.z) }
        // Nothing thought out yet, or the player has gone elsewhere with the game held.
        val x = m.x - ctx.eye.x; val z = m.z - ctx.eye.z; val a = atan2(-x, -z) + side * aside(sqrt(x * x + z * z))
        Vector3(ctx.eye.x - sin(a) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(a) * MENU_AHEAD)
    }
    /** The wordless card's scale (TheGame shows it so). */
    const val HINT = 1.25f
    /** Where the wordless card stands: on the side away from the menu, over no ledge, no rope of the way up and nobody on it. */
    fun hint(ctx: SceneContext): Vector3 {
        thought?.takeIf { it.fits(mountain, P3(ctx.eye.x, ctx.eye.y, ctx.eye.z), 0.15f) }?.hint?.let { return Vector3(it.at.x, it.at.y, it.at.z) }
        val m = mountain ?: return ctx.ahead(0.55f, ctx.eyeHeight - 0.2f, 0.35f * side); val a = atan2(-(m.x - ctx.eye.x), -(m.z - ctx.eye.z)) - 0.72f * side
        return Vector3(ctx.eye.x - sin(a) * 0.72f, m.y + 0.42f, ctx.eye.z - cos(a) * 0.72f)
    }
    /** How far to the side of a mountain [d] metres away the menu must turn so that no rock is in or before it (MenuSpotTest: all the levels). */
    internal fun aside(d: Float) = (1.33f - (d - 0.60f) * 2f).coerceIn(0.8f, 1.33f)
    /** Where the menu opens now, for autoplay's hand: [menuSpot], else ahead of the face as the kit does it. */
    fun menu(ctx: SceneContext) = menuSpot(ctx) ?: Vector3(ctx.eye.x - sin(ctx.yaw) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(ctx.yaw) * MENU_AHEAD)

    /** The point of the panel at [c] that is [right] and [up] metres from its middle. */
    fun on(ctx: SceneContext, c: Vector3, right: Float, up: Float): P3 {
        val a = atan2(ctx.eye.x - c.x, ctx.eye.z - c.z)
        return P3(c.x + cos(a) * right, c.y + up, c.z - sin(a) * right)
    }

    /** Whether the gaze meets the [w] x [h] metre panel at [c], or [pinch] is at it. Panels turn to the eye, upright. */
    fun hit(ctx: SceneContext, c: Vector3, w: Float, h: Float, pinch: Vector3): Boolean {
        val e = ctx.eye; val d = ctx.look
        val a = atan2(e.x - c.x, e.z - c.z)
        val rx = cos(a); val rz = -sin(a); val nx = sin(a); val nz = cos(a)
        fun inside(x: Float, y: Float, z: Float) = abs((x - c.x) * rx + (z - c.z) * rz) <= w / 2 + EDGE && abs(y - c.y) <= h / 2 + EDGE
        if (abs((pinch.x - c.x) * nx + (pinch.z - c.z) * nz) < TOUCH && inside(pinch.x, pinch.y, pinch.z)) return true
        val toward = d.x * nx + d.z * nz
        if (toward > -1e-3f) return false
        val t = ((c.x - e.x) * nx + (c.z - e.z) * nz) / toward
        return t > 0f && inside(e.x + d.x * t, e.y + d.y * t, e.z + d.z * t)
    }
}
