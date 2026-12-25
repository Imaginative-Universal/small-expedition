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
 * lies on the ledge (it grows with the party, and more when it is shown: [Finale.large]); [tip]: its upper side leaned toward [yaw]; [turn]: rolled about the way it looks, before it leans, radians. Whoever draws it (view/) puts it there as long as [on]; else it is at its usual spot, [Cast.findU], [Cast.findV].
 */
class Held { var on = false; internal set; var x = 0f; internal set; var y = 0f; internal set; var z = 0f; internal set; var yaw = 0f; internal set; var size = 1f; internal set; var tip = 0f; internal set; var turn = 0f; internal set }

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
    /** How high each stands over the ledge, metres: on somebody's shoulders. */
    val y = FloatArray(N); private val falls = FloatArray(N); private val storey = IntArray(N); private val start = FloatArray(N)
    /** Those who hold the rope, from its cut end on; how many. */
    val row = IntArray(N) { -1 }; var rowed = 0; private set
    val held = Held(); /** The middle of what they show, for whoever looks at it: the find, or the mug or the kettle that was beside it. A new one only when it has moved. */ var sight: P3? = null; private set
    /** Seconds since all of it was played or broken off, 0 before. */
    var over = 0f; private set
    /** Broken off: nobody plays any more, all stay where they got to. */
    var broken = false; private set

    private val fromU = FloatArray(N); private val fromV = FloatArray(N); private val u = FloatArray(N); private val v = FloatArray(N); private val toU = FloatArray(N); private val toV = FloatArray(N); private val need = FloatArray(N)
    /** Their places in the arc: where the scenes that need others end. */
    private val homeU = FloatArray(N); private val homeV = FloatArray(N); private var homed = false; /** Who holds up what is not the find itself: the mug, the kettle. */ private var raiser = -1; private val home: Float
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

    /** How many times its size the find is while it is shown. */
    private val large = if (palm) 1f else LARGE[scene.coerceIn(0, 8)]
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
        lead = cast(); home = when (scene) { RING -> 3.1f; TOSS -> 3.65f; HURRAH -> 2.45f; else -> if (!homed) 99f else if (storey.any { it > 0 }) 3.9f else (deed[lead]?.long ?: 0f) }
        for (i in 0 until N) if (there[i]) { val x = toU[i] - fromU[i]; val z = toV[i] - fromV[i]; need[i] = max(0.05f, sqrt(x * x + z * z) / PACE).coerceAtMost(LEAD - 0.1f); u[i] = fromU[i]; v[i] = fromV[i]; if (home > 90f) { homeU[i] = toU[i]; homeV[i] = toV[i] } }
        // Whoever carries hurries; up over the heads of the others, one storey after the other; whoever wants to stand where one of them waits yet, waits too.
        for (i in 0 until N) if (there[i] && storey[i] == 0 && deed[i] == Deed.Base) need[i] = need[i].coerceAtMost(GROUND)
        for (i in 0 until N) if (there[i] && storey[i] > 0) { need[i] = GROUND + CLIMBS * storey[i]; start[i] = need[i] - CLIMBS
            for (o in 0 until N) if (there[o] && storey[o] == 0 && deed[o] != Deed.Base) { val x = toU[o] - fromU[i]; val z = toV[o] - fromV[i]; if (x * x + z * z < APART * APART * big * big && start[o] < start[i] + 0.12f) { start[o] = start[i] + 0.12f; need[o] = (start[o] + need[o]).coerceIn(start[o] + 0.2f, LEAD) } } }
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
    /** Goes up on somebody else. */
    fun stacked(i: Int) = storey[i] > 0 && !broken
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
        homed = true; arc(count)
        for ((k, i) in order.withIndex()) { homeU[i] = (slotA[k] * tv + slotD[k] * tu).coerceIn(-ROOM_U, ROOM_U); homeV[i] = (-slotA[k] * tu + slotD[k] * tv).coerceIn(BACK, FRONT) }
    }
    /** Nobody nearer to anybody than shoulders allow; the lead stays. */
    private fun spread() {
        repeat(60) { for (i in 0 until N) if (there[i] && i != lead0) {
            for (o in 0 until N) if (there[o] && o != i) { val dx = toU[i] - toU[o]; val dz = toV[i] - toV[o]; val d = sqrt(dx * dx + dz * dz); val k = (APART * big - d) * (if (o == lead0) 1f else 0.5f); if (k > 0f) { if (d < 0.5f) toU[i] += k else { toU[i] += dx / d * k; toV[i] += dz / d * k } } }
            toU[i] = toU[i].coerceIn(-ROOM_U, ROOM_U); toV[i] = toV[i].coerceIn(BACK, FRONT) } }
    }
    private var lead0 = -1
    /** Up on [b]'s shoulders, or, [n] 2, on those of the one who stands there. */
    private fun on(i: Int, b: Int, n: Int, d: Deed, r: Int) { part(i, toU[b], toV[b], d, r, 0f); storey[i] = n }
    /** Pushed a little askew too, so that nobody stays wedged in a row: room between all who stand on the ledge, round the find ([least] mm from it) and before the pole. */
    private fun settle(least: Float) {
        repeat(90) { for (i in 0 until N) if (there[i] && storey[i] == 0) {
            for (o in 0 until N) if (there[o] && o != i && storey[o] == 0) off(i, toU[o], toV[o], APART * big, 0.5f)
            if (least > 0f) off(i, fu, fv, least, 1f); off(i, 0f, -26f, 16f, 1f); toU[i] = toU[i].coerceIn(-ROOM_U, ROOM_U); toV[i] = toV[i].coerceIn(BACK, FRONT) } }
        unwedge(least)
    }
    private fun off(i: Int, x: Float, z: Float, least: Float, share: Float) { val dx = toU[i] - x; val dz = toV[i] - z; val d = sqrt(dx * dx + dz * dz); val k = (least - d) * share; if (k <= 0f) return; if (d < 0.5f) toU[i] += if (toU[i] > 0f) -k else k else { toU[i] += (dx + 0.3f * dz) / d * k; toV[i] += (dz - 0.3f * dx) / d * k } }
    /** Whoever is wedged in a corner all the same goes to the nearest place that is free. */
    private fun unwedge(least: Float) {
        for (i in 0 until N) if (there[i] && storey[i] == 0 && !free(i, toU[i], toV[i], least, 0.85f)) {
            var best = 9e9f; var bu = toU[i]; var bv = toV[i]; var x = -ROOM_U
            while (x <= ROOM_U) { var z = BACK; while (z <= FRONT) { val d = (x - toU[i]) * (x - toU[i]) + (z - toV[i]) * (z - toV[i]); if (d < best && free(i, x, z, least, 0.95f)) { best = d; bu = x; bv = z }; z += 4f }; x += 5f }
            toU[i] = bu; toV[i] = bv }
    }
    private fun free(i: Int, x: Float, z: Float, least: Float, share: Float): Boolean {
        fun near(u: Float, v: Float, r: Float) = (x - u) * (x - u) + (z - v) * (z - v) < r * r
        for (o in 0 until N) if (there[o] && o != i && storey[o] == 0 && near(toU[o], toV[o], APART * big * share)) return false
        return !(least > 0f && near(fu, fv, least - 0.2f)) && !near(0f, -26f, 15f)
    }

    private fun cast(): Int {
        val ada = Figure.ADA; val bram = Figure.BRAM; val cora = Figure.CORA; val dot = Figure.DOT; val evan = Figure.EVAN; val fitz = Figure.FITZ; val hob = Figure.HOB
        when (scene) {
            // On his shoulders, the mitten as high as it goes; the others leap for it.
            1 -> { val l = pick(cora); val b = pick(bram); arc(if (b < 0) count else count - 1); if (b >= 0) { at(b, mid, Deed.Base, 1, 0f); on(l, b, 1, Deed.Show, 0) } else at(l, mid, Deed.Show, 0, 0f); key(0.30f, l, ABOVE); key(4.05f, l, DOWN); rest(1 shl mid, Deed.Leap, 0.15f); if (b >= 0) homes(); return l }
            // Large and cold in the middle, his mug held high behind it; a few on this side, a few on that.
            2 -> { val l = pick(dot); raiser = pick(fitz); val order = (0 until N).filter { free[it] }.sortedBy { across(fromU[it], fromV[it]) }; seen(raiser, findA, findD - 26f, Deed.Mug, 0, 0f); val left = if (findA > (lo + hi) / 2f) order.size / 2 else (order.size + 1) / 2; seen(l, findA + (if (findA > (lo + hi) / 2f) -27f else 27f), findD - 6f, Deed.Touch, 0, 0.75f, 1.2f); val own = if (findA > (lo + hi) / 2f) -1f else 1f
                for ((k, i) in order.withIndex()) { free[i] = false; val s = if (k < left) -1f else 1f; val q = if (k < left) k else order.size - 1 - k; val w = if (s == own) 14f else 0f; seen(i, findA + s * (w + TWOS[(q % 3) * 2]), findD + TWOS[(q % 3) * 2 + 1], Deed.Round, 1 + q, 0.40f) }; settle(24f); homes(); return l }
            // Two towers, and on top the two mittens come together.
            3 -> { if (count < 4) { arc(count, 1); val l = at(pick(cora), mid, Deed.Pair, 1, 1f, 0.8f); key(0.35f, l, RIGHT); key(3.85f, l, DOWN); rest(1 shl mid, Deed.Clap, 0.22f); return l }
                val l = pick(cora); val o = pick(ada); val b = pick(fitz); val g = pick(bram); val s = if (across(fromU[b], fromV[b]) >= across(fromU[g], fromV[g])) 1f else -1f; val m = (lo + hi) / 2f; val d = findD - 22f; seen(b, m + s * GATE, d, Deed.Base, 1, 0f); seen(g, m - s * GATE, d, Deed.Base, 2, 0f)
                val order = (0 until N).filter { free[it] }.sortedBy { across(fromU[it], fromV[it]) }; for ((k, i) in order.withIndex()) { free[i] = false; seen(i, m + (if (k < (order.size + 1) / 2) -1f else 1f) * (GATE + 26f), d + 10f, Deed.Leap, 1 + k, 0.15f) }; settle(20f)
                on(l, b, 1, Deed.Show, if (s > 0f) 1 else 2); on(o, g, 1, Deed.Show, if (s > 0f) 4 else 3); key(0.30f, l, if (s > 0f) RIGHT else LEFT); key(4.05f, l, DOWN); homes(); return l }
            // It goes from one to the next until all of them hold it, and the cut end comes to the player.
            4 -> { arc(count); val order = (0 until N).filter { free[it] }.sortedByDescending { across(fromU[it], fromV[it]) }; val from = if (findA >= (lo + hi) / 2f) 0 else 1
                for ((k, i) in order.withIndex()) { free[i] = false; val n = if (from == 0) k else order.size - 1 - k; at(i, count - 1 - k, Deed.Bear, n, 0f); row[n] = i }; rowed = order.size; settle(0f); key(0.30f, row[0], BOTH); return row[0] }
            // A lighthouse.
            5 -> { if (count < 4) { arc(count); val l = at(pick(bram), mid, Deed.Heave, 0, 1f, 0.75f); key(0.2f, l, ABOVE); key(4.05f, l, DOWN); rest(1 shl mid, Deed.Lookout, 0.5f); return l }
                val l = pick(dot); val b = pick(bram); val m = pick(ada); arc(count - 2); at(b, mid, Deed.Base, 1, 0f); on(m, b, 1, Deed.Mid, 3); on(l, b, 2, Deed.Show, 0); key(0.40f, l, ABOVE); key(4.05f, l, DOWN); rest(1 shl mid, Deed.Lookout, 0.35f)
                for (i in 0 until N) if (deed[i] == Deed.Lookout) { aimU[i] = toU[i] * 3f + 60f * tu; aimV[i] = toV[i] * 3f + 60f * tv }; homes(); return l }
            // Upright like a flag, a hand on each half, and all the others close about her.
            6 -> { val l = pick(ada); val m = findA.coerceIn(min(lo + 34f, 0f), max(hi - 34f, 0f)); seen(l, m, findD - 17f, Deed.Bow, 0, 0f); val order = (0 until N).filter { free[it] }.sortedBy { across(fromU[it], fromV[it]) }
                for ((k, i) in order.withIndex()) { free[i] = false; val q = if (order.size > 1) k * 4f / (order.size - 1) - 2f else 1f; seen(i, m + 16f * q, findD - 40f + 2.5f * q * q, Deed.Bow, 1 + k, 0.25f) }; settle(17f); key(0.30f, l, FLAG); key(4.05f, l, DOWN); homes(); return l }
            // Down round it, soles to the fire.
            7 -> { val order = (0 until N).filter { free[it] && it != bram }.sortedBy { across(fromU[it], fromV[it]) }; val l = pick(bram); raiser = l; val n = order.size + 1; val h = order.size / 2; val mid0 = findA.coerceIn(min(lo + 42f, 0f), max(hi - 42f, 0f))
                for (k in 0 until n) { val i = if (k == h) l else order[if (k < h) k else k - 1]; free[i] = false; val w = if (n > 1) (k / (n - 1f) - 0.5f) * 2.7f else 0f; seen(i, mid0 + 47f * sin(w), findD + 2f - 38f * cos(w), if (k == h) Deed.Kettle else Deed.Hearth, if (k < h) h - k else k - h, if (k == h) 0f else 0.22f) }; settle(25f); homes(); return l }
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
                val k = ((clock - start[i]) / (need[i] - start[i])).coerceIn(0f, 1f); u[i] = fromU[i] + (toU[i] - fromU[i]) * k; v[i] = fromV[i] + (toV[i] - fromV[i]) * k
                if (scene == RING && t > 0f) { val w = TAU * soft(t / home); val pu = toU[i]; val pv = toV[i] - MID; u[i] = pu * cos(w) - pv * sin(w); v[i] = MID + pu * sin(w) + pv * cos(w) }
                if (t > home) { val h = soft((t - home) / 0.45f); u[i] += (homeU[i] - u[i]) * h; v[i] += (homeV[i] - v[i]) * h }
                if (storey[i] > 0) { val q = ((clock - start[i]) / (need[i] - start[i])).coerceIn(0f, 1f); val up = 1f - (1f - q) * (1f - q); val off = soft((t - home - 0.10f) / 0.42f); val s0 = STOREY * big * storey[i]; y[i] = 0.001f * (s0 * up + 14f * big * 4f * q * (1f - q)) * (1f - off * off) }
                if (t > long || t > (deed[i]?.long ?: 0f) || t > home + 0.12f && (storey[i] > 0 && i != lead || deed[i] == Deed.Base)) deed[i] = null
            }
            else if (home < 90f && scene < RING) { val h = (dt * 6f).coerceAtMost(1f); u[i] += (homeU[i] - u[i]) * h; v[i] += (homeV[i] - v[i]) * h; if (y[i] > 0f) { falls[i] += 3f * dt; y[i] = max(0f, y[i] - falls[i] * dt) } }
            val du = u[i] - bu; val dv = v[i] - bv; if (way || t > home && !broken && storey[i] == 0 && scene < RING) walked[i] += sqrt(du * du + dv * dv) * 0.001f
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
        broken = true; deed.fill(null); rowed = 0; if (held.on && (last >= 0 && keyHow[last] != DOWN || held.y > oy)) { dropX = held.x; dropZ = held.z; dropped = clock }
    }
    private var dropX = 0f; private var dropZ = 0f; private var dropped = -1f

    /** After the figures have moved: puts the find into the hands that hold it now. */
    fun carry(all: List<Figure>) {
        if (!held.on) return
        // Large while it is shown, and as it was when it lies again.
        val shown = if (broken || t < 0f) 0f else soft((t - 0.35f) / 0.55f) * (if (home < 90f) 1f - soft((t - home - 0.05f) / 0.35f) else 1f); val full = (1f + (size(lead) - 1f) * SHARE) * (1f + (large - 1f) * shown)
        held.turn = if (scene == 6) 1.25f * shown else 0f; held.tip = TIP[scene.coerceIn(0, 8)] * shown
        if (dropped >= 0f) { held.y = max(oy, held.y - 0.4f * (clock - dropped).coerceAtMost(0.05f)); held.size = full; look(); return }
        if (broken) return
        var n = -1; for (k in 0 until keys) if (t >= keyT[k]) n = k; if (n < 0) { held.size = full; raised(all); return }
        last = n; where(n, all, a); val k = soft((t - keyT[n]) / (if (scene == 5) 0.55f else TAKE))
        if (k < 1f) { if (n > 0) where(n - 1, all, b) else { b[0] = ox + (c * fu + s * fv) * 0.001f; b[1] = oy; b[2] = oz + (-s * fu + c * fv) * 0.001f; b[3] = yaw }
            for (q in 0..2) a[q] = b[q] + (a[q] - b[q]) * k; var d = (a[3] - b[3]) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; a[3] = b[3] + d * k }
        held.x = a[0]; held.y = a[1]; held.z = a[2]; held.yaw = a[3]; held.size = held.size + ((if (keyHow[n] == BOTH) 0.75f * full else full) - held.size) * k; look()
    }
    private fun raised(all: List<Figure>) {
        if (raiser < 0) return; val f = all[raiser]; f.mitten(false, hand, 0); f.mitten(true, hand, 3)
        val x = (hand[0] + hand[3]) / 2; val y = (hand[1] + hand[4]) / 2 + 0.013f * f.big; val z = (hand[2] + hand[5]) / 2; val p = sight; if (p == null || abs(p.x - x) + abs(p.y - y) + abs(p.z - z) > 0.003f) sight = P3(x, y, z)
    }
    private fun look() { val p = sight; if (p == null || abs(p.x - held.x) + abs(p.y - held.y) + abs(p.z - held.z) > 0.003f) sight = P3(held.x, held.y + 0.004f, held.z) }
    private fun where(n: Int, all: List<Figure>, o: FloatArray) {
        val f = all[keyFeet[n]]; val y = f.heading; val sy = sin(y); val cy = cos(y); o[3] = y; val k = f.big
        if (keyHow[n] == DOWN) { val far = 0.0165f * k; o[0] = f.x + sy * far; o[1] = oy; o[2] = f.z + cy * far; return }
        f.mitten(false, hand, 0); f.mitten(true, hand, 3)
        when (keyHow[n]) {
            LEFT -> { o[0] = hand[0]; o[1] = hand[1] + 0.0005f * k; o[2] = hand[2] }
            RIGHT -> { o[0] = hand[3]; o[1] = hand[4] + 0.0005f * k; o[2] = hand[5] }
            FLAG -> { o[0] = (hand[0] + hand[3]) / 2 + sy * 0.003f * k; o[1] = (hand[1] + hand[4]) / 2 + 0.004f * k; o[2] = (hand[2] + hand[5]) / 2 + cy * 0.003f * k }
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
        /** From soles to shoulders, mm at size 1; how long the leap up takes, over the heads of the others, and from when on, s. */
        private const val STOREY = 24.5f; private const val CLIMBS = 0.36f; private const val GROUND = 0.6f
        /** How a find is held out: which side of it the player sees. By scene. */
        private val TIP = floatArrayOf(0f, 1.15f, 0.25f, 1.15f, 0.5f, 0f, 0f, 0.25f, 0f); private val LARGE = floatArrayOf(1f, 2.0f, 1.5f, 1.6f, 1.6f, 1.25f, 1.7f, 1.5f, 1f)
        private const val RIGHT = 0; private const val BOTH = 1; private const val ABOVE = 2; private const val DOWN = 3; private const val LEFT = 4; private const val FLAG = 5
        /** Scene 2: at each side of the cold fire, across from it and nearer, mm. Scene 3: how far each tower is from the middle. */
        private val TWOS = floatArrayOf(46f, -4f, 32f, -26f, 56f, -28f); private const val GATE = 19f

        /** The scene for expedition [id]; a free climb, 0, gets one of three, by the mountain's seed and by when it was won, so not the same each time. */
        fun sceneOf(id: Int, seed: Int, seconds: Float, count: Int) = if (id in 1..8) id else if (count < 5) HURRAH else RING + (seed * 31 + (seconds * 10f).toInt()).mod(3)
    }
}
