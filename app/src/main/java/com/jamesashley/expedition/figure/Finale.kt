package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The thing they found, while the summit's scene has moved it: metres in the root's frame, [y] at its foot, [yaw] as everywhere, [size] times as big as it
 * lies on the ledge. Whoever draws it (view/) puts it there as long as [on]; else it is at its usual spot, [Finale.FIND_U], [Finale.FIND_V].
 */
class Held { var on = false; internal set; var x = 0f; internal set; var y = 0f; internal set; var z = 0f; internal set; var yaw = 0f; internal set; var size = 1f; internal set }

/**
 * One little scene on the summit, after the cheer: 1..8 the expeditions', by what was found there, [RING], [TOSS], [HURRAH] a free climb's. Decides who walks
 * where, plays which part of [Rites] and which way they face, and where the find is. All parts share one clock, which starts when the last of
 * them has got to their place. Made once a result; [step] allocates nothing. Main thread only.
 *
 * Places are kept as millimetres on the ledge: u to the right as one looks at it, v out from the rock, as view/ has them. But they are chosen
 * for the player: a summit is at about the height of the eyes and may look aside, so all stand in a row across the view ([row]), not
 * behind each other, and nobody before what they look at. ([ox], [oy], [oz]) is the ledge's middle and [yaw] the way it looks out, or the
 * palm's; [there]: who is up there; [atX], [atZ]: where they stand, metres; the player's eye is over ([ex], [ez]).
 */
internal class Finale(val scene: Int, private val there: BooleanArray, private var ox: Float, private var oy: Float, private var oz: Float, private val yaw: Float, atX: FloatArray, atZ: FloatArray, ex: Float, ez: Float) {
    val deed = arrayOfNulls<Deed>(N); val role = IntArray(N)
    /** The parts' common clock, s; below 0 they are on their way. */
    var t = 0f; private set
    /** How far each is from where the rules have them, metres; walked on the way; which way they face; where their part's object lies. */
    val offX = FloatArray(N); val offZ = FloatArray(N); val walked = FloatArray(N); val faceX = FloatArray(N); val faceZ = FloatArray(N); val aimX = FloatArray(N); val aimZ = FloatArray(N)
    val held = Held(); /** The same place for whoever looks at it; a new one only when it has moved. */ var sight: P3? = null; private set
    /** Seconds since all of it was played or broken off, 0 before. */
    var over = 0f; private set
    /** Broken off: nobody plays any more, all stay where they got to. */
    var broken = false; private set

    private val fromU = FloatArray(N); private val fromV = FloatArray(N); private val u = FloatArray(N); private val v = FloatArray(N); private val toU = FloatArray(N); private val toV = FloatArray(N); private val need = FloatArray(N)
    private val aimU = FloatArray(N) { FIND_U }; private val aimV = FloatArray(N) { FIND_V }; /** 1 looks at it .. 0 at the player; from [turn] on at the player. */ private val mix = FloatArray(N); private val turn = FloatArray(N) { 99f }
    private val free = there.copyOf(N); private var walk = 0f; private val long: Float; private var clock = 0f
    private val s = sin(yaw); private val c = cos(yaw)
    /** Where the find goes: at [keyT] on its way to [keyWho]'s hands ([keyHow]), or, -1, down to the ledge at that one's feet. */
    private val keyT = FloatArray(6); private val keyWho = IntArray(6); private val keyHow = IntArray(6); private val keyFeet = IntArray(6); private var keys = 0
    private val a = FloatArray(4); private val b = FloatArray(4); private val hand = FloatArray(6); private var last = -1

    // Toward the player on the ledge; the find and half the ledge's width as the player sees them: a to the right, d nearer.
    private val tu: Float; private val tv: Float; private val findA: Float; private val findD: Float; private val half: Float

    /** Whoever leads: if they are called away the scene is over. */
    val lead: Int
    /** No more cheering after it. */
    val quiet get() = scene == 4 || scene == 6 || scene == 8
    /** Nobody beams any more. */
    val sad get() = scene == 4 || scene == 6

