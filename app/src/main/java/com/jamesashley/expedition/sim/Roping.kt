package com.jamesashley.expedition.sim

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * What the slice's run ([Expedition]) and the full game's ([Trek]) share: the hands (rules 2 to 7 of design/gdd/rope-and-party.md),
 * the frame, and what every run shows of itself. The two differ in where ledges come from, what a rope may end on, and
 * when a stretch is done: the open functions.
 */
abstract class Roping internal constructor(internal val surfaces: Surfaces, eye: P3, internal val w: World,
                                           crew: (World, () -> P3, (Ledge, Walker) -> Unit) -> Party) : Run, Hands {
    internal val tu = w.tu
    internal var eye = eye
    internal var look: P3? = null
    internal val party = crew(w, { this.eye }) { flag, c -> planted(flag, c) }
    internal val weather = Weather(w, party) { for (h in hands) if (h.cord != null) h.spent = true }.also { party.weather = it }
    internal val hands = Array(2) { Hand(it) }

    // ---- where the two runs differ ----

    /** A climber has planted [flag]. */
    internal abstract fun planted(flag: Ledge, by: Walker)
    /** At most [SLICE] seconds of the run. */
    internal abstract fun slice(dt: Float)
    internal abstract fun hint(): Cue?
    /** What a rope that was let go and does not hold says of itself, or null: nothing was refused. */
    internal open fun refusal(p: Tow): Event.Recoiled? = null
    /** [r] has just been tied; [steep]: too steep for them. */
    internal open fun laid(r: Cord, steep: Boolean) {}
    /** After a rope has gone. */
    internal open fun gone(r: Cord) {}
    /** A surface as a ledge, or null where none can be. */
    internal abstract fun ledgeOn(s: Spot?): Place?
    /** A rope may end in the air, on a new peg. */
    internal open val airPegs get() = true
    /** Something solid is in the way of a rope between these two. */
    internal open fun blocked(a: Ledge, b: P3) = false
    internal open fun blocked(a: Ledge, b: Ledge) = false
    /** A hand lost in the pull of the first rope and found open at a ledge has let go there. */
    internal open val forgives get() = false
    /** Nobody can use [r]: it can be taken back in a gust too, where a rope is otherwise only held. */
    internal open fun useless(r: Cord) = false
    /** Whether a rope may be tied to [a] at all. */
    internal open fun holds(a: Ledge) = true
    /** The player could tie something now and does not: time for the ghost hand. */
    internal open val idling get() = !tied && w.phase == Phase.First
    internal open val patience get() = tu.idleHint
    /** Another thing a pinch at a place, or along the look, may take before all else ([Trek]'s haul). */
    internal open fun special(hand: Int, at: P3, eye: P3, look: P3) = false
    /** What [special] would take with a pinch now, the basket's handle: then that lights and nothing else. */
    internal open fun wants(at: P3, eye: P3, look: P3): P3? = null
    internal open fun letGoSpecial(hand: Int) {}
    /** Before the frame's slices, once a frame. */
    internal open fun before(dt: Float) {}
    /** A pull that opens and is not a rope ([Trek]'s carved hand). */
    internal open fun called(p: Tow) = false

    internal enum class Mode { Open, Pull, Hold, Loose, Lift, Special }
    internal class Hand(val id: Int) {
        var mode = Mode.Open
        /** Last tracked place, and where the pinch closed. */
        var at = P3.ZERO; var from = P3.ZERO
        var tracked = false; var closed = false
        /** Seconds not tracked; [back]: it came back in this very frame, so opening now does not count as letting go. */
        var lost = 0f; var back = false
        var cord: Cord? = null; var cordT = 0f; var mayTake = false; var spent = false
        var climber: Walker? = null
        /** The pinch named a thing that was looked at ([Hands.point]). */
        var looked = false
    }

    override var time = 0f; internal set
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
    override var hover: Hover? = null; internal set
    override var cue: Cue? = null; internal set
    override val gust get() = weather.gust()
    override val gustIn get() = weather.soon
    override val gustSide get() = weather.soonSide
    override var result: Result? = null; internal set
    override fun drain(to: MutableList<Event>) { to.addAll(w.events); w.events.clear() }

    internal var pulling: Tow? = null
    /** A rope has been tied in this run: the first one catches more easily, and ends the ghost hand's lesson. */
    internal var tied = false
    /** The last thing they took they took with the fingers, not by the eyes. */
    internal var byFingers = false; private set
    /** Seconds since the first pinch after a rope in which something could have been done; below 0: nothing has been tried yet. */
    private var trying = -1f
    private var idle = 0f; private var dry = 0; internal var ghostHand = false; private var gazed = 0f

    // ---- the frame ----

    /** After this frame's commands. Long frames are cut into slices, so that nothing depends on the frame rate. */
    fun step(dt: Float) {
        if (dt > 0f) {
            hold(dt); before(dt)
            val n = max(1, ceil(dt / SLICE - 0.001f).toInt()); repeat(n) { slice(dt / n) }
            for (r in w.cords) shape(r, dt)
            party.place(dt); watch(dt)
        }
        pulling?.let { aim(it, dt) }
        hover = if (w.phase == Phase.Done) null else hovering()
        cue = hint()
        for (h in hands) h.back = false
    }

    /** Ropes on their way off go once nobody is out on them. */
    internal fun leave() {
        for (i in w.ropes.indices.reversed()) {
            val r = w.ropes[i]; if (!r.leaving || party.tugging(r) != null || party.occupied(r)) continue
            for (h in hands) if (h.cord === r) letGo(h)
            val at = r.at(0.5f); w.untie(r); w.events.add(if (r.recoil) Event.Recoiled(at) else Event.TakenBack(at)); tidy()
            gone(r)
        }
    }

    /** A peg goes with its last rope, or when whoever stands there has left (rule 1). */
    internal fun tidy() {
        for (i in w.anchors.indices.reversed()) {
            val a = w.anchors[i]; if (a.kind == AnchorKind.Peg && a.ties == 0 && !party.standsOn(a) && pulling?.from !== a) w.drop(a)
        }
    }

    // ---- the hands ----

    /** What the look is taken for: the eyes' as it is, a face's as [Trek] reads it. */
    internal open fun meant(look: P3) = look
    /** A pull by the look begins at [at]; it has ended in a rope to [at]; it is over. */
    internal open fun aimed(at: P3) {}
    internal open fun aimedTo(at: P3) {}
    internal open fun aimedNo() {}
    /** Degrees by which [a] seems nearer to the look than it is. */
    internal open fun favour(a: Ledge) = 0f
    /** A pinch has taken nothing. */
    internal open fun missed() {}
    /** Degrees beside a thing a look still takes it; and beside a rope, or a ledge before a rope. */
    internal open val wide get() = tu.gazeWide
    internal open val close get() = tu.gazeTight

    override fun grab(hand: Int, at: P3, eye: P3, look: P3): Grab {
        val look = meant(look); val h = hands[hand]; this.eye = eye; this.look = look; if (h.mode != Mode.Open) drop(h)
        h.at = at; h.from = at; h.tracked = true; h.closed = true; h.lost = 0f; h.back = false; h.looked = named; if (!counts) { idle = 0f; ghostHand = false } else if (trying < 0f) trying = 0f
        if (w.phase == Phase.Done) return Grab.Nothing
        if (special(hand, at, eye, look)) { h.mode = Mode.Special; if (!keeps) ghostHand = false; return Grab.Hold }
        val kind = pick(at, eye, look); if (kind != null) byFingers = !pickFar && !named
        // Fingers on an anchor win over a rope the other hand pulls from afar: a resting fist can read as a pinch.
        pulling?.let { if (kind == Target.Anchor && !pickFar && it.far && it.hand != hand) recoil() }
        // A climber in the fingers waves, whatever else the pinch takes: a coil or a ledge is nearly always near (rule 16).
        val greeted = if (kind == Target.Climber) false else greet(at)
        if (kind == Target.Rope) {
            val r = pickCord!!; if (serves(r)) { idle = 0f; ghostHand = false }; h.mode = Mode.Hold; h.cord = r; h.cordT = pickT; h.spent = false
            h.mayTake = weather.stage == GustStage.None && !party.crossed(r); r.held = true
            w.events.add(Event.Grabbed(r.at(pickT), Target.Rope)); return Grab.Hold
        }
        if (kind == Target.Climber) {
            val c = pickClimber!!; if (!keeps) { idle = 0f; ghostHand = false }; h.mode = Mode.Lift; h.climber = c; c.fell = c.at; party.taken(c)
            w.events.add(Event.Grabbed(c.at, Target.Climber)); return Grab.Lift
        }
        if (kind == Target.Anchor && pulling == null && refuses(pickLedge!!)) {
            val a = pickLedge!!; failed(); if (pickFar || named) summoned(a); w.events.add(Event.DryClick(at)); return Grab.Nothing
        }
        if (kind == Target.Anchor && pulling == null) {
            if (!keeps) ghostHand = false
            val a = pickLedge!!; h.mode = Mode.Pull; val p = Tow(hand, pickFar, a, tu, w.zips); pulling = p
            p.goal = if (pickFar) a.at else at; if (pickFar) aimed(a.at); p.to(p.goal); w.events.add(Event.Grabbed(a.at, Target.Anchor)); aim(p, 0f); return Grab.Pull
        }
        if (greeted) return Grab.Greet
        missed(); failed()
        w.events.add(Event.DryClick(at)); if (!tied && ++dry >= DRY) ghostHand = true
        return Grab.Nothing
    }

    private var named = false
    override fun point(hand: Int, at: P3, eye: P3, look: P3): Grab { named = true; try { return grab(hand, at, eye, look) } finally { named = false } }

    private fun greet(at: P3): Boolean {
        var who: Walker? = null; var near = tu.grabClimber
        for (c in party.all) if (c.onLedge || c.state == ClimberState.Walk || c.state == ClimberState.Ride) { val d = c.at.to(at); if (d <= near) { near = d; who = c } }
        who?.let { wave(it) }; return who != null
    }

    override fun move(hand: Int, at: P3?, eye: P3, look: P3) {
        val h = hands[hand]; this.eye = eye; this.look = meant(look)
        if (at == null) { h.tracked = false; return }
        if (!h.tracked) h.back = true
        h.tracked = true; h.at = at; h.lost = 0f
    }

    override fun release(hand: Int) {
        val h = hands[hand]; h.closed = false; val sure = h.tracked && !h.back
        when (h.mode) {
            Mode.Open -> {}
            Mode.Pull -> if (!sure) { if (!found(pulling!!, h)) recoil() } else if (!called(pulling!!)) { val n = w.ropes.size; tieUp(pulling!!); if (w.ropes.size == n) failed() }
            Mode.Loose -> { val r = h.cord!!; letGo(h); if (sure && !r.held) r.leaving = true; w.age++ }
            Mode.Hold -> { val r = h.cord!!; drop(h); if (sure) asked(r) }
            else -> drop(h)
        }
    }
    /** A pinch on [r] has opened without pulling it away. */
    internal open fun asked(r: Cord) {}
    /** A pull has been let go and tied nothing. */
    internal open fun failed() {}
    /** [a] gives no rope now, and why is known to who has tried; a look-and-pinch there calls the carved hand. */
    internal open fun refuses(a: Ledge) = false
    internal open fun summoned(a: Ledge) {}
    /** No rope can lead on from [a]: its ring does not light. */
    internal open fun mute(a: Ledge) = false
    /** A hint that is there stays, whatever they pull at. */
    internal open val keeps get() = false
    /** Holding [r] is of use now; else it is one more try. */
    internal open fun serves(r: Cord) = true
    /** A new stretch: the wait for the ghost hand begins anew. */
    internal open fun afresh() { ghostHand = false; idle = 0f; trying = -1f }
    /** A try does not begin the wait for the ghost hand anew: only a rope does, or a hand at something else than a ledge. */
    internal open val counts get() = false
    /** All stands still for a moment: the wait goes on after it. */
    internal open val rests get() = false

    /**
     * Before the first rope of a climb ([forgives]): a hand that tracking lost and that comes back open right at a ledge has let go there, and ties
     * (full-game-rules.md). By the hand only, not by the eyes, and not back at the start of the pull.
     */
    private fun found(p: Tow, h: Hand): Boolean {
        if (!forgives || tied || p.far || !h.tracked || h.at.to(p.from.at) < tu.cancelR) return false
        val to = magnet(p, h.at, tu.catchFirst)?.target ?: return false
        knot(p, to, Tie.Anchor); return true
    }

    override fun cancel() { for (h in hands) drop(h) }

    /** Ends whatever the hand does without any effect: a pull recoils, a rope stays, a climber dangles on. */
    private fun drop(h: Hand) {
        when (h.mode) { Mode.Open -> {}; Mode.Pull -> recoil(); Mode.Lift -> { h.climber?.let { party.letGo(it) }; h.climber = null; h.mode = Mode.Open }; Mode.Special -> { h.mode = Mode.Open; letGoSpecial(h.id) }; else -> letGo(h) }
    }
    internal fun letGo(h: Hand) {
        val r = h.cord; h.cord = null; h.mode = Mode.Open; if (r == null) return
        if (r.loose) { r.loose = false; w.age++ }
        r.held = hands.any { it.cord === r }
    }
    internal fun steady(r: Cord): Boolean { for (h in hands) if (h.cord === r && !h.spent) return true; return false }

    /** A hand holds a rope to some use: that is no try. */
    private fun steadies(): Boolean { for (h in hands) { val r = h.cord; if (r != null && serves(r)) return true }; return false }
    /** Holds, takings back, lifts, and hands lost for longer than the grace. */
    private fun hold(dt: Float) {
        if (idling && (pulling == null || counts)) { idle += dt; if ((pulling == null || keeps) && idle >= patience) ghostHand = true } else if (!rests) idle = 0f
        // Whatever the hands do: whoever has tried for so long is shown the way, and the hint stays.
        if (idling && trying >= 0f && !steadies()) { trying += dt; if (trying >= tu.trekTry) { if (!keeps) failed(); ghostHand = true } }
        for (h in hands) {
            if (!h.tracked) { h.lost += dt; if (h.lost > tu.lossGrace) drop(h); continue }
            val r = h.cord
            if (r != null) {
                val away = h.at.to(h.from) >= tu.takeBack; val alone = hands.none { it !== h && it.cord === r }
                if (h.mode == Mode.Hold && away && (h.mayTake || useless(r)) && alone && !r.fixed && !party.crossed(r)) { h.mode = Mode.Loose; r.loose = true; w.age++ }
                else if (h.mode == Mode.Loose && (!away || !alone || r.fixed)) { h.mode = Mode.Hold; r.loose = false; w.age++ }
            }
            val c = h.climber
            if (c != null && c.on == null) c.held = h.at - h.from
            else if (c != null && h.at.y - h.from.y >= tu.lift) { party.rescue(c); h.climber = null; h.mode = Mode.Open }
        }
    }

    internal fun shape(r: Cord, dt: Float) {
        var by: Hand? = null; for (h in hands) if (h.cord === r) by = h
        // The rope follows the hand's movement, so that one held from afar gives in the same way.
        val to = by?.let { restAt(r, it.cordT) + (it.at - it.from) }
        r.ease(dt, to, by?.cordT ?: 0.5f, if (r.loose) tu.takeBack else if (party.occupied(r)) SPRING / 2 else SPRING, weather.push(r))
    }
    private val rest = FloatArray(3)
    internal fun restAt(r: Cord, t: Float): P3 { r.still(t, rest); return P3(rest[0], rest[1], rest[2]) }

    // ---- rule 2: what a pinch takes ----

    private var pickFar = false; private var pickLedge: Ledge? = null; private var pickCord: Cord? = null; private var pickClimber: Walker? = null; private var pickT = 0f

    /** By gaze: by how many degrees a rope must be nearer to the look than a ledge to be meant. */
    internal open val ring get() = tu.gazeTight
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
            dC <= tu.gazeWide || dC <= wide && dC <= dA -> climber(nearC)
            // The nearer to the look; about equally near, the ledge.
            dA <= close && dA <= dR + ring -> anchor(nearA)
            dR <= close -> rope(nearR)
            dA <= wide -> anchor(nearA)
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
        for (c in party.all) if (c.catchable) { val d = body(c.at, p); if (d < dC) { dC = d; nearC = c } }
        for (a in w.ledges) if (a.crack < 1f) {
            val d = a.at.to(p); if (d < dA) { dA = d; nearA = a }
            if (d < tight && d <= tu.grabAnchorTight && d <= w.shortest(a) / 4) { tight = d; tightA = a }
        }
        for (r in w.cords) if (!r.leaving) { val d = r.near(p); if (d < dR) { dR = d; nearR = r; nearT = r.found } }
    }
    private fun far(eye: P3, look: P3) {
        clearNear()
        for (c in party.all) if (c.catchable) { val d = angle(eye, look, c.at); if (d < dC) { dC = d; nearC = c } }
        for (a in w.ledges) if (a.crack < 1f) { val d = angle(eye, look, a.at).let { if (it <= wide) max(0f, it - favour(a)) else it }; if (d < dA) { dA = d; nearA = a } }
        for (r in w.cords) if (!r.leaving) { val d = r.near(eye, look); if (d < dR) { dR = d; nearR = r; nearT = r.found } }
    }

    /** By hand before by gaze; nothing for a closed or a lost hand, and no anchor while a rope is pulled. */
    private fun hovering(): Hover? {
        val l = look ?: return null; var best: Hover? = null; var bestFar = true
        for (h in hands) {
            if (h.closed || !h.tracked || (best != null && !bestFar)) continue
            val b = wants(h.at, eye, l); if (b != null) { val far = b.to(h.at) > tu.handZone; if (best == null || !far) { best = Hover(h.id, Target.Basket, 0, b); bestFar = far }; continue }
            val k = pick(h.at, eye, l) ?: continue; if ((k == Target.Anchor && (pulling != null || mute(pickLedge!!))) || (best != null && pickFar)) continue
            val id: Int; val at: P3
            when (k) { Target.Anchor -> { id = pickLedge!!.id; at = pickLedge!!.at }; Target.Rope -> { id = pickCord!!.id; at = pickCord!!.at(pickT) }; else -> { id = pickClimber!!.id; at = pickClimber!!.at } }
            best = Hover(h.id, k, id, at); bestFar = pickFar
        }
        return best
    }

    // ---- rules 3 to 5: pulling and letting go ----

    /** What letting go would do. [place]: the ledge to be made, or the anchor's. */
    internal class Plan(val tie: Tie, val target: Ledge?, val place: Place?)
    internal class Glimpse(val anchor: Ledge?, val place: Place, val tie: Tie = if (anchor != null) Tie.Anchor else Tie.Catch)

    internal class Tow(override val hand: Int, override val far: Boolean, override val from: Ledge, tu: Tuning, private val zips: Boolean) : Curve(tu), Pull {
        override val zip get() = zips && -h >= tu.zipFall * d
        override var end = from.at; private set
        override var taut = false
        /** By the hand (or, far, by the eyes) alone, and with the ghost. */
        var plan = Plan(Tie.Recoil, null, null)
        var lit: Glimpse? = null; private var ghostLine: Curve? = null; private var ghostOf: Glimpse? = null
        /** Free air holds nothing by itself but does not keep the ghost out; the cancel and a hand at something it may not tie to do. */
        val ghosted get() = lit != null && plan.target == null && (plan.tie != Tie.Recoil || plan === FREE)
        override val tie get() = if (ghosted) lit!!.tie else plan.tie
        override val target: Anchor? get() = if (ghosted) lit!!.anchor else plan.target
        override val ledge: Spot? get() = (if (ghosted) lit!!.place.takeIf { lit!!.anchor == null } else plan.place)?.let { p -> if (spotOf !== p) { spotOf = p; spot = Spot(p.at, p.normal, !p.rock) }; spot }
        private var spotOf: Place? = null; private var spot: Spot? = null
        override val ghost: Line? get() {
            val g = lit; if (g == null || !ghosted) return null
            if (ghostOf !== g) { ghostOf = g; ghostLine = Curve(tu).also { val to = g.place.at; it.set(from.at, to, from.end(to, tu), g.anchor?.end(from.at, tu) ?: to) } }
            return ghostLine
        }
        /** Far: where the end is gliding to. */
        var goal = from.at
        /** Far: the end has been away from its start. */
        var left = false
        /** The spot of rock the eyes rest on, and for how long. */
        var spotAt: P3? = null; var spotFor = 0f
        var seen: Glimpse? = null; var seenFor = 0f; var away = 0f
        /** The end is at [p], or tied to [l]. */
        fun to(p: P3, l: Ledge? = null) { end = l?.end(from.at, tu) ?: p; set(from.at, l?.at ?: p, from.end(p, tu), end) }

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

    internal fun reaches(from: Ledge, to: P3) = Hang.length(from.at, to, tu) <= w.left + spare
    /** How much longer than what is left a rope may be, metres: what the reckoning of ways on allows for rounding. */
    internal open val spare get() = 0f
    private fun free(p: Tow, a: Ledge) = a !== p.from && !w.joined(p.from, a) && reaches(p.from, a.at) && holds(a) && !blocked(p.from, a)
    private fun anchorPlan(a: Ledge) = Plan(Tie.Anchor, a, null)

    private fun aim(p: Tow, dt: Float) {
        val h = hands[p.hand]; if (!h.tracked) return
        if (p.far) aimFar(p, dt) else { aimNear(p, h); glimpse(p, h, dt) }
        p.keep(time)
    }

    /** The nearest anchor within [r] of [at] that a rope from [p] may end at; without one, one it is already joined to. */
    private fun magnet(p: Tow, at: P3, r: Float): Plan? {
        var best: Ledge? = null; var near = r; var old: Ledge? = null; var no = false
        for (a in w.ledges) { val d = a.at.to(at); if (d <= r && a !== p.from) { if (free(p, a)) { if (d <= near) { near = d; best = a } } else if (w.joined(p.from, a)) old = a else if (!airPegs) no = true } }
        return best?.let { anchorPlan(it) } ?: old?.let { Plan(Tie.Recoil, null, Place.air(it.at)) } ?: if (no) NOTHING else null
    }

    private fun aimNear(p: Tow, h: Hand) {
        val f = h.at; val m = magnet(p, f, if (tied) tu.catchR else tu.catchFirst)
        if (m != null) { p.taut = false; p.to(m.target?.at ?: m.place?.at ?: Hang.fit(p.from.at, f, w.left, tu), m.target); p.plan = if (m.target == null) NOTHING else m; return }
        val q = surfaces.near(f, tu.catchR); val s = ledgeOn(q)?.takeIf { it.at.to(f) <= tu.catchR + tu.ledgeD && (!it.rock || q!!.at.to(f) <= tu.pegNear) }
        var plan = if (s != null) onSurface(p, s) else null
        if (plan != null) { val e = Hang.fit(p.from.at, f, w.left, tu); p.taut = e !== f; p.to(plan.target?.at ?: e, plan.target) }
        else if (!airPegs) { val e = Hang.fit(p.from.at, f, w.left, tu); p.taut = e !== f; plan = (if (p.taut) onRock(p, e)?.takeIf { it !== NOTHING } else null) ?: FREE; p.to(plan.target?.at ?: e, plan.target) }
        else { val e = Hang.fit(p.from.at, f, pegLimit(), tu); p.taut = e !== f; plan = inAir(p, e); p.to(plan.target?.at ?: e, plan.target) }
        // Rule 4.1, also for a pinch that closed well beside its anchor and opens again without having gone anywhere.
        if (plan.target == null && (p.end.to(p.from.at) < tu.cancelR || f.to(h.from) < tu.cancelR)) plan = NOTHING
        p.plan = plan
    }

    /** What a rope end at the real ledge [s] would do; an anchor close by wins; null when the meter does not reach. */
    private fun onSurface(p: Tow, s: Place): Plan? {
        magnet(p, s.at, tu.catchR)?.let { return if (it.target == null) NOTHING else it }
        if (s.rock && s.at.to(p.from.at) < tu.pegLeast) return FREE // as in the air: a ghost rope may still light
        val cost = Hang.length(p.from.at, s.at, tu) + if (s.rock) tu.pegCost else 0f
        if (cost > w.left) return null
        return if (blocked(p.from, s.at)) NOTHING else Plan(if (s.rock) Tie.Peg else Tie.Catch, null, s)
    }
    /** What a taut rope that ends at [e], short of the fingers, would do: nothing holds it in the air. */
    private fun onRock(p: Tow, e: P3): Plan? =
        magnet(p, e, tu.catchR)?.let { if (it.target == null) NOTHING else it } ?: ledgeOn(surfaces.near(e, tu.catchR))?.let { onSurface(p, it) }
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
        val l = look ?: return; var best: Ledge? = null; var near = wide
        for (a in w.ledges) if (a === p.from || w.joined(p.from, a) || !holds(a) || reaches(p.from, a.at)) { val d = angle(eye, l, a.at); if (d <= near) { near = d; best = a } }
        p.taut = false; var plan: Plan? = null
        if (best != null) { p.goal = best.end(p.from.at, tu); plan = if (free(p, best)) anchorPlan(best) else NOTHING }
        else {
            val s = ledgeOn(surfaces.along(eye, l, tu.lookMax))
            // A peg in bare rock is meant only where the eyes have rested: they pass over rock all the time.
            val q0 = p.spotAt; if (s != null && s.rock && q0 != null && q0.to(s.at) <= REST) p.spotFor += dt else { p.spotAt = s?.at?.takeIf { s.rock }; p.spotFor = 0f }
            if (s != null) plan = onSurface(p, s)?.let { if (it.tie == Tie.Peg && !airPegs && p.spotFor < tu.pegDwell) NOTHING else it }?.also { p.goal = it.target?.end(p.from.at, tu) ?: s.at }
            if (plan == null && !airPegs) { val q = s?.at ?: (eye + l * p.from.at.to(eye)); val e = Hang.fit(p.from.at, q, w.left, tu); p.taut = e !== q; plan = NOTHING; p.goal = e }
            if (plan == null) {
                val q = eye + l * p.from.at.to(eye); val e = Hang.fit(p.from.at, q, pegLimit(), tu); p.taut = e !== q
                plan = inAir(p, e); p.goal = plan.target?.at ?: e
            }
        }
        if (p.goal.to(p.from.at) >= tu.cancelR) p.left = true
        p.plan = if (plan.target == null && p.goal.to(p.from.at) < tu.cancelR) NOTHING else plan
        val k = 1 - exp(-GLIDE * dt / tu.farGlide); val e = p.end + (p.goal - p.end) * k
        val there = e.to(p.goal) < 0.001f
        if (there && plan.target != null) p.to(plan.target.at, plan.target) else p.to(Hang.fit(p.from.at, if (there) p.goal else e, w.left, tu))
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
        var best: Ledge? = null; var near = wide
        for (a in w.ledges) { val d = angle(eye, l, a.at); if (d <= near) { near = d; best = a } }
        if (best != null) return if (free(p, best) && best.at.to(eye) > tu.ghostMin) Glimpse(best, Place.air(best.at)) else null
        if (angle(eye, l, h.at) <= wide) return null
        val s = ledgeOn(surfaces.along(eye, l, tu.lookMax)) ?: return null
        // Eyes rest on the mountain's rock all the time: only a ledge or the room makes a ghost.
        if (s.rock) { magnet(p, s.at, tu.catchR)?.target?.let { if (it.at.to(eye) > tu.ghostMin) return Glimpse(it as Ledge, Place.air(it.at)) }; return null }
        val plan = onSurface(p, s) ?: return null; if ((plan.target?.at ?: s.at).to(eye) <= tu.ghostMin) return null
        return when (plan.tie) { Tie.Anchor -> Glimpse(plan.target, Place.air(plan.target!!.at)); Tie.Catch -> Glimpse(null, s); else -> null }
    }

    /** Rule 4. Ties by the state of `releaseBack` ago; a ghost lit since then counts too, as it is what the player sees. */
    private fun tieUp(p: Tow) {
        p.recall(time - tu.releaseBack); val old = p.oldPlan
        val g = if (old.target != null || old.tie == Tie.Recoil && old !== FREE) null else p.oldGhost ?: if (p.ghosted) p.lit else null
        val a = if (g != null) g.anchor else old.target; val place = if (g != null) g.place else old.place
        val made = g?.tie ?: old.tie
        if (made == Tie.Recoil || (a != null && (a !in w.anchors || !free(p, a)))) { recoil(refusal(p)); return }
        val to = a ?: run {
            val cost = Hang.length(p.from.at, place!!.at, tu) + if (made == Tie.Peg) tu.pegCost else 0f
            if (cost > w.left + 1e-5f) { recoil(refusal(p)); return }
            w.add(if (made == Tie.Peg) AnchorKind.Peg else AnchorKind.Catch, place.at, place.normal, place.real, rock = place.rock)
        }
        knot(p, to, made)
    }
    private fun knot(p: Tow, to: Ledge, made: Tie) {
        if (p.far && to.kind != AnchorKind.Peg && to.kind != AnchorKind.Catch) aimedTo(to.at); end(p); tied = true; afresh()
        val r = w.tie(p.from, to); val steep = !r.climbable && !(r.zip && r.top === p.from); w.events.add(Event.Tied(to.at, r.id, made, steep)); laid(r, steep)
    }
    internal fun recoil(why: Event.Recoiled? = null) { val p = pulling ?: return; end(p); w.events.add(why ?: Event.Recoiled(p.from.at)); tidy() }
    internal fun end(p: Tow) { pulling = null; if (p.far) aimedNo(); hands[p.hand].mode = Mode.Open }

    // ---- hints and habits ----

    internal fun wave(c: Walker) { c.wave = tu.waveTime; w.events.add(Event.Waved(c.at, c.id)) }

    /** Rule 16: heads turn to a hand close by, and Cora waves at whoever looks at her long enough, once a look. */
    private fun watch(dt: Float) {
        for (c in party.all) {
            c.gazing = null; if (!c.onLedge) continue
            var near = tu.noticeR; for (h in hands) if (h.tracked) { val d = h.at.to(c.at); if (d <= near) { near = d; c.gazing = h.at } }
        }
        val c = party.all[CORA]; val l = look
        if (l == null || !c.onLedge || angle(eye, l, c.at) > wide) { gazed = 0f; return }
        val was = gazed; gazed += dt; if (was < tu.waveDwell && gazed >= tu.waveDwell) wave(c)
    }
    internal fun cue(k: CueKind, at: P3, to: P3?, flat: Boolean = false): Cue = cue?.takeIf { it.kind == k && it.at == at && it.to == to && it.flat == flat } ?: Cue(k, at, to, flat)

    internal companion object {
        /** Longest slice of a frame, seconds. */
        const val SLICE = 0.025f
        const val DRY = 2; const val CORA = 2
        /** Looks only: how far a held rope gives, metres; how fast a far end settles within `farGlide`. */
        const val SPRING = 0.06f; const val GLIDE = 3f
        const val KEEP = 64
        /** How far the eyes may drift on a spot they rest on, metres. */
        const val REST = 0.04f
        /** A climber's height, metres. */
        const val BODY = 0.03f
        internal val NOTHING = Plan(Tie.Recoil, null, null)
        /** The rope's end in free air where the air takes no pegs: it springs back too, unless the eyes have lit a ghost. */
        internal val FREE = Plan(Tie.Recoil, null, null)
    }
}
