package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The six on the guided look round the room (design/across-the-room.md, 1): in a bow on their raft before the player, low, so that the room is seen over their heads. They look out where the
 * player looks, hands over their brows, and now and then one looks back at the player: well? Every flag that goes up they point at, all six, and then cheer. The raft comes along when the player
 * turns, late and gently ([middle], [turn], [RAFT_U] by [RAFT_V] about it): nobody has to look for them. Knows nothing of the SDK or of play/Tour.kt. No allocation but for a new look or flag. Main thread only.
 * Example, once a frame: `scouts.step(dt, eye, look, tour.risen?.at, tour.done, fade); for (f in scouts.figures) if (f.visible) draw.add(f)`.
 */
class Scouts(rigs: List<Rig>, /** The six themselves: those of a [Crew] when that goes on with them ([Crew.join]). */ val figures: List<Figure> = rigs.take(Crew.N).map { Figure(it) }) {
    /** The raft: the middle of its top, metres, and its turn about +y, radians; at 0 its broad side looks to +z. */
    var middleX = 0f; private set
    var middleY = 0f; private set
    var middleZ = 0f; private set
    var turn = 0f; private set
    /** Seconds since the last flag went up; large before the first. */
    var seen = 99f; private set
    private var t = 0f; private var yaw = 0f; private var fresh = true; private var goes = false; private var flag: P3? = null; private var target = P3.ZERO; private var there = P3.ZERO; private var back = P3.ZERO; private var ended = -1f

