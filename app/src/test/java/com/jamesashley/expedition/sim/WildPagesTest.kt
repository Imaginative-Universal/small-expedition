package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Players who do anything at all, on every expedition in its real rock: the ghost hand never shows what cannot be done from
 * there and then, and there is always something that leads on: a rope to tie, one to take back, a palm, the basket. WILD_RUNS (24) climbs a level, WILD_LEVELS ("6 8") narrows it.
 */
class WildPagesTest {
    private val tu = Tuning()
    @Test fun wildRuns_ofAllLevels_everyHintCanBeDone_andNobodyIsStuck() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val runs = System.getenv("WILD_RUNS")?.toIntOrNull() ?: 24; val only = System.getenv("WILD_LEVELS")?.split(' ')?.map { it.toInt() }; val bad = java.util.concurrent.ConcurrentLinkedQueue<String>()
        for (l in Real.levels) if (only == null || l.id in only) {
            Real.rock(l, Stand(FOOT, 0f, Base.Top)); val said = (1..runs).toList().parallelStream().map { wild(l, it, bad) }.toList()
            println("wild ${l.id}: ${said.sumOf { it.hints }} hints, longest without a way %.1f s (seed ${said.maxByOrNull { it.stuck }!!.seed}), ${said.count { it.done }} of $runs done".format(said.maxOf { it.stuck }))
        }
        assertEquals("[]", bad.take(12).toString())
    }
    private class Said(val seed: Int, val hints: Int, val stuck: Float, val done: Boolean)

    private fun wild(l: Level, seed: Int, bad: MutableCollection<String>): Said {
        val r = Random(seed * 100 + l.id); val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), r.nextInt(l.legs.size), dt = 1f / 40); val t = p.trek; var stuck = 0f; var most = 0f; var hints = 0; var told = false; var shown = false
        p.each = {
            val at = "level ${l.id} seed $seed at %.1f".format(t.time); val c = t.cue; val basket = t.basket
            if (c != null && c.kind == CueKind.GhostHand && !t.farewell && (basket == null || c.at.to(basket.handle) > .02f)) {
                if (!shown) hints++; shown = true
                val a = t.w.anchors.minByOrNull { it.at.to(c.at) }!!; val b = t.w.anchors.minByOrNull { it.at.to(c.to!!) }!!; val need = Hang.length(a.at, b.at, tu)
                /* From the hand they stand on: the ledge beside it may have fallen. */ val aloft = c.flat && t.palm.let { it != null && it.aboard > 0 && it.at.to(c.at) < .02f }
                val why = when { !t.holds(a) && !aloft || !t.holds(b) -> "no ledge"; c.flat -> null; need > t.w.left + .003f /* what is in the hand comes back when it opens: a hint stays through a pull */ -> "needs %.3f, %.3f left, %.3f in the hand".format(need, t.w.left, t.w.left - t.meter); t.w.joined(a, b) -> "hangs already"; t.blocked(a, b) -> "in the rock"
                    !Hang.climbable(a.at, b.at, tu) && !(t.w.zips && a.at.y - b.at.y >= tu.zipFall * Hang.run(a.at, b.at, tu)) -> "too steep"; else -> null }
                    ?: if (aloft) null
                    else if (t.climbers.any { it as Walker; it.ledge != null || it.on != null } && a !== t.gather && t.climbers.none { t.spot(it as Walker) === a }) "nobody at ${a.key}" else null
                if (why != null && !told) { told = true; bad.add("$at: hint ${a.key}-${b.key}: $why") }
            } else shown = false
            for (q in t.w.anchors) if (q.kind == AnchorKind.Peg && !told) { val on = t.party.all.count { it.ledge === q }; if (on > tu.pegRoom) { told = true; bad.add("$at: $on on a peg") } }
            val todo = t.todo; val live = t.phase == Phase.Climb && !t.farewell
            val way = t.through || c?.kind == CueKind.Rope || t.byHand || t.palm != null || todo != null && t.meter + .003f >= Hang.length(todo.first.at, todo.second.at, tu) && t.holds(todo.first) && t.holds(todo.second) || todo == null && basket != null && basket.up < 1f && l.legs[t.leg].basket
            val busy = t.pull != null || t.ropes.any { it.held } || t.climbers.any { it.state in BUSY }
            stuck = if (live && !way && !busy) stuck + p.dt else 0f; if (stuck > most) most = stuck
            if (stuck > 10f && !told) { told = true; bad.add("$at: stuck in leg ${t.leg + 1}, todo ${todo?.first?.key}-${todo?.second?.key}, meter %.2f, ${t.climbers.joinToString { c -> c as Walker; "${c.state} ${c.ledge?.key ?: c.on?.let { q -> q.a.key + "-" + q.b.key }}" }}, ropes ${t.ropes.joinToString { it.a.key + "-" + it.b.key }}".format(t.meter)) }
        }
        fun any() = t.w.anchors[r.nextInt(t.w.anchors.size)].at
        while (t.time < 120f && t.result == null) {
            when (r.nextInt(12)) {
                0 -> p.tie(any(), any()); 1 -> p.tieByLook(any(), any())
                2 -> p.tie(any(), FOOT + P3(r.nextFloat() * .8f - .4f, r.nextFloat() * .7f, r.nextFloat() * .3f - .1f))
                3 -> t.ropes.randomOrNull(r)?.let { q -> p.at[1] = q.at(.5f); p.frame(); p.grab(1); p.slide(1, p.at[1] + P3(0f, .17f, 0f)); p.release(1); p.rest(1) }
                4 -> { p.palm[0] = any() + P3(0f, 0f, .09f); p.at[0] = p.palm[0]!!; p.wait(r.nextFloat() * 5f); if (r.nextBoolean()) p.palm[0] = any() + P3(0f, 0f, .09f); p.wait(r.nextFloat() * 3f); p.palm[0] = null; p.rest(0) }
                5 -> { p.lookAt(any()); p.frame(); p.grab(1); p.wait(.1f); p.release(1) }
                6 -> t.basket?.let { p.at[1] = it.handle; p.frame(); p.grab(1); p.slide(1, p.at[1] + P3(0f, -.3f, 0f)); p.release(1); p.rest(1) }
                7, 8, 9 -> t.todo?.let { p.tie(it.first.at, it.second.at) }
                else -> { p.lookAt(t.climbers.random(r).at); p.wait(r.nextFloat() * 8f) }
            }
            p.frame(); p.look = if (r.nextBoolean()) p.look else p.away
        }
        return Said(seed, hints, most, t.result != null)
    }
    private companion object { val BUSY = setOf(ClimberState.Fall, ClimberState.Tent, ClimberState.Zip, ClimberState.Fly, ClimberState.Ride, ClimberState.Dangle, ClimberState.Held) }
}
