package com.jamesashley.expedition.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** One of the six, with what only the rules need to know. */
internal class Walker(override val id: Int, flags: Int = 3) : Climber {
    override var state = ClimberState.Tent
        set(v) { field = v; clock = 0f }
    override var clock = 0f
    override var at = P3.ZERO
    override var facing = P3(0f, 0f, 1f)
    override var slope = 0f
    override var walked = 0f
    override val rope get() = on?.id ?: -1
    override var ropeT = 0f
    override var grip = 1f
    override var left = 1f
    override var cheer = 0f
    override var wave = 0f
    override var pointing: P3? = null
    override var gazing: P3? = null
    override var front = false

    /** Exactly one of these while out of the tent and not falling: the rope, or the ledge stood on. */
    var on: Cord? = null
    var ledge: Ledge? = null
    /** The ledge they last left (or stand on), which way along the rope they set off, and how many metres ago. */
    var last: Ledge? = null
    var dir = 1; var gone = 0f
    /** Seconds until they come out of the tent. */
    var out = 0f
    var stray = 0f
    /** Tug: 0 out, 1 tugging, 2 back. [scurry]: t a second when called back in a hurry. */
    var leg = 0; var pulls = 0f; var scurry = 0f
    /** Has tugged at this ledge: points at the next stone, not at the flag. */
    var tried = false
    /** Seconds a dangle lasts, and where on the rope they slipped. */
    var hang = 1f; var slipT = 0f
    val reached = BooleanArray(flags + 1)
    var fell = P3.ZERO
    /** A fall: how far down and aside from [fell] the ground is, and the seconds down to it. */
    var deep = 0f; var sideX = 0f; var sideZ = 0f; var air = 0f
    /** A flight: the arc ends at [arc] seconds in [turn], there they have the speed [sink] downward, and come down on [land] at [air]. */
    var arc = 0f; var turn = P3.ZERO; var sink = 0f; var land = P3.ZERO
    /** Room to sit: how far aside from [land] they come down in the end, and there. The whole way down bends toward it, in the same time. */
    var aside = P3.ZERO; val lies get() = land + aside
    override val landed get() = if (state == ClimberState.Fall || state == ClimberState.Fly) max(0f, clock - air) else 0f
    /** Caught out of the air: how far the hand has carried them from [fell]. */
    var held = P3.ZERO
    /** Metres still to go over the ledge to the rim where [on] begins, of [steps], from [stood]. */
    var step = 0f; var steps = 1f; var stood = P3.ZERO
    /** Waits on the rope because there is no room at its end. */
    var queue = false
    /** Seconds out of the lantern's light; too long to go on. */
    var shade = 0f; var dark = false
    /** Speed on a zip line; the one who does not brake; which way they fly; where they come back to; their place on the palm. */
    var speed = 0f; var wild = false; var flight = P3.ZERO; var back: Ledge? = null; var seat = 0; var rode = false; /** Set down from a hand that is gone: from there to the ledge at an even pace, however far. */ var sinks = false
    /** Leftover of a change of place, faded out so that nobody jumps. */
    var ox = 0f; var oy = 0f; var oz = 0f; var place = -1; var watched = 0f
    val onLedge get() = ledge != null && (state == ClimberState.Wait || state == ClimberState.Cheer || state == ClimberState.Freeze)
    /** Rule 7: what keeps a rope from being taken back. Someone tugging does not. */
    val occupies get() = state == ClimberState.Walk || state == ClimberState.Crouch || state == ClimberState.Dangle || state == ClimberState.Held || state == ClimberState.Zip || state == ClimberState.Freeze
    /** What a pinch may take hold of. */
    val catchable get() = state == ClimberState.Dangle || state == ClimberState.Fly
}

/**
 * The party (rules 8, 11, 12): who stands where, who goes where. Moves in slices of [Expedition]; the wind is read from
 * [weather], and [planted] is called when somebody plants a flag, before anybody plans the next step.
 */
