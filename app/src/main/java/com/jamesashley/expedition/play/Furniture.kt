package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Every number of the scan of the room and of the crossing (design/across-the-room.md, "Data"). Metres, seconds, degrees. */
object Across {
    // ---- The guided look round (Tour).
    /** It ends after the longest in any case; when enough places are found and the head has turned so many degrees, not before the soonest. */
    const val TOUR_LONGEST = 20f; const val TOUR_NOTHING = 8f; /** So long the six cheer after it, before the tent is there; a hand cuts it short. */ const val TOUR_CHEER = 1.2f; const val TOUR_SOONEST = 6f; const val TOUR_ENOUGH = 2; const val TOUR_ROUND = 90f
    /** First the lines run over the floor alone; between two flags; how near to the look a place must be (degrees) and for how long; after the last flag. */
    const val TOUR_FLOOR = 1.6f; const val TOUR_APART = 0.9f; const val TOUR_SEEN = 24f; const val TOUR_DWELL = 0.25f; const val TOUR_REST = 1.2f; /** So long after the last flag of all, though the head has not turned that far. */ const val TOUR_ALL = 1.5f
    // ---- The six lead the look (Lead). Angles in radians.
    /** They greet first; the raft goes at most so far ahead of the look, and stops so far short of the flag, which would stand behind it. */
    const val LEAD_FIRST = 1.7f; const val LEAD_HOP = 0.66f; const val LEAD_SHORT = 0.35f; /** How far to each side while the room is unknown. */ const val LEAD_SIDE = 1.30f
    /** The player has turned to it: so near to the look, for so many seconds. It waits so long for that, and comes back at once when it is so far off; then so long until the next try. */
    const val LEAD_FACED = 0.35f; const val LEAD_REST = 0.45f; const val LEAD_WAIT = 4f; const val LEAD_LOST = 1.15f; const val LEAD_BACK = 1.6f
    /** After a flag they cheer before they go on; for a hand that is so near to it, metres, it keeps still, so long at most. */
    const val LEAD_CHEER = 1.0f; const val LEAD_HAND = 0.22f; const val LEAD_HOLD = 4f
    // ---- The rope across the room (Ways, Crossing).
    /** Clear of real things; how high the rope ends over the new camp, by the flag's pole; how much it hangs through, of its length. */
    const val CLEAR = 0.10f; val POLES = floatArrayOf(0.25f, 0.40f, 0.60f); val SAGS = floatArrayOf(0.06f, 0.025f, 0f)
    /** Over an obstacle it runs across a peg on a small cloud, so high over the straight line. */
    val PEGS = floatArrayOf(0.15f, 0.30f, 0.50f, 0.75f)
    /** What it costs a place that it lies a degree beside the present look, metres. */
    const val ASIDE = 1f / 30f
    /** Over bare floor the mountain stands so far from the eye, the best first: as far as on a table, with all of it in view. And so much of its room may be taken by real things. */
    val FLOORS = floatArrayOf(1.05f, 0.95f); const val TAKEN = 0.06f
    /** A mountain whose foot lies less than this under the eye hides its snow and its ledges: such a place only if there is no other. */ const val UNDER = 0.35f
    /** Never out of the chair: the eye stays this low and this near to where it began. */
    const val LEFT = 0.50f
    /** Fingers this near take the rope's end or reach the flag; or the look within so many degrees of them. */
    const val TAKE = 0.12f; const val REACHED = 0.25f; const val LOOK = 9f; const val AIM = 12f; /** The same when only the head is known: the eyes run ahead of it by so much. */ const val AIM_HEAD = 18f; /** So far the rope and the six on it stay from the middle of the player's head. */ const val FACE = 0.35f
    /** The look may leave the flag so long before the fingers open; and a hand may be lost so long; and fingers must be open so long. */
    const val SLIP = 0.35f; const val GRACE = 0.5f; const val OPEN = 0.06f
    /** Seconds without a rope: the ghost hand shows it; the six throw it themselves. A rope in the hand is waited for, but not for ever. Nobody waits over 10 s for something new. */
    const val HELP = 7f; const val THROW = 14f; const val HELD = 14f
    /** The rope's flight, its way back when it is let go elsewhere; the six slide one after another, so fast; and the pause after the last. */
    const val FLIGHT = 0.45f; const val BACK = 0.35f; const val NEXT = 0.55f; const val SPEED = 1.3f; const val QUICKEST = 1.1f; const val SLOWEST = 2.8f; const val AFTER = 2.2f
    // ---- What can carry a mountain.
    /** The smallest top, and how much of it must be there. */
    const val WIDE = 0.30f; const val DEEP = 0.25f; const val THERE = 0.90f
    /** Heights over the floor. What is lower than [FLOOR] is the floor itself. */
    const val FLOOR = 0.12f; const val HIGHEST = 1.30f
    /** Between two places; and the shortest and longest crossing, level. */
    const val APART = 0.80f; const val SHORTEST = 0.80f; const val LONGEST = 4.0f
    /** How far round the player it looks. */
    const val FAR = 5.0f
    /** An eye lower than this over the floor sits; and the eye of somebody who stands. */
    const val SITS = 1.40f; const val STANDS = 1.60f
    /** A plane's label counts for a top this near to it in height, and with this share of the top inside the plane's outline. */
    const val SAME_HEIGHT = 0.10f; const val SHARED = 0.30f
}

