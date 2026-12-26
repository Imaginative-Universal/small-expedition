package com.jamesashley.expedition.sim

import kotlin.math.max
import kotlin.math.sqrt

/**
 * One expedition of the full game: a run over a placed [Level] (design/gdd/full-game-rules.md; the call order is at the end of Api.kt).
 * The ledges are there from the start; each leg has its goal and its coil. [surfaces] knows the rock and the room.
 */
class Trek(override val level: Level, surfaces: Surfaces, eye: P3, tuning: Tuning = Tuning(), startLeg: Int = 0, /** What the mountain stands on: where somebody who falls comes down. */ stand: Stand = Stand(level.foot, 0f, Base.Top)) :
    Roping(surfaces, eye, acrossTo(level, eye).let { World(tuning, it, it, level.legs.size) }, ::Troop) {
    internal val troop = (party as Troop).also { it.trek = this }
    private val outlook = Outlook(w, surfaces)
    private val ledges = HashMap<String, Ledge>()

    internal val below = Below(this, stand)

    override var leg = 0; private set
    private val now get() = level.legs[leg]
    /** The ledge this leg starts from: the last goal, or the camp. */
    internal val start get() = w.flags[leg]!!
    /** The last goal is reached: they gather there. */
    internal var over = false; private set

    init {
        w.zips = Idea.Zip in level.ideas
        for ((i, s) in level.ledges.withIndex()) {
            val l = w.add(if (i == 0) AnchorKind.Camp else AnchorKind.Stone, s.at, s.out, false, 0, s.key, rock = true); l.ground = s.ground; ledges[s.key] = l
        }
        w.flags[0] = w.anchors[0]; w.coilOn = w.camp; w.coil = level.legs[0].coil
        weather.dayLong = if (level.day > 0f) level.day else 1f; weather.blows = { Idea.Wind in level.ideas && w.phase == Phase.Climb && !(over && !now.flag) }; weather.ahead = tu.gustAhead; weather.turns = false; weather.prompt = level.id == WINDY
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
    /** The light the mountain has now. */
    internal var sky = level.sky; private set
    private val lamp = Lamp(this)
    /** Where something small answers the look just now, in the first seconds of a night. */
    internal val answer get() = lamp.answer
    /** The ledge the next rope or the palm goes to; while a rope that is too steep still hangs, the one after it is off. */
    internal var next: Ledge? = null; private set
    /** A rope has been refused, or has come back, since the last one was tied: the next ledge is lit without a hint. */
    private var pointed = false
    /** A hand has taken a rope back in this run. */
    private var reused = false
    override var mark: Anchor? = null; private set
    override var reel = 0f; private set
    private var reeling = 0f
    /** Seconds since a hand was on the haul. */
    private var hauled = 99f
    /** Hob comes up, or all are there and nothing but that is missing. */
    private val hauling get() = now.basket && !over && hoist?.done == false && (hoist.shown.held || pullNow && !party.anyOut || hoist.up > 0f && hauled < tu.haulCalm)
    private var wasCalm = false
    override val calm get() = still > 0f || w.phase == Phase.Climb && hauling
    override val lantern: Lantern? get() = lamp.shown
    /** Seconds left of the moment after a pause. */
    internal var breath = 0f; private set
    override fun pause() { if (w.phase == Phase.Done && !farewell) { cancel(); return }; breath = tu.breath; weather.holds = true; cancel(); carry.paused() }
    override fun grab(hand: Int, at: P3, eye: P3, look: P3) = super.grab(hand, at, eye, look).also { if (it != Grab.Nothing && it != Grab.Greet) breath = 0f }
    override var byEyes = true
    private val face = Face(tu); private var raw = P3(0f, 0f, -1f)
    override fun meant(look: P3): P3 { raw = look; return if (byEyes) look else face.meant(look) }
    override fun aimed(at: P3) { if (!byEyes) face.takes(eye, raw, at) }
    override fun aimedTo(at: P3) { misses = if (byEyes) 0 else -1; if (!byEyes) face.ties(eye, raw, at) }
    /** Pinches at nothing since the last rope by the look: each lets a face reach further, so that nobody is shut out for good. */
    private var misses = 0
    override fun missed() { if (!byEyes && misses < 4) misses++ }
    override fun aimedNo() { face.ends(); missed() }
    private fun wasting(): Boolean { for (r in w.cords) if (r.waste) return true; return false }
    /**
     * What a face most likely means: where they stand, since that is where the next rope begins; with them on the carved hand, where
     * it is to bring them. Most until a rope has shown how the face is off; and never while a rope may be meant, in a gust or to be taken back.
     */
    override fun favour(a: Ledge): Float {
        if (byEyes) return 0f
        val rides = carry.on && carry.loaded; val it = if (rides) todo?.second ?: w.goal else todo?.first ?: gather
        return if (a !== it) 0f else if (!face.taught) FAVOUR else if (rides || todo != null && (weather.stage == GustStage.None || !party.anyOut) && !wasting()) FAVOUR / 2 + misses.coerceAtLeast(0) else 0f
    }
    override val wide get() = if (byEyes) tu.gazeWide else tu.gazeFace + misses * WIDER
    override val close get() = if (byEyes) tu.gazeTight else wide / 2
    /** Somebody stands on ice that has groaned: they hurry. */
    internal var groans = false; private set
    private val frost = Frost(this, Idea.Ice in level.ideas)
    internal val hoist: Hoist? = level.haul?.let { Hoist(this, ledges.getValue(it.top), ledges.getValue(it.bottom)) }
    override val basket: Basket? get() = hoist?.shown
    /** The rope home waits in the room (play/Homeward.kt): the last stretch, down to the tent, is not climbed, and the run ends with its last flag. To be set before that is won. */
    var homeward = false
    /** Home, and nothing left to climb: they wait for the player's palm ([Leg.flag] false on the last leg). */
    internal var farewell = false; private set
    /** Seconds since the first of them came home without a hand held out; then the carved one comes by itself. */
    private var alone = 0f
    /** Hob has been found, and all stands still for him. */
    override var still = 0f; private set
    /** Since the first of them reached him; and whether the moment itself has begun: when all are there, or after `hobWait`. */
    private var hobFor = 0f; private var met = false
    private fun withHob(dt: Float) {
        if (!met) {
            hobFor += dt; if (!troop.allWith(hoist!!.bottom) && hobFor < tu.hobWait) return
            met = true; w.events.add(Event.HobFound(hoist!!.at))
        }
        still = max(0f, still - dt)
    }
    /** The way to the goal is whole; and since when, in seconds of the run. */
    internal var through = false; private set
    private var wholeAt = 0f; private var wholeLeg = -1
    /** How they go once it is ([Tuning.trekSoon]). */
    internal var hurry = tu.trekPace; private set
    /** The same while the player can tie nothing until they are over ([held]). */
    internal var across = tu.trekBehind; private set

    init {
        for (p in party.all) { p.out = (p.id + 0.5f) * tu.campTime / party.all.size; p.at = w.camp.at }
        // Whoever goes into the basket is out first, the others after him.
        if (troop.sits) for (p in party.all) p.out = if (p.id == troop.load) FIRST else p.out + AFTER
        if (startLeg > 0) skipTo(startLeg.coerceAtMost(level.legs.size - 1))
        party.place(0f)
    }

    /** The legs before are strung along their ways as far as ropes go, and done; the party stands at the last goal. On ice their ropes have come off again. */
    private fun skipTo(n: Int) {
        tied = true
        for (i in 0 until n) {
            show(i); var a = start
            for (b in w.ways[i + 1]) { if (!frost.on && outlook.may(a, b) && !w.joined(a, b)) w.tie(a, b).fixed = true; a = b }
            if (level.legs[i].flag) a.planted = true
            if (level.legs[i].basket) hoist?.finish()
            for (c in party.all) c.reached[i + 1] = true
        }
        w.events.clear(); show(n)
        for (c in party.all) party.stand(c, start, ClimberState.Wait)
        if (troop.sits) troop.sitDown()
        w.phase = Phase.Climb; if (level.day > 0f) weather.day = 0f
        reckon()
    }

    /** Leg [n] begins: its goal, its way and its coil. What was left on the last coil is gone; older ropes stay for good. */
    private fun show(n: Int) {
        leg = n; tine(); fails = 0; shownFor = 0f; afresh(); val g = ledges.getValue(now.goal)
        if (n > 0) { w.serial++; for (r in w.cords) r.fixed = true }
        w.flags[n + 1] = g; w.ways[n + 1] = now.way.map { ledges.getValue(it) }; w.aim = g
        w.coil = now.coil; w.coilOn = start; w.age++
        now.sky?.let { sky = it }
        if (now.basket && hoist != null && hoist.bottom !== w.camp && !hoist.done) troop.join()
        helped = carry.on && outlook.look(g, frost.on).need[start.ix] > now.coil + Outlook.SLACK
        if (now.flag) { if (g.kind == AnchorKind.Stone) g.kind = AnchorKind.Flag; g.flag = n + 1; g.planted = false; w.events.add(Event.FlagShown(g.at, n + 1, 0, w.ways[n + 1].size + 1)) }
    }

    private fun begin() { w.phase = Phase.Climb; if (level.day > 0f) weather.day = 0f; show(0) }
    /** A hand is there before they are: the climb begins, and those still in the tent come out as fast as they can step on. */
    private fun hasten() { begin(); var k = 0; for (c in party.all) if (c.state == ClimberState.Tent) c.out = minOf(c.out, tu.palmOn * k++) }

    override fun way(flag: Int): List<Anchor> = if (flag in 1..w.last) w.ways[flag] else emptyList()

    // ---- the frame ----

    override fun slice(dt: Float) {
        if (w.phase != Phase.Done) {
            time += dt
            if (w.phase == Phase.Camp) { if (time >= tu.campTime) begin() else outlook.prepare() }
            for (r in w.cords) r.steady = steady(r)
            if (still > 0f) withHob(dt) else { if (breath <= 0f && !calm) frost.step(dt); waste(dt) }
            if (frost.on) follow()
            groans = frost.ticks; leave(); if (stale()) reckon()
            // Those at the goal have waited for the basket.
            if (now.basket && !over && hoist?.done == true) party.all.firstOrNull { it.ledge === w.goal && !hauled(it) }?.let { reached(w.goal!!, it) }
        }
        party.step(dt)
        if (!lost && Idea.Wind in level.ideas) for (c in party.all) { if (c.state == ClimberState.Dangle) slipped = true; if (slipped && c.state == ClimberState.Fall) lost = true }
        if (w.phase == Phase.Done) return
        val rest = calm; if (rest && !wasCalm) weather.hush(); wasCalm = rest
        if (still <= 0f && breath <= 0f) weather.step(dt, rest); tidy()
        // Whoever plays with the hands carries them home on their own: the carved one is for the eyes, or when no hand comes at all.
        val own = byFingers && hands.any { it.tracked }
        if (over && !now.flag) alone = if (carry.busy || own && carry.offered) 0f else alone + dt
        if (farewell) { if (carry.all) finish(false) else if (alone >= if (own) tu.woodLate else tu.woodComes) { alone = 0f; carry.call(w.goal!!) }; return }
        if (over && party.all.all { it.ledge === w.goal }) { if (!now.flag && carry.on) farewell = true else finish(false) } else if (level.day > 0f && weather.daylight <= 0f) finish(true)
    }

    /** [c] was pulled up: that alone does not bring the others there, so it wins no flag. */
    private fun hauled(c: Walker) = troop.hurt(c)
    /** Somebody stands at the goal: the leg is done, unless it waits for something else. */
    internal fun reached(l: Ledge, c: Walker) {
        if (over || l !== w.goal || now.basket && (hoist?.done == false || hauled(c))) return
        l.distant = false; if (now.flag) { l.planted = true; w.age++; for (o in party.all) if (o.ledge === l) o.reached[l.flag] = true /* also who stood here before it was the goal */; w.events.add(Event.FlagPlanted(l.at, l.flag, c.id)) }
        level.find?.let { if (it.ledge == l.key) w.events.add(Event.Found(l.at, it.what)) }
        fork?.let { tine(); chose = fork!!.taken }
        planted(l, c); party.cheerAll(l)
    }
    /** Everybody on a ledge near the pulley is glad of each notch. */
    internal fun cheerHaul() { val t = hoist!!.top; for (c in party.all) if (c.ledge === t && c.onLedge) { c.state = ClimberState.Cheer; c.cheer = tu.cheer } }
    /** The basket is up. */
    internal fun landed() { troop.unload(hoist!!.top); for (h in hands) if (h.mode == Mode.Special) h.mode = Mode.Open }
    /** Ice has taken [r] away. */
    internal fun drop(r: Cord) { for (h in hands) if (h.cord === r) letGo(h); w.untie(r); w.events.add(Event.Recoiled(r.at(0.5f))); tidy(); gone(r) }
    override fun special(hand: Int, at: P3, eye: P3, look: P3) = hoist?.take(hand, at, eye, look) == true
    override fun wants(at: P3, eye: P3, look: P3) = hoist?.let { if (!it.shown.held && it.meant(at, eye, look)) it.shown.handle else null }
    override fun letGoSpecial(hand: Int) { hoist?.letGo(hand) }
    override fun planted(flag: Ledge, by: Walker) {
        val n = party.all.size; if (leg + 1 < level.legs.size && !(homeward && leg + 2 == level.legs.size && !level.legs[leg + 1].flag)) show(leg + 1) else { over = true; if (!now.flag) weather.hush() /* home: the storm is done */ }
        if (party.all.size > n) { still = tu.hobStill; hobFor = 0f; met = false; weather.hush() }
        reckon()
    }

    private fun finish(dusk: Boolean) {
        cancel(); weather.end(); if (!farewell) { carry.end(); troop.bringBack() }; w.phase = Phase.Done
        val top = w.flags.indices.lastOrNull { it > 0 && w.flags[it]?.planted == true && level.legs[it - 1].flag } ?: 0
        val r = Result(top, BooleanArray(party.all.size) { farewell || !dusk && !now.flag /* all stand at the goal, also who turned home before the last flag */ || top > 0 && party.all[it].reached[top] }, w.left, time, dusk)
        result = r; if (!dusk) party.cheerAll(); w.events.add(Event.Done(w.flags[top]!!.at, r))
    }

    // ---- where the climb can go on (decision 4) ----

    private var checked = -1
    private fun stale() = checked != w.age || party.moved
    /** Rope on the coil, with what is on its way back. */
    private val coming: Float get() { var s = w.left; for (r in w.cords) if (r.leaving && r.coil == w.serial) s += r.length; return s }

    /** Everything that hangs on which ropes there are and who stands where. Not every frame: when either changes. */
    private fun reckon() {
        checked = w.age; party.moved = false; val g = w.goal; tine()
        if (w.phase != Phase.Climb || g == null || over) { if (over && !through) hurry = tu.trekHurry; through = over; todo = null; next = null; g?.distant = false; for (r in w.cords) r.waste = false; for (a in w.ledges) a.barren = false; main = if (over) g!! else main; gather = main; return }
        val sight = outlook.look(g, frost.on, helped); lifeline(sight)
        main = body(sight); val was = through; through = w.connected(main, g)
        if (through) { todo = null; byHand = false }
        // Where the next way hangs already when a flag is won, both walks share one `trekSoon`: the player can do nothing in either.
        if (through && (!was || leg != wholeLeg)) {
            if (!was) wholeAt = time; wholeLeg = leg
            hurry = tu.trekPace; for (c in party.all) hurry = max(hurry, soon(c, g, time - wholeAt)); hurry = hurry.coerceAtMost(tu.trekHurry)
        }
        spoiled(g, sight)
        for (r in w.cords) if (r.to == null) r.to = ahead(r)
        onward = sight; gather = if (through) g else goOn(sight)
        // The next rope, or the hand, starts where they gather, not where the stretch began.
        if (!through) { 
            // A rope from where they stand if there is enough for it, though it may be cheaper from a ledge they have left; else they go back there.
            val page = page(gather)
            if (page != null) { todo = page.first; byHand = page.second } else { todo = onward.first(gather); byHand = todo?.let { onward.carry[it.first.ix] } == true }
            // Before anybody walks back, a rope that is too steep is tugged at and comes off.
            val steep = w.cords.any { r -> (r.a === gather || r.b === gather) && barred(r, gather) && !r.waste }
            if (steep && todo?.first !== gather) { todo = null; byHand = false }
            else if (todo != null && todo!!.first !== gather) { val near = onward.from(gather, (if (frost.on) w.coil else coming) + Outlook.SLACK); if (near != null) { todo = near; byHand = false } else if (onward.need[gather.ix] <= (if (frost.on) w.coil else coming) + Outlook.SLACK) gather = todo!!.first }
            if (byHand) hurry = HAND }
        next = if (through) null else ahead(g, sight)
        g.distant = !through && now.flag && next.let { it != null && it !== g } && !(helped && gather.at.to(g.at) <= tu.palmFar) && !(outlook.may(gather, g) && Hang.length(gather.at, g.at, tu) <= (if (frost.on) w.coil else coming) + Outlook.SLACK)
        if (held) { for (c in party.all) across = max(across, soon(c, gather)); across = across.coerceAtMost(tu.trekHurry) } else across = tu.trekBehind
        if (frost.on) behind()
        barren()
    }

    override var fork: Fork? = null; private set
    override var chose = 0; private set
    /** They stand before a choice and nothing is tied: whatever shows a way would make it for the player. */
    internal val open get() = !over && fork?.taken == 0
    /** Which way of a leg with a fork hangs; with both begun the one that reaches the goal, else the one that was first. The level's own way is then that one. */
    private fun tine() {
        val key = now.fork; if (key == null) { fork = null; return }
        val from = start; val g = ledges.getValue(now.goal); val a = ledges.getValue(now.way.first()); val b = ledges.getValue(key); val was = fork?.takeIf { it.one === a }?.taken ?: 0
        val one = w.joined(from, a); val two = w.joined(from, b)
        val t = if (one && two) (if (w.joined(a, g)) 1 else if (w.joined(b, g)) 2 else max(1, was)) else if (one) 1 else if (two) 2 else 0
        if (fork?.one !== a || t != was) fork = Fork(from, a, b, t)
        val way = now.ways[if (t == 2) 1 else 0]; if (w.ways[leg + 1].firstOrNull() !== ledges.getValue(way.first())) w.ways[leg + 1] = way.map { ledges.getValue(it) }
    }

    /** [next]: with a rope that is too steep at the place they gather, what comes once it is off, so that nobody waits for it. */
    private fun ahead(g: Ledge, sight: Outlook.Sight): Ledge? {
        val red = w.cords.firstOrNull { !frost.on && (it.a === gather || it.b === gather) && red(it) } ?: return todo?.second
        return (page(gather, coming + red.length) ?: outlook.look(g, false, helped) { it === red }.first(gather)?.let { it to false })?.first?.second
    }
    /** Too steep for them, and about to be tried or being tried: it comes off by itself. */
    private fun red(r: Cord) = !r.climbable && !r.leaving && !r.fixed && !r.zip && (r.tugged || barred(r, gather))
    /** Whatever has happened, the climb can go on: with all of this stretch's rope back and still too little, the coil grows by what is missing. */
    private fun lifeline(sight: Outlook.Sight) {
        val short = sight.need[body(sight).ix] - coming; if (short <= Outlook.SLACK || short >= FAR / 2 || w.cords.any { !it.fixed && it.coil == w.serial } || w.ledges.any { it.kind == AnchorKind.Peg && it.coil == w.serial }) return
        w.coil += short + Outlook.SLACK; w.age++; checked = w.age
    }
    /**
     * Ice: ropes are used again. Those of earlier stretches come off once nobody needs them; and when the next rope is longer than
     * what is left, the oldest that lies behind everybody pulses to be taken back, as many as it takes.
     */
    private fun behind() {
        for (r in w.cords) if (r.coil != w.serial && !r.leaving && !needed(r)) { r.leaving = true; r.recoil = true; w.age++ }
        val next = todo; var short = if (through || next == null || byHand) 0f else Hang.length(next.first.at, next.second.at, tu) - coming
        for (r in w.cords) if (r.coil == w.serial && !r.fixed && !r.leaving) {
            val was = r.waste; r.waste = short > Outlook.SLACK && !needed(r, true); if (r.waste) short -= r.length else { r.wasted = 0f; r.asked = false }
            if (r.waste && !was) { r.wasted = GLOWS; w.events.add(Event.Wasted(r.at(0.5f), r.id)) }
        }
    }
    /** The coil goes with them, so that a rope taken back runs in where they stand. */
    private fun follow() {
        if (over) return; val to = if (troopOn(gather)) gather else if (w.coilOn.crack >= 1f) start else return; if (to.crack < 1f) w.coilOn = to
    }
    private fun troopOn(l: Ledge): Boolean { for (c in party.all) if (c.ledge === l) return true; return false }
    /** Ropes are used again here, so it matters who has set out. */
    internal val reuses get() = frost.on
    /** Somebody is on [r] or has still to come over it; [soon]: whoever walks away over it does not count, it can be asked for before they are off it. */
    private fun needed(r: Cord, soon: Boolean = false): Boolean {
        val q = w.reach(gather)
        for (c in party.all) {
            if (c.on === r && !(soon && (c.state == ClimberState.Walk || c.state == ClimberState.Crouch) && !c.queue)) return true
            var p = spot(c) ?: continue; if (q.dist[p.ix] >= FAR) continue
            while (p !== gather) { val v = q.via[p.ix] ?: break; if (v === r) return true; p = v.other(p) }
        }
        return false
    }
    /** The pace that brings [c] to [g] in `trekSoon`, of which [gone] seconds are over, with the zip lines, the ledges to cross and those to wait for on the way. */
    private fun soon(c: Walker, g: Ledge, gone: Float = 0f): Float {
        var p = spot(c) ?: return 0f; val q = w.reach(g); if (q.dist[p.ix] >= FAR) return 0f
        var walk = c.on?.let { if (c.state == ClimberState.Zip) 0f else max(0f, it.span - c.gone + c.step) } ?: 0f; var ride = 0f; var before = 0
        for (o in party.all) if (o !== c && spot(o) === p) before++
        var first = true
        while (p !== g) {
            val r = q.via[p.ix] ?: break; val zip = r.zip && r.top === p
            if (zip) ride += r.span / RIDE + (if (first) before * tu.zipGap / tu.zipLeast else 0f) else walk += r.span + (if (first) before * tu.spacing else 0f)
            walk += ACROSS; first = false; p = r.other(p)
        }
        return walk / (tu.speed * FLAT * max(tu.trekSoon - gone - ride, tu.trekSoon / 3))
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
    private fun strung(): Float { var s = 0f; for (r in w.cords) if (!r.fixed && !r.leaving && r.coil == w.serial) s += r.length; return s }

    /** The end of [r] that leads on from the party, or null while neither end can be reached. */
    private fun ahead(r: Cord): Ledge? {
        val da = w.reach(r.a).dist; val db = w.reach(r.b).dist; if (da[main.ix] >= FAR && db[main.ix] >= FAR) return null
        if (r.zip && !r.climbable) return if (r.top === r.a) r.b else r.a
        // From where they stand, not from where the stretch began: a rope back to its start leads there, not away from it.
        var a = 0; var b = 0
        for (c in party.all) { val p = spot(c) ?: continue; val x = da[p.ix]; val y = db[p.ix]; if (x >= FAR && y >= FAR) continue; if (x <= y) a++ else b++ }
        if (a == b) return if (da[main.ix] <= db[main.ix]) r.b else r.a
        return if (a > b) r.b else r.a
    }

    /**
     * Without a way to the goal they wait at the end of the newest rope the climb can go on from, however many ropes in a
     * row do not reach the flag yet; or go to look at a rope that is too steep.
     */
    private fun goOn(sight: Outlook.Sight): Ledge {
        val have = (if (frost.on) w.coil else coming) + Outlook.SLACK
        for (i in w.ropes.indices.reversed()) {
            val r = w.ropes[i]; if (r.coil != w.serial || r.leaving) continue
            for (p in arrayOf(r.a, r.b)) if (barred(r, p) && w.connected(main, p)) return p
            if (r.waste && !frost.on) continue
            val to = r.to ?: continue; if (!w.connected(main, to)) continue
            onward = on(r, to, sight, have) ?: continue
            var at = to
            repeat(w.ropes.size) { at = w.cords.lastOrNull { q -> q.coil == w.serial && (!q.waste || frost.on) && q.to != null && q.to !== at && q.other(q.to!!) === at && q.opens(at) && on(q, q.to!!, sight, have)?.also { onward = it } != null }?.to ?: return at }
            return at
        }
        onward = sight; return main
    }
    /**
     * The next hop of the level's own way from [from], and whether the palm does it; null: they are not on it, or it is no longer open
     * with the rope there is. It comes before a way that would take less rope: it is what the expedition is about.
     */
    private fun page(from: Ledge, left: Float = if (frost.on) w.coil else coming): Pair<Pair<Ledge, Ledge>, Boolean>? {
        val way = w.ways[leg + 1]; val i = if (from === start) 0 else way.indexOf(from) + 1; if (i >= way.size || i == 0 && from !== start) return null
        val hand = carry.on && helped; val have = left + Outlook.SLACK
        fun rope(a: Ledge, b: Ledge) = if (outlook.may(a, b)) Hang.length(a.at, b.at, tu) else FAR
        fun palm(a: Ledge, b: Ledge) = hand && holds(a) && holds(b) && a.at.to(b.at) <= tu.palmFar
        val to = way[i]; if (w.joined(from, to) || !holds(from) || !holds(to)) return null
        // What the hops after this one take at least.
        var rest = 0f; for (k in i + 1 until way.size) { val a = way[k - 1]; val b = way[k]; if (w.joined(a, b) || palm(a, b)) continue; val c = rope(a, b); if (c > have) return null; if (!frost.on) rest += c }
        if (rope(from, to) + rest <= have) return (from to to) to false
        return if (rest <= have && palm(from, to)) (from to to) to true else null
    }
    /** The sight that holds at the place they gather. */
    private var onward = outlook.Sight(0)
    /** How the climb goes on from [to], the end of [r], without going back over [r]; null: not with the rope there is. */
    private fun on(r: Cord, to: Ledge, sight: Outlook.Sight, have: Float): Outlook.Sight? {
        val s = if (!sight.fresh[to.ix] && sight.next[to.ix] === r.other(to)) outlook.look(w.goal!!, frost.on, helped, r) else sight
        return s.takeIf { it.need[to.ix] <= have && leaves(to, it) }
    }
    /** Ice: a peg has no room for all, so the rope to it does not come free for the next one; that has to be on the coil already. */
    private fun leaves(l: Ledge, sight: Outlook.Sight) =
        !frost.on || l.kind != AnchorKind.Peg || !sight.fresh[l.ix] || Hang.length(l.at, sight.next[l.ix]!!.at, tu) <= coming + Outlook.SLACK
    /** From [p], [r] is a rope to tug at: too steep, not down it, not there from its top either, and not the way they come down. */
    internal fun barred(r: Cord, p: Ledge) = !r.climbable && !r.tugged && !r.loose && !r.leaving && !r.fixed && !(r.zip && (r.ridden || r.top === p || w.connected(p, r.top) || w.connected(main, r.top)))

    /** Marks the ropes without which the goal could be reached again; as few as will do: a peg's before others, then those that leave the most to spare. */
    private fun spoiled(g: Ledge, sight: Outlook.Sight) {
        if (frost.on) return
        val off = HashSet<Cord>()
        if (!through && sight.need[main.ix] > coming + Outlook.SLACK) {
            val may = w.cords.filter { !it.fixed && !it.leaving && it.coil == w.serial }
            /** Rope over with [set] taken back; below 0: still no way. */
            fun spare(set: Set<Cord>): Float {
                var back = coming; for (r in set) back += r.length
                for (a in w.ledges) if (a.kind == AnchorKind.Peg && a.coil == w.serial && a.ties > 0 && w.cords.none { (it.a === a || it.b === a) && it !in set }) back += tu.pegCost
                return back - outlook.look(g, frost.on, helped) { it in set }.need[main.ix] + Outlook.SLACK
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
        // By hand the climb goes on for no rope at all; a rope to a peg that leads nowhere still gives the coil back when that is empty.
        else if (!through && helped && coming < tu.pegCost) for (r in w.cords) if (!r.fixed && !r.leaving && r.coil == w.serial && pegged(r) && r.to?.let { on(r, it, sight, coming + Outlook.SLACK) } == null) off.add(r)
        for (r in w.cords) {
            val was = r.waste; r.waste = r in off; if (!r.waste) { r.wasted = 0f; r.asked = false }
            if (r.waste && !was) fails += 2
            if (r.waste && !was) w.events.add(Event.Wasted(r.at(0.5f), r.id))
        }
    }

    private fun pegged(r: Cord) = r.a.kind == AnchorKind.Peg || r.b.kind == AnchorKind.Peg

    /** A marked rope comes off by itself after `wasteTime`, but not out of a hand, nor before those out on it or beyond it are back. */
    private fun waste(dt: Float) {
        for (r in w.cords) {
            if (!r.waste || r.leaving) continue
            // It glows as soon as the last of them has set out over it; the time until it comes off by itself begins when they are off it.
            if (frost.on && !r.asked && party.occupied(r)) continue
            r.wasted = minOf(1f, r.wasted + dt / (if (!frost.on) tu.wasteTime else if (reused) tu.iceWaste else tu.iceFirst)); if (r.wasted < 1f || r.held || pulling != null || party.crossed(r)) continue
            if (beyond(r)) continue
            r.leaving = true; r.recoil = !r.asked; w.age++
        }
    }
    /** Only a rope that pulses: a pinch takes it back, no pull is needed. With somebody out on it or beyond it, as soon as they are back. */
    override fun asked(r: Cord) {
        if (!r.waste || r.leaving || r.held) return
        r.asked = true; r.wasted = 1f; if (!party.crossed(r) && !beyond(r)) { r.leaving = true; w.age++ }
    }
    override val counts get() = true
    override val rests get() = still > 0f
    /** What was tried in this stretch and came to nothing: each brings the ghost hand sooner, and makes it stronger. */
    internal var fails = 0; private set
    /** Seconds a hint has been in view in this stretch. */
    private var shownFor = 0f
    override val keeps get() = fails > 0 || byHand
    override fun serves(r: Cord) = r.waste || weather.stage != GustStage.None
    override fun mute(a: Ledge) = a.barren
    override fun refuses(a: Ledge) = a.barren && fails > 0
    override fun summoned(a: Ledge) { if (helped && holds(a)) summon(a) }
    /** Calling it to where they stand on it already is one more try that comes to nothing. */
    private fun summon(a: Ledge) { misses = 0; if (carry.loaded && carry.waits(a)) failed(); carry.call(a) }
    /** Where only the palm leads on, a rope that reaches no ledge at all is no way to try. */
    private fun barren() {
        for (a in w.ledges) a.barren = byHand && !over && w.ledges.none { b -> b !== a && !w.joined(a, b) && holds(b) && Hang.length(a.at, b.at, tu) <= w.left + spare && outlook.hop(a, b).clear }
    }
    override fun failed() { fails++ }
    override fun afresh() { super.afresh(); pointed = false }
    override fun laid(r: Cord, steep: Boolean) { if (steep) pointed = true }
    override fun gone(r: Cord) { if (over || w.phase != Phase.Climb || r.coil != w.serial) return; if (!r.recoil) reused = true; pointed = true; reel += r.length; reeling = reel / tu.reelTime }
    /** Why nothing holds where [p] was let go, and who of them may try it: told, not waited for. */
    override fun refusal(p: Tow): Event.Recoiled? {
        val h = hands[p.hand]; var to: Ledge? = null; val l = look
        if (p.far) { if (l == null) return null; var near = wide; for (a in w.ledges) { val d = angle(eye, l, a.at); if (d <= near) { near = d; to = a } }; if (to == null) return null }
        else { if (h.at.to(p.from.at) < tu.cancelR) return null; var near = tu.catchR; for (a in w.ledges) { val d = a.at.to(h.at); if (d <= near) { near = d; to = a } }; if (to == null && !p.taut) return null }
        if (to === p.from || to != null && (w.joined(p.from, to) || !holds(to))) return null
        val why = if (to == null || !reaches(p.from, to.at)) Refused.TooLong else if (blocked(p.from, to)) Refused.Rock else return null
        var who = -1; for (c in party.all) if (c.ledge === p.from && c.onLedge && (who < 0 || c.front)) who = c.id
        pointed = true; return Event.Recoiled(p.from.at, why, to?.at, who)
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
    override val forgives get() = true
    override val spare get() = Outlook.SLACK
    override val ring get() = tu.gazeRing
    override fun blocked(a: Ledge, b: P3) = deepest(surfaces, Curve(tu).also { it.set(a.at, b, a.end(b, tu), b) }, tu) > tu.rockDip
    override fun blocked(a: Ledge, b: Ledge) = !outlook.hop(a, b).clear
    override fun holds(a: Ledge) = a.ground != Ground.Snow && a.crack < 1f

    // ---- the palm ----

    override fun palm(hand: Int, at: P3?, normal: P3, flat: Float) { carry.feel(hand, at, normal, flat) }
    override fun before(dt: Float) { if (cue.let { it != null && it.kind != CueKind.Coil }) shownFor += dt; breath = max(0f, breath - dt); weather.holds = breath > 0f; lamp.step(dt); hoist?.step(dt); hauled = if (hoist?.shown?.held == true) 0f else hauled + dt; reel = max(0f, reel - reeling * dt); if (w.phase == Phase.Climb || farewell) carry.step(dt) else if (w.phase == Phase.Camp && carry.meets(w.camp, dt)) hasten() }
    override fun useless(r: Cord) = r.waste || !r.climbable && !r.zip
    /** By gaze: a ledge pinched and let go again without looking away, or a look from the carved hand's ledge to another. */
    override fun called(p: Tow): Boolean {
        val h = hands[p.hand]; val l = look; if (l == null || !p.far && !h.looked || !helped && !farewell || p.tie != Tie.Recoil) return false
        var to: Ledge? = null; var near = wide
        for (a in w.ledges) { val d = angle(eye, l, a.at); if (d <= near && holds(a)) { near = d; to = a } }
        if (to == null || to !== p.from && !carry.waits(p.from)) return false
        // A rope pulled out and brought back is a rope thought better of, not a call.
        if ((p.left || !p.far && h.at.to(h.from) >= tu.cancelR) && to === p.from) return false
        end(p); summon(to); return true
    }

    // ---- hints ----

    override val home: Anchor? get() = if (w.phase == Phase.Climb && !now.flag && !over) w.goal else null

    override val idling get() = w.phase == Phase.Climb && !open && (todo?.let { can(it) } == true || pullNow) && !carry.busy && still <= 0f && w.cords.none { it.waste }
    /** Nothing but the basket is missing. */
    internal val pullNow get() = now.basket && !over && todo == null && hoist?.open == true
    /** On expedition 4, where the wind is new, its first gust meets one climber: the others wait on their ledges until it is over. */
    val lone get() = level.id == WINDY && weather.teaches
    override val patience get() = longest.let { if (fails == 0) it else minOf(it, max(tu.trekLeast, it - fails * tu.trekFail)) }
    private val longest get() = if (groans) tu.iceIdle else if (byHand) tu.palmHint else if (home != null) tu.homeIdle else if (tied) (if (lamp.on) tu.nightIdle else tu.trekIdle) else if (level.id == 1) tu.firstHint else tu.idleHint

    /** The player can do nothing more until they are over: the next rope is theirs that they still walk on. */
    internal val held get() = !through && !byHand && todo?.let { !can(it) } == true

    /** All that is left is that they walk: no rope can be tied until they have. */
    internal val onlyWalks get() = through || held

    /** It can be done now: by the palm, or both ledges are there and the coil has rope enough. */
    private fun can(n: Pair<Ledge, Ledge>) = holds(n.first) && holds(n.second) && (byHand || !w.joined(n.first, n.second) && outlook.may(n.first, n.second) && Hang.length(n.first.at, n.second.at, tu) <= w.left + Outlook.SLACK)
    override fun hint(): Cue? {
        val c = sought(); mark = marked(c); if (c == null || c.kind == CueKind.Coil) return c
        c.strength = if (right(c)) 0f else (tu.hintFrom + (1 - tu.hintFrom) * shownFor / tu.hintGrow + fails * tu.hintTry).coerceAtMost(1f); return c
    }
    /** The ledge [c] leads to; a rope comes in before the next ledge is lit. */
    private fun marked(c: Cue?): Ledge? {
        if (w.phase != Phase.Climb) return null; val to = c?.to
        if (open && (c == null || c.kind == CueKind.Coil)) return null
        if (c?.kind == CueKind.Coil) return next
        if (to != null) { if (c.kind == CueKind.Rope) return null; for (a in w.ledges) if (a.at == to) return a }
        return if (pointed) next else null
    }
    /** "Take it back": from the middle of [r] toward where they gather, and a little toward the player. */
    private fun back(r: Cord): Cue {
        val at = restAt(r, 0.5f); val on = (gather.at + P3(0f, OVER, 0f) - at).unit() + (eye - at).unit() * 0.4f
        return cue(CueKind.Rope, at, at + on.unit() * (tu.takeBack * DRAWN))
    }
    /** They are doing what [c] shows: it has said enough. */
    private fun right(c: Cue): Boolean = when (c.kind) {
        CueKind.GhostHand, CueKind.Anchor -> if (c.flat) carry.near(c.at) else pulling.let { it != null && it.from.at == c.at && it.target?.at == c.to }
        CueKind.Look -> look.let { it != null && angle(eye, it, c.at) <= wide }
        CueKind.Rope -> hands.any { it.cord != null && restAt(it.cord!!, 0.5f) == c.at }
        else -> false
    }
    /** Somebody stands in the dark: before the next rope, for without light nobody gets to it. */
    private fun dark(): Cue? { for (c in party.all) if (c.dark && c.shade >= (if (lamp.taught) tu.lampHint else tu.lampFirst) && c.state == ClimberState.Freeze) return cue(CueKind.Look, c.at, null); return null }
    /** Those cut off at [l] are fetched with the palm, where there is one and it is not too far; else the mark only says where they are: they come by themselves. */
    private fun astray(l: Ledge): Cue { val g = if (over) w.goal!! else gather; return if (carry.on && g !== l && l.at.to(g.at) <= tu.palmFar) cue(CueKind.Anchor, l.at, g.at, true) else cue(CueKind.Anchor, l.at, null) }
    /** The wind has taken somebody in this run. */
    private var slipped = false
    /** Somebody has fallen: whoever hangs next is shown at once. */
    private var lost = false
    private fun sought(): Cue? {
        if (w.phase != Phase.Climb) return null; val free = pulling == null || keeps
        carry.stuck?.let { at -> val g = w.goal; val to = todo?.second?.takeIf { g == null || g.at.to(at) > tu.palmFar } ?: g; if (to != null && free) return cue(CueKind.GhostHand, at, to.at, true) }
        // On ice also while they hold out a rope that is too short: this is what it needs. One that is being tried needs no hand.
        if (free || frost.on) for (r in w.cords) if (r.waste && !r.leaving && !r.asked && !red(r)) return back(r)
        weather.lesson?.let { if (!it.steady && party.hanging() == 0) return cue(CueKind.Rope, restAt(it, 0.5f), null) }
        for (c in party.all) if (c.state == ClimberState.Dangle && c.clock >= (if (lost) 0f else tu.hangHint)) { val a = c.at; val was = cue; return if (was != null && was.kind == CueKind.Anchor && was.at == a && was.to != null) was else cue(CueKind.Anchor, a, a + P3(0f, tu.lift * LIFTS, 0f)) }
        // Whoever has let the wind take somebody is shown in the next gust what a hand can do about it.
        if (slipped && weather.stage != GustStage.None) for (r in w.cords) if (!r.steady && !r.leaving && r.exposure >= tu.swayMin && party.occupied(r)) return cue(CueKind.Rope, restAt(r, 0.5f), null)
        dark()?.let { return it }
        val next = todo
        if ((ghostHand || byHand && !carry.known) && free && !open && !carry.busy && next != null && can(next)) return cue(CueKind.GhostHand, next.first.at, next.second.at, byHand)
        if (farewell && !carry.busy) { val g = w.goal!!.at; return cue(CueKind.GhostHand, g + P3(eye.x - g.x, 0f, eye.z - g.z).unit() * tu.palmTouch * 2f, g, true) }
        if (pullNow && (ghostHand || !hoist!!.known)) hoist!!.shown.let { if (!it.held) return cue(CueKind.GhostHand, it.handle, it.handle + P3(0f, -hoist!!.pull / tu.haulNotches * STROKE, 0f)) }
        for (c in party.all) if (c.stray >= tu.strayPulse) c.ledge?.let { l -> return astray(l) }
        return if (!tied && pulling == null && !carry.busy) cue(CueKind.Coil, w.coilOn.at, null) else null
    }

    private companion object {
        /** Pace to a hand that waits; the share of their pace that slopes leave them, about; metres over a ledge; a zip line's metres a second. */
        /** Degrees. */ const val WIDER = 3f; /** How far the picture lifts whoever hangs, of what it takes. */ const val LIFTS = 2f; const val FAVOUR = 7f
        /** Seconds until the one for the basket is out of the tent, and how much later the others are. */ const val FIRST = 0.3f; const val AFTER = 0.35f
        /** How brightly a rope glows before they are off it, of [Rope.wasted]. */ const val GLOWS = 0.05f; /** Metres over their ledge, and how far, of `takeBack`, the hand shows the pull. */ const val OVER = 0.04f; const val DRAWN = 1.3f
        const val HAND = 2.2f; /** The expedition that teaches the wind. */ const val WINDY = 4; /** A pull at the basket's handle as the ghost hand shows it, in notches: a little more than the one it is to win. */ const val STROKE = 1.2f; const val FLAT = 0.85f; const val ACROSS = 0.09f; const val RIDE = 0.4f
        /** Level, across the player's view of the mountain, to the right. */
        fun acrossTo(level: Level, eye: P3): P3 {
            var x = 0f; var z = 0f; for (l in level.ledges) { x += l.at.x; z += l.at.z }
            x = x / level.ledges.size - eye.x; z = z / level.ledges.size - eye.z
            val d = sqrt(x * x + z * z); return if (d < 1e-3f) P3(1f, 0f, 0f) else P3(-z / max(d, 1e-3f), 0f, x / d)
        }
    }
}
