package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** Whoever falls or flies past the end of a zip line comes down on something real and sits there: on every level, on all that a mountain can stand on. */
class FallTest {
    private val tu = Tuning()

    /** A table [half] metres to each side of the foot, its top at [top], over a floor at [floor]. */
    private class Room(private val x: Float, private val z: Float, private val half: Float, private val top: Float?, private val floor: Float) : Surfaces {
        override val source = "a table"
        fun under(p: P3) = if (top != null && p.y >= top - .001f && abs(p.x - x) <= half && abs(p.z - z) <= half) top else floor
        override fun near(p: P3, r: Float): Spot? = Spot(P3(p.x, under(p), p.z), P3.UP, true).takeIf { it.at.to(p) <= r }
        override fun along(eye: P3, look: P3, max: Float): Spot? { if (look.y > -.999f) return null; val y = under(eye); return Spot(P3(eye.x, y, eye.z), P3.UP, true).takeIf { eye.y - y <= max } }
    }
    private class Case(val name: String, val stand: Stand, val room: Surfaces, val ground: (P3) -> Float)
    private val cases: List<Case> = run {
        val top = Room(FOOT.x, FOOT.z, .5f, FOOT.y, .3f); val small = Room(FOOT.x, FOOT.z, .16f, FOOT.y, .3f); val low = Room(FOOT.x, FOOT.z, .5f, FOOT.y - .3f, .3f); val bare = Room(0f, 0f, 0f, null, .3f)
        listOf(Case("a table", Stand(FOOT, 0f, Base.Top), top) { top.under(it) }, Case("a small table", Stand(FOOT, 0f, Base.Top), small) { small.under(it) }, Case("an unknown room", Stand(FOOT, 0f, Base.Top), NoSurfaces) { FOOT.y },
            Case("a low table", Stand(FOOT, 0f, Base.Rock, .3f), low) { low.under(it) }, Case("a wall", Stand(FOOT, 0f, Base.Wall), bare) { .3f }, Case("a cloud", Stand(FOOT, 0f, Base.Cloud), bare) { FOOT.y + .04f })
    }
    /** The eight, and Free Climbs. */
    private val levels: List<Level> by lazy { val c = Class.forName("com.jamesashley.expedition.levels.Levels"); val o = c.getField("INSTANCE").get(null); val m = c.getMethod("free", Int::class.java, Int::class.java); Real.levels + (1..6).map { m.invoke(o, 7 * it, it) as Level } }
    private fun run(l: Level, c: Case, leg: Int, rock: Surfaces) = Trek(l.placed(FOOT, 0f), rock, EYE, tu, leg, c.stand).also { t -> repeat(400) { if (t.phase == Phase.Camp) t.step(1 / 72f) }; assertEquals(Phase.Climb, t.phase) }

    /** Follows [c] until they are gone; what is wrong with it, or null. */
    private fun follow(t: Trek, c: Walker, k: Case, rock: Surfaces, of: ClimberState): String? {
        val dt = 1 / 72f; t.step(dt); if (c.state != of) return "is in ${c.state}"
        var was = c.at; var still = 0f; var sat = 0f; var over = 0f; var said: String? = null; var n = 0
        while (c.state == of && n++ < 900) {
            val p = c.at; val slow = p.to(was) / dt < .015f && c.clock > .15f; still = if (slow) still + dt else 0f; was = p
            val up = minOf(abs(rock.depth(p)), abs(p.y - k.ground(p))); val hangs = up > .004f
            if (still > .12f && hangs && said == null) said = "stands still %.0f mm over everything after %.1f s".format(up * 1000, c.clock)
            if (c.landed > 0f) { sat += dt; if (hangs) over = maxOf(over, up) }
            t.step(dt)
        }
        if (said == null && n >= 900) said = "never comes back"
        if (said == null && over > .004f) said = "sits %.0f mm over everything".format(over * 1000)
        if (said == null && sat !in 1.1f..2.6f) said = "sits for %.1f s".format(sat)
        if (said == null && t.w.ledges.any { it.ground == Ground.Ice && abs(it.at.y - was.y) < .01f && it.at.to(was) < .05f }) said = "sits on ice that can go"
        return said
    }