    init {
        val px = ex - ox; val pz = ez - oz; val l = sqrt(px * px + pz * pz).coerceAtLeast(1e-3f); tu = (px * c - pz * s) / l; tv = (px * s + pz * c) / l
        findA = FIND_U * tv - FIND_V * tu; findD = FIND_U * tu + FIND_V * tv; half = 1f / sqrt(tv * tv / (WIDE * WIDE) + tu * tu / (DEEP * DEEP))
        for (i in 0 until N) if (free[i]) { val x = atX[i] - ox; val z = atZ[i] - oz; fromU[i] = (x * c - z * s) * 1000f; fromV[i] = (x * s + z * c) * 1000f; toU[i] = fromU[i]; toV[i] = fromV[i] }
        lead = cast(); if (scene in 1..7) spread()
        var most = 0.05f; for (i in 0 until N) if (there[i]) { val x = toU[i] - fromU[i]; val z = toV[i] - fromV[i]; need[i] = max(0.05f, sqrt(x * x + z * z) / PACE); most = max(most, need[i]); u[i] = fromU[i]; v[i] = fromV[i] }
        walk = most; t = -walk; var end = 0f; for (i in 0 until N) deed[i]?.let { end = max(end, it.long) }; long = end
    }

    /** [id], or if they are not there or have a part whoever is left; -1 for nobody. */
    private fun pick(id: Int): Int { if (free[id]) { free[id] = false; return id }; for (i in 0 until N) if (free[i]) { free[i] = false; return i }; return -1 }
    private fun part(i: Int, x: Float, z: Float, d: Deed, n: Int, look: Float, until: Float = 99f, au: Float = FIND_U, av: Float = FIND_V): Int {
        if (i < 0) return i; toU[i] = x; toV[i] = z; deed[i] = d; role[i] = n; mix[i] = look; turn[i] = until; aimU[i] = au; aimV[i] = av; return i
    }
    private fun key(at: Float, who: Int, how: Int) { if (who < 0) return; keyT[keys] = at; keyHow[keys] = how; keyWho[keys] = if (how == DOWN) -1 else who; keyFeet[keys] = who; keys++ }

    /** The same for a place as the player sees it; kept on the ledge and off the pole. */
    private fun seen(i: Int, a: Float, d: Float, part: Deed, n: Int, look: Float, until: Float = 99f): Int {
        var x = a * tv + d * tu; var z = -a * tu + d * tv; val far = sqrt(x * x / (WIDE * WIDE) + z * z / (DEEP * DEEP)); if (far > 1f) { x /= far; z /= far }
        z = max(z, -24f); if (x * x < 81f && z < -16f) z = -16f
        return part(i, x, z, part, n, look, until)
    }
    /** Everyone left over, in a row to both sides of what goes on between [lo] and [hi], each on the side they are on already; the small ones a step before the others. */
    private fun row(lo: Float, hi: Float, d: Deed, look: Float, until: Float = 99f) {
        val order = (0 until N).filter { free[it] }.sortedBy { fromU[it] * tv - fromV[it] * tu }; val n = order.size; if (n == 0) return
        val left = max(1f, lo + half); val right = max(0f, half - hi); val r = (n * right / (left + right) + 0.4f).toInt().coerceIn(0, n); val l = n - r
        for ((k, i) in order.withIndex()) { free[i] = false; val out = if (k < l) l - 1 - k else k - l; val apart = if (k < l) left / l else right / r; val small = i == Figure.DOT || i == Figure.EVAN
            seen(i, if (k < l) lo - apart * (out + 0.5f) else hi + apart * (out + 0.5f), if (small || k >= l && kotlin.math.abs(hi + apart * (out + 0.5f) - findA) < 14f) 13f else if (apart < 17f && out % 2 == 1) -8f else 1f, d, out + (if (k < l) 0 else 1), look, until) }
    }

    /** Where the ledge is narrow for the player's eye the places crowd at its rim: they push each other apart; the lead stays, and so does a fire. */
    private fun spread() {
        repeat(24) {
            for (i in 0 until N) if (there[i]) {
                for (o in 0 until N) if (there[o] && o != i) push(i, toU[o], toV[o], APART, if (i == lead) 0f else if (o == lead) 1f else 0.5f)
                if (i != lead && (scene == 2 || scene == 6 || scene == 7)) push(i, FIND_U, FIND_V, 20f, 1f)
                if (i != lead) { val far = sqrt(toU[i] * toU[i] / (WIDE * WIDE) + toV[i] * toV[i] / (DEEP * DEEP)); if (far > 1f) { toU[i] /= far; toV[i] /= far }; toV[i] = max(toV[i], -26f) }
            }
        }
    }
    private fun push(i: Int, x: Float, z: Float, least: Float, part: Float) {
        val dx = toU[i] - x; val dz = toV[i] - z; val d = sqrt(dx * dx + dz * dz); if (d >= least || part == 0f) return
        val k = (least - d) * part; if (d < 0.5f) toU[i] += k * (if (i % 2 == 0) 1f else -1f) else { toU[i] += dx / d * k; toV[i] += dz / d * k }
    }

