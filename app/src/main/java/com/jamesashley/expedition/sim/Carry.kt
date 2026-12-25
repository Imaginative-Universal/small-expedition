package com.jamesashley.expedition.sim

import kotlin.math.exp

/**
 * The palm as a ledge (full-game-rules.md, "Palm"): who stands on it, when they step on and off, and the carved wooden hand that
 * comes instead of the player's own for whoever plays by gaze. Asked once a frame, before the party moves.
 */
internal class Carry(private val trek: Trek, val on: Boolean) {
    private val w = trek.w; private val tu = trek.tu
    private class Open { var at: P3? = null; var last = P3.ZERO; var normal = P3.UP; var flat = 0f; var speed = 0f; var known = false }
    private val open = Array(2) { Open() }
    private val aboard = ArrayList<Walker>()
    /** 0, 1: a real hand; [WOOD]; -1 none. */
    private var who = -1
    private var at = P3.ZERO; private var normal = P3.UP; private var steady = 1f; private var lost = 0f
    /** Where they stepped on, and whether the hand has left it since; where they stepped off last and do not step on again yet. */
    private var from: Ledge? = null; private var away = false; private var shy: Ledge? = null; private var shyFor = 0f; private var shyLeg = 0
    private var touch: Ledge? = null; private var touchFor = 0f; private var beat = 0f
    // The carved hand: where it is, the ledge it goes to, the way there and how far along it.
    private var wood: P3? = null; private var woodTo: Ledge? = null; private var woodFrom = P3.ZERO; private var woodWay = 0f; private var woodRest = 0f; private var next: Ledge? = null; private var nextFor = 0f

    /** The ledge the carved hand was called to: only there they step on it. */
    private var asked: Ledge? = null
    /** It has set everybody down: it goes at once. */
    private var served = false
    val all get() = aboard.size == trek.party.all.size
    /** Somebody stands on the carved hand. */
    val loaded get() = who == WOOD && aboard.isNotEmpty()
    /** Someone is on it, or stepping on or off. */
    val busy get() = aboard.isNotEmpty() || touch != null && boarders(touch!!) || woodWay < 1f && woodTo != null
    private var quiet = 0f; private var riders = 0
    /** Where the hand is if somebody has stood on it for `palmHint` and neither it nor they have moved on. */
    val stuck: P3? get() = if (quiet >= (tu.palmHint - trek.fails * tu.trekFail).coerceAtLeast(SOON) && aboard.isNotEmpty() && !trek.farewell) at else null
    private fun rests(dt: Float) {
        val moves = if (who == WOOD) woodWay < 1f || next != null else who < 0 || open[who].speed > MOVES
        quiet = if (aboard.isEmpty() || aboard.size != riders || moves) 0f else quiet + dt; riders = aboard.size
    }
    /** Somebody has stood on it in this run: the lesson is over. */
    var known = false; private set
    val shown: Palm? get() = if (who < 0) null else Palm(if (who == WOOD) 0 else who, at, normal, steady, aboard.size, who == WOOD)

    /** What the player's hand [hand] is now; [p] null: no open palm. */
    fun feel(hand: Int, p: P3?, normal: P3, flat: Float) { val o = open[hand]; o.at = p; if (p != null) { o.normal = normal.unit(); o.flat = flat } }

    private fun track(dt: Float) {
        for (o in open) {
            val p = o.at; if (p == null) { o.known = false; continue }
            val v = if (o.known) p.to(o.last) / dt else 0f; o.speed += (v - o.speed) * (1 - exp(-dt / SMOOTH)); if (!o.known) o.speed = 0f; o.last = p; o.known = true
        }
    }
    private var metFor = 0f
    /** Before the climb begins: an open palm has lain still beside [l] for `palmDwell`, so that they need not be waited for. */
    fun meets(l: Ledge, dt: Float): Boolean {
        if (!on) return false
        track(dt); choose(dt); val yes = who in 0..1 && at.to(l.at) <= tu.palmTouch && steady >= STAND && still(); if (!yes) who = -1; metFor = if (yes) metFor + dt else 0f; return metFor >= tu.palmDwell
    }

