package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** What stays with the climbers ([Worn], [Marks]), the seven cups at the camp, whom the player looks at, and who does what on the summits of 3 and 4. */
class MarksTest {
    private val dt = 1f / 72f
    private class Camp(override val at: P3) : Anchor { override val id = 0; override val key = "camp"; override val kind = AnchorKind.Camp; override val normal = P3(0f, 0f, 1f); override val real = false; override val flag = 0; override val planted = false }
    /** How many quads one frame of [f] is, seen from its front. */
    private fun quads(f: Figure, b: Batch): Int { b.begin(); b.eye(f.x, f.y + 0.2f, f.z + 0.6f); f.write(b); return b.count }
    private fun figure(id: Int) = Figure(Kit.rigs[id]).also { it.state = ClimberState.Wait; it.faceZ = 1f; for (i in 0..60) it.step(dt, 0f, 0.2f, 0.6f) }

    @Test fun write_beltAndPatches_onlyWhenWorn() {
        val b = Batch(1000)
        for (id in 0..6) { val f = figure(id); val bare = quads(f, b); val n = Rig.NAMES[id]
            f.worn = Worn(true, 0); val belt = quads(f, b) - bare; f.worn = Worn(false, 1); val one = quads(f, b) - bare; f.worn = Worn(false, 2); val two = quads(f, b) - bare; f.worn = Worn(true, 2); val all = quads(f, b) - bare
            println("$n: belt $belt, one patch $one, two $two, all $all quads")
            assertTrue("$n: belt $belt", belt in 15..45); assertEquals("$n: every piece of the patch is turned to the front", 4, one); assertEquals(n, 8, two); assertEquals(n, belt + two, all); f.worn = Worn.NONE; assertEquals(n, bare, quads(f, b)) }
    }
    /** As drawn, mm: the shorter way across each piece. */
    @Test fun marks_everyRig_nothingThinnerThanItMayBe() {
        for (r in Kit.rigs) { val m = r.marks
            for (f in listOf(m.patch, m.cross)) for (q in 0 until f.faces) { val w = across(f, q); assertTrue("${r.id} ${f.name}: $w mm", w >= 1.2f) }
            val y = m.belt.pts.filterIndexed { i, _ -> i % 3 == 1 }; val turn = 1.2f * r.size * Figure.MAN; assertTrue("${r.id}: a turn is $turn mm high", turn >= 1.2f)
            val high = 3f * turn; assertTrue("${r.id}: three turns are $high mm high", high in 3f..7f); assertTrue(y.max() * Figure.MAN < 9f) }
    }
    private fun across(f: Flesh, q: Int): Float { fun d(a: Int, b: Int): Float { val i = f.idx[q * 4 + a] * 3; val j = f.idx[q * 4 + b] * 3; var s = 0f; for (k in 0..2) { val e = f.pts[i + k] - f.pts[j + k]; s += e * e }; return sqrt(s) * Figure.MAN }; return minOf(d(0, 1), d(1, 2)) }
    /** The patch lies on the front of the hood: a player before a climber sees it, not its back. */
    @Test fun marks_everyRig_patchLooksToTheFront() {
        for (r in Kit.rigs) for (f in listOf(r.marks.patch, r.marks.cross)) for (q in 0 until f.faces) { assertTrue("${r.id}", f.plane[q * 4 + 2] > 0.4f); assertEquals(Bone.Head.ordinal, f.bone) }
    }
    @Test fun worn_castCrewAndRaft_takeItOver() {
        val c = Cast(Kit.rigs); val w = { id: Int -> Worn(id % 2 == 0, id % 3) }; c.worn = w; for (f in c.figures) assertEquals(w(f.id), f.worn)
        val s = Slide(c.figures.map { it.rig }); s.begin(c.figures); for (f in s.figures) assertEquals(w(f.id), f.worn)
        val crew = Crew(Kit.rigs); crew.worn = w; for (f in crew.figures) assertEquals(w(f.id), f.worn)
    }
    @Test fun worn_changed_readAtDressAndAtTheNextClimb() {
        var belt = false; var asked = 0; val r = Fake(listOf(Man(0))); r.level = CastTest.camp(1); r.anchors = listOf(Camp(P3.ZERO)); val c = Cast(Kit.rigs); c.worn = { asked++; Worn(belt, 0) }; c.step(r, dt, 0f, 0.2f, 0.6f)
        val n = asked; belt = true; for (i in 0..100) c.step(r, dt, 0f, 0.2f, 0.6f); assertEquals("not each frame", n, asked); assertFalse(c.figures[0].worn.belt)
        c.dress(); assertTrue(c.figures[0].worn.belt); belt = false; r.level = CastTest.camp(2); c.step(r, dt, 0f, 0.2f, 0.6f); assertFalse(c.figures[0].worn.belt)
    }

