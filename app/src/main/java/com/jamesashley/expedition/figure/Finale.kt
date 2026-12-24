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
 * Places are millimetres on the ledge: u to the right as one looks at it, v out from the rock, as view/ has them. ([ox], [oy], [oz]) is the
 * ledge's middle and [yaw] the way it looks out, or the palm's; [there]: who is up there; [atX], [atZ]: where they stand, metres.
 */
internal class Finale(val scene: Int, private val there: BooleanArray, private var ox: Float, private var oy: Float, private var oz: Float, private val yaw: Float, atX: FloatArray, atZ: FloatArray) {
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

    /** Whoever leads: if they are called away the scene is over. */
    val lead: Int
    /** No more cheering after it. */
    val quiet get() = scene == 4 || scene == 6 || scene == 8
    /** Nobody beams any more. */
    val sad get() = scene == 4 || scene == 6

    init {
        for (i in 0 until N) if (free[i]) { val x = atX[i] - ox; val z = atZ[i] - oz; fromU[i] = (x * c - z * s) * 1000f; fromV[i] = (x * s + z * c) * 1000f; toU[i] = fromU[i]; toV[i] = fromV[i] }
        lead = cast()
        var most = 0.05f; for (i in 0 until N) if (there[i]) { val x = toU[i] - fromU[i]; val z = toV[i] - fromV[i]; need[i] = max(0.05f, sqrt(x * x + z * z) / PACE); most = max(most, need[i]); u[i] = fromU[i]; v[i] = fromV[i] }
        walk = most; t = -walk; var end = 0f; for (i in 0 until N) deed[i]?.let { end = max(end, it.long) }; long = end
    }

    /** [id], or if they are not there or have a part whoever is left; -1 for nobody. */
    private fun pick(id: Int): Int { if (free[id]) { free[id] = false; return id }; for (i in 0 until N) if (free[i]) { free[i] = false; return i }; return -1 }
    private fun part(i: Int, x: Float, z: Float, d: Deed, n: Int, look: Float, until: Float = 99f, au: Float = FIND_U, av: Float = FIND_V): Int {
        if (i < 0) return i; toU[i] = x; toV[i] = z; deed[i] = d; role[i] = n; mix[i] = look; turn[i] = until; aimU[i] = au; aimV[i] = av; return i
    }
    private fun key(at: Float, who: Int, how: Int) { if (who < 0) return; keyT[keys] = at; keyHow[keys] = how; keyWho[keys] = if (how == DOWN) -1 else who; keyFeet[keys] = who; keys++ }