    fun step(dt: Float) {
        if (!on) return
        track(dt); glide(dt); choose(dt); rests(dt)
        if (who < 0) { touch = null; return }
        catch()
        val t = beside(); if (t !== touch) { touch = t; touchFor = 0f; beat = 0f }
        val a = from; if (a != null && at.to(a.at) > tu.palmTouch + LEAVE) away = true
        shyFor += dt; val s = shy; if (s != null && (at.to(s.at) > tu.palmTouch + LEAVE || shyFor >= tu.palmPause && trek.leg != shyLeg && trek.helped)) shy = null
        if (t == null || steady < STAND || !still()) { touchFor = 0f; return }
        touchFor += dt; beat -= dt; if (touchFor < tu.palmDwell || beat > 0f) return
        if (aboard.isNotEmpty() && !trek.farewell && (t !== from || away || leads(t))) { if (trek.troop.roomy(t, aboard[0])) off(t) } else if (aboard.size < SEATS && (t !== shy || news(t)) && (who != WOOD || asked === t)) { shy = null; aboard(t) }
    }

    /** The hand they are on was out of sight, or the game paused: where it is seen again they glide there, and do not jump. */
    private var gap = false; private var slip = P3.ZERO; private var lean = P3.ZERO
    fun paused() { gap = true }
    private fun follow(o: Open, dt: Float) {
        val p = o.at!!; if (gap && aboard.isNotEmpty()) { slip = at - p; lean = normal - o.normal }; gap = false
        val far = slip.len(); val k = if (far < NEAR) 0f else 1 - GLIDES * minOf(dt, 1f / 60) / far
        if (k <= 0f) { slip = P3.ZERO; lean = P3.ZERO; at = p; normal = o.normal; return }
        slip = slip * k; lean = lean * k; at = p + slip; normal = (o.normal + lean).unit()
    }
    /** Which hand it is: the one they are on; else one near the mountain, before the carved one. */
    private fun choose(dt: Float) {
        if (aboard.isNotEmpty() && who != WOOD) {
            if (open[who].at == null) { if (trek.breath <= 0f) lost += dt; gap = true; if (lost > tu.lossGrace) { if (w.phase == Phase.Done) underneath() else { setBack(); who = -1 } } else return }
        }
        lost = 0f
        if (who == WOOD && aboard.isNotEmpty()) relieve(dt)
        if (aboard.isEmpty()) {
            who = -1; var least = REACH
            for (k in 0..1) { val p = open[k].at ?: continue; for (l in w.ledges) { val d = l.at.to(p); if (d < least) { least = d; who = k } } }
            if (who < 0 && wood != null) who = WOOD
            if (who < 0) for (k in 0..1) if (open[k].at != null) who = k
            if (who in 0..1) { wood = null; woodTo = null; next = null }
        }
        if (who == WOOD) { at = wood!!; normal = P3.UP; steady = 1f }
        else if (who >= 0) {
            val o = open[who]; follow(o, dt)
            val flat = ((o.flat - tu.palmTilt) / (tu.palmFlat - tu.palmTilt)).coerceIn(0f, 1f); val calm = ((tu.palmFast - o.speed) / (tu.palmFast - tu.palmCalm)).coerceIn(0f, 1f)
            steady += (flat * calm - steady) * (1 - exp(-dt / SMOOTH))
        }
    }
    private var relief = 0f
    /** An open palm held to the carved hand takes them over from it: they glide onto it. */
    private fun relieve(dt: Float) {
        val k = if (woodWay < 1f || w.phase == Phase.Done) -1 else (0..1).firstOrNull { val o = open[it]; o.at.let { p -> p != null && (p.to(at) <= tu.palmTouch || woodTo.let { l -> l != null && l.at.to(p) <= tu.palmTouch }) } && o.flat >= tu.palmFlat && o.speed <= tu.palmCalm / 2 } ?: -1
        relief = if (k < 0) 0f else relief + dt; if (relief < tu.palmDwell) return
        relief = 0f; who = k; gap = true; steady = 1f; wood = null; woodTo = null; next = null; asked = null
    }
    /** Slow enough to step on or off. */
    private fun still() = if (who == WOOD) woodWay >= 1f else open[who].speed <= tu.palmCalm / 2
    private fun beside(): Ledge? {
        if (who == WOOD) return woodTo.takeIf { woodWay >= 1f }
        var best: Ledge? = null; var near = tu.palmTouch; for (l in w.ledges) if (trek.holds(l)) { val d = l.at.to(at); if (d <= near) { near = d; best = l } }; return best
    }
    /** Somebody at [l] would step on: not at the goal, nor where a rope already leads on. */
    private fun boarders(l: Ledge): Boolean { for (c in trek.party.all) if (steps(c, l)) return true; return false }
    private fun steps(c: Walker, l: Ledge): Boolean = c.ledge === l && c.onLedge && (if (trek.farewell) l === w.goal else l !== w.goal && !leads(l))
    /** A rope leads on from [l]: they take that, also those who stand on the palm already. */
    private fun leads(l: Ledge): Boolean { val g = w.goal; return g != null && g !== l && w.connected(l, g) || trek.gather !== l && w.connected(l, trek.gather) || rope(l) }
    /** One tied in this stretch goes from [l] to where the climb can go on. */
    private fun rope(l: Ledge): Boolean { for (r in w.cords) if (!r.fixed && !r.waste && r.opens(l) && (r.a === l || r.b === l) && r.to.let { it != null && it !== l }) return true; return false }

