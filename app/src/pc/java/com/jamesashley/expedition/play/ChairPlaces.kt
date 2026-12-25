package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

/**
 * Where the second mountain goes for somebody who stays in the chair, in the 200 made-up rooms of CrossingTest: on furniture, on bare floor or nowhere, and what
 * keeps each other piece of furniture from being it. A count, no check: `ALSO=app/src/pc/java/com/jamesashley/expedition/play/ChairPlaces.kt bash tools/studio/across.sh ChairPlaces`.
 */
class ChairPlaces {
    /** One made-up piece: its middle, half its size, its top. */
    private class Box(val x: Float, val z: Float, val hx: Float, val hz: Float, val top: Float) {
        /** From [e] to its nearest edge, and to the nearest spot where the middle of a mountain can be: [Across.DEEP] / 2 inside. */
        fun edge(e: P3) = hypot(max(0f, abs(e.x - x) - hx), max(0f, abs(e.z - z) - hz))
        fun spot(e: P3) = hypot(max(0f, abs(e.x - x) - max(0f, hx - Across.DEEP / 2)), max(0f, abs(e.z - z) - max(0f, hz - Across.DEEP / 2)))
        fun holds(p: P3) = abs(p.x - x) <= hx + 0.12f && abs(p.z - z) <= hz + 0.12f
    }

