package com.jamesashley.expedition.sim

/** The party of the full game: goes where [Trek] says the climb goes on, and does what the ideas ask (full-game-rules.md). */
internal class Troop(w: World, eyeNow: () -> P3, planted: (Ledge, Walker) -> Unit) : Party(w, eyeNow, planted) {
    lateinit var trek: Trek

    override val pace get() = if (trek.lone) tu.trekPace else if (trek.through || trek.byHand) trek.hurry else if (trek.groans) tu.iceRun else tu.trekPace
    /** Whoever is still behind while others stand waiting already hurries after them. */
    override fun paceOf(c: Walker): Float {
        val p = pace; if (p >= tu.trekBehind || trek.through || c.on == null || c.state == ClimberState.Tug) return p
        // Never into the back of whoever goes before them.
        for (o in all) if (o !== c && o.on === c.on && o.last === c.last && o.occupies && o.gone >= c.gone && (o.gone > c.gone || o.id < c.id) && way(o) - way(c) < tu.spacing * ROOM) return p
        if (trek.held) return trek.across
        val l = trek.gather; if (c.on!!.other(c.last!!) === l && c.on!!.span - c.gone < tu.spacing) return p
        for (o in all) if (o !== c && o.ledge === l && o.onLedge) return tu.trekBehind; return p
    }
    override val uphill get() = tu.trekSlow
    override val home get() = trek.main
    /** Along the ropes where a way is whole; else as the crow flies, behind everyone who has a way. */
    override fun leftFrom(l: Ledge): Float {
        val g = w.goal ?: return 0f; val d = w.reach(g).dist[l.ix]; return if (d < FAR) d else NO_WAY + l.at.to(g.at)
    }

    // ---- over the ledge to the rope, and queues ----

    override val hop get() = HOP
    override val stroll get() = tu.speed * maxOf(pace, if (trek.through || trek.held) tu.trekBehind else tu.trekPace)
    /** To the rim where [c]'s rope begins. */
    private fun stepOut(c: Walker) { c.on!!.still(c.ropeT, f); c.stood = c.at; val x = f[0] - c.at.x; val z = f[2] - c.at.z; c.step = kotlin.math.sqrt(x * x + z * z); c.steps = maxOf(c.step, 1e-4f) }
    /** Metres along [r] from the rim at [p]; less than 0 while still on the ledge. */
    private fun way(o: Walker) = o.gone - o.step
    /** Whether [c] may set out from [p] over [r] now: single file, `spacing` apart, counted from where each one stands. */
    private fun mayGo(c: Walker, r: Cord, p: Ledge): Boolean {
        if (trek.still > 0f && p === trek.hoist?.bottom || trek.lone && anyOut) return false // they are with Hob; one at a time in the first gust
        r.still(if (r.a === p) 0f else 1f, f); val x = f[0] - c.at.x; val z = f[2] - c.at.z; val far = kotlin.math.sqrt(x * x + z * z)
        for (o in all) if (o !== c && o.on === r && o.last === p && o.state != ClimberState.Zip && o.state != ClimberState.Tug && o.occupies && way(o) + far < tu.spacing) return false
        return true
    }
    override fun setsOut(c: Walker, dt: Float): Boolean {
        if (c.dark && c.state != ClimberState.Tug && !c.on!!.leaving) { c.state = ClimberState.Freeze; return true }
        if (c.step <= 0f) return false
        val r = c.on!!; if (r.leaving) { comeTo(c, c.last!!); return true }
        for (o in all) if (o !== c && o.on === r && o.last === c.last && o.occupies && o.state != ClimberState.Zip && way(o).let { it > way(c) || it == way(c) && o.id < c.id } && way(o) - way(c) < tu.spacing * CROWD) return true
        val m = stroll * dt; c.walked += minOf(m, c.step); c.step -= m
        if (c.step > 0f) return true
        c.step = 0f; return false
    }
    override fun follows(c: Walker, at: Ledge) = c.ledge !== at && w.connected(c.ledge!!, at)
    override val hushed get() = trek.still > 0f || trek.breath > 0f
    override fun stands(l: Ledge, i: Int) = if (l === w.camp) CAMP[i] else null
    override fun small(l: Ledge) = l.kind == AnchorKind.Peg
    /** A peg holds `pegRoom`; the others wait on the rope before it, and turn round when the climb goes on elsewhere. */
    override fun queues(c: Walker): Boolean {
        val r = c.on!!; val l = r.other(c.last!!)
        if (r.leaving) { if (l === (r.to ?: l)) turn(c, r); return false }
        if (c.queue) { val g = w.goal; val to = if (g != null && w.connected(l, g)) g else trek.gather; if (to !== l && w.connected(l, to) && w.reach(to).via[l.ix] === r) { turn(c, r); return false } }
        for (o in all) if (o !== c && o.on === r && o.last === c.last && (o.queue || o.state == ClimberState.Freeze) && o.gone >= c.gone && (o.gone > c.gone || o.id < c.id) && way(o) - way(c) < tu.spacing) return true
        if (!small(l) || r.span - c.gone > tu.spacing) return false
        return heads(l, c) >= tu.pegRoom
    }
    /** How many but [c] stand on [l], with those who have not left it yet or come back to it: a tug ends where it began. */
    private fun heads(l: Ledge, c: Walker): Int { var n = 0; for (o in all) if (o !== c && (o.ledge === l || o.on != null && o.last === l && (o.state == ClimberState.Tug || o.gone <= 0f))) n++; return n }
    /** Whether [c] still finds a place on [l]. */
    fun roomy(l: Ledge, c: Walker) = !small(l) || heads(l, c) < tu.pegRoom
    /** Never more on a peg than fit, whatever brings them there: else the ledge they came from, or where the others are. */
    override fun seat(c: Walker, l: Ledge): Ledge {
        if (roomy(l, c)) return l
        for (i in 0..3) { val a = when (i) { 0 -> c.last; 1 -> home; 2 -> trek.start; else -> w.camp } ?: continue; if (a !== l && a in w.anchors && a.crack < 1f && roomy(a, c)) return a }
        return w.camp
    }
    private fun turn(c: Walker, r: Cord) { c.last = r.other(c.last!!); c.dir = -c.dir; c.gone = maxOf(0f, r.span - c.gone); c.queue = false }