/** What the headset calls a level surface. It has no word for a shelf. */
enum class Label { None, Table, Sofa, Bed, Cabinet, Chair, Appliance, Floor, Other }

/** A level plane the headset has found: its height, its outline (x and z pairs) and what it calls it. Free of the SDK. */
class Sheet(val y: Float, val rim: FloatArray, val label: Label)

/**
 * A piece of furniture that carries a mountain: the middle of its top ([x], [y], [z]), how high that is [over] the floor, its size ([wide] is the longer
 * side), its square metres, and what the headset calls it. [stand]: one mountain that fits on it, for an eye at [from]; [here]: from where the player
 * was when it was found, by turning alone; [above]: the top is too low for that eye, so the mountain stands on a cloud over it.
 */
class Piece(val label: Label, val x: Float, val y: Float, val z: Float, val over: Float, val wide: Float, val deep: Float, val area: Float,
            val stand: Stand, val from: P3, val here: Boolean, val above: Boolean, internal val spots: FloatArray) {
    /** Where its flag stands, and later the camp: on the real top; where that ends, in the middle of the mountain's foot. */
    val flag: P3 = Camps.mark(Furniture.ASKS, stand).let { m -> var on = false; for (i in 0 until spots.size / 2) if (hypot(spots[i * 2] - m.x, spots[i * 2 + 1] - m.z) < 0.10f) { on = true; break }; if (on) P3(m.x, y, m.z) else P3(stand.foot.x, y, stand.foot.z) }
    /** For the log of the headset: size, height, label, distance from [eye]. */
    fun said(eye: P3) = "$label %.2f x %.2f m, %.2f over the floor, %.2f m away%s%s".format(wide, deep, over, hypot(x - eye.x, z - eye.z), if (here) ", in reach by turning" else "", if (stand.on == Base.Rock) ", mountain on %.2f m of rock over it".format(stand.drop) else if (above) ", mountain on a cloud over it" else "")
}

/**
 * The furniture round a player whose eye is at [eye], from the room's triangles ([tris], nine floats each, the root's frame) and the planes' names. Pure
 * arithmetic; some hundred milliseconds, so off the main thread. A piece is in [pieces] only when [Camps] finds a mountain on it from the player's place or
 * from a free place beside it. Example: `Furniture(room.tris, sheets, eye).pieces.forEach { log(it.said(eye)) }`.
 */
class Furniture(private val tris: FloatArray, private val sheets: List<Sheet>, val eye: P3) {
    private val side = (2 * Across.FAR / CELL).toInt()
    private val heights = FloatArray(side * side * LAYERS); private val layers = ByteArray(side * side); private val part = IntArray(side * side * LAYERS) { -1 }
    private val vs = (2 * Across.FAR / VOX).toInt(); private val vh = ((UP + DOWN) / VOX).toInt(); private val solid = BooleanArray(vs * vs * vh)
    private val maps = ArrayList<Ground>()
    /** Which triangles come near which square of [BLOCK] metres, the outer squares with all that lies beyond: a map of two metres round a place need not go through a whole flat. */
    private val blocks = (2 * Across.FAR / BLOCK).toInt(); private val near = Array(blocks * blocks) { java.util.BitSet() }
    /** The floor's height in the root's frame. */
    val floor: Float
    /** Places for a mountain, at least [Across.APART] from each other: named ones first, then by size. */
    val pieces: List<Piece>
    /** Tops of the right size and height on which no mountain fits, for the log: crowded, or nobody can stand before them. */
    var refused = 0; private set

    init {
        for (o in 0..tris.size - 9 step 9) { sort(o); triangle(o) }
        floor = floorOf()
        val found = shapes().mapNotNull { s -> carry(s) ?: run { refused++; null } }
        val kept = ArrayList<Piece>()
        for (p in found.sortedByDescending { it.area + if (it.label == Label.None || it.label == Label.Other) 0f else 10f })
            if (kept.none { hypot(it.stand.foot.x - p.stand.foot.x, it.stand.foot.z - p.stand.foot.z) < Across.APART }) kept += p
        pieces = kept
    }

