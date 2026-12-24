package com.jamesashley.expedition.sim

/**
 * One run of the slice: the only owner of run state (ADR-0001), with [Roping]. Steps the party, the wind and
 * the daylight by dt, keeps the meter, and shows itself through [Run]. No rule needs chance, so `seed` changes nothing yet. Rules: design/gdd/rope-and-party.md. The
 * constructor and the call order are described at the end of Api.kt.
 */
class Expedition private constructor(surfaces: Surfaces, eye: P3, yaw: Float, tuning: Tuning, startAt: Phase, private val mountain: Mountain) :
    Roping(surfaces, eye, World(tuning, Mountain.turned(P3(1f, 0f, 0f), mountain.yaw), Mountain.turned(P3(1f, 0f, 0f), yaw)), ::Party) {
    constructor(surfaces: Surfaces, eye: P3, yaw: Float, seed: Int, tuning: Tuning = Tuning(), startAt: Phase = Phase.Camp) :
        this(surfaces, eye, yaw, tuning, startAt, Mountain(surfaces, eye, yaw, tuning))

    override fun way(flag: Int): List<Anchor> = if (flag in 1..3) w.ways[flag] else emptyList()
    private var doom = 0f; private var checked = -1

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

    override fun planted(flag: Ledge, by: Walker) {
        if (flag.flag == 1) { show(2); w.phase = Phase.Second; weather.day = 0f } else if (flag.flag == 2) w.phase = Phase.Third
    }

    override fun slice(dt: Float) {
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

    /** The lesson starts again with its hints and its wide catch when its only rope has gone (rule 13). */
    override fun gone(r: Cord) { if (w.ropes.isEmpty() && w.flags[1]?.planted != true) tied = false }

    private fun finish(dusk: Boolean) {
        cancel(); weather.end(); party.setDown(); w.phase = Phase.Done
        val top = (3 downTo 1).firstOrNull { w.flags[it]?.planted == true } ?: 0
        val r = Result(top, BooleanArray(6) { top > 0 && party.all[it].reached[top] }, w.left, time, dusk)
        result = r; if (!dusk) party.cheerAll(); w.events.add(Event.Done(w.flags[top]!!.at, r))
    }

    override fun ledgeOn(s: Spot?) = mountain.ledgeOn(s)

    /** Rule 13: one pulse at a time, the most useful first. */
    override fun hint(): Cue? {
        if (w.phase == Phase.Done) return null
        val one = w.flags[1]
        if (ghostHand && !tied && pulling == null && one != null) return cue(CueKind.GhostHand, w.coilOn.at, one.at)
        weather.lesson?.let { if (!it.steady && party.hanging() == 0) return cue(CueKind.Rope, restAt(it, 0.5f), null) }
        // Flag 2 stands but the way up to it was taken away below: that is where a rope is missing.
        if (w.flags[2]?.planted == true && w.flags[3] == null && one != null) return cue(CueKind.Anchor, one.at, null)
        for (c in party.all) if (c.stray >= tu.strayPulse) c.ledge?.let { return cue(CueKind.Anchor, it.at, null) }
        return if (!tied && pulling == null && w.phase == Phase.First) cue(CueKind.Coil, w.coilOn.at, null) else null
    }
}
