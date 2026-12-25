package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The thing they found, once the summit's scene has begun: metres in the root's frame, [y] at its foot, [yaw] as everywhere, [size] times as big as it
 * lies on the ledge (it grows with the party). Whoever draws it (view/) puts it there as long as [on]; else it is at its usual spot, [Cast.findU], [Cast.findV].
 */
class Held { var on = false; internal set; var x = 0f; internal set; var y = 0f; internal set; var z = 0f; internal set; var yaw = 0f; internal set; var size = 1f; internal set }

/**
 * The arrival and one little scene on the summit: 1..8 the expeditions', by what was found there, [RING], [TOSS], [HURRAH] a free climb's. As soon as the
 * last of them is up they grow ([size]), run to their places and cheer; [LEAD] seconds later the parts of [Rites] begin, on one clock, [t]. Decides who
 * stands where, plays what and which way they face, and where the find is. Made once a result; [step] allocates nothing. Main thread only.
 *
 * Places are kept as millimetres on the ledge: u to the right as one looks at it, v out from the rock, as view/ has them. But they are chosen for the
 * player, who sees a summit at about the height of the eyes and often from the side: an arc along the rim that is nearest to them ([arc]), as far apart
 * across the view as the ledge allows, whoever leads in the middle of it behind the find, the flag behind them all. ([ox], [oy], [oz]) is the ledge's
 * middle and [yaw] the way it looks out, or the palm's ([palm]); [there]: who is up there; [atX], [atZ]: where they stand, metres; the player's eye is over
 * ([ex], [ez]). [big]: how many times their size they grow to and keep, 1 for a picture that draws them as they are; the find lies at ([fu], [fv]), mm.
 */
internal class Finale(val scene: Int, private val there: BooleanArray, private var ox: Float, private var oy: Float, private var oz: Float, private val yaw: Float, atX: FloatArray, atZ: FloatArray, ex: Float, ez: Float, val big: Float = 1f, private val fu: Float = FIND_U, private val fv: Float = FIND_V, private val palm: Boolean = false) {
    val deed = arrayOfNulls<Deed>(N); val role = IntArray(N)
    /** The parts' common clock, s; below 0 they grow, run to their places and cheer. */
    var t = -LEAD; private set
    /** How far each is from where the rules have them, metres, and where that is; walked on the way, metres; which way they face; where their part's object lies. */
    val offX = FloatArray(N); val offZ = FloatArray(N); val x = FloatArray(N); val z = FloatArray(N); val walked = FloatArray(N); val faceX = FloatArray(N); val faceZ = FloatArray(N); val aimX = FloatArray(N); val aimZ = FloatArray(N)
    val held = Held(); /** The same place for whoever looks at it; a new one only when it has moved. */ var sight: P3? = null; private set
    /** Seconds since all of it was played or broken off, 0 before. */
    var over = 0f; private set
    /** Broken off: nobody plays any more, all stay where they got to. */
    var broken = false; private set

    private val fromU = FloatArray(N); private val fromV = FloatArray(N); private val u = FloatArray(N); private val v = FloatArray(N); private val toU = FloatArray(N); private val toV = FloatArray(N); private val need = FloatArray(N)
    /** Their places in the arc: where the scenes that need others end. */
    private val homeU = FloatArray(N); private val homeV = FloatArray(N); private val home: Float
    private val aimU = FloatArray(N) { fu }; private val aimV = FloatArray(N) { fv }; /** 1 looks at it .. 0 at the player; from [turn] on at the player. */ private val mix = FloatArray(N); private val turn = FloatArray(N) { 99f }
    private val free = there.copyOf(N); private val count = there.count { it }; private val long: Float; private var clock = 0f
    private val s = sin(yaw); private val c = cos(yaw)
    /** Where the find goes: at [keyT] on its way to [keyWho]'s hands ([keyHow]), or, -1, down to the ledge at that one's feet. */
    private val keyT = FloatArray(6); private val keyWho = IntArray(6); private val keyHow = IntArray(6); private val keyFeet = IntArray(6); private var keys = 0
    private val a = FloatArray(4); private val b = FloatArray(4); private val hand = FloatArray(6); private var last = -1

    // Toward the player on the ledge: a to the right as they see it, d nearer. The find there; how far the room to stand goes to both sides.
    private val tu: Float; private val tv: Float; private val findA: Float; private val findD: Float; private val lo: Float; private val hi: Float
    /** The arc: the places from the player's left to right, and which of them is the one behind the find. */
    private val slotA = FloatArray(N); private val slotD = FloatArray(N); private var mid = 0