    /** The room of CrossingTest with the same seed, and what stands in it. */
    private fun furnished(seed: Int): Pair<FloatArray, List<Box>> {
        val rnd = Random(seed); fun r(a: Float, b: Float): Float { return a + rnd.nextFloat() * (b - a) }
        val s = Soup(); fun p(x: Float, y: Float, z: Float): Vector3 { return Vector3(x, y, z) }
        val half = r(1f, 3f); val boxes = ArrayList<Box>()
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        repeat(6) { val x = r(-1.8f, 1.8f); val z = r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }; val hx = r(0.1f, 0.6f); val top = r(0.3f, 1.4f); val hz = r(0.1f, 0.5f); s.box(x, 0f, z, hx, top, hz)
            // What stands behind the walls is not in the room.
            if (abs(x) < half && abs(z) < half) boxes += Box(x, z, hx, hz, top) }
        return s.result() to boxes
    }

    @Test fun fromTheChair_whereTheSecondMountainGoes() {
        val eye = P3(0f, 1.15f, 0f); val look = P3(0f, -0.2f, -1f); val asks = Camps.Asks(Levels.of(2)); val goes = sortedMapOf<String, Int>(); val why = sortedMapOf<String, Int>(); val rooms = sortedMapOf<String, Int>(); val miss = ArrayList<Float>(); val near = ArrayList<Float>(); var present = 0
        for (i in 0 until ROOMS) {
            val (tris, boxes) = furnished(i); val f = Furniture(tris, emptyList(), eye); val flags = Flags(); flags.take(f)
            val now = Camps.suggest(Ground(tris, eye.x, eye.y, eye.z), eye, 0f, Camps.Asks(Levels.of(1))).stand; val coil = P3(now.foot.x + 0.02f, now.foot.y + 0.42f, now.foot.z - 0.03f)
            val w = Ways.pick(f, flags.all, coil, now.foot, null, eye, look, true, asks); val to = if (w == null) "nowhere" else if (w.flag.piece.label == Label.Floor) "bare floor" else "furniture"; goes.merge(to, 1, Int::plus)
            if (boxes.any { it.holds(now.foot) && abs(it.top - now.foot.y) < 0.1f }) present++
            if (to == "furniture") continue
            // Every other piece: the first thing that rules it out, in the order in which the player could do least about it.
            var best = -1; var said = "nothing else in the room"
            for (b in boxes) {
                if (b.holds(now.foot)) continue
                val flag = flags.all.firstOrNull { it.piece.label != Label.Floor && b.holds(it.piece.stand.foot) }
                val (rank, text) = when {
                    b.top !in eye.y - Camps.LOW_HAND..eye.y - Camps.HIGH -> 0 to "too high or too low for the arms"
                    2 * max(b.hx, b.hz) < Across.WIDE || 2 * minOf(b.hx, b.hz) < Across.DEEP -> 1 to "too small"
                    b.spot(eye) > Camps.FAR -> { miss += b.spot(eye) - Camps.FAR; near += b.edge(eye); 2 to "too far to turn to" }
                    flag == null -> 3 to "in reach, but no mountain fits (crowded, against a wall, or fused with the next piece)"
                    !flag.piece.here -> 4 to "a mountain fits, but only for somebody who gets up"
                    hypot(flag.at.x - now.foot.x, flag.at.z - now.foot.z) < Across.SHORTEST -> 5 to "nearer than ${Across.SHORTEST} m to the mountain they are on"
                    else -> { val s = f.refit(flag.piece, eye, asks)?.stand
                        if (s == null) 6 to "expedition 2 does not fit there" else if (hypot(s.foot.x - eye.x, s.foot.z - eye.z) > Camps.FAR + 0.05f) 7 to "fits, but a little out of reach" else if (hypot(s.foot.x - now.foot.x, s.foot.z - now.foot.z) < Across.SHORTEST - 0.1f) 5 to "nearer than ${Across.SHORTEST} m to the mountain they are on" else 8 to "no rope gets there" }
                }
                why.merge(text, 1, Int::plus); if (rank > best) { best = rank; said = text }
            }
            rooms.merge(said, 1, Int::plus)
        }
        println("from the chair, $ROOMS rooms: the second mountain goes to $goes; the first stands on furniture in $present"); println("  what stopped the nearest thing to a second piece, by room:"); for ((k, v) in rooms.entries.sortedByDescending { it.value }) println("    $v  $k")
        println("  the same, by piece:"); for ((k, v) in why.entries.sortedByDescending { it.value }) println("    $v  $k")
        val m = miss.sorted(); println("  too far to turn to, by how much: within 5 cm ${m.count { it < 0.05f }}, 10 cm ${m.count { it < 0.10f }}, 20 cm ${m.count { it < 0.20f }}, 40 cm ${m.count { it < 0.40f }}, of ${m.size}")
    }
    /** On foot and from the chair: where the second mountain goes, and how far beside the look on the summit its flag stands. */
    @Test fun theNextFlag_howFarBesideTheLook() {
        for (seated in listOf(false, true)) { val eye = P3(0f, if (seated) 1.15f else 1.65f, 0f); val asks = Camps.Asks(Levels.of(2)); val goes = sortedMapOf<String, Int>(); val off = ArrayList<Float>(); var missed = 0; var none = 0; var blocked = 0; var slowest = 0L
            for (i in 0 until ROOMS) { val (tris, _) = furnished(i); val f = Furniture(tris, emptyList(), eye); val flags = Flags(); flags.take(f)
                val now = Camps.suggest(Ground(tris, eye.x, eye.y, eye.z), eye, 0f, Camps.Asks(Levels.of(1))).stand; val coil = P3(now.foot.x + 0.02f, now.foot.y + 0.42f, now.foot.z - 0.03f); val look = coil - eye; val t0 = System.nanoTime()
                val w = Ways.pick(f, flags.all, coil, now.foot, null, eye, look, seated, asks); slowest = maxOf(slowest, System.nanoTime() - t0); goes.merge(if (w == null) "nowhere" else if (w.flag.piece.label == Label.Floor) "bare floor" else if (Ways.reaches(w.stand, eye)) "furniture in reach" else "furniture to walk to", 1, Int::plus)
                if (w == null || w.flag.piece.label == Label.Floor) { if (f.pieces.any { p -> hypot(p.flag.x - now.foot.x, p.flag.z - now.foot.z) in Across.SHORTEST..Across.LONGEST && Ways.way(f, Flag(0, p.flag, p), coil, now.foot, eye, asks) != null }) missed++; if (f.pieces.none { hypot(it.flag.x - now.foot.x, it.flag.z - now.foot.z) >= Across.SHORTEST }) none++ else blocked++ }
                if (w != null) off += Tour.angle(eye, look, P3(w.land.x, (w.land.y + w.end.y) / 2, w.land.z)) }
            off.sort(); println("${if (seated) "from the chair" else "on foot"}, $ROOMS rooms: $goes; furniture that fits passed over in $missed; without furniture: $none have no second piece 0.8 m off, in $blocked it takes no mountain or no rope; longest thought ${slowest / 1000000} ms; the flag is within 35 degrees of the look in ${off.count { it <= 35f }}, within 50 in ${off.count { it <= 50f }} of ${off.size}, in the middle %.0f".format(off[off.size / 2])) }
    }
    private companion object { val ROOMS = (System.getenv("ROOMS") ?: "200").toInt() }
}