    /** [look]: the way the player looks. [risen]: where a flag has just gone up, in that one frame, else null. [over]: the look round has ended: they turn to the player and cheer once more. */
    fun step(dt: Float, eye: P3, look: P3, risen: P3?, over: Boolean, fade: Float = 1f, /** They lead: the raft goes to this turn and not where the player looks (play/Lead.kt). */ ahead: Float? = null, /** What they look and point at then. */ goal: P3? = null) {
        t += dt; seen += dt; if (risen != null) { flag = over(risen, eye); seen = 0f }; ended = if (!over) -1f else if (ended < 0f) 0f else ended + dt
        val flat = sqrt(look.x * look.x + look.z * look.z); val want = ahead ?: if (flat > 0.2f) atan2(-look.x, -look.z) else yaw
        var d = (want - yaw) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU
        // It stays while they look about a little, and then comes all the way.
        if (fresh) { yaw = want; d = 0f } else { if (abs(d) > if (ahead != null) COMES else LEAVES) goes = true; if (abs(d) < COMES) goes = false; if (goes) yaw += (d * min(1f, dt / 0.35f)).coerceIn(-FAST * dt, FAST * dt) }
        val s = sin(yaw); val c = cos(yaw); val x = eye.x - s * AWAY; val z = eye.z - c * AWAY; val y = eye.y - LOW; val e = if (fresh) 1f else min(1f, dt / 0.25f)
        middleX = if (fresh) x else middleX + (x - middleX) * e; middleY += (y - middleY) * e; middleZ = if (fresh) z else middleZ + (z - middleZ) * e; turn = yaw; fresh = false
        val tx = goal?.x ?: (eye.x + look.x * 2f); val ty = goal?.y ?: (eye.y + look.y * 2f); val tz = goal?.z ?: (eye.z + look.z * 2f); if (abs(target.x - tx) + abs(target.y - ty) + abs(target.z - tz) > 0.05f) { target = P3(tx, ty, tz); there = over(target, eye) }
        if (back.to(eye) > 0.02f) back = eye
        for (i in figures.indices) { val f = figures[i]; val u = AT[i * 2] * 0.001f; val v = AT[i * 2 + 1] * 0.001f; val px = middleX + c * u + s * v; val pz = middleZ - s * u + c * v; val own = t - 0.09f * ORDER[i]
            f.tight = true; f.place(px, middleY, pz); f.big = Crew.BIG; f.fade = fade; f.clock = t; f.wave = 0f; f.cheer = 0f; f.deed = null; f.pointing = null; f.gazing = null; f.left = 1f
            f.state = if (own > 0f) ClimberState.Wait else ClimberState.Tent
            val ex = eye.x - px; val ez = eye.z - pz; val g = flag; val at = seen - 0.05f * ORDER[i]
            when {
                ended >= 0f -> { f.gazing = back; f.faceX = ex; f.faceZ = ez; f.deed = Deed.Hooray; f.deedT = ended + 0.07f * i; f.deedN = i }
                // There! All arms that way; then they turn round to the one who has found it.
                g != null && at in 0f..POINTS -> { f.pointing = g; aim(f, g.x - px, g.z - pz, ex, ez, 0.6f) }
                g != null && at in POINTS..CHEERS -> { f.gazing = back; f.faceX = ex; f.faceZ = ez; f.deed = Deed.Hooray; f.deedT = at - POINTS + 0.09f * i; f.deedN = i }
                own < HELLO -> { f.gazing = back; f.faceX = ex; f.faceZ = ez; f.wave = 1f }
                // This way! Three point there, three wave the player over, by turns.
                ahead != null && goal != null -> { val p = (own + (i % 2) * 1.1f) % 2.2f
                    if (p < 1.1f) { f.gazing = back; f.faceX = ex; f.faceZ = ez; if (i < 3) { f.deed = Deed.Come; f.deedT = p; f.deedN = i } else f.wave = 1f } else { f.pointing = there; aim(f, target.x - px, target.z - pz, ex, ez, 0.6f) } }
                else -> { val p = (own - HELLO + i * 1.55f) % 9.3f
                    if (p > 7.4f) { f.gazing = back; f.faceX = ex; f.faceZ = ez; if (i % 2 == 0) { f.deed = Deed.Come; f.deedT = p - 7.4f; f.deedN = i } else f.wave = 1f }
                    else { f.gazing = target; aim(f, target.x - px, target.z - pz, ex, ez, 0.35f)
                        if (i == Figure.ADA && p > 3.4f && p < 6.0f) { f.gazing = null; f.pointing = there } else { f.deed = Deed.Shade; f.deedT = own; f.deedN = i } } }
            }
        }
        for (f in figures) f.step(dt, eye.x, eye.y, eye.z)
    }
    /** What an arm points at for something at [p]: over it, for an arm stretched straight away from the player is hidden by who points. */
    private fun over(p: P3, eye: P3): P3 { val x = p.x - eye.x; val z = p.z - eye.z; return P3(p.x, p.y + UP * sqrt(x * x + z * z), p.z) }
    /** That way, but turned so far to the player's side that a face is seen and not six packs. */
    private fun aim(f: Figure, dx: Float, dz: Float, ex: Float, ez: Float, open: Float) {
        val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f); val e = sqrt(ex * ex + ez * ez).coerceAtLeast(0.01f); val nx = ex / e; val nz = ez / e; val dn = (dx * nx + dz * nz) / l
        // Nearly straight away from the player: to the side each stands on.
        val side = if (AT[f.id * 2] < 0f) 1f else -1f; val q = open + 0.9f * (-dn).coerceAtLeast(0f); f.faceX = dx / l + q * (0.55f * nx + side * nz); f.faceZ = dz / l + q * (0.55f * nz - side * nx)
    }

    companion object {
        /** Half the raft's width and depth, metres. */
        const val RAFT_U = 0.160f; const val RAFT_V = 0.055f
        /** They wave so long at first; so long they point at a flag, and until then they cheer, seconds. */
        const val HELLO = 1.6f; const val POINTS = 0.9f; const val CHEERS = 2.2f
        /** From the eye, level, and under it, metres: 26 degrees down. */
        const val AWAY = 0.66f; const val LOW = 0.32f
        /** So far the player turns before the raft comes, until it is so near, radians; radians a second at most. */
        private const val UP = 0.75f; private const val LEAVES = 0.38f; private const val COMES = 0.04f; private const val FAST = 1.5f; private val PI = kotlin.math.PI.toFloat(); private val TAU = 2f * PI
        /** By climber: to the right of the raft's middle and nearer to the player, mm. */
        private val AT = floatArrayOf(-26f, 8f, -132f, 14f, 78f, 0f, 27f, 14f, 130f, 16f, -80f, 0f)
        private val ORDER = intArrayOf(0, 4, 2, 1, 5, 3)
    }
}