    @Test fun nobody_standsStillInTheAir_afterAFall_onAnyLevel() {
        val wrong = ArrayList<String>(); var n = 0
        for (l in levels) for (k in cases) for (leg in l.legs.indices) {
            val rock = Real.rock(l, k.stand, k.room); val t = run(l, k, leg, rock); var a: Ledge = t.start
            for (key in l.legs[leg].way) { val b = t.w.ledges.first { it.key == key }
                if (!t.w.joined(a, b)) for (i in 1..5) { val r = t.w.tie(a, b); val c = t.party.all[1]; c.ledge = null; c.on = r; c.last = a; c.dir = if (r.a === a) 1 else -1; c.ropeT = i / 6f; c.gone = r.span * (if (r.a === a) i / 6f else 1 - i / 6f); c.state = ClimberState.Dangle; c.left = 0f; t.party.place(1f)
                    follow(t, c, k, rock, ClimberState.Fall)?.let { wrong += "${l.name} on ${k.name}, ${a.key}-${b.key} $i/6: $it" }; n++; if (r in t.w.ropes) t.w.untie(r); c.on = null; t.party.stand(c, t.start, ClimberState.Wait) }
                a = b }
        }
        assertTrue("$n falls", n > 500); assertEquals("${wrong.size} of $n", "", wrong.take(12).joinToString("\n"))
    }

    @Test fun nobody_standsStillInTheAir_afterAFlight_onAnyLevel() {
        val wrong = ArrayList<String>(); var n = 0
        for (l in levels) for (k in cases) {
            val rock = Real.rock(l, k.stand, k.room); val t = run(l, k, 0, rock)
            for (a in t.w.ledges.toList()) for (b in t.w.ledges.toList()) { val d = b.at - a.at; if (a === b || d.y > -.25f * kotlin.math.hypot(d.x, d.z) || t.w.joined(a, b)) continue
                val r = t.w.tie(a, b); val c = t.party.all[4]; c.ledge = null; c.on = r; c.last = a; c.dir = if (r.a === a) 1 else -1; c.ropeT = if (r.a === a) 1f else 0f; c.gone = r.span; c.wild = true; c.speed = .4f; c.state = ClimberState.Zip
                follow(t, c, k, rock, ClimberState.Fly)?.let { wrong += "${l.name} on ${k.name}, ${a.key}-${b.key}: $it" }; n++; if (r in t.w.ropes) t.w.untie(r); c.on = null; c.wild = false; t.party.stand(c, t.start, ClimberState.Wait) }
        }
        assertTrue("$n flights", n > 300); assertEquals("${wrong.size} of $n", "", wrong.take(12).joinToString("\n"))
    }

    // ---- room to sit ----

    private val table = cases[0]
    private fun level(id: Int) = Real.levels.first { it.id == id }
    /** Lets [c] hang at [part] of a rope from [a] to [b] and fall in the next step. */
    private fun hang(t: Trek, r: Cord, a: Ledge, c: Walker, part: Float) { c.ledge = null; c.on = r; c.last = a; c.dir = if (r.a === a) 1 else -1; c.ropeT = part; c.gone = r.span * (if (r.a === a) part else 1 - part); c.state = ClimberState.Dangle; c.left = 0f; t.party.place(1f) }
    private fun Trek.key(k: String) = w.ledges.first { it.key == k }
    private fun down(t: Trek, c: Walker) { var n = 0; while (c.landed <= 0f && n++ < 900) t.step(1 / 72f); assertTrue("comes down", c.landed > 0f) }
    /** Metres of air round the middle of a body that sits at [p]. */
    private fun air(rock: Surfaces, p: P3) = minOf(rock.depth(p + P3(0f, .015f, 0f)), rock.depth(p + P3(0f, .030f, 0f)))
    private fun flat(a: P3, b: P3) = kotlin.math.hypot(a.x - b.x, a.z - b.z)