    /** Somebody waits at [l] who has not just come there on this hand: then all of them step on. */
    private fun news(l: Ledge): Boolean { for (c in trek.party.all) if (!c.rode && steps(c, l)) return true; return false }

    private fun aboard(l: Ledge) {
        val c = trek.party.all.firstOrNull { steps(it, l) } ?: return
        if (aboard.isEmpty()) { from = l; away = false }
        take(c, l); w.events.add(Event.SteppedOnPalm(l.at, c.id)); beat = tu.palmOn
    }
    private fun take(c: Walker, l: Ledge) {
        var seat = 0; while (aboard.any { it.seat == seat }) seat++
        c.fell = c.at; c.on = null; c.ledge = null; c.last = l; c.stray = 0f; c.seat = seat; c.pointing = null; c.state = ClimberState.Ride; aboard.add(c); known = true; trek.party.moved = true
    }
    private fun off(l: Ledge) {
        val c = aboard.removeAt(0); asked = null; served = aboard.isEmpty(); w.events.add(Event.SteppedOffPalm(l.at, c.id)); beat = tu.palmOff
        if (shy !== l) { shy = l; shyFor = 0f; shyLeg = trek.leg; for (o in trek.party.all) o.rode = false }
        c.rode = true
        trek.troop.comeTo(c, l); if (aboard.isEmpty()) from = null
    }
    /** Whoever shot off a zip line lands on an open palm. */
    private fun catch() { for (c in trek.party.all) if (c.state == ClimberState.Fly && c.at.to(at) <= CATCH && aboard.size < SEATS) { w.events.add(Event.Caught(c.at, c.id)); val l = c.last!!; if (aboard.isEmpty()) { from = l; away = true }; take(c, l) } }
    private fun setBack() { for (c in aboard) { c.sinks = true; trek.party.stand(c, c.last?.takeIf { it in w.anchors } ?: trek.main, ClimberState.Wait) }; aboard.clear(); from = null }
    fun end() { aboard.clear(); who = -1; wood = null; woodTo = null; touch = null }

    /** The palm's own right and front, for the normal they were reckoned from. */
    private var turned: P3? = null; private var side = P3.ZERO; private var front = P3.ZERO
    /** Where [c] is on it: a step over from the ledge, then two rows of three and one behind, turned with the palm. */
    fun seat(c: Walker, f: FloatArray) {
        val n = normal; if (n !== turned) { turned = n; side = (w.across - n * (w.across dot n)).unit(); front = side.cross(n) }; val x = side; val z = front; val i = c.seat
        val u = if (i == 6) 0f else (i % 3 - 1) * SEAT; val v = if (i == 6) -SEAT * 1.6f else if (i < 3) SEAT * 0.55f else -SEAT * 0.55f
        val k = (c.clock / STEP).coerceIn(0f, 1f)
        f[0] = c.fell.x + (at.x + x.x * u + z.x * v - c.fell.x) * k; f[1] = c.fell.y + (at.y + x.y * u + z.y * v - c.fell.y) * k; f[2] = c.fell.z + (at.z + x.z * u + z.z * v - c.fell.z) * k
        trek.troop.face(c, trek.eye); c.slope = 0f
    }

