package com.jamesashley.expedition.sim

import kotlin.math.exp

/**
 * The haul (full-game-rules.md, "Haul"): a basket on a rope over a pulley at [top]. The handle is pulled down hand over hand;
 * let go, the basket slips back to its last notch.
 */
internal class Hoist(private val trek: Trek, val top: Ledge, val bottom: Ledge) {
    private val w = trek.w; private val tu = trek.tu
    var up = 0f; private set
    val done get() = up >= 1f
    private var notch = 0
    /** Metres of rope from the start to the top: what weighs less comes up with less. */
    val pull = tu.haulPull * (trek.level.haul?.weight ?: 1f)
    private val out = P3(top.normal.x, 0f, top.normal.z).unit()
    private val pulley = top.at + out * AWAY + P3(0f, HIGH, 0f)
    private val from = P3(bottom.normal.x, 0f, bottom.normal.z).unit().let { bottom.at + it * STANDS + P3(0f, tu.rimUp, 0f) }
    private val to = top.at + out * STANDS + P3(0f, LANDS, 0f)
    /** The handle's place: to the right of the pulley, unless it stands clearer of the ledge's ring on the left, as the player sees it. */
    private val rest = hung(1f).let { r -> val l = hung(-1f); if (apart(r) >= APART || apart(r) >= apart(l)) r else l }
    private fun hung(side: Float) = pulley + w.across * (side * ASIDE) + P3(trek.eye.x - pulley.x, 0f, trek.eye.z - pulley.z).unit() * FRONT + P3(0f, -HANGS, 0f)
    private fun apart(p: P3) = angle(trek.eye, (p - trek.eye).unit(), top.at)
    private var handle = rest
    /** How far the way up swings out from the rock, metres: no more than it takes to stay clear. */
    private val swing: Float
    /** The hand that pulls, where it was, and whether it holds from afar; the other one if both hold. */
    private var hand = -1; private var was = P3.ZERO; private val holds = BooleanArray(2)

    init {
        var s = 0f; while (s < MOST && (2..9).any { trek.surfaces.depth(way(it / 10f, s)) < CLEAR }) s += 0.02f
        swing = s
    }
    private fun way(u: Float, s: Float) = from + (to - from) * u + out * (s * 4 * u * (1 - u))
    private var atUp = -1f; private var atWas = P3.ZERO
    val at: P3 get() { if (atUp != up) { atUp = up; atWas = way(up, swing) }; return atWas }
    private var basket: Basket? = null
    /** The same one until something about it changes. */
    val shown: Basket get() {
        val n = notch / tu.haulNotches.toFloat(); val held = hand >= 0
        basket?.let { if (it.up == up && it.handle === handle && it.notch == n && it.held == held) return it }
        return Basket(up, at, pulley, handle, n, held).also { basket = it }
    }
    /** It can be pulled now: from the start where it stands in the camp, else once its load is there. */
    val open get() = !done && trek.still <= 0f && w.phase == Phase.Climb && (bottom === w.camp || trek.level.legs[trek.leg].basket)

    /** A pinch on the handle or the rope over it. */
    fun take(h: Int, p: P3, eye: P3, look: P3): Boolean {
        if (!meant(p, eye, look)) return false
        holds[h] = true; hand = h; was = p; w.events.add(Event.Grabbed(handle, Target.Basket)); known = true; return true
    }
    /** Whether a pinch now takes it: by hand and by gaze, where the handle is nearer than anything else. */
    fun meant(p: P3, eye: P3, look: P3): Boolean {
        if (!open) return false
        val x = p.x - handle.x; val z = p.z - handle.z; val y = p.y - p.y.coerceIn(minOf(handle.y, pulley.y), maxOf(handle.y, pulley.y)); val near = kotlin.math.sqrt(x * x + y * y + z * z)
        // What is nearer to the fingers is meant, unless nothing but the basket is missing.
        if (near <= tu.haulGrab) {
            if (!trek.pullNow) {
                for (l in w.ledges) if (l.at.to(p) < near) return false
                for (r in w.cords) if (!r.leaving && r.near(p) < near) return false
            }
            for (c in trek.party.all) if (c.catchable && c.at.to(p) < near) return false
        } else {
            val a = angle(eye, look, handle); if (a > trek.wide) return false
            // Nothing but the basket is missing: what is beside it must be nearer to the look by far.
            val more = if (trek.pullNow) FAVOUR else 0f
            for (l in w.ledges) if (!trek.pullNow && l.at.to(p) <= tu.handZone || angle(eye, look, l.at) + more < a) return false
            for (r in w.cords) if (!r.leaving && (r.near(p) <= tu.grabRope || r.near(eye, look) + more < a)) return false
            for (c in trek.party.all) if (c.catchable && angle(eye, look, c.at) <= tu.gazeWide) return false
        }
        return true
    }
    fun letGo(h: Int) { holds[h] = false; if (hand == h) { hand = if (holds[1 - h]) 1 - h else -1; if (hand >= 0) was = trek.hands[hand].at else if (trek.breath <= 0f && up * tu.haulNotches - notch > SLIPS) { w.events.add(Event.Hauled(at, false)); trek.failed() } } }
    /** Somebody has pulled at it: the lesson is over. */
    var known = false; private set

    /** The handle runs back to its place. */
    private fun back(dt: Float) {
        val k = 1 - exp(-dt * BACK); val x = handle.x + (rest.x - handle.x) * k; val y = handle.y + (rest.y - handle.y) * k; val z = handle.z + (rest.z - handle.z) * k
        if (x != handle.x || y != handle.y || z != handle.z) handle = P3(x, y, z)
    }
    fun step(dt: Float) {
        if (done) { back(dt); return }
        val floor = notch / tu.haulNotches.toFloat()
        if (hand >= 0) {
            val h = trek.hands[hand]; if (h.tracked) { val d = was.y - h.at.y; handle += h.at - was; if (handle.y < rest.y - LOWEST) handle = P3(handle.x, rest.y - LOWEST, handle.z); was = h.at; up = (up + d / pull).coerceIn(floor, 1f) }
        } else { if (trek.breath <= 0f) up = maxOf(floor, up - tu.haulSlip * dt); back(dt) }
        val n = (up * tu.haulNotches + 1e-3f).toInt()
        if (n >= tu.haulNotches) up = 1f
        if (n > notch) { notch = n; w.events.add(Event.Hauled(at, true)); trek.cheerHaul() }
        if (done) finish()
    }
    fun finish() { up = 1f; notch = tu.haulNotches; hand = -1; holds.fill(false); trek.landed() }

    private companion object {
        /** Metres: the pulley before and over the ledge; the basket before the middle of its ledges, and over the upper one; the handle beside, before and under the pulley. */
        /** Degrees the handle may be further from the look, while it is all that is missing. */ const val FAVOUR = 2f; /** Far enough from the ring, degrees. */ const val APART = 5f; const val AWAY = 0.085f; const val HIGH = 0.13f; const val STANDS = 0.036f; const val LANDS = 0.005f; const val ASIDE = 0.05f; const val FRONT = 0.035f; const val HANGS = 0.22f
        /** Most of a swing out, and what the basket keeps from the rock, metres; how quickly the handle runs back; the part of a notch that is worth a sound. */
        const val MOST = 0.16f; const val CLEAR = 0.03f; const val BACK = 14f; /** The knob goes no lower under its place, metres; the rope above it can be pulled on. */ const val LOWEST = 0.30f; const val SLIPS = 0.25f
    }
}