    /** Whoever leads: if they are called away the scene is over. */
    val lead: Int
    /** No more cheering after it. */
    val quiet get() = scene == 4 || scene == 6 || scene == 8
    /** Nobody beams any more. */
    val sad get() = (scene == 4 || scene == 6) && t > 0f

    init {
        val px = ex - ox; val pz = ez - oz; val l = sqrt(px * px + pz * pz).coerceAtLeast(1e-3f); tu = (px * c - pz * s) / l; tv = (px * s + pz * c) / l
        findA = across(fu, fv); findD = near(fu, fv)
        lo = min(min(across(-ROOM_U, BACK), across(-ROOM_U, FRONT)), min(across(ROOM_U, BACK), across(ROOM_U, FRONT))); hi = max(max(across(-ROOM_U, BACK), across(-ROOM_U, FRONT)), max(across(ROOM_U, BACK), across(ROOM_U, FRONT)))
        for (i in 0 until N) if (free[i]) { val x = atX[i] - ox; val z = atZ[i] - oz; fromU[i] = (x * c - z * s) * 1000f; fromV[i] = (x * s + z * c) * 1000f; toU[i] = fromU[i]; toV[i] = fromV[i] }
        lead = cast(); home = when (scene) { RING -> 3.1f; TOSS -> 3.65f; HURRAH -> 2.45f; else -> 99f }
        for (i in 0 until N) if (there[i]) { val x = toU[i] - fromU[i]; val z = toV[i] - fromV[i]; need[i] = max(0.05f, sqrt(x * x + z * z) / PACE).coerceAtMost(LEAD - 0.1f); u[i] = fromU[i]; v[i] = fromV[i]; if (home > 90f) { homeU[i] = toU[i]; homeV[i] = toV[i] } }
        long = deed[lead]?.long ?: 0f
        if (!palm) { held.on = true; held.x = ox + (c * fu + s * fv) * 0.001f; held.y = oy; held.z = oz + (-s * fu + c * fv) * 0.001f; held.yaw = yaw }
    }
    private fun across(u: Float, v: Float) = u * tv - v * tu
    private fun near(u: Float, v: Float) = u * tu + v * tv
    /** How near to the player one can stand at [a] across: the rim. */
    private fun rim(a: Float): Float {
        var d = 200f; if (abs(tu) > 1e-3f) d = min(d, ((if (tu > 0f) ROOM_U else -ROOM_U) - a * tv) / tu); if (abs(tv) > 1e-3f) d = min(d, ((if (tv > 0f) FRONT else BACK) + a * tu) / tv); return d
    }
    /** And how far from them, before the pole. */
    private fun rear(a: Float): Float {
        var d = -200f; if (abs(tu) > 1e-3f) d = max(d, ((if (tu > 0f) -ROOM_U else ROOM_U) - a * tv) / tu); if (abs(tv) > 1e-3f) d = max(d, ((if (tv > 0f) BACK else FRONT) + a * tu) / tv); return d
    }

    /** How big [i] is at this moment: one after the other they shoot up, a little too far. */
    fun size(i: Int): Float { val k = ((clock - 0.08f - 0.045f * i) / GROW).coerceIn(0f, 1f); val q = k - 1f; val own = if (palm) ON_PALM else min(big, Figure.MAN); return own + (big - own) * (1f + 2.4f * q * q * q + 1.4f * q * q) }
    /** At their place, before the parts begin: arms up. */
    fun cheers(i: Int) = !broken && t < -0.1f && clock > need[i]

    /** [id], or if they are not there or have a part whoever is left; -1 for nobody. */
    private fun pick(id: Int): Int { if (free[id]) { free[id] = false; return id }; for (i in 0 until N) if (free[i]) { free[i] = false; return i }; return -1 }
    private fun part(i: Int, x: Float, z: Float, d: Deed, n: Int, look: Float, until: Float = 99f, au: Float = fu, av: Float = fv): Int {
        if (i < 0) return i; toU[i] = x; toV[i] = z; deed[i] = d; role[i] = n; mix[i] = look; turn[i] = until; aimU[i] = au; aimV[i] = av; return i
    }
    private fun key(at: Float, who: Int, how: Int) { if (who < 0) return; keyT[keys] = at; keyHow[keys] = how; keyWho[keys] = if (how == DOWN) -1 else who; keyFeet[keys] = who; keys++ }