    // ---- the carved hand ----

    /** It lies at [l], or is on its way there. */
    fun waits(l: Ledge) = wood != null && woodTo === l
    /** Comes to [l], from out of the player's side when it is not there yet; called to where it lies, it takes them on again. */
    fun call(l: Ledge) {
        if (who in 0..1 && aboard.isNotEmpty()) return
        asked = l; served = false
        if (wood == null) { wood = beside(l) + toward(l) * 0.25f + P3(0f, -0.08f, 0f); go(l) }
        else if (woodTo === l) { if (woodWay >= 1f) shy = null }
        else { next = l; nextFor = 0f }
    }
    /** The end, and the hand that held them has gone: the carved one is there in its place, so that nobody falls out of the last scene. */
    private fun underneath() { who = WOOD; wood = at; woodTo = w.goal; woodWay = 1f; next = null }
    /** An open hand of the player's own comes near [p]. */
    fun near(p: P3): Boolean { for (o in open) if (o.at.let { it != null && it.to(p) <= tu.palmNear }) return true; return false }
    /** An open hand of the player's own is to be seen. */
    val offered get() = open[0].at != null || open[1].at != null
    private fun toward(l: Ledge) = P3(trek.eye.x - l.at.x, 0f, trek.eye.z - l.at.z).unit()
    private fun beside(l: Ledge): P3 { val n = P3(l.normal.x, 0f, l.normal.z); return l.at + (if (n.len() > 0.3f) (n.unit() + toward(l)).unit() else toward(l)) * tu.woodOff }
    private fun go(l: Ledge) { woodFrom = wood!!; woodTo = l; woodWay = 0f; woodRest = 0f }
    private fun glide(dt: Float) {
        val p = wood ?: return; val n = next
        // Called on while they are still stepping on: it waits for the last of them.
        if (n != null) { nextFor += dt; val t = woodTo; if (woodWay < 1f || t == null || t === shy || !boarders(t) || aboard.size >= SEATS || nextFor > PATIENCE) { next = null; go(n) } }
        val to = woodTo ?: return
        if (woodWay < 1f) {
            val e = beside(to); val far = woodFrom.to(e).coerceAtLeast(0.01f); woodWay = (woodWay + dt * tu.woodSpeed / far).coerceAtMost(1f)
            val s = woodWay * woodWay * (3 - 2 * woodWay); wood = woodFrom + (e - woodFrom) * s + toward(to) * (far * BULGE * 4 * s * (1 - s))
        } else if (aboard.isEmpty() && (served || !boarders(to))) { woodRest += dt; if (woodRest >= if (served) tu.woodDone else tu.woodRest) { wood = null; woodTo = null } } else { woodRest = 0f; wood = p }
    }

    private companion object {
        /** How fast they glide to a hand seen again, metres a second; so near that it is there. */ const val GLIDES = 0.8f; const val NEAR = 1e-4f
        const val WOOD = 2; const val SEATS = 7
        /** Seconds: how quickly a hand's speed and steadiness follow; a step from ledge to palm; how long the carved hand waits for stragglers. */
        const val SMOOTH = 0.12f; const val STEP = 0.4f; const val PATIENCE = 4f
        /** Metres: how near the mountain a hand counts; beyond the touch before a ledge is left; between two on the palm; a catch. */
        const val REACH = 0.30f; const val LEAVE = 0.03f; const val SEAT = 0.026f; const val CATCH = 0.10f
        /** Steady enough to walk on; how far the carved hand swings out, of its way. */
        const val STAND = 0.5f; /** Least seconds until the ghost palm shows where a hand that rests is to go. */ const val SOON = 1f; /** Faster than this a hand is on its way, metres a second. */ const val MOVES = 0.05f; const val BULGE = 0.18f
    }
}