    private fun cast(): Int {
        val ada = Figure.ADA; val bram = Figure.BRAM; val cora = Figure.CORA; val dot = Figure.DOT; val evan = Figure.EVAN; val fitz = Figure.FITZ; val hob = Figure.HOB
        when (scene) {
            1 -> { val l = part(pick(cora), 23f, -4f, Deed.Fetch, 0, 1f, 0.8f); key(0.35f, l, RIGHT); key(3.75f, l, DOWN)
                part(pick(ada), -20f, 14f, Deed.Marvel, 0, 0.5f, 1.6f); part(pick(bram), 0f, 18f, Deed.Marvel, 1, 0.45f, 1.6f); part(pick(dot), -8f, -9f, Deed.Marvel, 2, 0.5f, 1.6f); part(pick(evan), 8f, -23f, Deed.Marvel, 3, 0.5f, 1.6f); part(pick(fitz), 58f, 6f, Deed.Marvel, 4, 0.5f, 1.6f); rest(Deed.Marvel); return l }
            2 -> { val l = part(pick(dot), 20f, -12f, Deed.Touch, 0, 0.8f, 1.2f)
                part(pick(evan), 1f, -18f, Deed.Round, 0, 0.6f); part(pick(bram), 16f, 12f, Deed.Round, 1, 0.6f); part(pick(ada), -6f, 6f, Deed.Round, 2, 0.6f); part(pick(cora), 58f, 10f, Deed.Round, 3, 0.55f); part(pick(fitz), 65f, -14f, Deed.Round, 4, 0.45f); rest(Deed.Round); return l }
            3 -> { val l = part(pick(cora), 23f, -4f, Deed.Pair, 1, 1f, 0.8f); part(pick(ada), 3f, -4f, Deed.Pair, 0, 0f); key(0.35f, l, RIGHT); key(4.35f, l, DOWN)
                part(pick(bram), -22f, 16f, Deed.Clap, 0, 0.35f); part(pick(dot), -26f, -10f, Deed.Clap, 1, 0.35f); part(pick(evan), -8f, -22f, Deed.Clap, 2, 0.3f); part(pick(fitz), 60f, 2f, Deed.Clap, 3, 0.35f); rest(Deed.Clap); return l }
            4 -> { val row = intArrayOf(pick(cora), pick(evan), pick(bram), pick(ada))
                for (n in 0 until ROW) { val i = part(row[n], 21f - 20f * n, -2f + 3f * n, Deed.Pass, n, if (n == 0) 1f else 0f, 0.8f); key(if (n == 0) 0.35f else HAND0 + HANDS * (n - 1) - 0.12f, i, BOTH) }
                part(pick(dot), -28f, -20f, Deed.Bow, 3, 0f); part(pick(fitz), 58f, 0f, Deed.Bow, 6, 0.4f); rest(Deed.Bow); return row[0] }
            5 -> { val l = part(pick(bram), 21f, -4f, Deed.Heave, 0, 1f, 0.75f); key(0.2f, l, ABOVE); key(4.45f, l, DOWN); var n = 0
                fun out(id: Int, x: Float, z: Float) = part(pick(id), x, z, Deed.Lookout, n++, 0.6f, 99f, x * 4f, z + 40f)
                out(ada, -34f, 18f); out(cora, 46f, 16f); out(dot, -20f, -10f); out(evan, -2f, -20f); out(fitz, 62f, -8f); rest(Deed.Lookout); return l }
            6 -> { val l = part(pick(ada), 2f, 14f, Deed.Bow, 0, 0.5f, 3.4f); part(pick(bram), 21f, 2f, Deed.Bow, 1, 0.5f); part(pick(dot), 5f, -6f, Deed.Bow, 2, 0.5f); part(pick(evan), 18f, -20f, Deed.Bow, 3, 0.4f); part(pick(cora), 56f, 10f, Deed.Bow, 4, 0.45f); part(pick(fitz), 65f, -12f, Deed.Bow, 5, 0.4f); rest(Deed.Bow); return l }
            7 -> { val l = part(pick(bram), 20f, -10f, Deed.Kettle, 0, 0.8f)
                part(pick(ada), 16f, 12f, Deed.Warm, 0, 0.65f); part(pick(evan), 0f, -16f, Deed.Warm, 1, 0.6f); part(pick(cora), 60f, 8f, Deed.Warm, 2, 0.6f); part(pick(dot), 42f, 15f, Deed.Warm, 3, 0f); part(pick(fitz), 67f, -14f, Deed.Warm, 4, 0.7f); rest(Deed.Warm); return l }
            8 -> { val l = part(pick(hob), 0f, 11f, Deed.Seven, 0, 0f); part(pick(cora), 15f, 10f, Deed.Seven, 1, 0.5f, 2.2f, 0f, 11f); part(pick(dot), -14f, 10f, Deed.Seven, 2, 0.5f, 2.2f, 0f, 11f)
                part(pick(ada), -28f, -11f, Deed.Seven, 3, 0.4f, 2.2f, 0f, 11f); part(pick(bram), -6f, -15f, Deed.Seven, 4, 0f); part(pick(evan), 18f, -14f, Deed.Seven, 5, 0f); part(pick(fitz), 5f, -36f, Deed.Seven, 6, 0f); return l }
            TOSS -> { val l = part(pick(dot), 0f, 9f, Deed.Tossed, 0, 0f); part(pick(ada), -15f, 18f, Deed.Toss, 1, 0.8f, 3.65f, 0f, 9f); part(pick(cora), 15f, 18f, Deed.Toss, 2, 0.8f, 3.65f, 0f, 9f); part(pick(bram), -14f, -4f, Deed.Toss, 3, 0.8f, 3.65f, 0f, 9f); part(pick(fitz), 14f, -4f, Deed.Toss, 4, 0.8f, 3.65f, 0f, 9f)
                part(pick(evan), 38f, -8f, Deed.Cover, 0, 0.3f, 99f, 0f, 9f); for (i in 0 until N) if (free[i]) { free[i] = false; part(i, toU[i], toV[i], Deed.Cover, 1, 0.3f, 99f, 0f, 9f) }; return l }
            else -> { // each on the way round where they stand already, so that nobody crosses
                val ring = scene == RING; var n = 0; for (x in free) if (x) n++; val r = if (ring) max(14f, 4.35f * n) else max(10f, 2.6f * n); val order = (0 until N).filter { free[it] }.sortedBy { atan2(fromV[it] - MID, fromU[it]) }
                val first = if (order.isEmpty()) 0f else atan2(fromV[order[0]] - MID, fromU[order[0]])
                for ((k, i) in order.withIndex()) { free[i] = false; val w = first + k * TAU / n; part(i, r * cos(w), MID + r * sin(w), if (ring) Deed.Ring else Deed.Huddle, k, 1f, if (ring) 3.2f else 2.45f, 0f, MID) }
                return order.firstOrNull() ?: 0 }
        }
    }
    private fun rest(d: Deed) { for (i in 0 until N) if (free[i]) { free[i] = false; part(i, toU[i], toV[i], d, 5, 0.4f) } }

