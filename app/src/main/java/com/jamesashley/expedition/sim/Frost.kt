package com.jamesashley.expedition.sim

/** Ledges of ice (full-game-rules.md, "Ice"): they groan at the first boot, crack, fall with their ropes, and freeze back. */
internal class Frost(private val trek: Trek, val on: Boolean) {
    private val w = trek.w; private val tu = trek.tu

    private val ice = if (on) w.anchors.filter { it.ground == Ground.Ice } else emptyList()

    fun step(dt: Float) {
        for (i in ice.indices) {
            val l = ice[i]
            if (l.iced < 0f) {
                // Where a flag stands or is to stand the ice holds: they have to wait there.
                if (l !== w.goal && l !== trek.start && trek.party.standsOn(l)) { l.iced = 0f; w.events.add(Event.Ice(l.at, 0)) }
                continue
            }
            // A rope leads on: it holds until the last of them is off it, and goes behind them.
            val was = l.iced; l.iced += dt; if (l.iced >= tu.iceFall && was < tu.iceFall && crossed(l)) l.iced = was
            l.crack = (l.iced / tu.iceFall).coerceAtMost(1f)
            if (was < tu.iceCrack && l.iced >= tu.iceCrack) w.events.add(Event.Ice(l.at, 1))
            if (was < tu.iceFall && l.iced >= tu.iceFall) { w.events.add(Event.Ice(l.at, 2)); fall(l) }
            if (l.iced >= tu.iceFall + tu.iceBack) { l.iced = -1f; l.crack = 0f; w.age++ }
        }
    }
    /** Somebody stands on ice that has groaned: no time to lose. */
    val ticks: Boolean get() { for (l in ice) if (l.iced >= 0f && trek.party.standsOn(l)) return true; return false }
    private fun crossed(l: Ledge): Boolean {
        val g = trek.gather; val leads = g !== l && w.connected(l, g)
        for (c in trek.party.all) if (c.ledge === l && leads || c.on.let { it != null && (it.a === l || it.b === l) } && (leads || c.last === l)) return true
        return false
    }
    /** Its ropes come back to the coil. Who stands on it tumbles; who is on a rope near its other end makes it there. */
    private fun fall(l: Ledge) {
        if (trek.pulling?.from === l) trek.recoil()
        // Nobody sets out over them any more while the others are seen to.
        for (r in w.ropes) if (r.a === l || r.b === l) r.leaving = true
        w.age++
        for (c in trek.party.all) {
            val r = c.on; if (c.ledge === l) { trek.troop.tumble(c); continue }
            if (r == null || r.a !== l && r.b !== l) continue
            val far = r.other(l); val left = if (c.last === l) r.span - c.gone else c.gone; if (left <= NEAR) trek.troop.comeTo(c, far) else trek.troop.tumble(c)
        }
        for (i in w.ropes.indices.reversed()) { val r = w.ropes[i]; if (r.a === l || r.b === l) trek.drop(r) }
        w.age++; trek.party.moved = true
    }
    private companion object { const val NEAR = 0.10f }
}