internal open class Party(protected val w: World, private val eyeNow: () -> P3, private val planted: (Ledge, Walker) -> Unit) {
    /** An array, so that the many loops over it make no iterators; [climbers] is the same as a list. */
    var all = Array(6) { Walker(it, w.last) }; internal set
    var climbers: List<Walker> = all.asList(); protected set
    lateinit var weather: Weather
    protected val tu = w.tu
    /** Where the player's head is now: who hangs must be in sight from here, not from where the climb began. */
    protected val eye get() = eyeNow()
    protected val f = FloatArray(3); private val f2 = FloatArray(2); private val f3 = FloatArray(3)
    val anyOut get() = all.any { it.occupies }

    fun occupied(r: Cord): Boolean { for (c in all) if (c.on === r && c.occupies) return true; return false }
    /** The same but for those who only queue: they run back when it is taken. */
    fun crossed(r: Cord): Boolean { for (c in all) if (c.on === r && c.occupies && !c.queue) return true; return false }
    fun standsOn(l: Ledge): Boolean { for (c in all) if (c.ledge === l) return true; return false }
    fun tugging(r: Cord): Walker? { for (c in all) if (c.on === r && c.state == ClimberState.Tug) return c; return null }
    fun hanging(): Int { var n = 0; for (c in all) if (c.on != null && (c.state == ClimberState.Dangle || c.state == ClimberState.Held)) n++; return n }

    /** Metres to the goal: rule 8's measure of who is in front and who is last. */
    fun left(c: Walker): Float {
        c.ledge?.let { return leftFrom(it) }
        val r = c.on ?: return FAR
        return if (c.state == ClimberState.Tug) leftFrom(c.last!!) else r.span - c.gone + c.step + leftFrom(r.other(c.last!!))
    }

    // ---- what the full game's party does otherwise ([Troop]) ----

    protected open fun leftFrom(l: Ledge) = w.ledgeLeft(l)
    /** Pace against `speed`. */
    open val pace get() = if (w.flags[1]?.planted == true) 1f else tu.firstBoost
    /** The same for [c] alone. */
    protected open fun paceOf(c: Walker) = pace
    /** How much steepness slows them. */
    protected open val uphill get() = tu.slopeSlow
    /** Where they come out again after a fall. */
    open val home get() = w.camp
    /** Still on the ledge, on the way to the rope: moves [c] and says so. */
    protected open fun setsOut(c: Walker, dt: Float) = false
    /** No room at the end of the rope: stays where they are on it. */
    protected open fun queues(c: Walker) = false
    /** How far a step from rope to ledge may be, and its pace, metres a second; 0: it settles as quickly as it looks well. */
    protected open val hop get() = tu.ledgeW
    protected open val stroll get() = 0f
    /** The ledge [c] is really set on when [l] is meant: another where [l] has no room. */
    protected open fun seat(c: Walker, l: Ledge) = l
    protected open fun comeOut(c: Walker) { stand(c, home, ClimberState.Wait) }
    /** The states of the full game's ideas. */
    protected open fun act(c: Walker, dt: Float) {}
    /** Where someone neither on a rope nor on a ledge is, to [f]; false: nowhere special. */
    protected open fun aloft(c: Walker) = false
    /** Seconds they try a rope that is too steep, at its foot; 0: they walk out to where it gets too steep and tug there. */
    protected open val tries get() = 0f
    /** Tugged long enough: it is too steep. */
    protected open fun tugged(r: Cord) {}
    /** After a tug, back on the ledge. */
    protected open fun tried(r: Cord) {}
    /** Whether a hand that opens leaves them hanging, or sets them down. */
    open fun taken(c: Walker) { c.state = ClimberState.Held }
    open fun letGo(c: Walker) { c.state = ClimberState.Dangle }

