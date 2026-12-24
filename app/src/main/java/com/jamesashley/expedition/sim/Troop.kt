package com.jamesashley.expedition.sim

/** The party of the full game: goes where [Trek] says the climb goes on, and does what the ideas ask (full-game-rules.md). */
internal class Troop(w: World, eyeNow: () -> P3, planted: (Ledge, Walker) -> Unit) : Party(w, eyeNow, planted) {
    lateinit var trek: Trek

    override val pace get() = if (trek.through) tu.trekHurry else tu.trekPace
    override val uphill get() = tu.trekSlow
    override val home get() = trek.main
    /** Along the ropes where a way is whole; else as the crow flies, behind everyone who has a way. */
    override fun leftFrom(l: Ledge): Float {
        val g = w.goal ?: return 0f; val d = w.reach(g).dist[l.ix]; return if (d < FAR) d else NO_WAY + l.at.to(g.at)
    }

    override fun plan(c: Walker, dt: Float) {
        val p = c.ledge ?: return; val g = w.goal ?: return; if (w.phase != Phase.Climb || p === g) return
        val to = if (w.connected(p, g)) g else trek.gather
        c.stray = if (to === p || w.connected(p, to)) 0f else c.stray + dt
        if (trek.carry.busy) c.stray = minOf(c.stray, tu.strayPulse)
        if (c.stray >= (if (trek.carry.on) tu.palmStrand else tu.trekStrand)) { c.ledge = null; c.state = ClimberState.Tent; c.out = tu.respawn; return }
        if (to !== p) { w.reach(to).via[p.ix]?.let { if (it.zip && it.top === p) ride(c, it, p) else if (roomOn(it, p)) setOff(c, it, p) }; if (c.stray == 0f) return }
        if (!firstAt(c, p)) return
        for (r in w.ropes) if ((r.a === p || r.b === p) && trek.barred(r, p)) { goTug(c, r, p); return }
        c.pointing = if (c.tried) (trek.todo?.second ?: g).at else g.at
    }
    /** The lowest number on a ledge does the pointing and tugging there. */
    private fun firstAt(c: Walker, p: Ledge): Boolean { for (o in all) if (o.id < c.id && o.ledge === p) return false; return true }

    /** Tugged once: nobody will ever cross it, so it comes off (decision 4). */
    override fun tried(r: Cord) { if (!r.fixed && !r.leaving) { r.leaving = true; r.recoil = true; w.age++ } }

    // ---- zip lines ----

    /** Lets go down [r], a gap behind the one before. Evan lets everybody else go first. */
    private fun ride(c: Walker, r: Cord, p: Ledge) {
        var last = true
        for (o in all) {
            if (o === c) continue
            if (o.on === r && o.last === p && o.state == ClimberState.Zip && o.gone < tu.zipGap) return
            if (o.ledge === p || o.on.let { it != null && o.state != ClimberState.Tug && it.other(o.last!!) === p }) last = false
        }
        if (c.id == EVAN && !last) return
        head(c, r, p); c.state = ClimberState.Zip; c.speed = tu.zipLeast; c.wild = last; w.events.add(Event.Zipped(p.at, c.id, last))
    }
    override fun act(c: Walker, dt: Float) {
        when (c.state) {
            ClimberState.Zip -> {
                val r = c.on!!; val s = r.slope(c.ropeT) * c.dir; val k = kotlin.math.sqrt(1 + s * s)
                c.speed = (c.speed + (-s / k * tu.zipPull - c.speed * tu.zipDrag) * dt).coerceIn(tu.zipLeast, tu.zipMost)
                val m = c.speed * dt; c.gone += m; c.walked += m; c.ropeT = (c.ropeT + c.dir * m / (r.d * k)).coerceIn(0f, 1f)
                if (c.ropeT == (if (c.dir > 0) 1f else 0f)) { val l = r.other(c.last!!); if (c.wild) fly(c, r, l) else arrive(c, l) }
            }
            ClimberState.Fly -> if (c.clock >= tu.flyTime) { c.back = c.last; c.state = ClimberState.Tent; c.out = tu.flyBack }
            else -> {}
        }
    }
    /** Past the end of [r] at [l], out into the open: on the way they had, turned toward the player as far as the rock wants it. */
    private fun fly(c: Walker, r: Cord, l: Ledge) {
        val a = r.other(l).at; val on = P3(l.at.x - a.x, 0f, l.at.z - a.z).unit(); val you = P3(eye.x - l.at.x, 0f, eye.z - l.at.z).unit(); var way = you
        for (k in LEANS) { val d = (on + you * k).unit(); val e = l.at + d * tu.flyFar; if (trek.surfaces.depth(e) > CLEAR && trek.surfaces.depth(e - d * (tu.flyFar / 2)) > CLEAR / 2) { way = d; break } }
        c.on = null; c.ledge = null; c.last = l; c.fell = l.at; c.flight = way; c.state = ClimberState.Fly; c.wild = false
    }
    override fun aloft(c: Walker): Boolean {
        when (c.state) {
            ClimberState.Fly -> {
                val p = (c.clock / tu.flyTime).coerceIn(0f, 1f); val out = tu.flyFar * (1 - (1 - p) * (1 - p))
                f[0] = c.fell.x + c.flight.x * out; f[2] = c.fell.z + c.flight.z * out; f[1] = maxOf(trek.low, c.fell.y + tu.flyUp * 4 * p * (1 - p) - tu.flyFar * p * p * p)
                face(c, c.flight.x, c.flight.z); c.slope = 0f
            }
            ClimberState.Held -> { f[0] = c.fell.x + c.held.x; f[1] = c.fell.y + c.held.y; f[2] = c.fell.z + c.held.z }
            ClimberState.Tent -> { val l = c.back ?: return false; f[0] = l.at.x; f[1] = l.at.y; f[2] = l.at.z }
            ClimberState.Ride -> trek.carry.seat(c, f)
            else -> return false
        }
        return true
    }
    override fun comeOut(c: Walker) { val l = c.back?.takeIf { it in w.anchors }; c.back = null; if (l != null) comeTo(c, l) else super.comeOut(c) }
    /** Stands on [l] from now on, as if a rope had led there. */
    fun comeTo(c: Walker, l: Ledge) = arrive(c, l)
    /** Out of the air, into fingers. */
    override fun taken(c: Walker) { if (c.state == ClimberState.Fly) { c.held = P3.ZERO; w.events.add(Event.Caught(c.at, c.id)) }; super.taken(c) }
    override fun letGo(c: Walker) { if (c.on != null) super.letGo(c) else { comeTo(c, c.last?.takeIf { it in w.anchors } ?: home); c.wave = tu.waveTime } }
    fun face(c: Walker, to: P3) = face(c, to.x - c.at.x, to.z - c.at.z)

    override fun atGoal(l: Ledge, c: Walker) = trek.reached(l, c)

    /** Against the rock as it is, not against floating stones. */
    override fun covered(x: Float, y: Float, z: Float): Boolean {
        val eye = eye; val p = P3(x, y, z); val v = p - eye; val d = v.len(); if (d < 0.01f) return false
        val s = trek.surfaces.along(eye, v * (1f / d), d) ?: return false; return !s.room && s.at.to(eye) < d - BEHIND
    }

    private companion object { const val NO_WAY = 100f; const val BEHIND = 0.01f; const val EVAN = 4
        /** How far a flight turns toward the player, tried in turn; metres it keeps from the rock. */
        val LEANS = floatArrayOf(0.5f, 1.2f, 3f); const val CLEAR = 0.04f }
}