    /**
     * Bare floor round the player with room for a mountain on a cloud over it, all in reach by turning: only for a room whose furniture is not enough
     * (design: "tables, sofas, beds and shelves before bare floor"). Reckoned when first asked for, on the same thread as the rest.
     */
    val floors: List<Piece> by lazy {
        val out = ArrayList<Piece>()
        for (t in 0 until 12) for (d in Across.FLOORS) { val a = 2 * PI.toFloat() * t / 12; val x = eye.x - sin(a) * d; val z = eye.z - cos(a) * d
            if (out.any { hypot(it.x - x, it.z - z) < Across.APART } || pieces.any { it.here && hypot(it.stand.foot.x - x, it.stand.foot.z - z) < Across.APART }) continue
            val c = cellAt(x, z); if (c < 0 || node(c, floor, Across.FLOOR) < 0) continue
            val f = air(x, z, eye, ASKS) ?: continue
            if (pieces.any { it.here && hypot(it.stand.foot.x - f.stand.foot.x, it.stand.foot.z - f.stand.foot.z) < Across.APART }) continue
            out += Piece(Label.Floor, x, floor, z, 0f, Across.WIDE, Across.DEEP, Across.WIDE * Across.DEEP, f.stand, eye, true, true, floatArrayOf(x, z)) }
        out
    }
    /** What gets a flag: the furniture; and bare floor when there are fewer than [Across.TOUR_ENOUGH] pieces of it, also for who sits: they walk over, or have the mountain brought. */
    val offers: List<Piece> by lazy { if (pieces.size >= Across.TOUR_ENOUGH) pieces else pieces + floors.take(Across.TOUR_ENOUGH + 1) }

    /** The player sits, as far as the height of the eye tells. */
    val sits get() = eye.y - floor < Across.SITS
    /** The eye of a player at height [y] once they have walked over: whoever sits has got up. */
    fun stands(y: Float) = if (y - floor < Across.SITS) floor + Across.STANDS else y
    /** A mountain on a cloud over bare floor at [x], [z] for an eye at [e], facing it, or null: something stands in its room. */
    private fun air(x: Float, z: Float, e: P3, asks: Camps.Asks): Fit? {
        val s = Stand(P3(x, max(e.y - asks.under, floor + 0.05f), z), atan2(e.x - x, e.z - z), Base.Cloud); return if (open(s)) Fit(s, true) else null
    }
    /** Nothing real stands in the room of a mountain at [s]. */
    fun open(s: Stand): Boolean = filled(s, 4, 0.10f, 2, 0.12f, s.foot.y + 0.06f, s.foot.y + 0.57f) <= Across.TAKEN
    /** The share of a box over the foot of [s] that is solid: [i] steps of [u] to each side, [j] of [v] to the front and the back, from [low] to [high]. */
    private fun filled(s: Stand, i: Int, u: Float, j: Int, v: Float, low: Float, high: Float): Float {
        val c = cos(s.yaw); val n = sin(s.yaw); var all = 0; var hit = 0; var y = low
        while (y < high) { for (b in -j..j) for (a in -i..i) { val p = a * u; val r = b * v; all++; val q = vox(s.foot.x + c * p + n * r, y, s.foot.z - n * p + c * r); if (q >= 0 && solid[q]) hit++ }; y += 0.10f }
        return if (all == 0) 0f else hit.toFloat() / all
    }

    /**
     * The mountain of [s] with its foot at height [y] over the top that lies at about [top]: on a base of rock that stands on it, well inside its edges; on a cloud
     * where the top is too small for one or something stands there. Milliseconds; any thread.
     */
    fun raised(s: Stand, y: Float, top: Float): Stand {
        val cloud = Stand(P3(s.foot.x, y, s.foot.z), s.yaw, Base.Cloud); val c = cos(s.yaw); val n = sin(s.yaw)
        fun high(x: Float, z: Float, of: Float, tol: Float): Float { val q = cellAt(x, z); if (q < 0) return Float.NaN; val k = node(q, of, tol); return if (k < 0) Float.NaN else heights[k] }
        // The furniture is not flat: the height it has right here.
        val here = ArrayList<Float>(); for (i in -3..3) for (j in -3..3) high(s.foot.x + i * 0.05f, s.foot.z + j * 0.05f, top, BUMPS + STEP).let { if (!it.isNaN()) here += it }
        if (here.isEmpty()) return cloud; here.sort(); val at = here[here.size / 2]; val drop = y - at; if (drop < com.jamesashley.expedition.terrain.Plinth.LEAST) return cloud
        // Half a square of the grid is given away at each edge, so that the rock never stands out over the real one.
        fun on(x: Float, z: Float) = !high(x, z, at, RUG).isNaN()
        val e = CELL / 2; val rim = com.jamesashley.expedition.terrain.Tabletop.trace { u, v -> val x = s.foot.x + c * u + n * v; val z = s.foot.z - n * u + c * v; on(x - e, z - e) && on(x + e, z - e) && on(x - e, z + e) && on(x + e, z + e) }
        if (rim == null || !Lift.carries(rim) || filled(cloud, 2, 0.09f, 2, 0.07f, at + OVER_TOP, y - 0.02f) > Across.TAKEN) return cloud
        return Stand(cloud.foot, s.yaw, Base.Rock, drop, rim.rim)
    }

    // ---- The room as two grids: level surfaces, and what is solid.