    private fun cast(): Int {
        val ada = Figure.ADA; val bram = Figure.BRAM; val cora = Figure.CORA; val dot = Figure.DOT; val evan = Figure.EVAN; val fitz = Figure.FITZ; val hob = Figure.HOB
        // Beside the find, toward the middle of the ledge.
        val side = if (findA >= 0f) -1f else 1f; val by = findA + side * 18f; val near = findD + 7f;  val lo = minOf(by - 10f, findA - 11f); val hi = max(by + 10f, findA + 11f)
        when (scene) {
            1 -> { val l = seen(pick(cora), by, near, Deed.Fetch, 0, 1f, 0.8f); key(0.35f, l, RIGHT); key(3.75f, l, DOWN); row(lo, hi, Deed.Marvel, 0.25f, 1.7f); return l }
            2 -> { val l = seen(pick(dot), by, findD + 2f, Deed.Touch, 0, 0.75f, 1.2f); row(lo + 2f, hi + 2f, Deed.Round, 0.36f); return l }
            3 -> { val l = seen(pick(cora), by, near, Deed.Pair, 1, 1f, 0.8f); seen(pick(ada), by + side * 20f, near, Deed.Pair, 0, 0f); key(0.35f, l, RIGHT); key(3.85f, l, DOWN); row(minOf(by, by + side * 20f) - 8f, max(by, by + side * 20f) + 8f, Deed.Clap, 0.22f); return l }
            4 -> { val l = pick(cora); val next = (0 until N).filter { free[it] && it != dot }.sortedBy { side * (fromU[it] * tv - fromV[it] * tu) }; val step = minOf(20f, max(14f, (half - 4f - side * by) / 3f))
                seen(l, by, near, Deed.Pass, 0, 1f, 0.8f); key(0.35f, l, BOTH)
                for (n in 1 until ROW) { val i = next.getOrNull(n - 1)?.also { free[it] = false } ?: pick(dot); val k = n / 3f; seen(i, by + side * step * n, near * (1f - k) + 6f * k, Deed.Pass, n, 0f); key(HAND0 + HANDS * (n - 1) - 0.12f, i, BOTH) }
                for ((n, i) in (0 until N).filter { free[it] }.withIndex()) { free[i] = false; seen(i, findA - side * (8f + 20f * n), if (n == 0) 14f else 3f, Deed.Bow, 5, 0.2f) }; return l }
            5 -> { val l = seen(pick(bram), by, near, Deed.Heave, 0, 1f, 0.75f); key(0.2f, l, ABOVE); key(4.05f, l, DOWN); row(lo - 2f, hi, Deed.Lookout, 0.5f)
                for (i in 0 until N) if (deed[i] == Deed.Lookout) { aimU[i] = toU[i] * 3f + 60f * tu; aimV[i] = toV[i] * 3f + 60f * tv }; return l }
            6 -> { val l = seen(pick(ada), by, near, Deed.Bow, 0, 0.4f, 3.0f); row(lo, hi, Deed.Bow, 0.3f); return l }
            7 -> { val l = seen(pick(bram), by - side * 1f, findD + 4f, Deed.Kettle, 0, 0.5f); seen(pick(dot), findA - side * 20f, findD, Deed.Warm, 0, 0f); row(lo, 2f * half, Deed.Warm, 0.42f); return l }
            8 -> { val l = part(pick(hob), 0f, 11f, Deed.Seven, 0, 0f); part(pick(cora), 15f, 10f, Deed.Seven, 1, 0.5f, 2.2f, 0f, 11f); part(pick(dot), -14f, 10f, Deed.Seven, 2, 0.5f, 2.2f, 0f, 11f)
                part(pick(ada), -28f, -11f, Deed.Seven, 3, 0.4f, 2.2f, 0f, 11f); part(pick(bram), -6f, -15f, Deed.Seven, 4, 0f); part(pick(evan), 18f, -14f, Deed.Seven, 5, 0f); part(pick(fitz), 5f, -36f, Deed.Seven, 6, 0f); return l }
            TOSS -> { // she lies across the view, so that a face is seen and not two boots
                val l = part(pick(dot), 9f * tu, 9f * tv, Deed.Tossed, 0, 1f, 3.0f, 9f * tu + 300f * tv, 9f * tv - 300f * tu); fun by(i: Int, a: Float, d: Float, n: Int) { if (i < 0) return; seen(i, a, d, Deed.Toss, n, 0.7f, 3.65f); aimU[i] = 9f * tu; aimV[i] = 9f * tv }
                by(pick(ada), -19f, 13f, 1); by(pick(cora), 19f, 13f, 2); by(pick(bram), -13f, -7f, 3); by(pick(fitz), 13f, -7f, 4)
                part(pick(evan), 38f, -8f, Deed.Cover, 0, 0.3f, 99f, 0f, 9f); for (i in 0 until N) if (free[i]) { free[i] = false; part(i, toU[i], toV[i], Deed.Cover, 1, 0.3f, 99f, 0f, 9f) }; return l }
            RING -> { // each on the way round where they stand already, so that nobody crosses
                val order = (0 until N).filter { free[it] }.sortedBy { atan2(fromV[it] - MID, fromU[it]) }; val n = order.size; val r = max(14f, 4.35f * n); val first = atan2(fromV[order[0]] - MID, fromU[order[0]])
                for ((k, i) in order.withIndex()) { free[i] = false; val w = first + k * TAU / n; part(i, r * cos(w), MID + r * sin(w), Deed.Ring, k, 1f, 3.2f, 0f, MID) }; return order[0] }
            else -> { // a ring open to the player: faces, not packs
                val order = (0 until N).filter { free[it] }.sortedBy { fromU[it] * tv - fromV[it] * tu }; val n = order.size; val r = 3.6f * n
                for ((k, i) in order.withIndex()) { free[i] = false; val w = if (n == 1) 4.71f else 2.79f + 3.84f * k / (n - 1); val a = r * cos(w); val d = r * sin(w); part(i, a * tv + d * tu, MID - a * tu + d * tv, Deed.Huddle, k, 0.8f, 2.45f, 0f, MID) }
                return order.firstOrNull() ?: 0 }
        }
    }
    /** Moves it on. The player's eye is over ([ex], [ez]); ([x], [y], [z]) is the ledge's or the palm's middle now. */
    fun step(dt: Float, ex: Float, ez: Float, x: Float, y: Float, z: Float) {
        ox = x; oy = y; oz = z; clock += dt; if (!broken) t = clock - walk
        if (broken || t > long) over += dt
        for (i in 0 until N) if (there[i]) {
            val bu = u[i]; val bv = v[i]; val way = clock < need[i]
            if (!broken) {
                val k = (clock / need[i]).coerceAtMost(1f); u[i] = fromU[i] + (toU[i] - fromU[i]) * k; v[i] = fromV[i] + (toV[i] - fromV[i]) * k
                if (scene == RING && t > 0f && deed[i] == Deed.Ring) { val w = TAU * 1.05f * soft(t / 3.1f); val pu = toU[i]; val pv = toV[i] - MID; val r = 1f - 0.22f * soft((t - 3.0f) / 0.3f); u[i] = (pu * cos(w) - pv * sin(w)) * r; v[i] = MID + (pu * sin(w) + pv * cos(w)) * r }
                if (scene == HURRAH && t > 2.45f) { val r = 1f + 0.3f * soft((t - 2.45f) / 0.25f); u[i] = toU[i] * r; v[i] = MID + (toV[i] - MID) * r }
                if (t > (deed[i]?.long ?: 0f)) deed[i] = null
            }
            val du = u[i] - bu; val dv = v[i] - bv; if (way) walked[i] += sqrt(du * du + dv * dv) * 0.001f
            val fu = (u[i] - fromU[i]) * 0.001f; val fv = (v[i] - fromV[i]) * 0.001f; offX[i] = c * fu + s * fv; offZ[i] = -s * fu + c * fv
            aimX[i] = ox + (c * aimU[i] + s * aimV[i]) * 0.001f; aimZ[i] = oz + (-s * aimU[i] + c * aimV[i]) * 0.001f
            // The way they go; then what it is about and the player, as much of each as the part wants.
            val px = ox + (c * u[i] + s * v[i]) * 0.001f; val pz = oz + (-s * u[i] + c * v[i]) * 0.001f
            var gx = ex - px; var gz = ez - pz; var l = sqrt(gx * gx + gz * gz).coerceAtLeast(1e-3f); gx /= l; gz /= l
            val m = if (broken || deed[i] == null || t > turn[i]) 0f else mix[i]
            if (m > 0f) { var hx = aimX[i] - px; var hz = aimZ[i] - pz; l = sqrt(hx * hx + hz * hz).coerceAtLeast(1e-3f); hx /= l; hz /= l; gx = gx * (1f - m) + hx * m; gz = gz * (1f - m) + hz * m }
            if (way && !broken && need[i] > 0.1f) { val hx = c * du + s * dv; val hz = -s * du + c * dv; if (hx * hx + hz * hz > 1e-8f) { gx = hx; gz = hz } }
            faceX[i] = gx; faceZ[i] = gz
        }
    }