    /** One of them, alone and idle, looked at from 0.6 m. */
    private fun watched(night: Boolean): Pair<Run, Cast> { val r = Fake(listOf(Man(0), Man(1, at = P3(0.08f, 0f, 0f)))); return (if (night) Dark(r) else r) to Cast(Kit.rigs) }
    private class Dark(r: Run) : Run by r { override val lantern = Lantern(P3(0f, 0.2f, 0.6f), P3(0f, -0.3f, -1f), 0.2f) }
    private fun Cast.look(r: Run, at: P3, s: Float) { val e = P3(0f, 0.2f, 0.6f); val d = (at - e).unit(); player.looks = true; player.look[0] = d.x; player.look[1] = d.y; player.look[2] = d.z; var t = 0f; while (t < s) { t += dt; step(r, dt, e.x, e.y, e.z) } }
    @Test fun looked_afterASecond_andNotAtNight() {
        val (r, c) = watched(false); val head = P3(0f, 0.028f, 0f); c.look(r, P3(0f, 0.5f, 0f), 2f); assertEquals(-1, c.looked); c.look(r, head, 0.8f); assertEquals(-1, c.looked); c.look(r, head, 0.4f); assertEquals(0, c.looked); c.look(r, head, 3f); assertEquals("as long as it rests", 0, c.looked)
        c.look(r, P3(0f, 0.5f, 0f), 0.6f); assertEquals(-1, c.looked)
        val (n, d) = watched(true); d.look(n, P3(0f, 0.5f, 0f), 2f); d.look(n, head, 2f); assertEquals("the look is the lantern", -1, d.looked)
    }
    @Test fun looked_somebodyBusy_isStillTheOneMeant() {
        val r = Fake(listOf(Man(0), Man(1, ClimberState.Walk, at = P3(0.025f, 0f, 0f)))); val c = Cast(Kit.rigs); c.look(r, P3(0f, 0.5f, 0f), 2f)
        c.look(r, P3(0.025f, 0.021f, 0f), 1.3f); assertEquals("not the neighbor who has time", 1, c.looked)
    }
    @Test fun name_goesOverWhoeverStandsOnTheirShoulders() {
        val r = Fake(listOf(Man(0, at = P3(0f, 0.03f, 0f)), Man(1), Man(2, at = P3(0.05f, 0.03f, 0f)))); val c = Cast(Kit.rigs); c.look(r, P3(0f, 0.5f, 0f), 2f); val f = c.figures
        val ada = com.jamesashley.expedition.play.over(f[0], f); assertTrue(ada > f[0].y + 0.04f); assertEquals("Ada is on Bram", ada, com.jamesashley.expedition.play.over(f[1], f), 1e-4f)
        assertEquals("Cora is only beside them", f[2].y + 0.044f * f[2].big, com.jamesashley.expedition.play.over(f[2], f), 1e-4f)
    }
    @Test fun fingered_tipNearAndGone() {
        val (r, c) = watched(false); c.look(r, P3(0f, 0.5f, 0f), 2f); assertEquals(-1, c.fingered); val p = c.player; p.tipOn[1] = true; p.tip[3] = 0.08f; p.tip[4] = 0.03f; p.tip[5] = 0.03f; c.look(r, P3(0f, 0.5f, 0f), 0.7f); assertEquals("a hand that only goes past", -1, c.fingered); c.look(r, P3(0f, 0.5f, 0f), 0.5f); assertEquals(1, c.fingered); p.tipOn[1] = false; c.look(r, P3(0f, 0.5f, 0f), 0.1f); assertEquals(-1, c.fingered)
    }

    @Test fun cups_onceFitzIsOut_sevenApartAndClearOfAll() {
        for (left in listOf(true, false)) { val x = if (left) -0.2f else 0.2f; val spec = listOf(LedgeSpec("camp", P3.ZERO, P3(0f, 0f, 1f)), LedgeSpec("a", P3(x, 0.2f, 0f), P3(0f, 0f, 1f)))
            val r = Fake(listOf(Man(5, ClimberState.Tent))); r.level = Level(3, "", emptySet(), Sky.Dawn, 1, spec, emptyList(), listOf(Leg("a", 1f, emptyList())), 0f, null); r.anchors = listOf(Camp(P3.ZERO)); val k = Cups(Kit.rigs[0].toys); val b = Batch(200)
            for (i in 0..200) k.step(r, dt, 1f); assertFalse("before anybody is out", k.visible); (r.climbers[0] as Man).state = ClimberState.Wait; for (i in 0..200) k.step(r, dt, 1f); assertTrue(k.visible)
            b.begin(); b.eye(0f, 0.2f, 0.6f); k.write(b, 1f, 1f, 1f); println("cups: ${b.count} quads"); assertTrue("${b.count}", b.count in 28..49)
            for (i in 0 until Cups.N) { assertTrue("on the side away from the rope", k.atX(i) * x < 0f); assertTrue("clear of the middle, where the rope is tied", sqrt(k.atX(i) * k.atX(i) + k.atZ(i) * k.atZ(i)) > 0.040f); assertTrue("on the ledge", abs(k.atX(i)) < 0.082f && k.atZ(i) in 0.025f..0.050f)
                val cx = k.atX(i) - 0.062f; val cz = k.atZ(i) + 0.036f; assertTrue("clear of the coil", sqrt(cx * cx + cz * cz) > 0.03f)
                for (j in 0 until i) { val dx = k.atX(i) - k.atX(j); val dz = k.atZ(i) - k.atZ(j); assertTrue("$i and $j", sqrt(dx * dx + dz * dz) > 0.0083f) } } }
        val free = Fake(listOf(Man(5))); free.level = CastTest.camp(0); free.anchors = listOf(Camp(P3.ZERO)); val k = Cups(Kit.rigs[0].toys); for (i in 0..200) k.step(free, dt, 1f); assertFalse("not in Free Climb", k.visible)
    }
}
