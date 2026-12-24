package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** By gaze the nearer to the look is taken (full-game-rules.md, Ropes): on every rope of every way, and on short ones to a peg. */
class PickTest {
    private val tu = Tuning()
    /** What is lit at [at], and whether a pinch takes the same. */
    private fun Player.takes(at: P3): String {
        rest(1); lookAt(at); frame(); val h = run.hover; val g = grab(1); val pulled = run.pull?.from; val held = run.ropes.firstOrNull { it.held }; val basket = run.basket?.held == true
        val what = if (basket) "basket" else if (g == Grab.Pull) "ring ${pulled!!.key}#${pulled.id}" else if (g == Grab.Hold) "rope ${held!!.id}" else "$g"
        val lit = when (h?.target) { Target.Anchor -> "ring ${run.anchors.first { it.id == h!!.id }.key}#${h!!.id}"; Target.Rope -> "rope ${h!!.id}"; else -> "${h?.target}" }
        if (run.pull != null) run.cancel() else release(1); frame(); return if (basket || lit == what) what else "$what though $lit is lit"
    }
    private fun looks(p: Player, r: Rope, name: String, bad: MutableList<String>) {
        for (t in listOf(.5f, .3f, .7f)) { val w = p.takes(r.at(t)); if (w != "rope ${r.id}") bad += "$name at $t (${"%.1f".format(angle(p.eye, (r.at(t) - p.eye).unit(), if (t < .5f) r.a.at else r.b.at))} from its ring): $w" }
        for (a in listOf(r.a, r.b)) { val w = p.takes(a.at); if (w != "ring ${a.key}#${a.id}") bad += "$name ring ${a.key}: $w" }
    }
    @Test fun lookingAtTheMiddle_takesTheRope_lookingAtTheRing_takesTheRing() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val bad = ArrayList<String>(); var n = 0; var pegs = 0
        for (l in Real.levels) for ((i, g) in l.legs.withIndex()) {
            var a = if (i == 0) l.camp.key else l.legs[i - 1].goal
            for (b in g.way) {
                val from = a; a = b; val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val x = p.on(from) as Ledge; val y = p.on(b) as Ledge
                if (p.trek.w.joined(x, y) || p.trek.blocked(x, y) || !Hang.climbable(x.at, y.at, tu) && !p.trek.w.zips) continue
                p.trek.w.coil = 5f; p.trek.w.age++; val r = p.trek.w.tie(x, y); p.frame(); n++; looks(p, r, "level ${l.id} $from-$b", bad)
                // A short stray one, to a peg on the way.
                val q = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val s = q.trek.surfaces.near(x.at + (y.at - x.at).unit() * .2f, .1f) ?: continue
                if (x.at.to(s.at) < .15f || q.run.anchors.any { it.at.to(s.at) < tu.catchR }) continue
                q.trek.w.coil = 5f; q.trek.w.age++; val peg = q.trek.w.add(AnchorKind.Peg, s.at, s.normal, false, rock = true); val z = q.trek.w.tie(q.on(from) as Ledge, peg); q.frame(); if (peg !in q.run.anchors) continue
                pegs++; looks(q, z, "level ${l.id} $from to a peg toward $b", bad)
            }
        }
        println("pick: $n ropes, $pegs to a peg"); bad.forEach { println("pick: $it") }; assertTrue(n >= 20 && pegs >= 5); assertEquals("${bad.size} wrong", 0, bad.size)
    }
}
