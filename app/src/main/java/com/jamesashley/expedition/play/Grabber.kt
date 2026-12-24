package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.MENU_AHEAD
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.Hands.Pinch
import com.jamesashley.expedition.kit.platform.TipPinch
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Hands
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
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
    /** A pinch taken though it was not quite closed ([shut]): how far apart the tips open it; 0 for any other. */
    private val opens = FloatArray(2)
    /** What this hand took it took by the look, from afar; and where it closed. */
    private val afar = BooleanArray(2); private val began = arrayOf(P3.ZERO, P3.ZERO)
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
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val look = P3(ctx.look.x, ctx.look.y, ctx.look.z)
        // The kit's clock runs on under the menu while this is not called, and adds 0.1 s a frame at most.
        val back = ctx.time - last > PAUSED
        last = ctx.time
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
            val at = P3(p.point.x, p.point.y, p.point.z)
            if (shut(to, k, p, at)) {
                // Still closed from pressing Begin, Restart or Resume: not meant for the mountain.
                if (back && !down[k]) spent[k] = true
                if (!down[k] && !spent[k]) {
                    // While the other hand pulls nothing lights, so then the distance says it.
                    val near = atSomething(to, k, at) || down[1 - k] && afar[1 - k] && (to as? Run)?.anchors?.any { it.at.to(at) <= REACH } == true
                    if (!near && onPanel(to, p.point)) { spent[k] = true; Log.i(Kit.TAG, "grab: hand $k pinched on a panel, ignored") }
                    else if (!near && resting(to, k)) { spent[k] = true; Log.i(Kit.TAG, "grab: hand $k closed at rest while the other is at work, ignored") }
                    else {
                        // A hand at the thing itself wins over one that took something from afar and has gone nowhere with it.
                        if (near && down[1 - k] && afar[1 - k] && now[1 - k]?.point?.let { P3(it.x, it.y, it.z).to(began[1 - k]) < STAYED } == true) { to.cancel(); down[1 - k] = false; spent[1 - k] = true; Log.i(Kit.TAG, "grab: hand $k takes over") }
                        down[k] = true; afar[k] = !near; began[k] = at
                        val coil = if (near) null else (to as? Run)?.takeIf { vague(it) }?.let { (it.coilOn.at - eye).unit() }?.takeIf { (it dot look) > TOWARDS }
                        to.grab(k, at, eye, coil ?: look)
                    }
                }
                to.move(k, at, eye, look)
            } else {
                spent[k] = false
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
        val took = to.grab(stand, at, eye, look)
        Log.i(Kit.TAG, "grab: the system's pinch (${s.by}) on $key took $took, hands ${if (ctx.handsLive) "seen" else "not seen"}")
    }

    /**
     * They look at nothing that can be taken. Before the first rope, or while only the head tells where they look, a pinch then means the
     * rope on the coil.
     */
    private fun vague(run: Run) = run.hover == null && (!ctx.lookFromEyes || run.ropes.none { !it.fixed })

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
     * Whether hand [k] pinches. Fingers that came together at a ring and stopped just short of it count too, until they part again: at
     * the thing itself nobody means anything else, and the headset may never show the tips nearer.
     */
    private fun shut(to: Hands, k: Int, p: Pinch, at: P3): Boolean {
        if (p.closed) { if (opens[k] > 0f) opens[k] = maxOf(opens[k], TipPinch.OPENS); return true }
        if (opens[k] > 0f && down[k]) { if (p.gap < opens[k]) return true } else if (p.almost && !down[k] && !spent[k] && atSomething(to, k, at)) {
            opens[k] = maxOf(TipPinch.OPENS, p.gap + PARTS_BY); Log.i(Kit.TAG, "grab: hand $k almost pinched at it, tips %.0f mm".format(p.gap * 1000)); return true
        }
        opens[k] = 0f; return false
    }

    /**
     * The hand that closed far from everything does nothing, for the other one is at work: at a ledge, or holding what it took there. So
     * a loose fist in the lap, which reads as a pinch, takes nothing. A hand that merely lies open beside the mountain does not count.
     */
    private fun resting(to: Hands, k: Int): Boolean {
        if (down[1 - k] && !afar[1 - k]) return true
        val o = now[1 - k]?.point ?: return false; val run = to as? Run ?: return false
        val q = P3(o.x, o.y, o.z); return run.anchors.any { it.at.to(q) <= REACH }
    }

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
            ((to as? Run)?.result != null && Boards.hit(ctx, Boards.result(ctx), PanelSize.RESULT_W * Boards.resultScale * ctx.mPerDp,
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
        private const val PAUSED = 0.15f; /** A hand that took from afar and has moved less than this since has not begun to pull, metres. */ private const val STAYED = 0.08f; private val REACH = com.jamesashley.expedition.sim.Tuning().handZone
        const val CLIMBER = 0; const val ANCHOR = 1; const val ROPE = 2; const val BASKET = 3; const val AROUND = 4
        private val WHOLE = Mark(AROUND, 0); private val BELOW = Mark(AROUND, 1)
        /** Where the view lays the coil from its anchor (PeakView): to the side at the camp, elsewhere, and back; metres. */
        private const val COIL_U = 0.062f; private const val COIL_UP = -0.050f; private const val COIL_V = -0.036f
        /** Cosine of how far beside the coil a look still is at the mountain: 18 degrees. */
        private const val TOWARDS = 0.951f
        /** An almost closed pinch opens when the tips are this much further apart than they were, metres. */
        private const val PARTS_BY = 0.012f
        /** Where along a rope it can be taken. */
        private val PARTS = floatArrayOf(0.5f, 0.3f, 0.7f)
        /** The unseen balls the system's gaze must meet: 4 to 5 degrees each way at arm's length. */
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
    /** The foot of the mountain that stands now: the result panel goes beside it. */
    var mountain: P3? = null
    /** Its ledges and peaks, which no panel may stand among. */
    var outline: List<P3> = emptyList()
    /** How near a panel's face a pinch must be to be on it, and the slack round its edge, metres. */
    private const val TOUCH = 0.06f; private const val EDGE = 0.01f

    /** 1: panels stand to the left; -1: to the right, for the left-handed. */
    val side get() = if (Kit.leftHanded) -1f else 1f
    fun bar(ctx: SceneContext) = ctx.barSpot()
    /** Metres from the bar's middle, to the right, of its [button]: "quit", "restart" or "menu". The inner one is always Menu. */
    fun barKey(ctx: SceneContext, button: String) = side * ctx.mPerDp * when (button) { "quit" -> -212f; "menu" -> 212f; else -> 0f }
    fun title(ctx: SceneContext) = ctx.ahead(0.75f, ctx.eyeHeight - 0.12f)
    /** Where the result card stands since [settle], and its size there: the nearer, the smaller, so that it always looks the same. */
    private var card: Vector3? = null
    var resultScale = 1f; private set
    fun result(ctx: SceneContext): Vector3 = card ?: ctx.ahead(CARD, ctx.eyeHeight - 0.08f, -0.50f * side)

    /**
     * The climb is over: the card may hide bare rock now, but not the [party], and nobody should have to look for it. It
     * stands right beside them as the player sees it, on the side where it hides fewer ledges, before the rock there.
     */
    fun settle(ctx: SceneContext, party: List<P3>) {
        val e = P3(ctx.eye.x, ctx.eyeHeight, ctx.eye.z); home = e; resultScale = 1f; card = null
        if (mountain == null || party.isEmpty()) return
        fun angle(p: P3) = atan2(-(p.x - e.x), -(p.z - e.z))
        fun off(a: Float, b: Float): Float { var d = a - b; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat(); return d }
        val at = angle(P3(party.map { it.x }.average().toFloat(), 0f, party.map { it.z }.average().toFloat()))
        val half = atan2(com.jamesashley.expedition.ui.PanelSize.RESULT_W * ctx.mPerDp / 2, CARD)
        fun middle(s: Float) = at + s * (party.maxOf { off(angle(it), at) * s }.coerceIn(0f, 0.3f) + 0.07f + half)
        fun behind(s: Float) = outline.filter { abs(off(angle(it), middle(s))) < half + 0.12f }
        // Never so far from the mountain's middle that the head must turn for it: then rather over rock.
        val mid = angle(mountain!!); fun far(s: Float) = abs(off(middle(s), mid)) > ASIDE
        val s = if (far(side) != far(-side)) (if (far(side)) -side else side) else if (behind(-side).size < behind(side).size) -side else side
        val d = ((behind(s).minOfOrNull { sqrt((it.x - e.x) * (it.x - e.x) + (it.z - e.z) * (it.z - e.z)) } ?: 1f) - 0.14f).coerceIn(0.42f, CARD)
        resultScale = d / CARD; val a = middle(s)
        card = Vector3(e.x - sin(a) * d, ctx.eyeHeight - 0.08f * resultScale, e.z - cos(a) * d)
    }
    /** Metres to the card where it stands free. */
    private const val CARD = 0.68f
    /** The most the card may stand to the side of the mountain, radians. */
    private const val ASIDE = 0.85f
    /** Where the player's head was when the result came up. */
    var home = P3.ZERO
    /** Where the menu opens while a mountain stands: beside it, on the result panel's side; null when none does. For FuiScene.menuSpot. */
    fun menuSpot(ctx: SceneContext): Vector3? = mountain?.let { m ->
        val x = m.x - ctx.eye.x; val z = m.z - ctx.eye.z; val a = atan2(-x, -z) + side * aside(sqrt(x * x + z * z))
        Vector3(ctx.eye.x - sin(a) * MENU_AHEAD, ctx.eyeHeight - 0.06f, ctx.eye.z - cos(a) * MENU_AHEAD)
    }
    /** How far to the side of a mountain [d] metres away the menu must turn so that no rock is in or before it (MenuSpotTest: all the levels). */
    internal fun aside(d: Float) = (1.27f - (d - 0.60f) * 2f).coerceIn(0.8f, 1.25f)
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