    /** The same for a place as the player sees it; kept on the ledge and before the pole. */
    private fun seen(i: Int, a: Float, d: Float, part: Deed, n: Int, look: Float, until: Float = 99f): Int {
        val x = (a * tv + d * tu).coerceIn(-ROOM_U, ROOM_U); val z = (-a * tu + d * tv).coerceIn(BACK, FRONT); return part(i, x, z, part, n, look, until)
    }
    /** In place [k] of the arc. */
    private fun at(i: Int, k: Int, d: Deed, n: Int, look: Float, until: Float = 99f) = seen(i, slotA[k], slotD[k], d, n, look, until)

    /**
     * The arc: [n] places evenly across the ledge as the player sees it, all at the rim but the one behind the find and, less so, those beside it. At least
     * [left] places are to the left of that one.
     */
    private fun arc(n: Int, left: Int = 0, behind: Float = 19f) {
        if (n == 0) return
        val step = if (n > 1) min(STEP * big, (hi - lo) / (n - 1)) else 0f; val most = hi - step * (n - 1); var best = 9e9f; var from = lo
        for (j in min(left, n - 1) until n) { val f = (findA - j * step).coerceIn(lo, max(lo, most)); val e = abs(f + j * step - findA) + 0.2f * step * abs(j - (n - 1) / 2f); if (e < best) { best = e; mid = j; from = f } }
        val a0 = from + mid * step; val off = a0 - findA; val d0 = min(rim(a0), findD - sqrt(max(0f, behind * behind - off * off))).coerceAtLeast(min(rim(a0), rear(a0))); val back = rim(a0) - d0
        for (k in 0 until n) { val a = from + k * step; slotA[k] = a; val w = if (step > 0f) (a - a0) / (2.3f * step) else 0f; slotD[k] = max(rim(a) - back * max(0f, 1f - w * w), min(rim(a), rear(a)))
            // Beside the find, not in it.
            val g = abs(a - findA); val clear = 12f * big; if (k != mid && g < clear) { val h = sqrt(clear * clear - g * g); if (abs(slotD[k] - findD) < h) slotD[k] = if (findD - h > rear(a)) findD - h else findD + h } }
    }
    /** Everyone left over takes the places left over, in the order they stand in already, so that nobody crosses; [n] counts outward from the middle one. */
    private fun rest(taken: Int, d: Deed, look: Float, until: Float = 99f, first: Int = 1) {
        val order = (0 until N).filter { free[it] }.sortedBy { across(fromU[it], fromV[it]) }; var k = 0
        for (i in order) { while (taken shr k and 1 == 1) k++; free[i] = false; at(i, k, d, first - 1 + abs(k - mid), look, until); k++ }
    }
    /** For the free climbs, whose scenes end in the arc: who goes where. */
    private fun homes(order: List<Int> = (0 until N).filter { there[it] }.sortedBy { across(toU[it], toV[it]) }) {
        arc(count)
        for ((k, i) in order.withIndex()) { homeU[i] = (slotA[k] * tv + slotD[k] * tu).coerceIn(-ROOM_U, ROOM_U); homeV[i] = (-slotA[k] * tu + slotD[k] * tv).coerceIn(BACK, FRONT) }
    }
    /** Nobody nearer to anybody than shoulders allow; the lead stays. */
    private fun spread() {
        repeat(60) { for (i in 0 until N) if (there[i] && i != lead0) {
            for (o in 0 until N) if (there[o] && o != i) { val dx = toU[i] - toU[o]; val dz = toV[i] - toV[o]; val d = sqrt(dx * dx + dz * dz); val k = (APART * big - d) * (if (o == lead0) 1f else 0.5f); if (k > 0f) { if (d < 0.5f) toU[i] += k else { toU[i] += dx / d * k; toV[i] += dz / d * k } } }
            toU[i] = toU[i].coerceIn(-ROOM_U, ROOM_U); toV[i] = toV[i].coerceIn(BACK, FRONT) } }
    }
    private var lead0 = -1

