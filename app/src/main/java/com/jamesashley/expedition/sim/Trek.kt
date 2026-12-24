package com.jamesashley.expedition.sim

import kotlin.math.max
import kotlin.math.sqrt

/**
 * One expedition of the full game: a run over a placed [Level] (design/gdd/full-game-rules.md; the call order is at the end of Api.kt).
 * The ledges are there from the start; each leg has its goal and its coil. [surfaces] knows the rock and the room.
 */
class Trek(override val level: Level, surfaces: Surfaces, eye: P3, tuning: Tuning = Tuning(), startLeg: Int = 0) :
    Roping(surfaces, eye, acrossTo(level, eye).let { World(tuning, it, it, level.legs.size) }, ::Troop) {
    internal val troop = (party as Troop).also { it.trek = this }
    private val outlook = Outlook(w, surfaces)
    private val ledges = HashMap<String, Ledge>()

    /** Nobody falls lower than this: the snow at the foot. */
    internal val low = level.ledges.minOf { it.at.y } - 0.04f

    override var leg = 0; private set
    private val now get() = level.legs[leg]
    /** The ledge this leg starts from: the last goal, or the camp. */
    private val start get() = w.flags[leg]!!
    /** The last goal is reached: they gather there. */
    internal var over = false; private set

    init {
        w.zips = Idea.Zip in level.ideas
        for ((i, s) in level.ledges.withIndex()) {
            val l = w.add(if (i == 0) AnchorKind.Camp else AnchorKind.Stone, s.at, s.out, false, 0, s.key, rock = true); l.ground = s.ground; ledges[s.key] = l
        }
        w.flags[0] = w.anchors[0]; w.coilOn = w.camp; w.coil = level.legs[0].coil
        weather.dayLong = if (level.day > 0f) level.day else 1f; weather.blows = { Idea.Wind in level.ideas && w.phase == Phase.Climb }
    }
    /** Where the party's body is, where it goes to wait, and the next rope a player could tie ([reckon]). */
    internal var main = w.camp; private set
    internal var gather = w.camp; private set
    internal var todo: Pair<Ledge, Ledge>? = null; private set
    /** [todo] is a way for the palm. */
    internal var byHand = false; private set
    /** Ropes alone do not do this leg: the way goes over the player's palm. */
    internal var helped = false; private set
    internal val carry = Carry(this, Idea.Palm in level.ideas)
    override val palm: Palm? get() = carry.shown
    /** The way to the goal is whole. */
    internal var through = false; private set
    /** How they go once it is ([Tuning.trekSoon]). */
    internal var hurry = tu.trekPace; private set

    init {
        for (p in party.all) { p.out = (p.id + 0.5f) * tu.campTime / party.all.size; p.at = w.camp.at }
        if (startLeg > 0) skipTo(startLeg.coerceAtMost(level.legs.size - 1))
        party.place(0f)
    }

    /** The legs before are strung along their ways as far as ropes go, and done; the party stands at the last goal. */
    private fun skipTo(n: Int) {
        tied = true
        for (i in 0 until n) {
            show(i); var a = start
            for (b in w.ways[i + 1]) { if (outlook.may(a, b) && !w.joined(a, b)) w.tie(a, b).fixed = true; a = b }
            if (level.legs[i].flag) a.planted = true
            for (c in party.all) c.reached[i + 1] = true
        }
        w.events.clear(); show(n)
        for (c in party.all) party.stand(c, start, ClimberState.Wait)
        w.phase = Phase.Climb; if (level.day > 0f) weather.day = 0f
        reckon()
    }

    /** Leg [n] begins: its goal, its way and its coil. What was left on the last coil is gone; older ropes stay for good. */
    private fun show(n: Int) {
        leg = n; val g = ledges.getValue(now.goal)
        if (n > 0) { w.serial++; for (r in w.ropes) r.fixed = true }
        w.flags[n + 1] = g; w.ways[n + 1] = now.way.map { ledges.getValue(it) }; w.aim = g
        w.coil = now.coil; w.coilOn = start; w.age++
        helped = carry.on && outlook.look(g, false).need[start.ix] > now.coil + Outlook.SLACK
        if (now.flag) { if (g.kind == AnchorKind.Stone) g.kind = AnchorKind.Flag; g.flag = n + 1; g.planted = false; w.events.add(Event.FlagShown(g.at, n + 1, 0, w.ways[n + 1].size + 1)) }
    }

    override fun way(flag: Int): List<Anchor> = if (flag in 1..w.last) w.ways[flag] else emptyList()

    // ---- the frame ----

    override fun slice(dt: Float) {
        if (w.phase != Phase.Done) {
            time += dt
            if (w.phase == Phase.Camp && time >= tu.campTime) { w.phase = Phase.Climb; if (level.day > 0f) weather.day = 0f; show(0) }
            for (r in w.ropes) r.steady = steady(r)
            leave(); if (stale()) reckon(); waste(dt)
        }
        party.step(dt)
        if (w.phase == Phase.Done) return
        weather.step(dt); tidy()
        if (over && party.all.all { it.ledge === w.goal }) finish(false) else if (level.day > 0f && weather.daylight <= 0f) finish(true)
    }

    /** Somebody stands at the goal: the leg is done, unless it waits for something else. */
    internal fun reached(l: Ledge, c: Walker) {
        if (over || l !== w.goal) return
        if (now.flag) { l.planted = true; w.age++; w.events.add(Event.FlagPlanted(l.at, l.flag, c.id)) }
        level.find?.let { if (it.ledge == l.key) w.events.add(Event.Found(l.at, it.what)) }
        planted(l, c); party.cheerAll()
    }
    override fun planted(flag: Ledge, by: Walker) { if (leg + 1 < level.legs.size) show(leg + 1) else over = true; reckon() }

    private fun finish(dusk: Boolean) {
        cancel(); carry.end(); weather.end(); party.setDown(); w.phase = Phase.Done
        val top = w.flags.indices.lastOrNull { it > 0 && w.flags[it]?.planted == true && level.legs[it - 1].flag } ?: 0
        val r = Result(top, BooleanArray(party.all.size) { top > 0 && party.all[it].reached[top] }, w.left, time, dusk)
        result = r; if (!dusk) party.cheerAll(); w.events.add(Event.Done(w.flags[top]!!.at, r))
    }

    // ---- where the climb can go on (decision 4) ----

    private var checked = -1
    private fun stale() = checked != w.age || party.moved
    /** Rope on the coil, with what is on its way back. */
    private val coming: Float get() { var s = w.left; for (r in w.ropes) if (r.leaving && r.coil == w.serial) s += r.length; return s }

    /** Everything that hangs on which ropes there are and who stands where. Not every frame: when either changes. */
    private fun reckon() {
        checked = w.age; party.moved = false; val g = w.goal
        if (w.phase != Phase.Climb || g == null || over) { if (over && !through) hurry = tu.trekHurry; through = over; todo = null; for (r in w.ropes) r.waste = false; main = if (over) g!! else main; gather = main; return }
        val sight = outlook.look(g, false, helped)
        main = body(sight); val was = through; through = w.connected(main, g)
        todo = if (through) null else sight.first(main); byHand = todo?.let { sight.carry[it.first.ix] } == true
        if (byHand && !through) hurry = HAND
        if (through && !was) {
            hurry = tu.trekPace; for (c in party.all) hurry = max(hurry, soon(c, g)); hurry = hurry.coerceAtMost(tu.trekHurry)
        }
        spoiled(g, sight)
        for (r in w.ropes) if (r.to == null) r.to = ahead(r)
        gather = if (through) g else goOn(sight)
    }

    /** The pace that brings [c] to [g] in `trekSoon`, with the zip lines, the ledges to cross and those to wait for on the way. */
    private fun soon(c: Walker, g: Ledge): Float {
        var p = spot(c) ?: return 0f; val q = w.reach(g); if (q.dist[p.ix] >= FAR) return 0f
        var walk = c.on?.let { if (c.state == ClimberState.Zip) 0f else max(0f, it.span - c.gone + c.step) } ?: 0f; var ride = 0f; var before = 0
        for (o in party.all) if (o !== c && spot(o) === p) before++
        var first = true
        while (p !== g) {
            val r = q.via[p.ix] ?: break; val zip = r.zip && r.top === p
            if (zip) ride += r.span / RIDE + (if (first) before * tu.zipGap / tu.zipLeast else 0f) else walk += r.span + (if (first) before * tu.spacing else 0f)
            walk += ACROSS; first = false; p = r.other(p)
        }
        return walk / (tu.speed * FLAT * max(tu.trekSoon - ride, tu.trekSoon / 3))
    }

    /** The ledge the climb goes on from: the leg's start while everybody hangs together with it, else where most of them are, if the coil gets them on from there. */
    private fun body(sight: Outlook.Sight): Ledge {
        val f = start; var one = true
        for (c in party.all) {
            val p = spot(c) ?: continue; val near = w.connected(f, p) || w.connected(p, f)
            if (near && carry.on && leg > 0) return f // Whoever the hand has not fetched yet does not hold up those who are there.
            if (!near) one = false
        }
        if (one) return f
        var best = f; var most = 0; val all = coming + strung()
        for (c in party.all) {
            val p = spot(c) ?: continue; if (sight.need[p.ix] > all + Outlook.SLACK) continue
            var n = 0; for (o in party.all) { val q = spot(o) ?: continue; if (w.connected(q, p)) n++ }
            if (n > most || n == most && sight.need[p.ix] < sight.need[best.ix]) { most = n; best = p }
        }
        return best
    }
    /** Where [c] stands or is on the way to. */
    internal fun spot(c: Walker): Ledge? = c.ledge ?: c.on?.let { r -> if (c.state == ClimberState.Tug) c.last else r.other(c.last!!) }
    /** What this leg's ropes and pegs would give back. */
    private fun strung(): Float { var s = 0f; for (r in w.ropes) if (!r.fixed && !r.leaving && r.coil == w.serial) s += r.length; return s }

    /** The end of [r] that leads on from the party, or null while neither end can be reached. */
    private fun ahead(r: Cord): Ledge? {
        val a = w.reach(r.a).dist[main.ix]; val b = w.reach(r.b).dist[main.ix]
        return when { a >= FAR && b >= FAR -> null; r.zip && !r.climbable -> if (r.top === r.a) r.b else r.a; a <= b -> r.b; else -> r.a }
    }

    /**
     * Without a way to the goal they wait at the end of the newest rope the climb can go on from, however many ropes in a
     * row do not reach the flag yet; or go to look at a rope that is too steep.
     */
    private fun goOn(sight: Outlook.Sight): Ledge {
        val have = coming + Outlook.SLACK
        for (i in w.ropes.indices.reversed()) {
            val r = w.ropes[i]; if (r.coil != w.serial || r.leaving) continue
            for (p in arrayOf(r.a, r.b)) if (barred(r, p) && w.connected(main, p)) return p
            if (r.waste) continue
            val to = r.to ?: continue; if (!w.connected(main, to) || sight.need[to.ix] > have) continue
            var at = to
            repeat(w.ropes.size) { at = w.ropes.lastOrNull { q -> q.coil == w.serial && !q.waste && q.to != null && q.to !== at && q.other(q.to!!) === at && q.opens(at) && sight.need[q.to!!.ix] <= have }?.to ?: return at }
            return at
        }
        return main
    }
    /** From [p], [r] is a rope to tug at: too steep, not down it, and not there from its top either. */
    internal fun barred(r: Cord, p: Ledge) = !r.climbable && !r.tugged && !r.loose && !r.leaving && !r.fixed && !(r.zip && (r.top === p || w.connected(p, r.top)))

    /** Marks the ropes without which the goal could be reached again; as few as will do: a peg's before others, then those that leave the most to spare. */
    private fun spoiled(g: Ledge, sight: Outlook.Sight) {
        val off = HashSet<Cord>()
        if (!through && sight.need[main.ix] > coming + Outlook.SLACK) {
            val may = w.ropes.filter { !it.fixed && !it.leaving && it.coil == w.serial }
            /** Rope over with [set] taken back; below 0: still no way. */
            fun spare(set: Set<Cord>): Float {
                var back = coming; for (r in set) back += r.length
                for (a in w.anchors) if (a.kind == AnchorKind.Peg && a.coil == w.serial && a.ties > 0 && w.ropes.none { (it.a === a || it.b === a) && it !in set }) back += tu.pegCost
                return back - outlook.look(g, false, helped) { it in set }.need[main.ix] + Outlook.SLACK
            }
            val each = may.associateWith { spare(setOf(it)) }
            val order = may.sortedWith(compareByDescending<Cord> { pegged(it) }.thenByDescending { each.getValue(it) }.thenByDescending { it.id })
            val one = order.firstOrNull { each.getValue(it) >= 0f }
            if (one != null) off.add(one)
            else {
                for (r in order) { off.add(r); if (spare(off) >= 0f) break }
                for (r in off.toList().sortedByDescending { order.indexOf(it) }) { off.remove(r); if (spare(off) < 0f) off.add(r) }
            }
        }
        for (r in w.ropes) {
            val was = r.waste; r.waste = r in off; if (!r.waste) r.wasted = 0f
            if (r.waste && !was) w.events.add(Event.Wasted(r.at(0.5f), r.id))
        }
    }

    private fun pegged(r: Cord) = r.a.kind == AnchorKind.Peg || r.b.kind == AnchorKind.Peg

    /** A marked rope comes off by itself after `wasteTime`, but not out of a hand, nor before those out on it or beyond it are back. */
    private fun waste(dt: Float) {
        for (r in w.ropes) {
            if (!r.waste || r.leaving) continue
            r.wasted = minOf(1f, r.wasted + dt / tu.wasteTime); if (r.wasted < 1f || r.held || pulling != null || party.crossed(r)) continue
            if (beyond(r)) continue
            r.leaving = true; r.recoil = true; w.age++
        }
    }
    /** Somebody is still walking back over [r]. */
    private fun beyond(r: Cord): Boolean {
        val far = r.to ?: return false; val near = r.other(far); if (!r.opens(far)) return false
        for (c in party.all) if (c.ledge === far && near !== far && w.connected(far, gather) && w.reach(gather).via[far.ix] === r) return true
        return false
    }

    // ---- what a rope may end on (decision 3) ----

    override fun ledgeOn(s: Spot?): Place? = ledgeOn(s, eye, tu)
    override val airPegs get() = false
    override fun blocked(a: Ledge, b: P3) = deepest(surfaces, Curve(tu).also { it.set(a.at, b, a.end(b, tu), b) }, tu) > tu.rockDip
    override fun blocked(a: Ledge, b: Ledge) = !outlook.hop(a, b).clear
    override fun holds(a: Ledge) = a.ground != Ground.Snow

    // ---- the palm ----

    override fun palm(hand: Int, at: P3?, normal: P3, flat: Float) { carry.feel(hand, at, normal, flat) }
    override fun before(dt: Float) { if (w.phase == Phase.Climb) carry.step(dt) }
    /** By gaze: a ledge pinched and let go again without looking away, or a look from the carved hand's ledge to another. */
    override fun called(p: Tow): Boolean {
        val l = look; if (l == null || !p.far || !helped || p.tie != Tie.Recoil) return false
        var to: Ledge? = null; var near = tu.gazeWide
        for (a in w.anchors) { val d = angle(eye, l, a.at); if (d <= near && holds(a)) { near = d; to = a } }
        if (to == null || to !== p.from && !carry.waits(p.from)) return false
        end(p); carry.call(to); return true
    }

    // ---- hints ----

    override val idling get() = w.phase == Phase.Climb && todo != null && !carry.busy && w.ropes.none { it.waste }
    override val patience get() = if (tied) tu.trekIdle else tu.idleHint

    override fun hint(): Cue? {
        if (w.phase != Phase.Climb) return null
        if (pulling == null) for (r in w.ropes) if (r.waste) return cue(CueKind.Rope, restAt(r, 0.5f), null)
        weather.lesson?.let { if (!it.steady && party.hanging() == 0) return cue(CueKind.Rope, restAt(it, 0.5f), null) }
        val next = todo
        if ((ghostHand || byHand && !carry.known) && pulling == null && !carry.busy && next != null) return cue(CueKind.GhostHand, next.first.at, next.second.at, byHand)
        for (c in party.all) if (c.stray >= tu.strayPulse) c.ledge?.let { return cue(CueKind.Anchor, it.at, null) }
        return if (!tied && pulling == null) cue(CueKind.Coil, w.coilOn.at, null) else null
    }

    private companion object {
        /** Pace to a hand that waits; the share of their pace that slopes leave them, about; metres over a ledge; a zip line's metres a second. */
        const val HAND = 2.2f; const val FLAT = 0.85f; const val ACROSS = 0.09f; const val RIDE = 0.4f
        /** Level, across the player's view of the mountain, to the right. */
        fun acrossTo(level: Level, eye: P3): P3 {
            var x = 0f; var z = 0f; for (l in level.ledges) { x += l.at.x; z += l.at.z }
            x = x / level.ledges.size - eye.x; z = z / level.ledges.size - eye.z
            val d = sqrt(x * x + z * z); return if (d < 1e-3f) P3(1f, 0f, 0f) else P3(-z / max(d, 1e-3f), 0f, x / d)
        }
    }
}