    private fun block(d: Float) = ((d + Across.FAR) / BLOCK).toInt().coerceIn(0, blocks - 1)
    private fun sort(o: Int) {
        val i0 = block(min(tris[o], min(tris[o + 3], tris[o + 6])) - eye.x); val i1 = block(max(tris[o], max(tris[o + 3], tris[o + 6])) - eye.x)
        val j0 = block(min(tris[o + 2], min(tris[o + 5], tris[o + 8])) - eye.z); val j1 = block(max(tris[o + 2], max(tris[o + 5], tris[o + 8])) - eye.z)
        for (j in j0..j1) for (i in i0..i1) near[j * blocks + i].set(o / 9)
    }
    /** The triangles that a [Ground] at [x], [z] looks at, and some more, in their order. */
    private fun around(x: Float, z: Float): FloatArray {
        val r = Ground.R + 0.01f; val all = java.util.BitSet(tris.size / 9); for (j in block(z - r - eye.z)..block(z + r - eye.z)) for (i in block(x - r - eye.x)..block(x + r - eye.x)) all.or(near[j * blocks + i])
        val out = FloatArray(all.cardinality() * 9); var n = 0; var t = all.nextSetBit(0); while (t >= 0) { System.arraycopy(tris, t * 9, out, n, 9); n += 9; t = all.nextSetBit(t + 1) }; return out
    }

    private fun triangle(o: Int) {
        val ax = tris[o]; val ay = tris[o + 1]; val az = tris[o + 2]; val bx = tris[o + 3]; val by = tris[o + 4]; val bz = tris[o + 5]; val cx = tris[o + 6]; val cy = tris[o + 7]; val cz = tris[o + 8]
        val x0 = min(ax, min(bx, cx)); val x1 = max(ax, max(bx, cx)); if (x1 < eye.x - Across.FAR || x0 > eye.x + Across.FAR) return
        val z0 = min(az, min(bz, cz)); val z1 = max(az, max(bz, cz)); if (z1 < eye.z - Across.FAR || z0 > eye.z + Across.FAR) return
        val y0 = min(ay, min(by, cy)); val y1 = max(ay, max(by, cy)); if (y1 < eye.y - DOWN || y0 > eye.y + UP) return
        val ux = bx - ax; val uy = by - ay; val uz = bz - az; val wx = cx - ax; val wy = cy - ay; val wz = cz - az
        val nx = uy * wz - uz * wy; val ny = uz * wx - ux * wz; val nz = ux * wy - uy * wx; val l = sqrt(nx * nx + ny * ny + nz * nz); if (!(l > 1e-9f)) return
        if (abs(ny) / l > Ground.LEVEL) {
            val i0 = col(x0 - eye.x).coerceIn(0, side - 1); val i1 = col(x1 - eye.x).coerceIn(0, side - 1); val j0 = col(z0 - eye.z).coerceIn(0, side - 1); val j1 = col(z1 - eye.z).coerceIn(0, side - 1); val area = ux * wz - uz * wx
            for (j in j0..j1) for (i in i0..i1) {
                val x = midX(i); val z = midZ(j); val a = ((x - ax) * wz - (z - az) * wx) / area; val b = (ux * (z - az) - uz * (x - ax)) / area
                if (a >= -EDGE && b >= -EDGE && a + b <= 1f + EDGE) put(j * side + i, (ay + a * uy + b * wy).coerceIn(y0, y1))
            }
        }
        val long = sqrt(max(ux * ux + uy * uy + uz * uz, max(wx * wx + wy * wy + wz * wz, (cx - bx) * (cx - bx) + (cy - by) * (cy - by) + (cz - bz) * (cz - bz))))
        val s = ceil(long / (VOX * 0.8f)).toInt().coerceIn(1, 400)
        if (s == 1) { val i = vox(ax, ay, az); if (i >= 0) solid[i] = true; val j = vox(bx, by, bz); if (j >= 0) solid[j] = true; val k = vox(cx, cy, cz); if (k >= 0) solid[k] = true; return }
        for (i in 0..s) for (j in 0..s - i) { val p = i.toFloat() / s; val q = j.toFloat() / s; val c = vox(ax + ux * p + wx * q, ay + uy * p + wy * q, az + uz * p + wz * q); if (c >= 0) solid[c] = true }
    }
    private fun col(d: Float) = ((d + Across.FAR) / CELL).toInt()
    private fun midX(i: Int) = eye.x - Across.FAR + (i + 0.5f) * CELL
    private fun midZ(j: Int) = eye.z - Across.FAR + (j + 0.5f) * CELL
    private fun put(c: Int, y: Float) {
        val n = layers[c].toInt(); val o = c * LAYERS
        for (k in 0 until n) if (abs(heights[o + k] - y) < Ground.SAME) { if (y > heights[o + k]) heights[o + k] = y; return }
        if (n < LAYERS) { heights[o + n] = y; layers[c] = (n + 1).toByte() }
    }
    private fun vox(x: Float, y: Float, z: Float): Int {
        val i = kotlin.math.floor((x - eye.x + Across.FAR) / VOX).toInt(); val j = kotlin.math.floor((z - eye.z + Across.FAR) / VOX).toInt(); val k = kotlin.math.floor((y - eye.y + DOWN) / VOX).toInt()
        return if (i !in 0 until vs || j !in 0 until vs || k !in 0 until vh) -1 else (k * vs + j) * vs + i
    }

