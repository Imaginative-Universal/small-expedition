package com.jamesashley.expedition.sim

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One run of the game: the only owner of run state (ADR-0001). Takes the hands' commands, steps the party, the wind and
 * the daylight by dt, keeps the meter, and shows itself through [Run]. No rule needs chance, so [seed] changes nothing yet. Rules: design/gdd/rope-and-party.md. The
 * constructor and the call order are described at the end of Api.kt.
 */
class Expedition(private val surfaces: Surfaces, eye: P3, yaw: Float, seed: Int, tuning: Tuning = Tuning(),
                 startAt: Phase = Phase.Camp) : Run, Hands {
    private val tu = tuning
    private var eye = eye
    private var look: P3? = null
    private val mountain = Mountain(surfaces, eye, yaw, tu)
    private val w = World(tu, Mountain.turned(P3(1f, 0f, 0f), mountain.yaw), Mountain.turned(P3(1f, 0f, 0f), yaw))
    internal val party = Party(w, { this.eye }) { flag, _ -> planted(flag) }
    private val weather = Weather(w, party) { for (h in hands) if (h.cord != null) h.spent = true }.also { party.weather = it }
    private val hands = Array(2) { Hand(it) }

    private enum class Mode { Open, Pull, Hold, Loose, Lift }
    private class Hand(val id: Int) {
        var mode = Mode.Open
        /** Last tracked place, and where the pinch closed. */
        var at = P3.ZERO; var from = P3.ZERO
        var tracked = false; var closed = false
        /** Seconds not tracked; [back]: it came back in this very frame, so opening now does not count as letting go. */
        var lost = 0f; var back = false
        var cord: Cord? = null; var cordT = 0f; var mayTake = false; var spent = false
        var climber: Walker? = null
    }

    override var time = 0f; private set
    override val phase get() = w.phase
    override val daylight get() = weather.daylight
    override val coil get() = w.coil
    override val coilOn: Anchor get() = w.coilOn
    /** While pulling, the loops already run off are gone from it. */
    override val meter get() = max(0f, w.left - (pulling?.length ?: 0f))
    override val anchors: List<Anchor> get() = w.anchors
    override val ropes: List<Rope> get() = w.ropes
    override val climbers: List<Climber> get() = party.climbers
    override val pull: Pull? get() = pulling
    override var hover: Hover? = null; private set
    override var cue: Cue? = null; private set
    override val gust get() = weather.gust()
    override var result: Result? = null; private set
    override fun way(flag: Int): List<Anchor> = if (flag in 1..3) w.ways[flag] else emptyList()
    override fun drain(to: MutableList<Event>) { to.addAll(w.events); w.events.clear() }

    private var pulling: Tow? = null
    /** A rope has been tied in this run: the first one catches more easily, and ends the ghost hand's lesson. */
    private var tied = false
    private var idle = 0f; private var dry = 0; private var ghostHand = false
    private var doom = 0f; private var checked = -1; private var gazed = 0f

    init {
        val c = mountain.camp; w.flags[0] = w.add(AnchorKind.Camp, c.at, c.normal, c.real).also { w.coilOn = it }; w.coil = tu.coil1
        for (p in party.all) { p.out = (p.id + 0.5f) * tu.campTime / party.all.size; p.at = c.at }
        if (startAt == Phase.Second || startAt == Phase.Third) skipTo(startAt)
        party.place(0f)
    }

    /** Api.kt, "startAt": the ways before are strung and fixed, their flags planted, all six at the last one. */
    private fun skipTo(p: Phase) {
        show(1); tied = true
        for (n in 1..(if (p == Phase.Third) 2 else 1)) {
            var a = w.flags[n - 1]!!; for (b in w.ways[n]) { w.tie(a, b).fixed = true; a = b }
            a.planted = true; w.age++; for (c in party.all) c.reached[n] = true
            w.events.clear(); show(n + 1)
        }
        val at = w.flags[if (p == Phase.Third) 2 else 1]!!
        for (c in party.all) party.stand(c, at, ClimberState.Wait)
        w.phase = p; weather.day = 0f
    }

    /** Shows flag [n] with the way to it and its coil; every rope that stands is then fixed (rule 5). */
    private fun show(n: Int) {
        val seen = ArrayList<Ledge>()
        if (n == 1) { w.flags[0]?.let { seen.add(it) }; w.flags[1] = w.add(AnchorKind.Flag, mountain.flag1.at, mountain.flag1.normal, false, 1); w.ways[1] = listOf(w.flags[1]!!) }
        else {
            val before = ArrayList<P3>(); before.add(w.camp.at); for (k in 1 until n) for (a in w.ways[k]) before.add(a.at)
            val way = mountain.way(n, before); w.serial++; for (r in w.ropes) r.fixed = true
            w.ways[n] = way.stones.map { w.add(AnchorKind.Stone, it.at, it.normal, it.real) } + w.add(AnchorKind.Flag, way.flag.at, way.flag.normal, way.flag.real, n)
            w.flags[n] = w.ways[n].last(); var a = w.flags[n - 1]!!; var sum = 0f
            for (b in w.ways[n]) { sum += Hang.length(a.at, b.at, tu); a = b }
            w.coil = sum * (if (n == 2) tu.coilF2 else tu.coilF3); w.coilOn = w.flags[n - 1]!!
        }
        seen.addAll(w.ways[n]); w.age++; w.events.add(Event.FlagShown(w.flags[n]!!.at, n, seen.count { it.real }, seen.size))
    }

    private fun planted(flag: Ledge) {
        if (flag.flag == 1) { show(2); w.phase = Phase.Second; weather.day = 0f } else if (flag.flag == 2) w.phase = Phase.Third
    }

    // ---- the frame ----

    /** After this frame's commands. Long frames are cut into slices, so that nothing depends on the frame rate. */
    fun step(dt: Float) {
        if (dt > 0f) {
            hold(dt)
            val n = max(1, ceil(dt / SLICE - 0.001f).toInt()); repeat(n) { slice(dt / n) }
            for (r in w.ropes) shape(r, dt)
            party.place(dt); watch(dt)
        }
        pulling?.let { aim(it, dt) }
        hover = if (w.phase == Phase.Done) null else hovering()
        cue = hint()
        for (h in hands) h.back = false
    }

    private fun slice(dt: Float) {
        if (w.phase != Phase.Done) {
            time += dt
            if (w.phase == Phase.Camp && time >= tu.campTime) { w.phase = Phase.First; show(1) }
            for (r in w.ropes) r.steady = steady(r)
            leave(); routes(); lesson(dt)
        }
        party.step(dt)
        if (w.phase == Phase.Done) return
        routes(); weather.step(dt); tidy()
        val top = w.flags[3]
        if (top != null && top.planted && party.all.all { it.ledge === top }) finish(false) else if (weather.daylight <= 0f) finish(true)
    }

    /** What a new way changes: its ropes are fixed, and flag 3 appears once flag 2 can be reached (rules 5, 9). */
    private fun routes() {
        if (checked == w.age) return
        checked = w.age
        val one = w.flags[1] ?: return
        if (!one.planted && w.connected(w.camp, one)) { var p = w.camp; while (p !== one) { val r = w.reach(one).via[p.ix]!!; r.fixed = true; p = r.other(p) } }
        val two = w.flags[2] ?: return
        if (w.flags[3] == null && w.connected(w.camp, two)) show(3)
    }

    /** Rule 13: a coil that can no longer reach flag 1 gives its last rope back. */
    private fun lesson(dt: Float) {
        val one = w.flags[1] ?: return; if (one.planted) return
        val last = w.ropes.lastOrNull()?.takeIf { !it.fixed && !it.leaving }
        val stuck = last != null && !w.connected(w.camp, one) && w.anchors.none { a ->
            a !== one && w.connected(a, w.camp) && Hang.climbable(a.at, one.at, tu) && Hang.length(a.at, one.at, tu) <= w.left && !w.joined(a, one) }
        if (last == null || !stuck) { doom = 0f; for (r in w.ropes) if (r.doomed) { r.doomed = false; w.age++ }; return }
        if (!last.doomed) { last.doomed = true; w.age++; doom = 0f }
        doom += dt
        if (doom >= tu.autoRecoil && pulling == null && !last.held && !party.occupied(last)) { last.leaving = true; last.recoil = true }
    }

    /** Ropes on their way off go once nobody is out on them. */
    private fun leave() {
        for (i in w.ropes.indices.reversed()) {
            val r = w.ropes[i]; if (!r.leaving || party.tugging(r) != null) continue
            for (h in hands) if (h.cord === r) letGo(h)
            val at = r.at(0.5f); w.untie(r); w.events.add(if (r.recoil) Event.Recoiled(at) else Event.TakenBack(at)); tidy()
            // The lesson starts again with its hints and its wide catch when its only rope has gone (rule 13).
            if (w.ropes.isEmpty() && w.flags[1]?.planted != true) tied = false
        }
    }

    /** A peg goes with its last rope, or when whoever stands there has left (rule 1). */
    private fun tidy() {
        for (i in w.anchors.indices.reversed()) {
            val a = w.anchors[i]; if (a.kind == AnchorKind.Peg && a.ties == 0 && !party.standsOn(a) && pulling?.from !== a) w.drop(a)
        }
    }

    private fun finish(dusk: Boolean) {
        cancel(); weather.end(); party.setDown(); w.phase = Phase.Done
        val top = (3 downTo 1).firstOrNull { w.flags[it]?.planted == true } ?: 0
        val r = Result(top, BooleanArray(6) { top > 0 && party.all[it].reached[top] }, w.left, time, dusk)
        result = r; if (!dusk) party.cheerAll(); w.events.add(Event.Done(w.flags[top]!!.at, r))
    }

    // ---- the hands ----

    override fun grab(hand: Int, at: P3, eye: P3, look: P3): Grab {
        val h = hands[hand]; this.eye = eye; this.look = look; if (h.mode != Mode.Open) drop(h)
        h.at = at; h.from = at; h.tracked = true; h.closed = true; h.lost = 0f; h.back = false; idle = 0f; ghostHand = false
        if (w.phase == Phase.Done) return Grab.Nothing
        val kind = pick(at, eye, look)
        // Fingers on an anchor win over a rope the other hand pulls from afar: a resting fist can read as a pinch.
        pulling?.let { if (kind == Target.Anchor && !pickFar && it.far && it.hand != hand) recoil() }
        // A climber in the fingers waves, whatever else the pinch takes: a coil or a ledge is nearly always near (rule 16).
        val greeted = if (kind == Target.Climber) false else greet(at)
        if (kind == Target.Rope) {
            val r = pickCord!!; h.mode = Mode.Hold; h.cord = r; h.cordT = pickT; h.spent = false
            h.mayTake = weather.stage == GustStage.None && !party.occupied(r); r.held = true
            w.events.add(Event.Grabbed(r.at(pickT), Target.Rope)); return Grab.Hold
        }
        if (kind == Target.Climber) {
            val c = pickClimber!!; h.mode = Mode.Lift; h.climber = c; c.state = ClimberState.Held
            w.events.add(Event.Grabbed(c.at, Target.Climber)); return Grab.Lift
        }
        if (kind == Target.Anchor && pulling == null) {
            val a = pickLedge!!; h.mode = Mode.Pull; val p = Tow(hand, pickFar, a, tu); pulling = p
            p.goal = if (pickFar) a.at else at; p.to(p.goal); w.events.add(Event.Grabbed(a.at, Target.Anchor)); aim(p, 0f); return Grab.Pull
        }
        if (greeted) return Grab.Greet
        w.events.add(Event.DryClick(at)); if (!tied && ++dry >= DRY) ghostHand = true
        return Grab.Nothing
    }

    private fun greet(at: P3): Boolean {
        var who: Walker? = null; var near = tu.grabClimber
        for (c in party.all) if (c.onLedge || c.state == ClimberState.Walk) { val d = c.at.to(at); if (d <= near) { near = d; who = c } }
        who?.let { wave(it) }; return who != null
    }

    override fun move(hand: Int, at: P3?, eye: P3, look: P3) {
        val h = hands[hand]; this.eye = eye; this.look = look
        if (at == null) { h.tracked = false; return }
        if (!h.tracked) h.back = true
        h.tracked = true; h.at = at; h.lost = 0f
    }

    override fun release(hand: Int) {
        val h = hands[hand]; h.closed = false; val sure = h.tracked && !h.back
        when (h.mode) {
            Mode.Open -> {}
            Mode.Pull -> if (sure) tieUp(pulling!!) else recoil()
            Mode.Loose -> { val r = h.cord!!; letGo(h); if (sure && !r.held) r.leaving = true; w.age++ }
            else -> drop(h)
        }
    }

    override fun cancel() { for (h in hands) drop(h) }

    /** Ends whatever the hand does without any effect: a pull recoils, a rope stays, a climber dangles on. */
    private fun drop(h: Hand) {
        when (h.mode) { Mode.Open -> {}; Mode.Pull -> recoil(); Mode.Lift -> { h.climber?.state = ClimberState.Dangle; h.climber = null; h.mode = Mode.Open }; else -> letGo(h) }
    }
    private fun letGo(h: Hand) {
        val r = h.cord; h.cord = null; h.mode = Mode.Open; if (r == null) return
        if (r.loose) { r.loose = false; w.age++ }
        r.held = hands.any { it.cord === r }
    }
    private fun steady(r: Cord): Boolean { for (h in hands) if (h.cord === r && !h.spent) return true; return false }

    /** Holds, takings back, lifts, and hands lost for longer than the grace. */
    private fun hold(dt: Float) {
        if (!tied && pulling == null && w.phase == Phase.First) { idle += dt; if (idle >= tu.idleHint) ghostHand = true }
        for (h in hands) {
            if (!h.tracked) { h.lost += dt; if (h.lost > tu.lossGrace) drop(h); continue }
            val r = h.cord
            if (r != null) {
                val away = h.at.to(h.from) >= tu.takeBack; val alone = hands.none { it !== h && it.cord === r }
                if (h.mode == Mode.Hold && away && h.mayTake && alone && !r.fixed && !party.occupied(r)) { h.mode = Mode.Loose; r.loose = true; w.age++ }
                else if (h.mode == Mode.Loose && (!away || !alone || r.fixed)) { h.mode = Mode.Hold; r.loose = false; w.age++ }
            }
            val c = h.climber
            if (c != null && h.at.y - h.from.y >= tu.lift) { party.rescue(c); h.climber = null; h.mode = Mode.Open }
        }
    }

    private fun shape(r: Cord, dt: Float) {
        var by: Hand? = null; for (h in hands) if (h.cord === r) by = h
        // The rope follows the hand's movement, so that one held from afar gives in the same way.
        val to = by?.let { restAt(r, it.cordT) + (it.at - it.from) }
        r.ease(dt, to, by?.cordT ?: 0.5f, if (r.loose) tu.takeBack else if (party.occupied(r)) SPRING / 2 else SPRING, weather.push(r))
    }
    private val rest = Curve(tu)
    private fun restAt(r: Cord, t: Float): P3 { rest.set(r.a.at, r.b.at); return rest.at(t) }

    // ---- rule 2: what a pinch takes ----

    private var pickFar = false; private var pickLedge: Ledge? = null; private var pickCord: Cord? = null; private var pickClimber: Walker? = null; private var pickT = 0f

    /** The table of rule 2, for a pinch and for the swelling before it. */
    private fun pick(at: P3, eye: P3, look: P3): Target? {
        pickFar = false; near(at)
        val c = nearC; val a = nearA; val r = nearR
        if (min(dC, min(dA, dR)) <= tu.handZone) return when {
            dC <= tu.grabClimber -> climber(c)
            tightA != null -> anchor(tightA)
            dR <= tu.grabRope -> rope(r)
            dA <= tu.handZone -> anchor(a)
            dC <= dR -> climber(c)
            else -> rope(r)
        }
        pickFar = true; far(eye, look)
        return when {
            dC <= tu.gazeWide -> climber(nearC)
            dA <= tu.gazeTight -> anchor(nearA)
            dR <= tu.gazeTight -> rope(nearR)
            dA <= tu.gazeWide -> anchor(nearA)
            else -> null
        }
    }
    private fun climber(c: Walker?): Target { pickClimber = c; return Target.Climber }
    private fun anchor(a: Ledge?): Target { pickLedge = a; return Target.Anchor }
    private fun rope(r: Cord?): Target { pickCord = r; pickT = nearT; return Target.Rope }

    private var nearC: Walker? = null; private var nearA: Ledge? = null; private var tightA: Ledge? = null; private var nearR: Cord? = null
    private var nearT = 0f; private var dC = FAR; private var dA = FAR; private var dR = FAR
    private fun clearNear() { nearC = null; nearA = null; tightA = null; nearR = null; dC = FAR; dA = FAR; dR = FAR }

    /** To a hanging body: from the rope down to the boots, so that from below it is nearer than its rope. */
    private fun body(at: P3, p: P3): Float { val y = p.y.coerceIn(at.y - BODY, at.y); val dx = p.x - at.x; val dy = p.y - y; val dz = p.z - at.z; return sqrt(dx * dx + dy * dy + dz * dz) }
    private fun near(p: P3) {
        clearNear(); var tight = FAR
        for (c in party.all) if (c.state == ClimberState.Dangle) { val d = body(c.at, p); if (d < dC) { dC = d; nearC = c } }
        for (a in w.anchors) {
            val d = a.at.to(p); if (d < dA) { dA = d; nearA = a }
            if (d < tight && d <= tu.grabAnchorTight && d <= w.shortest(a) / 4) { tight = d; tightA = a }
        }
        for (r in w.ropes) if (!r.leaving) { val d = r.near(p); if (d < dR) { dR = d; nearR = r; nearT = r.found } }
    }
    private fun far(eye: P3, look: P3) {
        clearNear()
        for (c in party.all) if (c.state == ClimberState.Dangle) { val d = angle(eye, look, c.at); if (d < dC) { dC = d; nearC = c } }
        for (a in w.anchors) { val d = angle(eye, look, a.at); if (d < dA) { dA = d; nearA = a } }
        for (r in w.ropes) if (!r.leaving) { val d = r.near(eye, look); if (d < dR) { dR = d; nearR = r; nearT = r.found } }
    }

    /** By hand before by gaze; nothing for a closed or a lost hand, and no anchor while a rope is pulled. */
    private fun hovering(): Hover? {
        val l = look ?: return null; var best: Hover? = null; var bestFar = true
        for (h in hands) {
            if (h.closed || !h.tracked || (best != null && !bestFar)) continue
            val k = pick(h.at, eye, l) ?: continue; if ((k == Target.Anchor && pulling != null) || (best != null && pickFar)) continue
            val id: Int; val at: P3
            when (k) { Target.Anchor -> { id = pickLedge!!.id; at = pickLedge!!.at }; Target.Rope -> { id = pickCord!!.id; at = pickCord!!.at(pickT) }; else -> { id = pickClimber!!.id; at = pickClimber!!.at } }
            best = Hover(h.id, k, id, at); bestFar = pickFar
        }
        return best
    }

    // ---- rules 3 to 5: pulling and letting go ----

    /** What letting go would do. [place]: the ledge to be made, or the anchor's. */
    private class Plan(val tie: Tie, val target: Ledge?, val place: Place?)
    private class Glimpse(val anchor: Ledge?, val place: Place)

    private class Tow(override val hand: Int, override val far: Boolean, override val from: Ledge, tu: Tuning) : Curve(tu), Pull {
        override var end = from.at; private set
        override var taut = false
        /** By the hand (or, far, by the eyes) alone, and with the ghost. */
        var plan = Plan(Tie.Recoil, null, null)
        var lit: Glimpse? = null; private var ghostLine: Curve? = null; private var ghostOf: Glimpse? = null
        val ghosted get() = lit != null && plan.target == null && plan.tie != Tie.Recoil
        override val tie get() = if (ghosted) (if (lit!!.anchor != null) Tie.Anchor else Tie.Catch) else plan.tie
        override val target: Anchor? get() = if (ghosted) lit!!.anchor else plan.target
        override val ledge: Spot? get() = (if (ghosted) lit!!.place.takeIf { lit!!.anchor == null } else plan.place)?.let { p -> if (spotOf !== p) { spotOf = p; spot = Spot(p.at, p.normal) }; spot }
        private var spotOf: Place? = null; private var spot: Spot? = null
        override val ghost: Line? get() {
            val g = lit; if (g == null || !ghosted) return null
            if (ghostOf !== g) { ghostOf = g; ghostLine = Curve(tu).also { it.set(from.at, g.place.at) } }
            return ghostLine
        }
        /** Far: where the end is gliding to. */
        var goal = from.at
        var seen: Glimpse? = null; var seenFor = 0f; var away = 0f
        fun to(p: P3) { end = p; set(from.at, p) }

        // The last moments, for `releaseBack`: a ring of samples, tracked frames only.
        private val at = FloatArray(KEEP); private val plans = arrayOfNulls<Plan>(KEEP); private val ghosts = arrayOfNulls<Glimpse>(KEEP); private var n = 0
        fun keep(t: Float) { val i = n++ % KEEP; at[i] = t; plans[i] = plan; ghosts[i] = if (ghosted) lit else null }
        var oldPlan = plan; private set
        var oldGhost: Glimpse? = null; private set
        /** Finds the newest sample no later than [t], or the oldest there is. */
        fun recall(t: Float) {
            var i = n - 1; val first = max(0, n - KEEP); while (i > first && at[i % KEEP] > t) i--
            oldPlan = plans[max(0, i) % KEEP] ?: plan; oldGhost = ghosts[max(0, i) % KEEP]
        }
    }

    private fun reaches(from: Ledge, to: P3) = Hang.length(from.at, to, tu) <= w.left
    private fun free(p: Tow, a: Ledge) = a !== p.from && !w.joined(p.from, a) && reaches(p.from, a.at)
    private fun anchorPlan(a: Ledge) = Plan(Tie.Anchor, a, null)

    private fun aim(p: Tow, dt: Float) {
        val h = hands[p.hand]; if (!h.tracked) return
        if (p.far) aimFar(p, dt) else { aimNear(p, h); glimpse(p, h, dt) }
        p.keep(time)
    }

    /** The nearest anchor within [r] of [at] that a rope from [p] may end at; without one, one it is already joined to. */
    private fun magnet(p: Tow, at: P3, r: Float): Plan? {
        var best: Ledge? = null; var near = r; var old: Ledge? = null
        for (a in w.anchors) { val d = a.at.to(at); if (d <= r && a !== p.from) { if (free(p, a)) { if (d <= near) { near = d; best = a } } else if (w.joined(p.from, a)) old = a } }
        return best?.let { anchorPlan(it) } ?: old?.let { Plan(Tie.Recoil, null, Place.air(it.at)) }
    }

    private fun aimNear(p: Tow, h: Hand) {
        val f = h.at; val m = magnet(p, f, if (tied) tu.catchR else tu.catchFirst)
        if (m != null) { p.taut = false; p.to(m.target?.at ?: m.place!!.at); p.plan = if (m.target == null) NOTHING else m; return }
        val s = mountain.ledgeOn(surfaces.near(f, tu.catchR))?.takeIf { it.at.to(f) <= tu.catchR + tu.ledgeD }
        var plan = if (s != null) onSurface(p, s) else null
        if (plan != null) { val e = Hang.fit(p.from.at, f, w.left, tu); p.taut = e !== f; p.to(plan.target?.at ?: e) }
        else { val e = Hang.fit(p.from.at, f, pegLimit(), tu); p.taut = e !== f; plan = inAir(p, e); p.to(plan.target?.at ?: e) }
        // Rule 4.1, also for a pinch that closed well beside its anchor and opens again without having gone anywhere.
        if (plan.target == null && (p.end.to(p.from.at) < tu.cancelR || f.to(h.from) < tu.cancelR)) plan = NOTHING
        p.plan = plan
    }

    /** What a rope end at the real ledge [s] would do; an anchor close by wins; null when the meter does not reach. */
    private fun onSurface(p: Tow, s: Place): Plan? {
        magnet(p, s.at, tu.catchR)?.let { return if (it.target == null) NOTHING else it }
        return if (reaches(p.from, s.at)) Plan(Tie.Catch, null, s) else null
    }
    /** Length a rope may have if it ends in a new peg; with too little left for any peg, just what is left. */
    private fun pegLimit() = if (canPeg()) w.left - tu.pegCost else w.left
    private fun canPeg() = w.left - tu.pegCost > tu.cancelR
    /** A rope end in the air at [e]. */
    private fun inAir(p: Tow, e: P3): Plan {
        if (p.taut) magnet(p, e, tu.catchR)?.let { return if (it.target == null) NOTHING else it }
        return if (canPeg()) Plan(Tie.Peg, null, Place.air(e)) else NOTHING
    }

    /** The end goes where the eyes are, start anchor included: looking at it again lets the rope recoil. */
    private fun aimFar(p: Tow, dt: Float) {
        val l = look ?: return; var best: Ledge? = null; var near = tu.gazeWide
        for (a in w.anchors) if (a === p.from || w.joined(p.from, a) || reaches(p.from, a.at)) { val d = angle(eye, l, a.at); if (d <= near) { near = d; best = a } }
        p.taut = false; var plan: Plan? = null
        if (best != null) { p.goal = best.at; plan = if (free(p, best)) anchorPlan(best) else NOTHING }
        else {
            val s = mountain.ledgeOn(surfaces.along(eye, l, tu.lookMax))
            if (s != null) plan = onSurface(p, s)?.also { p.goal = it.target?.at ?: s.at }
            if (plan == null) {
                val q = eye + l * p.from.at.to(eye); val e = Hang.fit(p.from.at, q, pegLimit(), tu); p.taut = e !== q
                plan = inAir(p, e); p.goal = plan.target?.at ?: e
            }
        }
        p.plan = if (plan.target == null && p.goal.to(p.from.at) < tu.cancelR) NOTHING else plan
        val k = 1 - exp(-GLIDE * dt / tu.farGlide); val e = p.end + (p.goal - p.end) * k
        p.to(Hang.fit(p.from.at, if (e.to(p.goal) < 0.001f) p.goal else e, w.left, tu))
    }

    /** The ghost rope of a near pull (rule 3): what the eyes rest on, if a rope could end there. */
    private fun glimpse(p: Tow, h: Hand, dt: Float) {
        val now = look?.let { seen(p, h, it) }
        val same = now != null && p.seen.let { it != null && alike(it, now) }
        if (same) p.seenFor += dt else { p.seen = now; p.seenFor = 0f }
        val lit = p.lit
        if (lit != null && (now == null || !alike(lit, now))) { p.away += dt; if (p.away >= tu.ghostDwell) p.lit = null } else p.away = 0f
        // What was lit may have gone, been joined, or the coil may have changed.
        if (p.lit?.let { g -> if (g.anchor != null) g.anchor !in w.anchors || !free(p, g.anchor) else !reaches(p.from, g.place.at) } == true) p.lit = null
        val s = p.seen; if (s != null && p.seenFor >= tu.ghostDwell - 1e-4f && p.lit.let { it == null || !alike(it, s) }) { p.lit = s; p.away = 0f }
    }
    private fun alike(a: Glimpse, b: Glimpse) = if (a.anchor != null || b.anchor != null) a.anchor === b.anchor else a.place.at.to(b.place.at) <= tu.catchR
    private fun seen(p: Tow, h: Hand, l: P3): Glimpse? {
        var best: Ledge? = null; var near = tu.gazeWide
        for (a in w.anchors) { val d = angle(eye, l, a.at); if (d <= near) { near = d; best = a } }
        if (best != null) return if (free(p, best) && best.at.to(eye) > tu.ghostMin) Glimpse(best, Place.air(best.at)) else null
        if (angle(eye, l, h.at) <= tu.gazeWide) return null
        val s = mountain.ledgeOn(surfaces.along(eye, l, tu.lookMax)) ?: return null
        val plan = onSurface(p, s) ?: return null; if ((plan.target?.at ?: s.at).to(eye) <= tu.ghostMin) return null
        return when (plan.tie) { Tie.Anchor -> Glimpse(plan.target, Place.air(plan.target!!.at)); Tie.Catch -> Glimpse(null, s); else -> null }
    }

    /** Rule 4. Ties by the state of `releaseBack` ago; a ghost lit since then counts too, as it is what the player sees. */
    private fun tieUp(p: Tow) {
        p.recall(time - tu.releaseBack); val old = p.oldPlan
        val g = if (old.target != null || old.tie == Tie.Recoil) null else p.oldGhost ?: if (p.ghosted) p.lit else null
        val a = if (g != null) g.anchor else old.target; val place = if (g != null) g.place else old.place
        val made = if (g != null) (if (a != null) Tie.Anchor else Tie.Catch) else old.tie
        if (made == Tie.Recoil || (a != null && (a !in w.anchors || !free(p, a)))) { recoil(); return }
        val to = a ?: run {
            val cost = Hang.length(p.from.at, place!!.at, tu) + if (made == Tie.Peg) tu.pegCost else 0f
            if (cost > w.left + 1e-5f) { recoil(); return }
            w.add(if (made == Tie.Peg) AnchorKind.Peg else AnchorKind.Catch, place.at, place.normal, place.real)
        }
        end(p); tied = true; ghostHand = false
        val r = w.tie(p.from, to); w.events.add(Event.Tied(to.at, r.id, made, !r.climbable))
    }
    private fun recoil() { val p = pulling ?: return; end(p); w.events.add(Event.Recoiled(p.from.at)); tidy() }
    private fun end(p: Tow) { pulling = null; hands[p.hand].mode = Mode.Open }

    // ---- hints and habits ----

    private fun wave(c: Walker) { c.wave = tu.waveTime; w.events.add(Event.Waved(c.at, c.id)) }

    /** Rule 16: heads turn to a hand close by, and Cora waves at whoever looks at her long enough, once a look. */
    private fun watch(dt: Float) {
        for (c in party.all) {
            c.gazing = null; if (!c.onLedge) continue
            var near = tu.noticeR; for (h in hands) if (h.tracked) { val d = h.at.to(c.at); if (d <= near) { near = d; c.gazing = h.at } }
        }
        val c = party.all[CORA]; val l = look
        if (l == null || !c.onLedge || angle(eye, l, c.at) > tu.gazeWide) { gazed = 0f; return }
        val was = gazed; gazed += dt; if (was < tu.waveDwell && gazed >= tu.waveDwell) wave(c)
    }

    /** Rule 13: one pulse at a time, the most useful first. */
    private fun hint(): Cue? {
        if (w.phase == Phase.Done) return null
        val one = w.flags[1]
        if (ghostHand && !tied && pulling == null && one != null) return cue(CueKind.GhostHand, w.coilOn.at, one.at)
        weather.lesson?.let { if (!it.steady && party.hanging() == 0) return cue(CueKind.Rope, restAt(it, 0.5f), null) }
        // Flag 2 stands but the way up to it was taken away below: that is where a rope is missing.
        if (w.flags[2]?.planted == true && w.flags[3] == null && one != null) return cue(CueKind.Anchor, one.at, null)
        for (c in party.all) if (c.stray >= tu.strayPulse) c.ledge?.let { return cue(CueKind.Anchor, it.at, null) }
        return if (!tied && pulling == null && w.phase == Phase.First) cue(CueKind.Coil, w.coilOn.at, null) else null
    }
    private fun cue(k: CueKind, at: P3, to: P3?): Cue = cue?.takeIf { it.kind == k && it.at == at && it.to == to } ?: Cue(k, at, to)

    private companion object {
        /** Longest slice of a frame, seconds. */
        const val SLICE = 0.025f
        const val DRY = 2; const val CORA = 2
        /** Looks only: how far a held rope gives, metres; how fast a far end settles within `farGlide`. */
        const val SPRING = 0.06f; const val GLIDE = 3f
        const val KEEP = 64
        /** A climber's height, metres. */
        const val BODY = 0.03f
        val NOTHING = Plan(Tie.Recoil, null, null)
    }
}