    override fun plan(c: Walker, dt: Float) {
        val p = c.ledge ?: return; val g = w.goal ?: return; if (w.phase != Phase.Climb || p === g) return
        val to = if (w.connected(p, g)) g else trek.gather
        if (strands(c, p, to, dt)) return
        if (c.dark && to !== p && c.stray == 0f) { c.state = ClimberState.Freeze; return }
        if (to !== p) { w.reach(to).via[p.ix]?.let { if (it.zip && it.top === p) toRide(c, it, p) else if (mayGo(c, it, p)) { setOff(c, it, p); stepOut(c); if (trek.reuses) moved = true } }; if (c.stray == 0f) return }
        if (!firstAt(c, p)) return
        for (r in w.cords) if ((r.a === p || r.b === p) && trek.barred(r, p)) { goTug(c, r, p); stepOut(c); return }
        c.pointing = trek.answer ?: if (c.tried) (trek.next ?: g).at else g.at
    }
    /** Counts how long [c], at [p] or in the row before it, is cut off from [to]; true: too long, back over the tent. */
    private fun strands(c: Walker, p: Ledge, to: Ledge, dt: Float): Boolean {
        c.stray = if (to === p || w.connected(p, to) || c.id == load && p === trek.hoist?.top && !trek.over) 0f else c.stray + dt
        if (trek.carry.busy) c.stray = minOf(c.stray, tu.strayPulse)
        if (c.stray < (if (trek.carry.on && !trek.over) tu.palmStrand else if (trek.through && !trek.carry.on) minOf(tu.strandLast, tu.trekStrand) else tu.trekStrand)) return false
        c.ledge = null; c.on = null; c.state = ClimberState.Tent; c.out = tu.respawn; return true
    }
    /** The lowest number on a ledge does the pointing and tugging there. */
    private fun firstAt(c: Walker, p: Ledge): Boolean { for (o in all) if (o.id < c.id && o.ledge === p) return false; return true }

    /** It slips from under whoever tried it, and the next rope can be pulled at once. */
    override fun tugged(r: Cord) = tried(r)
    override val tries get() = tu.tryTime
    /** Tugged once: nobody will ever cross it, so it comes off (decision 4). */
    override fun tried(r: Cord) { if (!r.fixed && !r.leaving) { r.leaving = true; r.recoil = true; w.age++ } }