    private fun cast(): Int {
        val ada = Figure.ADA; val bram = Figure.BRAM; val cora = Figure.CORA; val dot = Figure.DOT; val evan = Figure.EVAN; val fitz = Figure.FITZ; val hob = Figure.HOB
        when (scene) {
            1 -> { arc(count); val l = at(pick(cora), mid, Deed.Fetch, 0, 1f, 0.8f); key(0.35f, l, RIGHT); key(3.75f, l, DOWN); rest(1 shl mid, Deed.Marvel, 0.25f, 1.7f); return l }
            2 -> { arc(count, behind = 17f); val l = at(pick(dot), mid, Deed.Touch, 0, 0.75f, 1.2f); rest(1 shl mid, Deed.Round, 0.36f); return l }
            // The one with the old mitten holds it out to the player's right, so she stands on the left.
            3 -> { arc(count, 1); val l = at(pick(cora), mid, Deed.Pair, 1, 1f, 0.8f); key(0.35f, l, RIGHT); key(3.85f, l, DOWN); var busy = 1 shl mid; if (mid > 0) { at(pick(ada), mid - 1, Deed.Pair, 0, 0f); busy = busy or (1 shl mid - 1) }; rest(busy, Deed.Clap, 0.22f); return l }
            // It goes from hand to hand to the player's left.
            4 -> { arc(count, ROW - 1); val l = at(pick(cora), mid, Deed.Pass, 0, 1f, 0.8f); key(0.35f, l, BOTH); var busy = 1 shl mid
                val next = (0 until N).filter { free[it] && it != dot }.sortedByDescending { across(fromU[it], fromV[it]) }
                for (n in 1 until ROW) { if (mid - n < 0) break; val i = next.getOrNull(n - 1)?.also { free[it] = false } ?: pick(dot); if (i < 0) break; at(i, mid - n, Deed.Pass, n, 0f); busy = busy or (1 shl mid - n); key(HAND0 + HANDS * (n - 1) - 0.12f, i, BOTH) }
                rest(busy, Deed.Bow, 0.2f, first = 5); return l }
            5 -> { arc(count); val l = at(pick(bram), mid, Deed.Heave, 0, 1f, 0.75f); key(0.2f, l, ABOVE); key(4.05f, l, DOWN); rest(1 shl mid, Deed.Lookout, 0.5f)
                for (i in 0 until N) if (deed[i] == Deed.Lookout) { aimU[i] = toU[i] * 3f + 60f * tu; aimV[i] = toV[i] * 3f + 60f * tv }; return l }
            6 -> { arc(count); val l = at(pick(ada), mid, Deed.Bow, 0, 0.4f, 3.0f); rest(1 shl mid, Deed.Bow, 0.3f); return l }
            7 -> { arc(count); val l = at(pick(bram), mid, Deed.Kettle, 0, 0.5f); rest(1 shl mid, Deed.Warm, 0.42f); return l }
            8 -> { fun on(i: Int, x: Float, z: Float, n: Int, look: Float) = part(i, x * big, z * big, Deed.Seven, n, look, 2.2f, 0f, 11f * big)
                val l = on(pick(hob), 0f, 11f, 0, 0f); on(pick(cora), 15f, 10f, 1, 0.5f); on(pick(dot), -14f, 10f, 2, 0.5f); on(pick(ada), -28f, -11f, 3, 0.4f); on(pick(bram), -6f, -15f, 4, 0f); on(pick(evan), 18f, -14f, 5, 0f); on(pick(fitz), 5f, -36f, 6, 0f); return l }
            TOSS -> { // she lies across the view, so that a face is seen and not two boots
                val d0 = 11f; val cu = d0 * tu; val cv = d0 * tv; val l = part(pick(dot), cu, cv, Deed.Tossed, 0, 1f, 3.0f, cu + 300f * tv, cv - 300f * tu); lead0 = l
                fun by(i: Int, a: Float, d: Float, n: Int) { if (i < 0) return; seen(i, a * big, d0 + d * big, Deed.Toss, n, 0.7f, 3.65f); aimU[i] = cu; aimV[i] = cv }
                by(pick(ada), -19f, 4f, 1); by(pick(cora), 19f, 4f, 2); by(pick(bram), -13f, -14f, 3); by(pick(fitz), 13f, -14f, 4)
                val e = pick(evan); if (e >= 0) { seen(e, if (-lo > hi) lo else hi, 4f, Deed.Cover, 0, 0.3f); aimU[e] = cu; aimV[e] = cv }
                for (i in 0 until N) if (free[i]) { free[i] = false; part(i, toU[i], toV[i], Deed.Cover, 1, 0.3f, 99f, cu, cv) }; spread(); homes(); return l }
            RING -> { // each on the way round where they stand already, so that nobody crosses; they look out, so that faces go by
                val order = (0 until N).filter { free[it] }.sortedBy { atan2(fromV[it] - MID, fromU[it]) }; val n = order.size; val r = max(12f * big, 2.6f * n * big); val first = atan2(fromV[order[0]] - MID, fromU[order[0]])
                for ((k, i) in order.withIndex()) { free[i] = false; val w = first + k * TAU / n; part(i, r * cos(w), MID + r * sin(w), Deed.Ring, k, 1f, 3.2f, 0f, MID) }; homes(); return order[0] }
            else -> { // the arc itself, drawn close, heads in toward the rim: faces, not packs
                val order = (0 until N).filter { free[it] }.sortedBy { across(fromU[it], fromV[it]) }; val n = order.size; if (n == 0) return 0
                homes(order); val m = slotA[mid]; val d = slotD[mid] + 4f
                for ((k, i) in order.withIndex()) { free[i] = false; seen(i, m + (slotA[k] - m) * 0.82f, slotD[k] - 4f, Deed.Huddle, k, 0.55f, 2.45f); aimU[i] = m * tv + (d + 16f) * tu; aimV[i] = -m * tu + (d + 16f) * tv }
                return order[0] }
        }
    }
    /** Moves it on. The player's eye is over ([ex], [ez]); ([x], [y], [z]) is the ledge's or the palm's middle now. */
    fun step(dt: Float, ex: Float, ez: Float, mx: Float, my: Float, mz: Float) {
        ox = mx; oy = my; oz = mz; clock += dt; if (!broken) t = clock - LEAD
        if (broken || t > long) over += dt
        for (i in 0 until N) if (there[i]) {
            val bu = u[i]; val bv = v[i]; val way = clock < need[i]
            if (!broken) {
                val k = (clock / need[i]).coerceAtMost(1f); u[i] = fromU[i] + (toU[i] - fromU[i]) * k; v[i] = fromV[i] + (toV[i] - fromV[i]) * k
                if (scene == RING && t > 0f) { val w = TAU * soft(t / home); val pu = toU[i]; val pv = toV[i] - MID; u[i] = pu * cos(w) - pv * sin(w); v[i] = MID + pu * sin(w) + pv * cos(w) }
                if (t > home) { val h = soft((t - home) / 0.45f); u[i] += (homeU[i] - u[i]) * h; v[i] += (homeV[i] - v[i]) * h }
                if (t > long || t > (deed[i]?.long ?: 0f)) deed[i] = null
            }
            val du = u[i] - bu; val dv = v[i] - bv; if (way) walked[i] += sqrt(du * du + dv * dv) * 0.001f
            x[i] = ox + (c * u[i] + s * v[i]) * 0.001f; z[i] = oz + (-s * u[i] + c * v[i]) * 0.001f
            val fu = (u[i] - fromU[i]) * 0.001f; val fv = (v[i] - fromV[i]) * 0.001f; offX[i] = c * fu + s * fv; offZ[i] = -s * fu + c * fv
            aimX[i] = ox + (c * aimU[i] + s * aimV[i]) * 0.001f; aimZ[i] = oz + (-s * aimU[i] + c * aimV[i]) * 0.001f
            // The way they go; then what it is about and the player, as much of each as the part wants.
            var gx = ex - x[i]; var gz = ez - z[i]; var l = sqrt(gx * gx + gz * gz).coerceAtLeast(1e-3f); gx /= l; gz /= l
            val m = if (broken || deed[i] == null || t < -0.3f || t > turn[i]) 0f else mix[i]
            if (m > 0f) { var hx = aimX[i] - x[i]; var hz = aimZ[i] - z[i]; l = sqrt(hx * hx + hz * hz).coerceAtLeast(1e-3f); hx /= l; hz /= l; if (scene == RING) { hx = -hx; hz = -hz }; gx = gx * (1f - m) + hx * m; gz = gz * (1f - m) + hz * m }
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
        if (!held.on) return
        val full = 1f + (size(lead) - 1f) * SHARE
        if (dropped >= 0f) { held.y = max(oy, held.y - 0.4f * (clock - dropped).coerceAtMost(0.05f)); held.size = full; look(); return }
        if (broken) return
        var n = -1; for (k in 0 until keys) if (t >= keyT[k]) n = k; if (n < 0) { held.size = full; return }
        last = n; where(n, all, a); val k = soft((t - keyT[n]) / TAKE)
        if (k < 1f) { if (n > 0) where(n - 1, all, b) else { b[0] = ox + (c * fu + s * fv) * 0.001f; b[1] = oy; b[2] = oz + (-s * fu + c * fv) * 0.001f; b[3] = yaw }
            for (q in 0..2) a[q] = b[q] + (a[q] - b[q]) * k; var d = (a[3] - b[3]) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; a[3] = b[3] + d * k }
        held.x = a[0]; held.y = a[1]; held.z = a[2]; held.yaw = a[3]; held.size = held.size + ((if (keyHow[n] == BOTH) 0.75f * full else full) - held.size) * k; look()
    }
    private fun look() { val p = sight; if (p == null || abs(p.x - held.x) + abs(p.y - held.y) + abs(p.z - held.z) > 0.003f) sight = P3(held.x, held.y + 0.004f, held.z) }
    private fun where(n: Int, all: List<Figure>, o: FloatArray) {
        val f = all[keyFeet[n]]; val y = f.heading; val sy = sin(y); val cy = cos(y); o[3] = y; val k = f.big
        if (keyHow[n] == DOWN) { val far = 0.0165f * k; o[0] = f.x + sy * far; o[1] = oy; o[2] = f.z + cy * far; return }
        f.mitten(false, hand, 0); f.mitten(true, hand, 3)
        when (keyHow[n]) {
            RIGHT -> { o[0] = hand[3]; o[1] = hand[4] + 0.0005f * k; o[2] = hand[5] }
            BOTH -> { o[0] = (hand[0] + hand[3]) / 2 + sy * 0.003f * k; o[1] = (hand[1] + hand[4]) / 2 - 0.001f * k; o[2] = (hand[2] + hand[5]) / 2 + cy * 0.003f * k }
            else -> { o[0] = (hand[0] + hand[3]) / 2 + sy * 0.002f * k; o[1] = (hand[1] + hand[4]) / 2 + 0.0005f * k; o[2] = (hand[2] + hand[5]) / 2 + cy * 0.002f * k }
        }
    }

    companion object {
        const val N = 7; const val RING = 9; const val TOSS = 10; const val HURRAH = 11
        /** Seconds from the last one's arrival until the parts begin: growing, running to their places, a cheer. */
        const val LEAD = 1.35f
        /** How many times their size they are at the end, on a ledge and on a palm; in this time, s; the find's share of it. */
        const val BIG = 1.5f; const val ON_PALM = 1.2f; private const val GROW = 0.5f; private const val SHARE = 0.7f
        /** Where a find comes up, mm: before the middle, or for a player who looks from the side at the end nearest to them. All three are clear of where the rules have anybody wait. */
        const val FIND_U = 10f; const val FIND_V = 28f; const val END_U = 40f; const val END_V = 0f
        /** From how far aside on (the sine), it is an end. */
        const val ASIDE = 0.65f
        /** Scene 4: how many the rope goes through, when it is first handed on, and how much later each time, s. */
        const val ROW = 4; const val HAND0 = 1.1f; const val HANDS = 0.65f
        /** mm/s: they are in a hurry to see it. */
        private const val PACE = 130f
        /** Across the view from one to the next at size 1 where there is room, and no two nearer than this, mm: shoulders are some 17 wide. */
        private const val STEP = 16f; private const val APART = 13f
        /** The room to stand at size [BIG] on every ledge there is (terrain/Shape.kt: at least 62 to both sides and 41 to the front), before the pole, mm. */
        private const val ROOM_U = 55f; private const val FRONT = 34f; private const val BACK = -22f
        /** The middle of a dance, before the pole, mm; how long a thing is on its way from hand to hand, s. */
        private const val MID = 10f; private const val TAKE = 0.25f
        private const val RIGHT = 0; private const val BOTH = 1; private const val ABOVE = 2; private const val DOWN = 3

        /** The scene for expedition [id]; a free climb, 0, gets one of three, by the mountain's seed and by when it was won, so not the same each time. */
        fun sceneOf(id: Int, seed: Int, seconds: Float, count: Int) = if (id in 1..8) id else if (count < 5) HURRAH else RING + (seed * 31 + (seconds * 10f).toInt()).mod(3)
    }
}