    /** All holds its breath: whoever hangs, hangs on. */
    internal open val hushed get() = false
    fun step(dt: Float) {
        fronts()
        for (c in all) {
            c.clock += dt; c.wave = max(0f, c.wave - dt); c.cheer = max(0f, c.cheer - dt); c.pointing = null
            when (c.state) {
                ClimberState.Tent -> { c.out -= dt; if (c.out <= 0f && w.phase != Phase.Done) comeOut(c) }
                ClimberState.Wait -> plan(c, dt)
                ClimberState.Cheer -> if (c.clock >= tu.cheer) { c.state = ClimberState.Wait; plan(c, 0f) }
                ClimberState.Walk, ClimberState.Crouch -> if (!setsOut(c, dt)) walk(c, dt)
                ClimberState.Tug -> if (!setsOut(c, dt)) tug(c, dt)
                ClimberState.Dangle -> if (!hushed) { c.left -= dt / c.hang; if (c.left <= 0f) fall(c) }
                ClimberState.Held -> {}
                ClimberState.Fall -> if (c.clock >= tu.respawn * DUSTED) { val rest = tu.respawn - c.clock; c.state = ClimberState.Tent; c.out = rest }
                else -> act(c, dt)
            }
            if (c.state != ClimberState.Crouch) c.grip = min(1f, c.grip + tu.gripBack * dt)
        }
        slips()
    }

    private fun fronts() {
        var best = all[0]
        if (w.flags[1]?.planted == true) { var least = left(best); for (c in all) { val l = left(c); if (l < least - 1e-4f) { least = l; best = c } } }
        for (c in all) c.front = c === best
    }

    /** Somebody has come to a ledge since this was last cleared. */
    var moved = false
    /** Puts [c] on a ledge. */
    fun stand(c: Walker, to: Ledge, s: ClimberState) {
        val l = seat(c, to); moved = true; c.on = null; c.step = 0f; c.queue = false; c.ledge = l; c.last = l; c.stray = 0f; c.tried = false; c.slope = 0f; c.gone = 0f; c.state = s
        if (l.flag > 0) c.reached[l.flag] = true
    }

    /** On a ledge: go on, try a steep rope, point, or be stranded. */
    protected open fun plan(c: Walker, dt: Float) {
        val p = c.ledge ?: return; val g = w.goal ?: return; if (w.phase == Phase.Camp || w.phase == Phase.Done || p === g) return
        val route = w.connected(p, g)
        c.stray = if (route || w.connected(p, w.camp)) 0f else c.stray + dt
        if (c.stray >= tu.strandTime) { c.ledge = null; c.on = null; c.state = ClimberState.Tent; c.out = tu.respawn; return }
        val to = if (route) g else w.waitAt(p)
        if (to !== p) { w.reach(to).via[p.ix]?.let { if (roomOn(it, p)) setOff(c, it, p) }; return }
        if (!c.front) return
        for (r in w.cords) if ((r.a === p || r.b === p) && !r.climbable && !r.tugged && !r.loose && !r.leaving) {
            goTug(c, r, p); return
        }
        c.pointing = if (c.tried) (w.ways[g.flag].firstOrNull { !w.connected(it, p) } ?: g).at else g.at
    }

    protected fun goTug(c: Walker, r: Cord, p: Ledge) { head(c, r, p); c.state = ClimberState.Tug; c.leg = 0; c.scurry = 0f; r.tugged = true }

    /** Single file, [Tuning.spacing] apart. */
    protected fun roomOn(r: Cord, p: Ledge): Boolean {
        for (o in all) if (o.on === r && o.last === p && o.gone < tu.spacing && (o.state == ClimberState.Walk || o.state == ClimberState.Crouch || o.state == ClimberState.Freeze)) return false
        return true
    }
    protected fun head(c: Walker, r: Cord, p: Ledge) { c.on = r; c.ledge = null; c.last = p; c.dir = if (r.a === p) 1 else -1; c.ropeT = if (c.dir > 0) 0f else 1f; c.gone = 0f; c.step = 0f; c.queue = false }
    protected fun setOff(c: Walker, r: Cord, p: Ledge) { head(c, r, p); c.state = ClimberState.Walk; w.events.add(Event.SteppedOn(p.at, c.id)) }

    /** Moves along the rope, [way] 1 on or -1 back, at the rules' pace times [pace]; true at the end of it. */
    private fun creep(c: Walker, dt: Float, way: Int, pace: Float): Boolean {
        val r = c.on!!; val s = r.lean(c.ropeT)
        val v = tu.speed * max(0.1f, 1 - uphill * abs(r.slope(c.ropeT)) / tu.climbLimit) * pace * paceOf(c)
        val m = v * dt; c.gone = max(0f, c.gone + way * m); c.walked += m
        c.ropeT += c.dir * way * m / (r.run * sqrt(1 + s * s))
        val end = if (c.dir * way > 0) c.ropeT >= 1f else c.ropeT <= 0f
        c.ropeT = c.ropeT.coerceIn(0f, 1f); return end
    }

