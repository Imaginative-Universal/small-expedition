package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hob is found: the still moment of expedition 8, as long as [Run.still] runs. He sits in the snow beside the basket and whistles; he looks up; whoever has
 * got there gathers round him, Dot (or whoever is nearest) puts her arms round him, and they lift him into the basket, where the rules have had him all
 * along. All of them are a little bigger meanwhile, for the mountain is wide and this is small. Then each goes back to where the rules want them. By
 * climber id; metres in the root's frame. [step] allocates nothing once it has begun. Main thread only. The poses: [Rites], [Deed.Lost] to [Deed.Hug].
 */
internal class Meeting {
    /** Seconds of the moment gone, while it lasts; 0 while the rules hold [Run.still] for the last of them to come; -1 before and after. The sound (audio/Pieces.kt) keeps to the same clock. */
    var t = -1f; private set
    /** The poses' clock: [t], and below 0 while they wait. */
    var clock = 0f; private set
    /** Who plays a part in it now, and how far each is from where the rules have them; walked on the way. */
    val inIt = BooleanArray(N); val offX = FloatArray(N); val offZ = FloatArray(N); val walked = FloatArray(N)
    val deed = arrayOfNulls<Deed>(N); val role = IntArray(N); /** The clock of a [Deed.Sight]. */ val since = FloatArray(N)
    /** Where Hob is; he goes into the basket at the end. */
    var x = 0f; private set
    var y = 0f; private set
    var z = 0f; private set
    /** How big those in it are. */
    var size = Figure.MAN; private set
    /** Somebody is in it, or still on the way back from it. */
    val away: Boolean get() { if (t >= 0f || hail in 0f..REACTS + 0.6f) return true; for (i in 0 until N) if (offX[i] != 0f || offZ[i] != 0f) return true; return false }
    private var wait = 0f; private var whole = 0f; private var topX = 0f; private var topY = 0f; private var topZ = 0f; private var rightX = 1f; private var rightZ = 0f; private var nearX = 0f; private var nearZ = 1f; private var homeX = 0f; private var homeZ = 0f
    private var hugger = -1; private val spot = IntArray(N) { -1 }; private var came = 0; private val seenX = FloatArray(N); private val seenZ = FloatArray(N)

    /** Seconds since the player's rope reached his ledge and he jumped up, all alone, for all to see; -1 before that and once somebody is with him. The rules do not know him yet: [Cast] draws him at ([x], [y], [z]). */
    var hail = -1f; private set
    /** How big Hob is: larger than anybody until he is held. */
    val sizeHob: Float get() = if (t < 0f) Figure.MAN + (LARGE - Figure.MAN) * soft(hail / 0.35f) else size + (LARGE - size) * (1f - soft((t - HUGS + 0.3f) / 0.4f))
    private fun tied(run: Run): Boolean { val l = run.ropes; for (i in l.indices) { val r = l[i]; if (on(r.a.at) || on(r.b.at)) return true }; return false }
    private fun on(p: P3) = kotlin.math.abs(p.x - topX) + kotlin.math.abs(p.y - topY) + kotlin.math.abs(p.z - topZ) < 0.02f

