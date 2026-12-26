package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * The rope home in across's dense room, and why there is none in the made-up ones. Not a test of the build: `ALSO="...play/Homeward.kt ...test/.../HomewardTest.kt
 * ...pc/.../play/DenseRoom.kt ...pc/.../play/HomeRooms.kt" OUT=build/across-room bash tools/studio/across.sh HomeRooms`; ROOMS=200, ROOM=<file> as DenseRoom.kt has it.
 */
class HomeRooms {
    /** Home is asked for when the summit is reached: what a room this dense costs, and every player in it. */
    @Test fun dense() {
        for (sits in listOf(true, false)) { val eye = if (sits) DenseRoom.eye else P3(0f, 1.65f, 0f); val t0 = System.nanoTime(); val s = HomewardTest.scene(DenseRoom.tris, eye, sits); val t1 = System.nanoTime()
            val w = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, sits); val t2 = System.nanoTime(); val w2 = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, sits); val t3 = System.nanoTime(); val a = w?.let { Home.rope(s.room, s.from, it.land, s.eye) }; val t4 = System.nanoTime()
            println("dense, ${if (sits) "seated" else "standing"}: ${s.room.pieces.size} pieces, room and crossings %.0f ms, home %.1f ms, again %.1f, the rope when it is tied %.2f; ".format((t1 - t0) / 1e6, (t2 - t1) / 1e6, (t3 - t2) / 1e6, (t4 - t3) / 1e6) + (w?.let { "home is ${it.flag.piece.said(s.eye)}, rope %.2f m, its end %.2f m under the eye${if (it.peg != null) ", over a peg" else ""}".format(it.length, s.eye.y - it.end.y) } ?: "no home"))
            // From the chair the only piece in reach may be the one 8 stands on; and a coil with something real beside it has no rope. Then the ending is the one on the mountain.
            if (w == null) { assertTrue("no home, though the coil is free", sits || !s.room.clear(s.from.x, s.from.y, s.from.z, Across.CLEAR)); continue }; assertEquals(w.land, w2!!.land); assertNotNull(a)
            for (who in HomewardTest.Who.values()) if (who.sits == sits) for (c in listOf(false, true)) { val sum = HomewardTest.Sum(); HomewardTest.play(s, w, who, sum, "dense", c); println("dense, $who, ${if (c) "caught" else "pole"}: %.1f s, quiet %.1f, ${sum.caught} caught, ${sum.wooden} on the carved hand ${sum.fails}".format(sum.longest, sum.quiet)); assertEquals(emptyList<String>(), sum.fails) } }
    }
    /** Of a room without a rope: what is in its way, for every piece. */
    private fun said(f: Furniture, flags: List<Flag>, from: P3, present: P3, eye: P3, seated: Boolean) = f.pieces.filter { !Home.holds(it, present) }.joinToString(" | ") { p -> val one = listOf(Flag(0, p.flag, p)); val d = hypot(p.flag.x - present.x, p.flag.z - present.z)
        "%.2f x %.2f, %.2f high, %.2f m off, %.2f from the eye: ".format(p.wide, p.deep, p.over, d, hypot(p.flag.x - eye.x, p.flag.z - eye.z)) + (if (Home.rope(f, from, p.flag, eye) != null) "a rope to its flag" else if (Home.rope(f, from, p.flag, eye + P3(0f, 9f, 0f)) != null) "a rope but for the head" else Ways.rope(f, from, p.flag).let { if (it != null) "a rope, but not for riders" else "nothing" }) }
    @Test fun virtual() { val eye = P3(0f, 1.65f, 0f); val f = Furniture(com.jamesashley.expedition.kit.platform.Rooms.virtual(), emptyList(), eye); println("virtual: " + said(f, emptyList(), P3(0f, 0.9f, 1.2f), P3(0f, 0.3f, 1.2f), eye, false)) }
    /** 8 on every flag of the dense room, a standing player before it: where there is a home, and all kinds of players go there. Where there is none, the reason: something real at the coil, or no way through. */
    @Test fun denseFromEveryFlag() { val base = HomewardTest.scene(DenseRoom.tris, P3(0f, 1.65f, 0f), false); var homes = 0
        for (f in base.flags) { val e0 = base.eye; val d = hypot(e0.x - f.at.x, e0.z - f.at.z).coerceAtLeast(0.01f); val yaw = kotlin.math.atan2(e0.x - f.at.x, e0.z - f.at.z); val eye = P3(f.at.x + (e0.x - f.at.x) / d * 0.72f, e0.y, f.at.z + (e0.z - f.at.z) / d * 0.72f)
            val l = com.jamesashley.expedition.levels.Levels.of(8).placed(f.at, yaw); val s = HomewardTest.Scene(base.room, base.flags, base.tent, f.at, l.ledge(l.legs[2].goal).at + P3(0f, 0.12f, 0f), eye); val w = Home.find(s.room, s.flags, s.tent, s.from, s.present, eye, false)
            val said = "dense, 8 on %.2f x %.2f, %.2f high, at %.2f %.2f: ".format(f.piece.wide, f.piece.deep, f.piece.over, f.at.x, f.at.z)
            if (w == null) { println(said + if (s.room.clear(s.from.x, s.from.y, s.from.z, Across.CLEAR)) "no home, no way through" else "no home, something real is less than 10 cm from the coil"); continue }
            homes++; val bad = ArrayList<String>(); var longest = 0f; for (who in HomewardTest.Who.values()) if (!who.sits) for (c in listOf(false, true)) { val sum = HomewardTest.Sum(); HomewardTest.play(s, w, who, sum, "dense", c); bad += sum.fails; longest = maxOf(longest, sum.longest) }
            println(said + "home is ${w.flag.piece.said(eye)}, rope %.2f m, every player done in %.1f s $bad".format(w.length, longest)); assertEquals(emptyList<String>(), bad) }
        println("dense: a home from $homes of ${base.flags.size} flags") }
    @Test fun why() {
        for (sits in listOf(false, true)) { val n = LinkedHashMap<String, Int>(); var ms = 0.0; var most = 0.0
            for (i in 0 until (System.getenv("ROOMS") ?: "200").toInt()) { val s = HomewardTest.scene(HomewardTest.furnished(i), P3(0f, if (sits) 1.15f else 1.65f, 0f), sits); val t = System.nanoTime(); val w = Home.find(s.room, s.flags, s.tent, s.from, s.present, s.eye, sits); val d = (System.nanoTime() - t) / 1e6; ms += d; most = maxOf(most, d)
                val real = s.room.pieces; val free = real.filter { !Home.holds(it, s.present) }; val own = real.firstOrNull { Home.holds(it, s.tent) }
                val a = when { real.isEmpty() -> "no furniture"; free.isEmpty() -> "one piece, 8 on it"; w != null && own != null && w.flag.piece === own -> "HOME, the tent's"; w != null && own == null -> "HOME, the tent was on none"; w != null && own != null && Home.holds(own, s.present) -> "HOME, 8 is on the tent's"; w != null -> "HOME, no way to the tent's"
                    free.none { hypot(it.flag.x - s.present.x, it.flag.z - s.present.z) in Across.SHORTEST..Across.LONGEST } -> "all nearer than 0.8 m"; sits && free.none { it.here } -> "none in reach of the chair"; else -> "no rope" }
                n[a] = (n[a] ?: 0) + 1; if (a == "no rope") println("room $i, no rope: " + said(s.room, s.flags, s.from, s.present, s.eye, sits)) }
            println("${if (sits) "chair" else "standing"}: ${n.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value}" }}; finding it %.1f ms in the mean, %.1f at most".format(ms / (System.getenv("ROOMS") ?: "200").toInt(), most)) }
    }
}