    /** Broken off: in this frame nobody plays any more, and what was in hand falls beside their feet. */
    fun stop() {
        if (broken) return
        broken = true; deed.fill(null); if (held.on && last >= 0 && keyHow[last] != DOWN) { dropX = held.x; dropZ = held.z; dropped = clock }
    }
    private var dropX = 0f; private var dropZ = 0f; private var dropped = -1f

    /** After the figures have moved: puts the find into the hands that hold it now. */
    fun carry(all: List<Figure>) {
        if (keys == 0) return
        if (dropped >= 0f) { held.y = max(oy, held.y - 0.4f * (clock - dropped).coerceAtMost(0.05f)); held.size = 1f; look(); return }
        if (broken) return
        var n = -1; for (k in 0 until keys) if (t >= keyT[k]) n = k; if (n < 0) return
        last = n; where(n, all, a); val k = soft((t - keyT[n]) / TAKE)
        if (k < 1f) { if (n > 0) where(n - 1, all, b) else { b[0] = ox + (c * FIND_U + s * FIND_V) * 0.001f; b[1] = oy; b[2] = oz + (-s * FIND_U + c * FIND_V) * 0.001f; b[3] = yaw }
            for (q in 0..2) a[q] = b[q] + (a[q] - b[q]) * k; var d = (a[3] - b[3]) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; a[3] = b[3] + d * k }
        held.on = true; held.x = a[0]; held.y = a[1]; held.z = a[2]; held.yaw = a[3]; held.size = held.size + ((if (keyHow[n] == BOTH) 0.75f else 1f) - held.size) * k; look()
    }
    private fun look() { val p = sight; if (p == null || kotlin.math.abs(p.x - held.x) + kotlin.math.abs(p.y - held.y) + kotlin.math.abs(p.z - held.z) > 0.003f) sight = P3(held.x, held.y + 0.004f, held.z) }
    private fun where(n: Int, all: List<Figure>, o: FloatArray) {
        val f = all[keyFeet[n]]; val y = f.heading; val sy = sin(y); val cy = cos(y); o[3] = y
        if (keyHow[n] == DOWN) { val far = 0.0165f; o[0] = f.x + sy * far; o[1] = oy; o[2] = f.z + cy * far; return }
        f.mitten(false, hand, 0); f.mitten(true, hand, 3)
        when (keyHow[n]) {
            RIGHT -> { o[0] = hand[3]; o[1] = hand[4] + 0.0005f; o[2] = hand[5] }
            BOTH -> { o[0] = (hand[0] + hand[3]) / 2 + sy * 0.003f; o[1] = (hand[1] + hand[4]) / 2 - 0.001f; o[2] = (hand[2] + hand[5]) / 2 + cy * 0.003f }
            else -> { o[0] = (hand[0] + hand[3]) / 2 + sy * 0.002f; o[1] = (hand[1] + hand[4]) / 2 + 0.0005f; o[2] = (hand[2] + hand[5]) / 2 + cy * 0.002f }
        }
    }

