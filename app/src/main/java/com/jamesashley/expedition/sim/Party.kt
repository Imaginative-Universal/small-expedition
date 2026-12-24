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
internal class Walker(override val id: Int) : Climber {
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
    /** Seconds a dangle lasts. */
    var hang = 1f
    val reached = BooleanArray(4)
    var fell = P3.ZERO
    /** Leftover of a change of place, faded out so that nobody jumps. */
    var ox = 0f; var oy = 0f; var oz = 0f; var place = -1; var watched = 0f
    val onLedge get() = ledge != null && (state == ClimberState.Wait || state == ClimberState.Cheer)
    /** Rule 7: what keeps a rope from being taken back. Someone tugging does not. */
    val occupies get() = state == ClimberState.Walk || state == ClimberState.Crouch || state == ClimberState.Dangle || state == ClimberState.Held
}

/**
 * The party (rules 8, 11, 12): who stands where, who goes where. Moves in slices of [Expedition]; the wind is read from
 * [weather], and [planted] is called when somebody plants a flag, before anybody plans the next step.
 */
internal class Party(private val w: World, private val eye: P3, private val planted: (Ledge, Walker) -> Unit) {
    /** An array, so that the many loops over it make no iterators; [climbers] is the same as a list. */
    val all = Array(6) { Walker(it) }
    val climbers: List<Walker> = all.asList()
    lateinit var weather: Weather
    private val tu = w.tu
    private val f = FloatArray(3)
    val anyOut get() = all.any { it.occupies }

    fun occupied(r: Cord): Boolean { for (c in all) if (c.on === r && c.occupies) return true; return false }
    fun standsOn(l: Ledge): Boolean { for (c in all) if (c.ledge === l) return true; return false }
    fun tugging(r: Cord): Walker? { for (c in all) if (c.on === r && c.state == ClimberState.Tug) return c; return null }
    private fun hanging(): Int { var n = 0; for (c in all) if (c.state == ClimberState.Dangle || c.state == ClimberState.Held) n++; return n }

    /** Metres to the goal: rule 8's measure of who is in front and who is last. */
    fun left(c: Walker): Float {
        c.ledge?.let { return w.ledgeLeft(it) }
        val r = c.on ?: return FAR
        return if (c.state == ClimberState.Tug) w.ledgeLeft(c.last!!) else r.length - c.gone + w.ledgeLeft(r.other(c.last!!))
    }