    // ---- zip lines ----

    /** Nobody but [c] still has to come over [r] from [p]: not one there, nor on the way there from however far. */
    private fun alone(c: Walker, r: Cord, p: Ledge): Boolean {
        val g = w.goal; val to = if (g != null && w.connected(p, g)) g else trek.gather; val q = w.reach(to)
        for (o in all) if (o !== c && !(o.on === r && o.last === p && (o.state == ClimberState.Zip || o.gone > 0f))) {
            if (o.on === r && o.last === p) return false
            var at = trek.spot(o) ?: if (o.state == ClimberState.Tent) o.back?.takeIf { it in w.anchors } ?: home else continue
            if (q.dist[at.ix] >= FAR) continue
            while (at !== p && at !== to) at = q.via[at.ix]!!.other(at)
            if (at === p) return false
        }
        return true
    }
    /** To the rim of [p] where the zip line [r] begins. Evan lets everybody else go first; Hob, when he is there. */
    private fun toRide(c: Walker, r: Cord, p: Ledge) {
        if (c.id == (if (all.size > HOB) HOB else EVAN) && !alone(c, r, p) || !mayGo(c, r, p)) return
        head(c, r, p); c.state = ClimberState.Walk; stepOut(c)
    }
    override fun walk(c: Walker, dt: Float) {
        val r = c.on!!; val p = c.last!!
        if (!r.zip || r.top !== p || c.gone > 0f) { super.walk(c, dt); return }
        // At the rim: lets go a gap behind the one before.
        if (r.leaving) { comeTo(c, p); return }
        for (o in all) if (o !== c && o.on === r && o.last === p && o.state == ClimberState.Zip && o.gone < tu.zipGap) return
        r.ridden = true; c.state = ClimberState.Zip; c.speed = tu.zipLeast; // Nobody shoots past the ledge where Hob sits.
        c.wild = !small(r.other(p)) && (r.other(p) !== trek.hoist?.bottom || r.other(p) === w.camp) && alone(c, r, p); w.events.add(Event.Zipped(p.at, c.id, c.wild))
    }
    override fun act(c: Walker, dt: Float) {
        when (c.state) {
            ClimberState.Zip -> {
                val r = c.on!!; val s = r.lean(c.ropeT) * c.dir; val k = kotlin.math.sqrt(1 + s * s)
                c.speed = (c.speed + (-s / k * tu.zipPull - c.speed * tu.zipDrag) * dt).coerceIn(tu.zipLeast, tu.zipMost)
                val l = r.other(c.last!!); val end = row(c, r, l)
                if (end < FAR) {
                    // No room on the peg: they hang from the rope in a row before it.
                    c.speed = minOf(c.speed, maxOf(0f, end - c.gone) * BRAKE); val g = w.goal
                    if (g != null && w.phase == Phase.Climb && strands(c, l, if (w.connected(l, g)) g else trek.gather, dt)) return
                }
                val m = c.speed * dt; c.gone += m; c.walked += m; c.ropeT = (c.ropeT + c.dir * m / (r.run * k)).coerceIn(0f, 1f)
                if (c.ropeT == (if (c.dir > 0) 1f else 0f) && roomy(l, c)) { if (c.wild) fly(c, r, l) else arrive(c, l) }
            }
            ClimberState.Freeze -> if (!c.dark) c.state = if (c.ledge != null) ClimberState.Wait else ClimberState.Walk
            ClimberState.Fly -> if (c.landed >= tu.sits) { c.back = c.last; c.state = ClimberState.Tent; c.out = tu.flyBack }
            else -> {}
        }
    }
    /** How far down [r] a rider may come while the peg [l] has no place left for them, metres; FAR: all the way. */
    private fun row(c: Walker, r: Cord, l: Ledge): Float {
        if (!small(l)) return FAR
        var n = heads(l, c); for (o in all) if (o !== c && o.on === r && o.last === c.last && o.state == ClimberState.Zip && (o.gone > c.gone || o.gone == c.gone && o.id < c.id)) n++
        return if (n < tu.pegRoom) FAR else maxOf(0f, r.span - tu.spacing * (n - tu.pegRoom + 1))
    }
    /** Past the end of [r] at [l], out into the open: on the way they had, turned toward the player as far as the rock wants it. */
    private fun fly(c: Walker, r: Cord, l: Ledge) {
        val a = r.other(l).at; val on = P3(l.at.x - a.x, 0f, l.at.z - a.z).unit(); val you = P3(eye.x - l.at.x, 0f, eye.z - l.at.z).unit(); var way = you
        for (k in LEANS) { val d = (on + you * k).unit(); val e = l.at + d * tu.flyFar; if (trek.surfaces.depth(e) > CLEAR && trek.surfaces.depth(e - d * (tu.flyFar / 2)) > CLEAR / 2) { way = d; break } }
        c.on = null; c.ledge = null; c.last = l; c.fell = l.at; c.flight = way; c.state = ClimberState.Fly; c.wild = false; comeDown(c)
    }
    /** Where the arc of a flight, from [Walker.fell] along [Walker.flight], is at [t] seconds, to [f]. */
    private fun arc(c: Walker, t: Float) {
        val p = (t / tu.flyTime).coerceIn(0f, 1f); val out = tu.flyFar * (1 - (1 - p) * (1 - p))
        f[0] = c.fell.x + c.flight.x * out; f[2] = c.fell.z + c.flight.z * out; f[1] = c.fell.y + tu.flyUp * 4 * p * (1 - p) - tu.flyFar * p * p * p
    }
    /** The arc is flown until it meets something, or to its end; from there they drop to the first place to sit on. */
    private fun comeDown(c: Walker) {
        val g = trek.below.under(c.fell + c.flight * tu.flyFar + P3(0f, tu.flyUp, 0f)); var t = OFF
        while (t < tu.flyTime) { arc(c, t); if (f[1] <= g || trek.surfaces.depth(P3(f[0], f[1], f[2])) < 0f) break; t += GLANCE }
        c.arc = (t - GLANCE).coerceIn(OFF, tu.flyTime); arc(c, c.arc); c.turn = P3(f[0], f[1], f[2]); val p = c.arc / tu.flyTime
        c.sink = maxOf(LEAST, (tu.flyUp * 4 * (2 * p - 1) + 3 * tu.flyFar * p * p) / tu.flyTime); c.land = trek.below.land(c.turn)
        val a = tu.flyDrop; val h = maxOf(0f, c.turn.y - c.land.y); c.air = c.arc + maxOf((kotlin.math.sqrt(c.sink * c.sink + 2 * a * h) - c.sink) / a, c.turn.to(P3(c.land.x, c.turn.y, c.land.z)) / ASIDE, 1e-3f); c.aside = trek.below.aside(c, c.land)
    }
    override fun ground(c: Walker) {
        val l = trek.below.land(c.at); c.land = l; c.aside = trek.below.aside(c, l); c.deep = maxOf(0f, c.at.y - l.y); c.sideX = l.x - c.at.x; c.sideZ = l.z - c.at.z
        // A short fall is over sooner; how long it is until they are back does not change.
        c.air = tu.respawn * LANDED * kotlin.math.sqrt(c.deep / DROP).coerceIn(SHORT, 1f)
    }
    override fun aloft(c: Walker): Boolean {
        when (c.state) {
            ClimberState.Fly -> {
                if (c.clock <= c.arc) arc(c, c.clock) else {
                    val all = c.air - c.arc; val t = minOf(c.clock - c.arc, all); val q = t / all; val s = 1 - (1 - q) * (1 - q)
                    val k = t * (c.sink + tu.flyDrop * t / 2) / (all * (c.sink + tu.flyDrop * all / 2))
                    f[0] = c.turn.x + (c.land.x - c.turn.x) * s; f[1] = c.turn.y + (c.land.y - c.turn.y) * k; f[2] = c.turn.z + (c.land.z - c.turn.z) * s
                }
                bend(c, c.clock / c.air)
                face(c, c.flight.x, c.flight.z); c.slope = 0f
            }
            ClimberState.Held -> { f[0] = c.fell.x + c.held.x; f[1] = c.fell.y + c.held.y; f[2] = c.fell.z + c.held.z }
            ClimberState.Tent -> { val l = c.back ?: return false; f[0] = l.at.x; f[1] = l.at.y; f[2] = l.at.z }
            ClimberState.Ride -> if (c.id == load && loaded) { val b = trek.hoist!!.at; f[0] = b.x; f[1] = b.y + ON_LOAD; f[2] = b.z; face(c, eye) } else trek.carry.seat(c, f)
            else -> return false
        }
        return true
    }
    /** Who the basket is for: hurt Fitz on expedition 7, from the first moment; else Hob, once he is found. */
    val load get() = if (trek.level.id == HURT) FITZ else HOB
    fun hurt(c: Walker) = load == FITZ && c.id == FITZ
    /** Fitz sits in the basket until it is up. */
    val sits get() = load == FITZ && trek.hoist?.done == false
    fun sitDown() { val c = all[FITZ]; c.back = null; c.last = trek.hoist!!.bottom; c.ledge = null; c.on = null; c.state = ClimberState.Ride; loaded = true }
    override fun comeOut(c: Walker) { if (c.id == FITZ && sits) { sitDown(); return }; val l = c.back?.takeIf { it in w.anchors }; c.back = null; if (l != null) comeTo(c, l) else super.comeOut(c) }
    // ---- Hob ----

