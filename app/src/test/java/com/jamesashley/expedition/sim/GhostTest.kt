package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Pull with the hand, look at a ledge out of reach, let go (rule 3 of rope-and-party.md), in the full game: on every level's real rock. */
class GhostTest {
    private val tu = Tuning()
    private fun real() = assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
    /** Every rope of every way, each in a fresh climb with rope enough, the head [back] metres further from the mountain. */
    private fun each(back: Float, go: (Player, Ledge, Ledge, String) -> Unit): Int {
        var n = 0; for (l in Real.levels) for ((i, g) in l.legs.withIndex()) {
            var a = if (i == 0) l.camp.key else l.legs[i - 1].goal
            for (b in g.way) {
                val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val x = p.on(a) as Ledge; val y = p.on(b) as Ledge; val from = a; a = b
                if (p.trek.w.joined(x, y) || p.trek.blocked(x, y) || !Hang.climbable(x.at, y.at, tu) && !p.trek.w.zips) continue
                p.eye = EYE + P3(EYE.x - FOOT.x, 0f, EYE.z - FOOT.z).unit() * back; p.look = p.away; p.frame(); p.trek.w.coil = 5f; p.trek.w.age++; n++; go(p, x, y, "level ${l.id} $from-$b")
            }
        }
        return n
    }
    /** Pinches [a] and holds the rope's end 0.15 m from it toward the player. */
    private fun Player.hold(a: Anchor) { look = away; at[1] = a.at; frame(); assertEquals(Grab.Pull, grab(1)); slide(1, a.at + (eye - a.at).unit() * .15f) }

    @Test fun handHeldBack_eyesOnTheFarLedge_lightsIt_andTiesOnLettingGo() {
        real(); val bad = ArrayList<String>(); val other = ArrayList<String>()
        val n = each(.2f) { p, a, b, name ->
            p.hold(a); val q = p.run.pull!!; if (q.ghost != null) bad += "$name lit before the look"
            // The fingers are at another anchor: that one is meant, rule 4 of rope-and-party.md.
            if (q.target != null) { other += "$name takes ${q.target?.key}"; return@each }
            p.lookAt(b.at); p.wait(tu.ghostDwell + .05f)
            if (q.ghost == null || q.target !== b) bad += "$name: ${q.tie} ${q.target?.key}, eye ${b.at.to(p.eye)}, left ${p.trek.w.left}, needs ${Hang.length(a.at, b.at, tu)}"
            else { p.release(1); p.frame(); if (p.run.ropes.none { it.a === a && it.b === b || it.a === b && it.b === a }) bad += "$name not tied" }
        }
        println("ghost: $n ropes, hand at another anchor $other"); assertTrue("$n", n >= 20); assertEquals("[]", bad.toString()); assertTrue("$other", other.size <= 2)
    }
    /** From where the player really stands: only a ledge nearer to the eye than `ghostMin` makes no ghost, the hand is there already. */
    @Test fun fromTheUsualPlace_onlyLedgesNearerThanGhostMin_makeNoGhost() {
        real(); val near = ArrayList<String>(); val bad = ArrayList<String>()
        val n = each(0f) { p, a, b, name ->
            p.hold(a); if (p.run.pull!!.target != null) return@each
            p.lookAt(b.at); p.wait(.5f); val lit = p.run.pull!!.ghost != null; val d = b.at.to(p.eye); if (d <= tu.ghostMin) near += "$name %.2f m".format(d); if (lit != (d > tu.ghostMin)) bad += "$name $d"
        }
        println("ghost: of $n ropes from the usual place ${near.size} end within ${tu.ghostMin} m of the eye $near"); assertEquals("[]", bad.toString())
        // The limit itself, on a small mountain.
        val p = trek(FIRST); val k = p.on("knee"); val a = p.on("camp"); for ((d, lit) in listOf(tu.ghostMin - .02f to false, tu.ghostMin + .02f to true)) {
            p.eye = k.at + (EYE - k.at).unit() * d; p.hold(a); p.lookAt(k.at); p.wait(.5f); assertEquals("$d", lit, p.run.pull!!.ghost != null); p.slide(1, a.at); p.release(1); p.frame() }
    }
    @Test fun aLedgeTheRopeCannotReach_doesNotLight_andLettingGoSpringsBack() {
        real(); var n = 0
        for (l in Real.levels) for (i in l.legs.indices) for (k in l.ledges.indices) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val a = p.trek.start; val b = p.trek.w.anchors[k]; if (b === a || Hang.length(a.at, b.at, tu) <= p.trek.w.left + .01f) continue
            n++; p.hold(a); p.lookAt(b.at); p.wait(.5f); val name = "level ${l.id} ${a.key}-${b.key}"; assertNotSame(name, b, p.run.pull!!.target); val was = p.run.ropes.size; p.release(1); p.frame(); assertTrue(name, p.run.ropes.size == was || p.run.ropes.last().let { it.a !== b && it.b !== b })
        }
        assertTrue("$n", n >= 20)
    }
    @Test fun theCancel_stillKeepsTheGhostOut() {
        val p = trek(FIRST); val a = p.on("camp"); p.at[1] = a.at; p.frame(); p.grab(1); p.slide(1, a.at + P3(0f, 0f, tu.cancelR * .8f)); p.lookAt(p.on("knee").at); p.wait(.6f); assertNull(p.run.pull!!.ghost); p.release(1); p.frame(); assertTrue(p.run.ropes.isEmpty())
    }
    @Test fun eyesAwayAgain_theGhostGoes_andNothingIsTied() {
        val p = trek(FIRST); p.hold(p.on("camp")); p.lookAt(p.on("knee").at); p.wait(.5f); assertNotNull(p.run.pull!!.ghost); p.look = p.away; p.wait(.6f); assertNull(p.run.pull!!.ghost); p.release(1); p.frame(); assertTrue(p.run.ropes.isEmpty())
    }
}