    companion object {
        const val N = 7; const val RING = 9; const val TOSS = 10; const val HURRAH = 11
        /** Where view/PeakView.kt lays the find on its ledge, mm. */
        const val FIND_U = 40f; const val FIND_V = -16f
        /** Scene 4: how many the rope goes through, when it is first handed on, and how much later each time, s. */
        const val ROW = 4; const val HAND0 = 1.1f; const val HANDS = 0.65f
        /** mm/s: they are in a hurry to see it. */
        private const val PACE = 105f
        /** No two nearer than this, mm: shoulders are some 17 wide. */
        private const val APART = 15.5f
        /** As far from the ledge's middle as anyone goes, to the sides and out, mm. */
        private const val WIDE = 64f; private const val DEEP = 38f
        /** The middle of a dance, before the pole, mm; how long a thing is on its way from hand to hand, s. */
        private const val MID = 10f; private const val TAKE = 0.25f
        private const val RIGHT = 0; private const val BOTH = 1; private const val ABOVE = 2; private const val DOWN = 3

        /** The scene for expedition [id]; a free climb, 0, gets one of three, by the mountain's seed and by when it was won, so not the same each time. */
        fun sceneOf(id: Int, seed: Int, seconds: Float, count: Int) = if (id in 1..8) id else if (count < 5) HURRAH else RING + (seed * 31 + (seconds * 10f).toInt()).mod(3)
    }
}