    /** Hob sits in the basket. */
    var loaded = false; private set
    /** He is found: from now on they are seven, and he is the haul's load. */
    fun join(): Boolean {
        if (all.size > HOB) return false
        val h = Walker(HOB, w.last); all += h; climbers = all.asList(); h.last = trek.hoist!!.bottom; h.state = ClimberState.Ride; loaded = true; h.wave = tu.waveTime; return true
    }
    /** The six are at [l], with him. */
    fun allWith(l: Ledge): Boolean { for (c in all) if (c.id != HOB && c.ledge !== l) return false; return true }
    /** The basket is up: he climbs out at [l]. */
    fun unload(l: Ledge) { if (loaded) { loaded = false; comeTo(all[load], l) } }
    /** Off a ledge that is gone. */
    fun tumble(c: Walker) { c.last = null; c.ledge = null; fall(c) }
    /** The end: nobody stays on a rope, in the air, in the basket or in the tent. */
    fun bringBack() {
        for (c in all) if (c.ledge == null) {
            val r = c.on; val l = if (r != null) { if (c.state == ClimberState.Tug || c.gone < r.span / 2) c.last!! else r.other(c.last!!) } else c.back ?: c.last
            c.back = null; stand(c, l?.takeIf { it in w.anchors } ?: home, ClimberState.Wait)
        }
        loaded = false
    }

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