    protected open fun walk(c: Walker, dt: Float) {
        val r = c.on!!; val blown = weather.shakes(r); val victim = weather.victim === c
        if (blown != (c.state == ClimberState.Crouch)) c.state = if (blown) ClimberState.Crouch else ClimberState.Walk
        if (blown) {
            // Spared ones stop at the floor: during the first gust all but its one victim, later while enough hang.
            val spared = if (weather.first) !victim else hanging() >= tu.maxDangle
            val g = c.grip - r.exposure / tu.gripTime * dt
            c.grip = if (spared) max(g, min(c.grip, tu.gripFloor)) else max(0f, g)
        }
        c.queue = queues(c)
        if (creep(c, dt, 1, if (c.queue) 0f else if (!blown) 1f else if (victim) 0f else tu.crouch) && !c.queue) arrive(c, r.other(c.last!!))
    }

    protected fun arrive(c: Walker, l: Ledge) {
        stand(c, l, ClimberState.Wait); if (w.phase == Phase.Done) return
        val on = c.ledge!!; if (on !== w.goal) { plan(c, 0f); return }
        c.state = ClimberState.Cheer; c.cheer = tu.cheer
        atGoal(on, c)
    }
    /** Somebody stands at the goal. */
    protected open fun atGoal(l: Ledge, c: Walker) {
        if (l.planted) return
        l.planted = true; w.age++; w.events.add(Event.FlagPlanted(l.at, l.flag, c.id)); planted(l, c); cheerAll()
    }

    /** Whether [c] goes on at once, cheering as they walk, when somebody else has reached [at]. */
    protected open fun follows(c: Walker, at: Ledge) = false
    /** [at]: where the flag is, if somebody has just come there. */
    fun cheerAll(at: Ledge? = null) {
        for (o in all) if (o.onLedge && at != null && follows(o, at)) { o.cheer = tu.cheer; if (o.state == ClimberState.Cheer) o.state = ClimberState.Wait }
        else if (o.onLedge) { o.state = ClimberState.Cheer; o.cheer = tu.cheer }
        else if (o.state == ClimberState.Walk || o.state == ClimberState.Crouch || o.state == ClimberState.Tug) o.cheer = tu.cheer
    }

    private fun tug(c: Walker, dt: Float) {
        val r = c.on!!; val home = if (c.dir > 0) 0f else 1f
        if (r.leaving) {
            if (c.scurry == 0f) c.scurry = max(abs(c.ropeT - home), 0.01f) / tu.scurry
            c.leg = 2; val was = c.ropeT; c.ropeT = (c.ropeT - c.dir * c.scurry * dt).coerceIn(0f, 1f); c.walked += abs(c.ropeT - was) * r.length
            if (c.ropeT == home) back(c); return
        }
        val g = w.goal
        if (c.leg < 2 && g != null && w.connected(c.last!!, g)) c.leg = 2
        when (c.leg) {
            0 -> {
                val red = r.redFrom(c.dir); if (tries > 0f) { c.leg = 1; c.pulls = 0f; r.point(red, f); w.events.add(Event.TooSteep(P3(f[0], f[1], f[2]), c.id)); return }
                val there = (red - c.ropeT) * c.dir <= 0f || creep(c, dt, 1, 1f) || (red - c.ropeT) * c.dir <= 0f
                if (there) { c.ropeT = red; c.leg = 1; c.pulls = 0f; r.point(red, f); w.events.add(Event.TooSteep(P3(f[0], f[1], f[2]), c.id)) }
            }
            1 -> { r.tug = 1f; c.pulls += dt; if (c.pulls >= (if (tries > 0f) tries else tu.tugTime)) { c.leg = 2; tugged(r) } }
            else -> if (c.ropeT == home || creep(c, dt, -1, 1f)) back(c)
        }
    }
    private fun back(c: Walker) { val r = c.on!!; stand(c, c.last!!, ClimberState.Wait); c.tried = true; tried(r) }