    fun step(dt: Float) {
        fronts()
        for (c in all) {
            c.clock += dt; c.wave = max(0f, c.wave - dt); c.cheer = max(0f, c.cheer - dt); c.pointing = null
            when (c.state) {
                ClimberState.Tent -> { c.out -= dt; if (c.out <= 0f && w.phase != Phase.Done) stand(c, w.camp, ClimberState.Wait) }
                ClimberState.Wait -> plan(c, dt)
                ClimberState.Cheer -> if (c.clock >= tu.cheer) { c.state = ClimberState.Wait; plan(c, 0f) }
                ClimberState.Walk, ClimberState.Crouch -> walk(c, dt)
                ClimberState.Tug -> tug(c, dt)
                ClimberState.Dangle -> { c.left -= dt / c.hang; if (c.left <= 0f) fall(c) }
                ClimberState.Held -> {}
                ClimberState.Fall -> if (c.clock >= tu.respawn * DUSTED) { val rest = tu.respawn - c.clock; c.state = ClimberState.Tent; c.out = rest }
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

    /** Puts [c] on a ledge. */
    fun stand(c: Walker, l: Ledge, s: ClimberState) {
        c.on = null; c.ledge = l; c.last = l; c.stray = 0f; c.tried = false; c.slope = 0f; c.gone = 0f; c.state = s
        if (l.flag > 0) c.reached[l.flag] = true
    }

    /** On a ledge: go on, try a steep rope, point, or be stranded. */
    private fun plan(c: Walker, dt: Float) {
        val p = c.ledge ?: return; val g = w.goal ?: return; if (w.phase == Phase.Camp || w.phase == Phase.Done || p === g) return
        val route = w.connected(p, g)
        c.stray = if (route || w.connected(p, w.camp)) 0f else c.stray + dt
        if (c.stray >= tu.strandTime) { c.ledge = null; c.on = null; c.state = ClimberState.Tent; c.out = tu.respawn; return }
        val to = if (route) g else w.waitAt(p)
        if (to !== p) { w.reach(to).via[p.ix]?.let { if (roomOn(it, p)) setOff(c, it, p) }; return }
        if (!c.front) return
        for (r in w.ropes) if ((r.a === p || r.b === p) && !r.climbable && !r.tugged && !r.loose && !r.leaving) {
            head(c, r, p); c.state = ClimberState.Tug; c.leg = 0; c.scurry = 0f; r.tugged = true; return
        }
        c.pointing = if (c.tried) (w.ways[g.flag].firstOrNull { !w.connected(it, p) } ?: g).at else g.at
    }

    /** Single file, [Tuning.spacing] apart. */
    private fun roomOn(r: Cord, p: Ledge): Boolean {
        for (o in all) if (o.on === r && o.last === p && o.gone < tu.spacing && (o.state == ClimberState.Walk || o.state == ClimberState.Crouch)) return false
        return true
    }
    private fun head(c: Walker, r: Cord, p: Ledge) { c.on = r; c.ledge = null; c.last = p; c.dir = if (r.a === p) 1 else -1; c.ropeT = if (c.dir > 0) 0f else 1f; c.gone = 0f }
    private fun setOff(c: Walker, r: Cord, p: Ledge) { head(c, r, p); c.state = ClimberState.Walk; w.events.add(Event.SteppedOn(p.at, c.id)) }

    /** Moves along the rope, [way] 1 on or -1 back, at the rules' pace times [pace]; true at the end of it. */
    private fun creep(c: Walker, dt: Float, way: Int, pace: Float): Boolean {
        val r = c.on!!; val s = r.slope(c.ropeT)
        val v = tu.speed * max(0.1f, 1 - tu.slopeSlow * abs(s) / tu.climbLimit) * pace * (if (w.flags[1]?.planted == true) 1f else tu.firstBoost)
        val m = v * dt; c.gone = max(0f, c.gone + way * m); c.walked += m
        c.ropeT += c.dir * way * m / (r.d * sqrt(1 + s * s))
        val end = if (c.dir * way > 0) c.ropeT >= 1f else c.ropeT <= 0f
        c.ropeT = c.ropeT.coerceIn(0f, 1f); return end
    }

    private fun walk(c: Walker, dt: Float) {
        val r = c.on!!; val blown = weather.shakes(r); val victim = weather.victim === c
        if (blown != (c.state == ClimberState.Crouch)) c.state = if (blown) ClimberState.Crouch else ClimberState.Walk
        if (blown) {
            // Spared ones stop at the floor: during the first gust all but its one victim, later while enough hang.
            val spared = if (weather.first) !victim else hanging() >= tu.maxDangle
            val g = c.grip - r.exposure / tu.gripTime * dt
            c.grip = if (spared) max(g, min(c.grip, tu.gripFloor)) else max(0f, g)
        }
        if (creep(c, dt, 1, if (!blown) 1f else if (victim) 0f else tu.crouch)) arrive(c, r.other(c.last!!))
    }

    private fun arrive(c: Walker, l: Ledge) {
        stand(c, l, ClimberState.Wait); if (w.phase == Phase.Done) return
        if (l !== w.goal) { plan(c, 0f); return }
        c.state = ClimberState.Cheer; c.cheer = tu.cheer
        if (l.planted) return
        l.planted = true; w.age++; w.events.add(Event.FlagPlanted(l.at, l.flag, c.id)); planted(l, c); cheerAll()
    }

    fun cheerAll() {
        for (o in all) if (o.onLedge) { o.state = ClimberState.Cheer; o.cheer = tu.cheer }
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
                val red = r.redFrom(c.dir); val there = (red - c.ropeT) * c.dir <= 0f || creep(c, dt, 1, 1f) || (red - c.ropeT) * c.dir <= 0f
                if (there) { c.ropeT = red; c.leg = 1; c.pulls = 0f; r.point(red, f); w.events.add(Event.TooSteep(P3(f[0], f[1], f[2]), c.id)) }
            }
            1 -> { r.tug = 1f; c.pulls += dt; if (c.pulls >= tu.tugTime) c.leg = 2 }
            else -> if (c.ropeT == home || creep(c, dt, -1, 1f)) back(c)
        }
    }
    private fun back(c: Walker) { stand(c, c.last!!, ClimberState.Wait); c.tried = true }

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

    /** A slip behind a stone would leave a ring with nobody in it: they skid along the rope to the nearest place in the open. */
    private fun skid(c: Walker) {
        val r = c.on!!; val was = c.ropeT; if (inSight(r, was)) return
        for (i in 1..SKIDS) for (way in intArrayOf(c.dir, -c.dir)) {
            val t = was + way * i / SKIDS.toFloat(); if (t !in 0f..1f || !inSight(r, t)) continue
            r.point(t, f); c.ox = c.at.x - f[0]; c.oy = c.at.y - f[1]; c.oz = c.at.z - f[2]
            c.ropeT = t; c.gone = max(0f, c.gone + (t - was) * c.dir * r.length); return
        }
    }

    /** Whether the eye sees all of a body that hangs from [r] at [t], past every stone, as the wind bends it now and when it is still again. */
    fun inSight(r: Cord, t: Float): Boolean { r.still(t, f); if (!clear()) return false; r.point(t, f); return clear() }
    private fun clear(): Boolean {
        val x = f[0]; val y = f[1]; val z = f[2]
        for (a in w.anchors) if (a.kind != AnchorKind.Peg) { if (hides(a, x, y - CHEST, z) || hides(a, x, y - BOOTS, z)) return false }
        return true
    }
    /** Whether the line from the eye to a point meets the stone of [a], taken as a flat ellipsoid of the size it is drawn. */
    private fun hides(a: Ledge, x: Float, y: Float, z: Float): Boolean {
        val k = if (a.kind == AnchorKind.Camp) CAMP_K else 1f; val rx = w.right.x; val rz = w.right.z
        // In the stone's frame, each axis divided by its half size: the stone is then a ball of radius 1.
        val ex = eye.x - a.at.x; val ey = (eye.y - a.at.y + ROCK) / ROCK; val ez = eye.z - a.at.z
        val px = x - a.at.x; val py = (y - a.at.y + ROCK) / ROCK; val pz = z - a.at.z
        val eu = (ex * rx + ez * rz) / (ROCK_W * k); val ev = (ez * rx - ex * rz) / (ROCK_D * k)
        val du = (px * rx + pz * rz) / (ROCK_W * k) - eu; val dy = py - ey; val dv = (pz * rx - px * rz) / (ROCK_D * k) - ev
        val s = (-(eu * du + ey * dy + ev * dv) / max(1e-6f, du * du + dy * dy + dv * dv)).coerceIn(0f, 1f)
        val u = eu + du * s; val h = ey + dy * s; val v = ev + dv * s
        return u * u + h * h + v * v < 1f
    }

    fun rescue(c: Walker) { c.state = ClimberState.Walk; c.grip = 1f; c.left = 1f; c.wave = tu.waveTime; w.events.add(Event.Rescued(c.at, c.id)) }
    private fun fall(c: Walker) { w.events.add(Event.Fell(c.at, c.id)); c.fell = c.at; c.on = null; c.state = ClimberState.Fall; c.left = 0f }

    /** Dusk: whoever hangs, falls or is held is set down at the ledge they left. */
    fun setDown() {
        for (c in all) if (c.state == ClimberState.Dangle || c.state == ClimberState.Held || c.state == ClimberState.Fall)
            stand(c, c.last?.takeIf { it in w.anchors } ?: w.camp, ClimberState.Wait)
    }

    /** Where everyone is shown, once a frame after the ropes have moved. */
    fun place(dt: Float) {
        val fade = exp(-dt * GLIDE)
        for (c in all) {
            val r = c.on; val l = c.ledge; val key = r?.id ?: if (l != null) -10 - l.id else -1
            when {
                r != null -> { r.point(c.ropeT, f); val way = if (c.state == ClimberState.Tug && c.leg == 2) -c.dir else c.dir
                    c.slope = r.slope(c.ropeT) * way; val a = c.last!!.at; val b = r.other(c.last!!).at; val k = c.dir * way; face(c, (b.x - a.x) * k, (b.z - a.z) * k) }
                l != null -> { slot(l, c.id); val g = w.goal
                    val to = c.pointing ?: if (g == null || l === g || w.phase == Phase.Done) eye else g.at; face(c, to.x - l.at.x, to.z - l.at.z) }
                c.state == ClimberState.Fall -> {
                    val p = min(1f, c.clock / (tu.respawn * LANDED)); val a = p * 2 * PI.toFloat()
                    f[0] = c.fell.x + CURL * sin(a); f[1] = c.fell.y - DROP * p * p; f[2] = c.fell.z + CURL * (1 - cos(a))
                }
                else -> { f[0] = w.camp.at.x; f[1] = w.camp.at.y; f[2] = w.camp.at.z }
            }
            if (key != c.place) {
                val jump = c.at - P3(f[0], f[1], f[2]); val walks = key != -1 && c.place != -1 && jump.len() < tu.ledgeW
                c.ox = if (walks) jump.x else 0f; c.oy = if (walks) jump.y else 0f; c.oz = if (walks) jump.z else 0f; c.place = key
            }
            c.ox *= fade; c.oy *= fade; c.oz *= fade
            val x = f[0] + c.ox; val y = f[1] + c.oy; val z = f[2] + c.oz
            if (x != c.at.x || y != c.at.y || z != c.at.z) c.at = P3(x, y, z)
        }
    }
    private fun face(c: Walker, dx: Float, dz: Float) {
        val l = sqrt(dx * dx + dz * dz); if (l < 1e-4f) return
        val x = dx / l; val z = dz / l; if (abs(x - c.facing.x) + abs(z - c.facing.z) > 1e-4f) c.facing = P3(x, 0f, z)
    }
    /** Two rows of three; along the wall where the ledge stands out from one, else across the player's view. */
    private fun slot(l: Ledge, i: Int) {
        val n = l.normal; val k = sqrt(n.x * n.x + n.z * n.z); val wall = l.real && n.y < tu.upFacing && k > 0.1f
        val rx = if (wall) n.z / k else w.right.x; val rz = if (wall) -n.x / k else w.right.z
        val s = (i % 3 - 1) * tu.ledgeW / 3; val d = (if (i < 3) 1 else -1) * tu.ledgeD / 4
        f[0] = l.at.x + rx * s - rz * d; f[1] = l.at.y; f[2] = l.at.z + rz * s + rx * d
    }

    private companion object {
        /** Looks only: how fast a step from ledge to rope settles; the fall's shares of `respawn`, depth and curl in metres. */
        const val GLIDE = 9f; const val LANDED = 0.35f; const val DUSTED = 0.65f; const val DROP = 0.30f; const val CURL = 0.04f
        /** Half sizes of the stones as view/Props.kt draws them, the camp's against the others', and how far below the rope a hanging chest and boots are. */
        const val ROCK_W = 0.066f; const val ROCK_D = 0.044f; const val ROCK = 0.018f; const val CAMP_K = 1.6f; const val CHEST = 0.015f; const val BOOTS = 0.045f
        const val SKIDS = 50
    }
}