    private companion object {
        /**
         * The camp, metres to the right of its middle and out from it: in front of the tent and beside it, seen from the player's
         * seat (a little from the right and above). The tent has the left at the back (view/PeakView.kt, TENT_U, TENT_V), the coil
         * the right at the back; between the ring in the middle and the eye nobody stands, nor where a basket waits.
         */
        val CAMP = arrayOf(floatArrayOf(0.0301f, -0.0137f), floatArrayOf(-0.0434f, 0.0341f), floatArrayOf(0.0018f, -0.0171f), floatArrayOf(0.0614f, -0.0087f), floatArrayOf(-0.0592f, 0.0393f), floatArrayOf(0.0375f, -0.0442f), floatArrayOf(-0.0136f, 0.0165f))
        /** A flight: seconds until he is clear of the ledge, seconds between two looks at what is under the arc, the least speed downward and the speed aside after it, metres a second; the shortest fall as a share of a long one. */
        const val OFF = 0.4f; const val GLANCE = 0.05f; const val LEAST = 0.05f; const val ASIDE = 0.4f; const val SHORT = 0.3f
        const val NO_WAY = 100f; const val BEHIND = 0.01f; const val EVAN = 4; const val FITZ = 5; const val HOB = 6; /** The expedition Fitz is hurt on. */ const val HURT = 7; /** Metres over the basket's floor. */ const val ON_LOAD = 0.012f
        /** The longest walk from a rim to a place on the ledge, metres; how near those who set out come to each other, of `spacing`. */
        const val HOP = 0.2f; const val CROWD = 0.6f; /** How far behind the next one those who hurry stay, of `spacing`. */ const val ROOM = 1.3f
        /** How softly a rider comes to a halt in the row, 1 / seconds. */
        const val BRAKE = 8f
        /** How far a flight turns toward the player, tried in turn; metres it keeps from the rock. */
        val LEANS = floatArrayOf(0.5f, 1.2f, 3f); const val CLEAR = 0.04f }
}