    private fun slips() {
        while (true) {
            var last: Walker? = null; var far = -1f
            for (c in all) if (c.state == ClimberState.Crouch && c.grip <= 0f) { val l = left(c); if (l > far) { far = l; last = c } }
            val c = last ?: return
            if (hanging() >= tu.maxDangle) { c.grip = tu.gripFloor; continue }
            c.state = ClimberState.Dangle; c.left = 1f; c.hang = if (weather.first) tu.dangleFirst else tu.dangleTime
            if (weather.victim === c) weather.victim = null
            skid(c)
            c.on!!.point(c.ropeT, f); w.events.add(Event.Slipped(P3(f[0], f[1], f[2]), c.id))
        }
    }

    /**
     * A slip behind a stone would leave a ring with nobody in it: they skid along the rope to the nearest place in the open,
     * clear of anyone who hangs already.
     * Where a rope has no such place, to the one that shows most of them once the wind is over. A rope nearly all behind a
     * stone is searched again against the rock as it is drawn, so that the few open centimetres are found.
     */
    private fun skid(c: Walker) {
        c.slipT = c.ropeT; if (search(c) < WAIST) { tight = true; squeeze(c); tight = false }
    }
    /** Slides [c] to the best place on their rope and returns what [seen] says of it. */
    private fun search(c: Walker): Int {
        val r = c.on!!; val was = c.ropeT; var most = seen(r, was, c); var to = was
        for (i in 1..SKIDS) for (way in intArrayOf(c.dir, -c.dir)) {
            if (most == ALL) break
            val t = was + way * i / SKIDS.toFloat(); if (t !in 0f..1f) continue
            val n = seen(r, t, c); if (n > most) { most = n; to = t }
        }
        if (to != was) slide(c, to); return most
    }
    /** The same for a small opening: the nearest of the best places on the rope, best of all one with its like on both sides. */
    private fun squeeze(c: Walker) {
        val r = c.on!!; for (i in 0..SKIDS) sights[i] = seen(r, i / SKIDS.toFloat(), c)
        var most = seen(r, c.ropeT, c) * 2; var to = c.ropeT; var near = 0f
        for (i in 0..SKIDS) {
            val n = sights[i]; val worth = n * 2 + if (i in 1 until SKIDS && sights[i - 1] >= n && sights[i + 1] >= n) 1 else 0
            val t = i / SKIDS.toFloat(); val far = abs(t - c.slipT); if (worth > most || worth == most && far < near) { most = worth; to = t; near = far }
        }
        if (to != c.ropeT) slide(c, to)
    }
    private val sights = IntArray(SKIDS + 1)
    /** Whether [hides] goes by the stones about as drawn ([ring]) and not by half a body more all round ([outline]). */
    private var tight = false
    /** Moves [c] along their rope to [t]; the way there is shown as a quick slide. */
    private fun slide(c: Walker, t: Float) {
        val r = c.on!!; r.point(t, f); c.ox = c.at.x - f[0]; c.oy = c.at.y - f[1]; c.oz = c.at.z - f[2]
        c.gone = max(0f, c.gone + (t - c.ropeT) * c.dir * r.length); c.ropeT = t
    }