    /** Moves it on by [dt]; [figures] are where they were drawn last. */
    fun step(run: Run, dt: Float, eyeX: Float, eyeZ: Float, figures: List<Figure>) {
        val all = run.climbers; val load = run.basket; var known = false; for (i in all.indices) if (all[i].id == HOB) known = true
        if (!known && load != null && load.up <= 0f && run.level?.id == HIS && run.result == null) {
            if (hail >= 0f) hail += dt else { if (hail < -1.5f || topAt !== run.level) { topAt = run.level; place(load.at, run, eyeX, eyeZ); hail = -1f }; if (tied(run)) { place(load.at, run, eyeX, eyeZ); hail = 0f } }
        } else if (hail >= 0f && !(run.still > 0f && t < 0f)) hail = -1f
        if (run.still > 0f && load != null) {
            if (t < 0f) begin(run, eyeX, eyeZ)
            hail = -1f; t = whole - run.still; if (t <= 0f) { clock -= dt; wait = -clock } else clock = t
        } else t = -1f
        val on = t >= 0f && load != null; size = if (!on) Figure.MAN else Figure.MAN + (BIG - Figure.MAN) * soft((if (t > 0f) wait + t else -clock) / 0.35f) * soft((whole - t) / 0.35f)
        if (on) { val k = soft((t - LIFT) / (whole - 0.05f - LIFT)); x = homeX + (load!!.at.x - homeX) * k; z = homeZ + (load.at.z - homeZ) * k; y = topY + (load.at.y - topY) * k + 0.030f * sin(PI.toFloat() * k) }
        for (i in all.indices) { val c = all[i]; val n = c.id; if (n >= N) continue
            val free = c.rope < 0 && (c.state == ClimberState.Wait || c.state == ClimberState.Cheer); deed[n] = null; inIt[n] = false
            if (n == HOB) { if (on) { inIt[n] = true; deed[n] = Deed.Lost }; continue }
            var gx = 0f; var gz = 0f
            // There he is! Whoever stands still for it, wherever that is.
            val sees = hail - 0.12f - 0.07f * n; if (hail >= 0f && sees in 0f..REACTS && c.rope < 0 && (c.state == ClimberState.Wait || c.state == ClimberState.Freeze)) { inIt[n] = true; deed[n] = Deed.Sight; role[n] = n; since[n] = sees }
            if (on && free && c.at.to(P3(topX, c.at.y, topZ)) < ON_IT && kotlin.math.abs(c.at.y - topY) < 0.02f) {
                if (spot[n] < 0) { spot[n] = came++; if (hugger < 0 && (n == Figure.DOT || came == 1)) hugger = n; if (n == Figure.DOT && t < HUGS - 0.3f) hugger = n }
                inIt[n] = true; deed[n] = if (n == hugger) Deed.Hug else Deed.Gather; role[n] = spot[n]
                // The one who holds him is at his side; the others half round, a head behind.
                val q = if (n == hugger) 0 else 1 + (spot[n] - (if (hugger >= 0 && spot[hugger] < spot[n]) 1 else 0)); val a = (PLACE[q * 2] + if (t < HUGS - 0.35f) APART[q] else 0f) * side; val d = PLACE[q * 2 + 1]
                val near = if (n == hugger && t < HUGS - 0.35f) 1.5f else 1f // not at once: first she has to believe it
                gx = homeX + (rightX * a + nearX * d) * 0.001f * near - c.at.x; gz = homeZ + (rightZ * a + nearZ * d) * 0.001f * near - c.at.z
            }
            // Glides there and back again, at a walk; nobody who is wanted elsewhere is held.
            val dx = gx - offX[n]; val dz = gz - offZ[n]; val l = sqrt(dx * dx + dz * dz); if (l > 1e-5f) { val m = min(1f, PACE * dt / l); offX[n] += dx * m; offZ[n] += dz * m; walked[n] += l * m }
        }
    }
    private fun begin(run: Run, eyeX: Float, eyeZ: Float) {
        whole = run.still; clock = 0f; wait = 0f; hugger = -1; came = 0; spot.fill(-1); if (hail < 0f) place(run.basket!!.at, run, eyeX, eyeZ)
    }
    /** Where he is on his ledge, by the basket at [b]. */
    private fun place(b: P3, run: Run, eyeX: Float, eyeZ: Float) {
        var least = 9f; topX = b.x; topY = b.y; topZ = b.z
        for (i in run.anchors.indices) { val a = run.anchors[i]; val d = a.at.to(b); if (d < least) { least = d; topX = a.at.x; topY = a.at.y; topZ = a.at.z } }
        val ex = eyeX - topX; val ez = eyeZ - topZ; val l = sqrt(ex * ex + ez * ez).coerceAtLeast(1e-3f); nearX = ex / l; nearZ = ez / l; rightX = nearZ; rightZ = -nearX
        // Beside the basket, over the ledge's middle from it, so that there is room round him and it does not hide him.
        val bx = b.x - topX; val bz = b.z - topZ; val a = bx * rightX + bz * rightZ; val d = bx * nearX + bz * nearZ; val side = if (a > 0f) -1f else 1f
        val u = a + side * 0.034f; val v = max(-0.004f, d - 0.030f).coerceAtMost(0.014f); homeX = topX + rightX * u + nearX * v; homeZ = topZ + rightZ * u + nearZ * v; x = homeX; y = topY; z = homeZ
        this.side = side
    }

    private var topAt: com.jamesashley.expedition.sim.Level? = null
    /** Away from the basket, and nearer to the player, from him, mm: whoever holds him, then the others as they come, two behind the two, three past the basket, where there is room: nobody straight behind him or it. */
    private val PLACE = floatArrayOf(15f, 1f, -55f, -20f, 26f, -19f, -17f, -21f, -89f, -20f, -72f, -20f); private var side = 1f
    /** So much farther to the side until he is held, mm: while he is large and alone in the middle he would hide those behind him. */
    private val APART = floatArrayOf(0f, 0f, 8f, -7f, 0f, 0f)
    companion object {
        const val N = 7; private const val HOB = 6
        /** Seconds: he looks up, he is held, he goes into the basket. */
        const val LOOKS = 0.55f; const val HUGS = 1.75f; const val LIFT = 2.4f
        /** For how long they are beside themselves at the sight of him; how large he is, alone; the expedition that is his. */
        const val REACTS = 1.7f; private const val LARGE = 1.95f; private const val HIS = 8
        private const val BIG = 1.5f; private const val PACE = 0.13f
        /** As far from the middle of a ledge as anyone stands, m. */
        private const val ON_IT = 0.075f
    }
}