    /** Nothing real within [r] of this point, as far as the scan knows. */
    fun clear(x: Float, y: Float, z: Float, r: Float): Boolean {
        val n = ceil(r / VOX).toInt()
        val i0 = kotlin.math.floor((x - eye.x + Across.FAR) / VOX).toInt(); val j0 = kotlin.math.floor((z - eye.z + Across.FAR) / VOX).toInt(); val k0 = kotlin.math.floor((y - eye.y + DOWN) / VOX).toInt()
        for (k in k0 - n..k0 + n) for (j in j0 - n..j0 + n) for (i in i0 - n..i0 + n) {
            if (i !in 0 until vs || j !in 0 until vs || k !in 0 until vh || !solid[(k * vs + j) * vs + i]) continue
            // To the nearest corner of that cell: rather a little too careful.
            fun off(v: Float, o: Float, q: Int): Float { val lo = o + q * VOX; return if (v < lo) lo - v else if (v > lo + VOX) v - lo - VOX else 0f }
            val dx = off(x, eye.x - Across.FAR, i); val dy = off(y, eye.y - DOWN, k); val dz = off(z, eye.z - Across.FAR, j)
            if (dx * dx + dy * dy + dz * dz < r * r) return false
        }
        return true
    }
    /** The same for the whole straight line from [a] to [b]. */
    fun clear(a: P3, b: P3, r: Float): Boolean { val n = ceil(a.to(b) / (VOX * 0.6f)).toInt().coerceAtLeast(1); for (i in 0..n) { val t = i.toFloat() / n; if (!clear(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, r)) return false }; return true }