    /**
     * How much of a body that hangs from [r] at [t] the eye sees past the stones: a digit for the rope when still, then one as
     * the wind bends it now. With [c], a place in line with somebody else who hangs counts no more than a head in sight.
     */
    fun seen(r: Cord, t: Float, c: Walker? = null): Int {
        r.still(t, f); val calm = if (c != null && crowded(c, true)) min(1, parts()) else parts()
        r.point(t, f); return calm * 10 + if (c != null && crowded(c, false)) min(1, parts()) else parts()
    }
    /** Whether [f] is within `hangApart` of another hanging climber, across the line of sight. */
    private fun crowded(c: Walker, calm: Boolean): Boolean {
        val eye = eye; val dx = f[0] - eye.x; val dy = f[1] - eye.y; val dz = f[2] - eye.z; val d2 = max(1e-6f, dx * dx + dy * dy + dz * dz)
        for (o in all) if (o !== c && (o.state == ClimberState.Dangle || o.state == ClimberState.Held)) {
            val r = o.on ?: continue; if (calm) r.still(o.ropeT, f3) else r.point(o.ropeT, f3)
            val x = f3[0] - eye.x; val y = f3[1] - eye.y; val z = f3[2] - eye.z; val along = (x * dx + y * dy + z * dz) / d2
            val ax = x - dx * along; val ay = y - dy * along; val az = z - dz * along
            if (ax * ax + ay * ay + az * az < tu.hangApart * tu.hangApart) return true
        }
        return false
    }
    /** Head, waist, boots: how many of them, from the head down, are in sight. */
    private fun parts(): Int {
        val x = f[0]; val y = f[1]; val z = f[2]
        for (i in HANGS.indices) if (covered(x, y - HANGS[i], z)) return i
        return HANGS.size
    }
    /** Whether something of the mountain stands between the eye and a point. */
    protected open fun covered(x: Float, y: Float, z: Float): Boolean { for (a in w.ledges) if (a.kind != AnchorKind.Peg && hides(a, x, y, z)) return true; return false }
    /**
     * Whether the line from the eye to a point passes through the stone of [a]: walked in short steps past the stone,
     * against its outline as view/Props.kt draws it (widest at the snow's rim, then narrower down the rock) and half a body more.
     */
    private fun hides(a: Ledge, x: Float, y: Float, z: Float): Boolean {
        val eye = eye; val k = if (a.kind == AnchorKind.Camp) CAMP_K else 1f; val wall = along(a); val rx = f2[0]; val rz = f2[1]
        val ex = eye.x - a.at.x; val ez = eye.z - a.at.z; val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z
        val eu = (ex * rx + ez * rz) / (ROCK_W * k); val ev = (ez * rx - ex * rz) / (ROCK_D * k)
        val du = (dx * rx + dz * rz) / (ROCK_W * k); val dv = (dz * rx - dx * rz) / (ROCK_D * k); val q = du * du + dv * dv
        val near = -(eu * du + ev * dv) / max(1e-6f, q); val cu = eu + du * near; val cv = ev + dv * near; val c2 = cu * cu + cv * cv
        if (c2 >= 1f) return false
        val half = sqrt((1f - c2) / max(1e-6f, q)); val from = max(0f, near - half); val to = min(1f, near + half)
        if (from >= to) return false
        for (i in 0..STEPS) {
            val s = from + (to - from) * i / STEPS; val u = eu + du * s; val v = ev + dv * s
            // The rock under a ledge on a wall leans back to the wall.
            val down = a.at.y - (eye.y + dy * s); val out = if (!tight) outline(down) else if (wall) ring(down, WALL_RINGS) else if (a.real) (if (down > 0f) RIM else 0f) else ring(down, AIR_RINGS); val b = if (wall) v + LEAN * down.coerceIn(0f, 0.044f) / (ROCK_D * k) else v
            if (u * u + b * b < out * out) return true
        }
        return false
    }
    /** How wide a stone is [down] metres below its top, 1 at the rim. */
    private fun outline(down: Float): Float = when {
        down < -0.004f || down > 0.052f -> 0f
        down < 0.006f -> 1f
        down < 0.013f -> 1f - 0.18f * (down - 0.006f) / 0.007f
        else -> 0.82f - 0.62f * (down - 0.013f) / 0.036f
    }

    /**
     * The same as the rings of view/Props.kt draw it, at their roughest: [rings] is metres down, then width, ring by ring.
     * On a table all below the rim counts as the table.
     */
    private fun ring(down: Float, rings: FloatArray): Float {
        if (down < -0.002f) return 0f
        for (i in 2 until rings.size step 2) if (down <= rings[i]) {
            val s = (down - rings[i - 2]) / (rings[i] - rings[i - 2]); return RIM * (rings[i - 1] + (rings[i + 1] - rings[i - 1]) * s.coerceIn(0f, 1f))
        }
        return 0f
    }