    @Test fun landing_besideAWall_isOutOfIt() {
        for ((id, a, b) in listOf(Triple(7, "camp", "crown"), Triple(8, "camp", "ice"), Triple(5, "porch", "chin"))) for (k in cases.take(3)) {
            val l = level(id); val rock = Real.rock(l, k.stand, k.room); val t = run(l, k, 0, rock); val r = t.w.tie(t.key(a), t.key(b)); val c = t.party.all[1]; hang(t, r, t.key(a), c, .5f); down(t, c)
            println("$id $a-$b on ${k.name}: %.1f mm of air, moved %.0f mm".format(air(rock, c.at) * 1000, c.aside.len() * 1000)); assertTrue("$id $a-$b on ${k.name}: ${air(rock, c.at)}", air(rock, c.at) >= .0113f)
        }
    }
    @Test fun landing_onAnyLevel_hasRoom_orIsAsFarOutAsItGoes() {
        var n = 0; var tight = 0; var worst = 1f; var moved = 0; var far = 0f; val say = ArrayList<String>()
        for (l in levels) { val rock = Real.rock(l, table.stand, table.room); val t = run(l, table, 0, rock)
            for (a in t.w.ledges.toList()) for (b in t.w.ledges.toList()) if (a !== b && !t.w.joined(a, b)) for (i in 1..5) { val r = t.w.tie(a, b); val c = t.party.all[1]; hang(t, r, a, c, i / 6f); t.step(1 / 72f); val p = c.lies; val q = air(rock, p); n++
                if (c.aside !== P3.ZERO) { moved++; far = maxOf(far, c.aside.len()) }; worst = minOf(worst, q); if (q < .0113f) { tight++; say += "${l.name} ${a.key}-${b.key} $i: %.1f".format(q * 1000) }
                assertTrue("through the table", p.y >= FOOT.y - .001f || flat(p, FOOT) > .5f); assertTrue("never worse", q >= .0113f || q >= air(rock, c.land) - .0001f)
                if (r in t.w.ropes) t.w.untie(r); c.on = null; t.party.stand(c, t.start, ClimberState.Wait) } }
        println("$n landings, $moved moved, at most ${far * 1000} mm; $tight without room, the tightest ${worst * 1000} mm: ${say.take(12)}"); assertTrue("$tight of $n", tight <= n / 15)
    }
    @Test fun twoWhoFallTogether_sitBesideEachOther_inTheSameTime() {
        var n = 0; var none = 0; for (l in Real.levels) { val rock = Real.rock(l, table.stand, table.room)
            for (b in l.legs[0].way) { val t = run(l, table, 0, rock); val r = t.w.tie(t.w.camp, t.key(b)); val c = t.party.all[2]; val e = t.party.all[4]; hang(t, r, t.w.camp, c, .5f); hang(t, r, t.w.camp, e, .52f); t.step(1 / 72f); val alone = c.air; val was = c.lies
                assertEquals("the first is not asked to move for the second", was, c.lies); val far = (e.air - alone); assertTrue("$far", abs(far) < .2f); var fast = 0f; var at = e.at; while (e.landed <= 0f) { t.step(1 / 72f); fast = maxOf(fast, e.at.to(at)); at = e.at }; n++
                assertTrue("no jump: $fast", fast < .02f); if (e.aside === P3.ZERO && flat(c.lies, e.lies) < .0279f) none++ else assertTrue("${l.name} camp-$b: ${flat(c.lies, e.lies)}", flat(c.lies, e.lies) >= .0279f) } }
        println("two at a time: $n, no room $none"); assertEquals(0, none)
    }
    @Test fun twoWhoFlyOneAfterTheOther_sitBesideEachOther() {
        val l = level(2); val rock = Real.rock(l, table.stand, table.room); var n = 0
        val t = run(l, table, 0, rock); for (a in t.w.ledges.toList()) for (b in t.w.ledges.toList()) { val d = b.at - a.at; if (a === b || d.y > -.25f * kotlin.math.hypot(d.x, d.z) || t.w.joined(a, b)) continue
            val r = t.w.tie(a, b); val two = listOf(t.party.all[2], t.party.all[4]); for (c in two) { c.ledge = null; c.on = r; c.last = a; c.dir = if (r.a === a) 1 else -1; c.ropeT = if (r.a === a) 1f else 0f; c.gone = r.span; c.wild = true; c.speed = .4f; c.state = ClimberState.Zip; t.step(1 / 72f); assertEquals(ClimberState.Fly, c.state); repeat(20) { t.step(1 / 72f) } }
            assertTrue("${a.key}-${b.key}: ${two[0].lies} ${two[1].lies}", flat(two[0].lies, two[1].lies) >= .0279f || abs(two[0].lies.y - two[1].lies.y) > .035f); n++
            if (r in t.w.ropes) t.w.untie(r); for (c in two) { c.on = null; c.wild = false; t.party.stand(c, t.start, ClimberState.Wait) } }
        assertTrue("$n", n > 5)
    }
    /** What stands on the ground where they would sit: the last flag's pole, a peg, a rope that ends low there. */
    @Test fun landing_keepsClearOfPoles_pegs_andLowRopes() {
        for (l in Real.levels) { val rock = Real.rock(l, table.stand, table.room); val t = run(l, table, 0, rock); val c = t.party.all[1]
            val goal = t.key(l.legs.last { it.flag }.goal); val pole = goal.at + goal.normal * -.026f
            for (d in listOf(P3.ZERO, P3(.008f, 0f, 0f), P3(0f, 0f, .01f))) { val m = t.below.aside(c, pole + d); if (air(rock, pole + d) >= .0115f) { assertTrue("${l.name}: room beside the pole", m !== P3.ZERO); assertTrue("${l.name}: ${flat(pole + d + m, pole)}", flat(pole + d + m, pole) >= .0159f); assertEquals("on the same ledge", goal.at.y, pole.y + m.y, .006f) } }
            // Out on the table, where nothing else is.
            val p = P3(FOOT.x + .42f, FOOT.y, FOOT.z + .42f); assertTrue(t.below.aside(c, p) === P3.ZERO); val peg = t.w.add(AnchorKind.Peg, p, P3.UP, false, 0, "", rock = true)
            val m = t.below.aside(c, p); assertTrue("beside the peg: ${m.len()}", m.len() in .0179f..0.03f); assertEquals(0f, m.y, .001f)
            val q = peg.at + P3(-.05f, 0f, 0f); val free = t.below.aside(c, q); val r = t.w.tie(peg, goal); val e = r.at(if (r.a === peg) .02f else .98f).let { P3(it.x, FOOT.y, it.z) }; val z = t.below.aside(c, e)
            assertTrue("a rope over there is no matter", free === P3.ZERO || flat(q, e) < .05f); assertTrue("beside the rope", z !== P3.ZERO); for (i in 0..50) { val o = r.at(i / 50f); val s = e + z; assertFalse("${l.name}: the rope is in the body, $i", flat(o, s) < .0135f && o.y - s.y in 0f..0.035f) } }
    }
    @Test fun noRoom_keepsThePlace() {
        // Pegs everywhere round it.
        val l = level(1); val t = run(l, table, 0, Real.rock(l, table.stand, table.room)); val p = P3(FOOT.x + .4f, FOOT.y, FOOT.z + .4f); for (i in -4..4) for (k in -4..4) t.w.add(AnchorKind.Peg, p + P3(i * .02f, 0f, k * .02f), P3.UP, false, 0, "", rock = true)
        assertTrue(t.below.aside(t.party.all[1], p) === P3.ZERO)
    }
}