    /** Moves it on. The player's eye is over ([ex], [ez]); ([x], [y], [z]) is the ledge's or the palm's middle now. */
    fun step(dt: Float, ex: Float, ez: Float, x: Float, y: Float, z: Float) {
        ox = x; oy = y; oz = z; clock += dt; if (!broken) t = clock - walk
        if (broken || t > long) over += dt
        for (i in 0 until N) if (there[i]) {
            val bu = u[i]; val bv = v[i]; val way = clock < need[i]
            if (!broken) {
                val k = (clock / need[i]).coerceAtMost(1f); u[i] = fromU[i] + (toU[i] - fromU[i]) * k; v[i] = fromV[i] + (toV[i] - fromV[i]) * k
                if (scene == RING && t > 0f && deed[i] == Deed.Ring) { val w = TAU * 1.05f * soft(t / 3.1f); val pu = toU[i]; val pv = toV[i] - MID; val r = 1f - 0.22f * soft((t - 3.0f) / 0.3f); u[i] = (pu * cos(w) - pv * sin(w)) * r; v[i] = MID + (pu * sin(w) + pv * cos(w)) * r }
                if (scene == HURRAH && t > 2.45f) { val r = 1f + 0.55f * soft((t - 2.45f) / 0.25f); u[i] = toU[i] * r; v[i] = MID + (toV[i] - MID) * r }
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
        held.on = true; held.x = a[0]; held.y = a[1]; held.z = a[2]; held.yaw = a[3]; look()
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
        const val ROW = 4; const val HAND0 = 1.35f; const val HANDS = 0.85f
        /** mm/s: they are in a hurry to see it. */
        private const val PACE = 85f
        /** The middle of a dance, before the pole, mm; how long a thing is on its way from hand to hand, s. */
        private const val MID = 10f; private const val TAKE = 0.25f
        private const val RIGHT = 0; private const val BOTH = 1; private const val ABOVE = 2; private const val DOWN = 3

        /** The scene for expedition [id]; a free climb, 0, gets one of three, by the mountain's seed and by when it was won, so not the same each time. */
        fun sceneOf(id: Int, seed: Int, seconds: Float, count: Int) = if (id in 1..8) id else if (count < 5) HURRAH else RING + (seed * 31 + (seconds * 10f).toInt()).mod(3)
    }
}