    /** Back on the rope where they slipped: a slip gains no ground. */
    open fun rescue(c: Walker) { slide(c, c.slipT); c.state = ClimberState.Walk; c.grip = 1f; c.left = 1f; c.wave = tu.waveTime; w.events.add(Event.Rescued(c.at, c.id)) }
    protected fun fall(c: Walker) { w.events.add(Event.Fell(c.at, c.id)); c.fell = c.at; c.on = null; c.state = ClimberState.Fall; c.left = 0f; ground(c) }
    /** Finds out where a fall from `fell` ends. */
    protected open fun ground(c: Walker) { c.aside = P3.ZERO; c.deep = DROP; c.sideX = 0f; c.sideZ = 0f; c.air = tu.respawn * LANDED }

    /** Dusk: whoever hangs, falls or is held is set down at the ledge they left. */
    fun setDown() {
        for (c in all) if (c.state == ClimberState.Dangle || c.state == ClimberState.Held || c.state == ClimberState.Fall || c.state == ClimberState.Fly || c.state == ClimberState.Ride)
            stand(c, c.last?.takeIf { it in w.anchors } ?: home, ClimberState.Wait)
    }

    /** [f] on the way down, of which the share [p] is over, bent toward the place with room to sit. */
    protected fun bend(c: Walker, p: Float) { val a = c.aside; if (a === P3.ZERO) return; val q = p.coerceIn(0f, 1f); val k = q * q * (3 - 2 * q); f[0] += a.x * k; f[1] += a.y * k; f[2] += a.z * k }

    /** Where everyone is shown, once a frame after the ropes have moved. */
    fun place(dt: Float) {
        val fade = exp(-dt * GLIDE)
        for (c in all) {
            val r = c.on; val l = c.ledge; val key = r?.id ?: if (l != null) -10 - l.id else -1
            when {
                r != null && c.step > 0f -> { r.point(c.ropeT, f); face(c, f[0] - c.stood.x, f[2] - c.stood.z); c.slope = 0f; val k = c.step / c.steps
                    f[0] += (c.stood.x - f[0]) * k; f[1] += (c.stood.y - f[1]) * k; f[2] += (c.stood.z - f[2]) * k }
                r != null -> { r.point(c.ropeT, f); val way = if (c.state == ClimberState.Tug && c.leg == 2) -c.dir else c.dir
                    c.slope = r.lean(c.ropeT) * way; val a = c.last!!.at; val b = r.other(c.last!!).at; val k = c.dir * way; face(c, (b.x - a.x) * k, (b.z - a.z) * k) }
                l != null -> { slot(l, c.id); val g = w.goal
                    val to = c.pointing ?: if (g == null || l === g || w.phase == Phase.Done) eye else g.at; face(c, to.x - l.at.x, to.z - l.at.z) }
                c.state == ClimberState.Fall -> {
                    val p = min(1f, c.clock / c.air); val a = p * 2 * PI.toFloat(); val curl = CURL * min(1f, c.deep / DROP)
                    f[0] = c.fell.x + c.sideX * p + curl * sin(a); f[1] = c.fell.y - c.deep * p * p; f[2] = c.fell.z + c.sideZ * p + curl * (1 - cos(a)); bend(c, p)
                }
                else -> if (!aloft(c)) { f[0] = home.at.x; f[1] = home.at.y; f[2] = home.at.z }
            }
            if (key != c.place) {
                val jump = c.at - P3(f[0], f[1], f[2]); val walks = c.sinks || key != -1 && c.place != -1 && jump.len() < hop
                c.ox = if (walks) jump.x else 0f; c.oy = if (walks) jump.y else 0f; c.oz = if (walks) jump.z else 0f; c.place = key
            }
            val far = sqrt(c.ox * c.ox + c.oz * c.oz)
            if (c.sinks) {
                val whole = sqrt(far * far + c.oy * c.oy); val k = if (whole < 1e-4f) 0f else max(0f, 1 - SINKS * dt / whole); c.ox *= k; c.oy *= k; c.oz *= k; if (k <= 0f || l == null) c.sinks = false
            } else if (stroll > 0f && l != null && far > 0f) {
                // To their place on foot, looking where they go.
                val m = min(far, stroll * dt); val k = 1 - m / far; if (far > 0.004f) { face(c, -c.ox, -c.oz); c.walked += m }
                c.ox *= k; c.oy *= fade; c.oz *= k
            } else { c.ox *= fade; c.oy *= fade; c.oz *= fade }
            val x = f[0] + c.ox; val y = f[1] + c.oy; val z = f[2] + c.oz
            if (x != c.at.x || y != c.at.y || z != c.at.z) c.at = P3(x, y, z)
        }
    }
    protected fun face(c: Walker, dx: Float, dz: Float) {
        val l = sqrt(dx * dx + dz * dz); if (l < 1e-4f) return
        val x = dx / l; val z = dz / l; if (abs(x - c.facing.x) + abs(z - c.facing.z) > 1e-4f) c.facing = P3(x, 0f, z)
    }
    /** The level direction a ledge's long side runs, to [f2]: along its wall (then true), else across the player's view. */
    private fun along(l: Ledge): Boolean {
        val n = l.normal; val k = sqrt(n.x * n.x + n.z * n.z); val wall = (l.real || l.rock) && n.y < tu.upFacing && k > 0.1f
        f2[0] = if (wall) n.z / k else w.across.x; f2[1] = if (wall) -n.x / k else w.across.z; return wall
    }
    /** Where climber [i] stands on [l] if not in the rows: metres along its long side and out from it. */
    protected open fun stands(l: Ledge, i: Int): FloatArray? = null
    /** A peg's small ledge, with room for `pegRoom`. */
    protected open fun small(l: Ledge) = false
    /** Two rows of three, the back one half a place aside so that nobody hides behind another; along the wall where the ledge stands out from one, else across the player's view. */
    private fun slot(l: Ledge, i: Int) {
        along(l); val rx = f2[0]; val rz = f2[1]
        val own = stands(l, i); if (own != null) { f[0] = l.at.x + rx * own[0] - rz * own[1]; f[1] = l.at.y; f[2] = l.at.z + rz * own[0] + rx * own[1]; return }
        if (small(l)) {
            // In a row, the next one up where somebody has left.
            var n = 0; for (o in all) if (o.ledge === l && o.id < i) n++
            val s = (n % tu.pegRoom - (tu.pegRoom - 1) / 2f) * PEG_APART; f[0] = l.at.x + rx * s; f[1] = l.at.y; f[2] = l.at.z + rz * s; return
        }
        // The seventh stands before them, in the gap.
        val s = if (i == 6) tu.ledgeW / 12 else (i % 3 - 1) * tu.ledgeW / 3 + (if (i < 3) -1 else 1) * tu.ledgeW / 12; val d = if (i == 6) tu.ledgeD * 0.47f else (if (i < 3) 1 else -1) * tu.ledgeD / 4
        f[0] = l.at.x + rx * s - rz * d; f[1] = l.at.y; f[2] = l.at.z + rz * s + rx * d
    }