    /** The floor: what the headset names so, else the lowest height with a good part of the level surface under the eye. Never the storey below. */
    private fun floorOf(): Float {
        sheets.filter { it.label == Label.Floor && eye.y - it.y in LEAST_EYE..DOWN }.maxByOrNull { areaOf(it.rim) }?.let { return it.y }
        val bins = IntArray((DOWN / 0.05f).toInt() + 1)
        for (c in layers.indices) for (k in 0 until layers[c]) { val d = eye.y - heights[c * LAYERS + k]; if (d in LEAST_EYE..DOWN) bins[(d / 0.05f).toInt()]++ }
        val most = bins.maxOrNull() ?: 0; if (most == 0) return eye.y - Across.STANDS
        val b = bins.indices.last { bins[it] * 4 >= most }; var sum = 0f; var n = 0
        for (c in layers.indices) for (k in 0 until layers[c]) { val h = heights[c * LAYERS + k]; if (abs(eye.y - h - (b + 0.5f) * 0.05f) < 0.05f) { sum += h; n++ } }
        return if (n > 0) sum / n else eye.y - (b + 0.5f) * 0.05f
    }
    private fun areaOf(q: FloatArray): Float { var a = 0f; val n = q.size / 2; for (i in 0 until n) { val j = (i + 1) % n; a += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1] }; return abs(a) / 2 }

    // ---- One top after another.

    /** A top: its cells (node numbers), its height, and the middles of the places where [Across.WIDE] x [Across.DEEP] of it are there. */
    private class Shape(val id: Int, val nodes: IntArray, val y: Float, val spots: FloatArray, val label: Label)

    private fun shapes(): List<Shape> {
        // The flattest first: a top is begun in its middle and not on a slope at its edge.
        val order = ArrayList<Int>(); val flat = IntArray(part.size)
        for (j in 1 until side - 1) for (i in 1 until side - 1) for (k in 0 until layers[j * side + i]) {
            val q = (j * side + i) * LAYERS + k; val h = heights[q]; if (h - floor !in Across.FLOOR..Across.HIGHEST) continue
            var n = 0; for (dj in -1..1) for (di in -1..1) if (node((j + dj) * side + i + di, h, 0.015f) >= 0) n++
            flat[q] = n; order += q
        }
        // By a number from 9 down to 0, equal ones as they came.
        val sorted = ArrayList<Int>(order.size); for (f in 9 downTo 0) for (q in order) if (flat[q] == f) sorted += q
        val out = ArrayList<Shape>(); var stack = IntArray(1024); var id = 0
        for (q in sorted) {
            if (part[q] >= 0) continue
            val first = heights[q]; var top = 0; val own = ArrayList<Int>(); part[q] = id; stack[top++] = q
            while (top > 0) {
                val n = stack[--top]; own += n; val c = n / LAYERS; val h = heights[n]; val i = c % side; val j = c / side
                for (d in 0..3) {
                    val i1 = i + DI[d]; val j1 = j + DJ[d]; if (i1 !in 0 until side || j1 !in 0 until side) continue
                    val m = node(j1 * side + i1, h, STEP); if (m < 0 || part[m] >= 0 || abs(heights[m] - first) > BUMPS) continue
                    part[m] = id; if (top == stack.size) stack = stack.copyOf(top * 2); stack[top++] = m
                }
            }
            if (own.size * CELL * CELL >= Across.WIDE * Across.DEEP * 0.8f) {
                val nodes = own.toIntArray(); val y = own.map { heights[it] }.sorted()[own.size / 2]; val spots = spots(id, nodes)
                if (spots.isNotEmpty()) out += Shape(id, nodes, y, spots, label(nodes, y))
            }
            id++
        }
        return out
    }
    /** The surface in cell [c] nearest to [h] and within [tol] of it, or -1. */
    private fun node(c: Int, h: Float, tol: Float): Int { var best = -1; var near = tol; for (k in 0 until layers[c]) { val d = abs(heights[c * LAYERS + k] - h); if (d <= near) { near = d; best = c * LAYERS + k } }; return best }
    private fun of(id: Int, x: Float, z: Float): Boolean {
        val i = col(x - eye.x); val j = col(z - eye.z); if (i !in 0 until side || j !in 0 until side || x < eye.x - Across.FAR || z < eye.z - Across.FAR) return false
        val c = j * side + i; for (k in 0 until layers[c]) if (part[c * LAYERS + k] == id) return true; return false
    }

    private fun spots(id: Int, nodes: IntArray): FloatArray {
        val out = ArrayList<Float>(); val whole = inner(id, nodes)
        for (n in nodes) { val c = n / LAYERS; val x = midX(c % side); val z = midZ(c / side)
            // Well inside all of it is there, however it is turned.
            var ok = c in whole; var t = 0
            while (!ok && t < TURNS) { val a = PI.toFloat() * t / TURNS; val s = sin(a); val co = cos(a); var there = 0
                for (j in 0..5) for (i in 0..6) { val u = (i / 6f - 0.5f) * Across.WIDE; val v = (j / 5f - 0.5f) * Across.DEEP; if (of(id, x + co * u + s * v, z - s * u + co * v)) there++ }
                ok = there >= 42 * Across.THERE; t++ }
            if (ok) { out += x; out += z } }
        return out.toFloatArray()
    }

    /** The cells of top [id] with nothing but top round them, further than half of a mountain's foot reaches. */
    private fun inner(id: Int, nodes: IntArray): Set<Int> {
        val n = ceil(hypot(Across.WIDE, Across.DEEP) / 2 / CELL).toInt() + 1; if (nodes.size < (2 * n + 1) * (2 * n + 1)) return emptySet()
        val on = java.util.BitSet(side * side); for (q in nodes) on.set(q / LAYERS)
        // First along the rows, then down the columns.
        val row = java.util.BitSet(side * side); var c = on.nextSetBit(0)
        while (c >= 0) { val i = c % side; if (i >= n && i < side - n && on.nextClearBit(c - n) > c + n) row.set(c); c = on.nextSetBit(c + 1) }
        val out = HashSet<Int>(); c = row.nextSetBit(0)
        while (c >= 0) { val j = c / side; if (j >= n && j < side - n && (-n..n).all { row.get(c + it * side) }) out += c; c = row.nextSetBit(c + 1) }
        return out
    }

    /** What the headset calls this top: the plane that shares most of it. */
    private fun label(nodes: IntArray, y: Float): Label {
        var best = Label.None; var most = Across.SHARED
        for (s in sheets) { if (s.label == Label.None || s.label == Label.Floor || abs(s.y - y) > Across.SAME_HEIGHT) continue
            var n = 0; for (q in nodes) { val c = q / LAYERS; if (inside(s.rim, midX(c % side), midZ(c / side))) n++ }
            val share = n.toFloat() / nodes.size; if (share > most) { most = share; best = s.label } }
        return best
    }
    private fun inside(q: FloatArray, x: Float, z: Float): Boolean { var r = false; val n = q.size / 2; var j = n - 1
        for (i in 0 until n) { if ((q[i * 2 + 1] > z) != (q[j * 2 + 1] > z) && x < (q[j * 2] - q[i * 2]) * (z - q[i * 2 + 1]) / (q[j * 2 + 1] - q[i * 2 + 1]) + q[i * 2]) r = !r; j = i }; return r }

    // ---- Does a mountain stand there?

    private fun carry(s: Shape): Piece? {
        // As long and as wide as the narrowest box round it, whichever way that is turned.
        var wide = 0f; var deep = 9f; var cx = 0f; var cz = 0f
        for (t in 0 until TURNS) { val a = PI.toFloat() * t / TURNS; val co = cos(a); val si = sin(a); var u0 = 99f; var u1 = -99f; var v0 = 99f; var v1 = -99f
            for (n in s.nodes) { val c = n / LAYERS; val x = midX(c % side); val z = midZ(c / side); val u = co * x - si * z; val v = si * x + co * z; u0 = min(u0, u); u1 = max(u1, u); v0 = min(v0, v); v1 = max(v1, v) }
            if (min(u1 - u0, v1 - v0) + CELL < deep) { deep = min(u1 - u0, v1 - v0) + CELL; wide = max(u1 - u0, v1 - v0) + CELL; val u = (u0 + u1) / 2; val v = (v0 + v1) / 2; cx = co * u + si * v; cz = -si * u + co * v } }
        fun piece(f: Fit, from: P3, here: Boolean) = Piece(s.label, cx, s.y, cz, s.y - floor, wide, deep, s.nodes.size * CELL * CELL, f.stand, from, here, f.above, s.spots)
        val asks = ASKS
        // From where the player is, else from the nearest free place beside it; sitting down or standing up may be what it takes.
        val near = nearest(s.spots, eye.x, eye.z); if (near < REACH) fit(s.spots, s.y, eye, asks)?.let { return piece(it, eye, true) }
        val eyes = if (eye.y - floor < Across.SITS) floatArrayOf(eye.y, floor + Across.STANDS) else floatArrayOf(eye.y)
        for (above in if (eyes.any { it - s.y <= Camps.LOW_HAND }) booleanArrayOf(false) else booleanArrayOf(true)) for (e in places(s.spots)) for (h in eyes) {
            val at = P3(e.x, h, e.z); fit(s.spots, s.y, at, asks, above)?.let { return piece(it, at, false) }
        }
        return null
    }

    /** Free places to stand before a top with these [spots], the nearest to the player first. */
    fun places(spots: FloatArray): List<P3> {
        val out = ArrayList<P3>(); val n = spots.size / 2; val step = max(1, n / 12)
        for (i in 0 until n step step) for (d in 0 until 16) { val a = 2 * PI.toFloat() * d / 16; val x = spots[i * 2] + sin(a) * Camps.WELL; val z = spots[i * 2 + 1] + cos(a) * Camps.WELL
            if (out.any { abs(it.x - x) + abs(it.z - z) < 0.15f } || !free(x, z)) continue; out += P3(x, 0f, z) }
        out.sortBy { hypot(it.x - eye.x, it.z - eye.z) }
        return if (out.size > WAYS) out.subList(0, WAYS) else out
    }
    /** Somebody can stand here: on the floor, not in a thing, and not behind the player's walls. */
    private fun free(x: Float, z: Float): Boolean {
        if (hypot(x - eye.x, z - eye.z) > Across.LONGEST + Camps.FAR) return false
        var under = false; for (d in 0..4) { val c = cellAt(x + DX[d] * 0.15f, z + DZ[d] * 0.15f); if (c >= 0 && node(c, floor, Across.FLOOR) >= 0) under = true }
        if (!under) return false
        var y = floor + 0.35f; while (y < floor + 1.7f) { if (!clear(x, y, z, BODY)) return false; y += 0.2f }
        return clear(P3(eye.x, floor + OVER_ALL, eye.z), P3(x, floor + OVER_ALL, z), 0.02f)
    }
    private fun cellAt(x: Float, z: Float): Int { val i = col(x - eye.x); val j = col(z - eye.z); return if (i !in 0 until side || j !in 0 until side) -1 else j * side + i }
    private fun nearest(spots: FloatArray, x: Float, z: Float): Float { var m = 99f; for (i in 0 until spots.size / 2) m = min(m, hypot(spots[i * 2] - x, spots[i * 2 + 1] - z)); return m }

    /** A mountain on a top; [above]: lifted over it, on rock or on a cloud. */
    class Fit(val stand: Stand, val above: Boolean)

    /** The room round a top as [Camps] asks for it, made once for each top and height of the eye: it takes longer than all that is asked of it. A long top is looked at from where the eye is. */
    private fun ground(spots: FloatArray, e: P3, wide: Boolean): Ground {
        var x0 = 99f; var x1 = -99f; var z0 = 99f; var z1 = -99f; for (i in 0 until spots.size / 2) { x0 = min(x0, spots[i * 2]); x1 = max(x1, spots[i * 2]); z0 = min(z0, spots[i * 2 + 1]); z1 = max(z1, spots[i * 2 + 1]) }
        val long = wide || max(x1 - x0, z1 - z0) > 1.8f; val x = if (long) e.x else (x0 + x1) / 2; val z = if (long) e.z else (z0 + z1) / 2
        maps.firstOrNull { abs(it.ey - e.y) < 0.02f && hypot(it.ex - x, it.ez - z) < (if (long) 0.6f else 0.01f) }?.let { return it }
        if (maps.size > 2) maps.removeAt(0); return Ground(around(x, z), x, e.y, z).also { maps += it }
    }
    /** Lets go of the maps: they are some megabytes, and nothing asks them while a mountain is climbed. */
    fun rest() = maps.clear()
    /** Another board close over the foot of a mountain at [s]: a shelf's, which is too thin to be noticed as filling its room. */
    private fun roofed(s: Stand): Boolean { val c = cos(s.yaw); val n = sin(s.yaw); var hit = 0
        for (i in -4..4) for (j in -3..3) { val a = i * 0.09f; val b = j * 0.07f; val q = cellAt(s.foot.x + c * a + n * b, s.foot.z - n * a + c * b); if (q < 0) continue
            for (k in 0 until layers[q]) if (heights[q * LAYERS + k] - s.foot.y in 0.10f..ROOM) { hit++; break } }
        return hit > 63 * ROOFED }

    /**
     * A mountain that asks for [asks] on [p]'s top, for the eye at [e], or null. When the top is lower under the eye than an arm goes, [above] is tried: a base of
     * rock lifts it, or a cloud. Off the main thread; one thread at a time.
     */
    fun fit(p: Piece, e: P3, asks: Any? = null): Fit? { val a = asks as? Camps.Asks ?: ASKS; return fit(p.spots, p.y, e, a) ?: if (e.y - p.y > Camps.LOW_HAND) fit(p.spots, p.y, e, a, true) else null }

    /**
     * The mountain on [p] for a player who is at [now] when the rope is tied: from there if they are near enough, else for the free place before it that is
     * nearest to them, where they will come to and stand. Null: nothing fits any more. [turning]: only from where they are. [stopped]: nobody waits for it any more.
     */
    fun refit(p: Piece, now: P3, asks: Any? = null, turning: Boolean = false, stopped: () -> Boolean = { false }): Fit? {
        val a = asks as? Camps.Asks ?: ASKS; val off = nearest(p.spots, now.x, now.z)
        if (stopped()) return null
        if (p.label == Label.Floor) return if (off in Across.FLOORS.last() - 0.15f..REACH) air(p.x, p.z, now, a) else null
        if (off < REACH) fit(p, now, a)?.let { return it }
        if (turning) return null
        for (e in places(p.spots).sortedBy { hypot(it.x - now.x, it.z - now.z) }) if (stopped()) return null else fit(p, P3(e.x, stands(now.y), e.z), a)?.let { return it }
        return fit(p, p.from, a)
    }

    /** [p] may be in reach of [now] by turning: otherwise nobody need ask. */
    internal fun near(p: Piece, now: P3) = nearest(p.spots, now.x, now.z) < REACH

    private fun fit(spots: FloatArray, y: Float, e: P3, asks: Camps.Asks, above: Boolean = false, wideMap: Boolean = false): Fit? {
        if (!above && e.y - y !in Camps.HIGH..Camps.LOW_HAND) return null
        val g = ground(spots, e, wideMap); val n = spots.size / 2; var best: Camps.Pick? = null; val tried = ArrayList<Int>()
        // The spots at the best distance from this eye, not two next to each other.
        repeat(TRIES) {
            var pick = -1; var least = 0.42f
            for (i in 0 until n) { val o = abs(hypot(spots[i * 2] - e.x, spots[i * 2 + 1] - e.z) - Camps.WELL); if (o < least && tried.none { abs(spots[it * 2] - spots[i * 2]) + abs(spots[it * 2 + 1] - spots[i * 2 + 1]) < 0.17f }) { least = o; pick = i } }
            if (pick < 0) return@repeat
            tried += pick; val x = spots[pick * 2]; val z = spots[pick * 2 + 1]; val yaw = atan2(e.x - x, e.z - z)
            val m = Camps.mark(asks, Stand(P3(x, if (above) e.y - asks.under else y, z), yaw, if (above) Base.Cloud else Base.Top))
            val c = Camps.near(g, e, P3(m.x, m.y + 0.06f, m.z), !above, null, asks) ?: return@repeat; val s = c.stand
            val on = if (above) s.on == Base.Cloud && c.cost < DEAR && s.foot.y > y + 0.05f else s.on == Base.Top && abs(s.foot.y - y) < BUMPS
            if (on && nearest(spots, s.foot.x, s.foot.z) < BESIDE && !roofed(s) && (best == null || c.cost < best!!.cost)) best = c
        }
        return best?.let { Fit(if (above) raised(it.stand, it.stand.foot.y, y) else it.stand, above) }
    }

    internal companion object {
        /** The grid of level surfaces and of what is solid; how far that reaches under and over the eye. */
        private const val BLOCK = 1f; private const val CELL = 0.05f; private const val LAYERS = 6; private const val VOX = 0.08f; private const val DOWN = 2.1f; private const val UP = 1.1f; private const val EDGE = 1e-3f
        /** No eye is nearer to the floor than this. */
        private const val LEAST_EYE = 0.60f
        /** From one cell to the next, and over the whole of a top: a sofa is not flat. */
        private const val STEP = 0.03f; private const val BUMPS = 0.07f
        private const val TURNS = 12
        /** So uneven may a top be under a base of rock; and so far over it a thing begins that is in the way of one. */
        private const val RUG = 0.045f; private const val OVER_TOP = 0.14f
        /** Places to stand that are tried for a top, spots on it for each, and how far the foot may be from them. */
        private const val WAYS = 12; private const val TRIES = 3; private const val BESIDE = 0.12f
        /** How high a mountain's room is, and how much of it may lie under another board. */
        private const val ROOM = 0.60f; private const val ROOFED = 0.20f
        /** A cloud that costs more stands in something. */
        private const val DEAR = 5f
        /** Further than this from the eye no mountain is climbed without getting up. */
        private const val REACH = 1.12f
        /** Half as wide as a player; and higher over the floor than furniture is, for asking whether a wall lies between. */
        private const val BODY = 0.17f; private const val OVER_ALL = 1.95f
        private val DI = intArrayOf(1, -1, 0, 0); private val DJ = intArrayOf(0, 0, 1, -1); private val DX = floatArrayOf(0f, 1f, -1f, 0f, 0f); private val DZ = floatArrayOf(0f, 0f, 0f, 1f, -1f)
        /** Asked for before it is known which expedition comes: the second, the first that is climbed after a crossing. */
        val ASKS by lazy { Camps.Asks(Levels.of(2)) }
    }
}