    protected companion object {
        /** Looks only: how fast a step from ledge to rope settles; the fall's shares of `respawn`, depth and curl in metres. */
        const val GLIDE = 9f; /** Metres a second. */ const val SINKS = 0.6f; /** Between two on a peg, metres. */ const val PEG_APART = 0.021f; const val LANDED = 0.35f; const val DUSTED = 0.65f; const val DROP = 0.30f; const val CURL = 0.04f
        /** Half sizes of a stone's rim as view/Props.kt draws it, with half a body more; the camp's against the others'. */
        const val ROCK_W = 0.085f; const val ROCK_D = 0.060f; const val CAMP_K = 1.6f; const val SKIDS = 50; const val STEPS = 24; const val LEAN = 0.86f; const val ALL = 33; const val WAIST = 20
        /** The drawn rim against [ROCK_W] and [ROCK_D], and the rings of a ledge in the air and on a wall: the lowest each can reach, its width. */
        const val RIM = 0.84f
        val AIR_RINGS = floatArrayOf(0f, 1f, 0.007f, 1.02f, 0.015f, 0.72f, 0.025f, 0.4f, 0.040f, 0.08f)
        val WALL_RINGS = floatArrayOf(0f, 1f, 0.007f, 1.02f, 0.016f, 0.8f, 0.028f, 0.5f, 0.048f, 0.14f)
        /** Head, waist and boots of a hanging body, metres below the rope. */
        val HANGS = floatArrayOf(0f, 0.022f, 0.045f)
    }
}
