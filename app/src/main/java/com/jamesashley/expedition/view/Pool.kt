package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Body
import com.jamesashley.expedition.terrain.RockMesh
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The lantern's light (art bible, section 3): where the look falls on the rock, its facets are drawn again a hair above it in two
 * warm steps, amber and then ochre, each facet whole, so that the light ends on the rock's own edges. A change of colour, not of light. Where the
 * look meets nothing the pool stays on the rock nearest to it. All in the mountain's frame inside; told and asked in the root's.
 */
internal class Pool(private val rock: Body, private val m: RockMesh, private val stand: Stand, private val band: ByteArray, level: Int) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private val night = Tint().set(Sky.Night, level).rgb; private val amber = Tint().lamp().rgb; private val ochre = Tint().ember().rgb
    /** The middle of each facet and how far its corners are from it. */
    private val mid = FloatArray(m.count * 4)
    private var px = 0f; private var py = 0f; private var pz = 0f; private var known = false
    /** For all that is not rock: full light within [r0] of the lit place, none beyond [r1], metres. */
    private var r0 = 0.09f; private var r1 = 0.11f
    private var ex = 0f; private var ey = 0f; private var ez = 0f

    init {
        for (f in 0 until m.count) {
            val o = f * 9; for (q in 0..2) mid[f * 4 + q] = (m.pos[o + q] + m.pos[o + 3 + q] + m.pos[o + 6 + q]) / 3
            var far = 0f; for (k in 0..2) { val x = m.pos[o + k * 3] - mid[f * 4]; val y = m.pos[o + k * 3 + 1] - mid[f * 4 + 1]; val z = m.pos[o + k * 3 + 2] - mid[f * 4 + 2]; far = max(far, x * x + y * y + z * z) }
            mid[f * 4 + 3] = sqrt(far)
        }
    }

    /** How strong the lamp is, 0..1: it grows when a night has just come. */
    var power = 1f
    /** Moves the pool to where the unit line [look] from [eye] meets the rock; [wide]: half the light's angle, degrees. */
    fun aim(eyeX: Float, eyeY: Float, eyeZ: Float, lookX: Float, lookY: Float, lookZ: Float, wide: Float, dt: Float) {
        val ox = eyeX - stand.foot.x; val oy = eyeY - stand.foot.y; val oz = eyeZ - stand.foot.z
        ex = c * ox - s * oz; ey = oy; ez = s * ox + c * oz
        // The way through the rock's shape is dear: asked every third frame, glided to in between.
        if (!known || turn++ % 3 == 0) seek(P3(c * lookX - s * lookZ, lookY, s * lookX + c * lookZ), wide)
        val k = if (known) (dt / 0.06f).coerceAtMost(1f) else 1f; known = true
        px += (tx - px) * k; py += (ty - py) * k; pz += (tz - pz) * k; glow(dt)
    }
    private var sentX = 9f; private var sentY = 9f; private var sentZ = 9f; private var sentAt = 0f; private var seen = 0f
    /** The light or the eye has moved since this last said so: half a millimetre, or a centimetre. */
    fun stirred(): Boolean {
        val e = ex + ey + ez; if (restless) return true
        if (kotlin.math.abs(px - sentX) + kotlin.math.abs(py - sentY) + kotlin.math.abs(pz - sentZ) < 0.0005f && power == sentAt && kotlin.math.abs(e - seen) < 0.01f) return false
        sentX = px; sentY = py; sentZ = pz; sentAt = power; seen = e; return true
    }
    private var turn = 0; private var tx = 0f; private var ty = 0f; private var tz = 0f
    private fun seek(look: P3, wide: Float) {
        val lx = look.x; val lz = look.z
        var t = 0.05f; var best = 9f; var at = 0.5f; var i = 0
        while (t < FAR && i++ < 60) { val d = rock.depth(ex + lx * t, ey + look.y * t, ez + lz * t); if (d < best) { best = d; at = t }; if (d < 0.002f) break; t += max(d * 0.95f, 0.004f) }
        var x = ex + lx * at; var y = ey + look.y * at; var z = ez + lz * at
        if (best > 0.004f) rock.nearest(P3(x, y, z), 2f)?.let { x = it.at.x; y = it.at.y; z = it.at.z }
        tx = x; ty = y; tz = z
        // Its edge is the rule's: as far as a ledge has light enough to walk by ([com.jamesashley.expedition.sim.Lamp]).
        val r = (at * tan(wide * WALK * 0.01745f)).coerceIn(0.075f, 0.21f); r1 = r; r0 = r * INNER
    }

    /** 1 in the middle of the pool .. 0 outside it, for a place in the root's frame. */
    fun lit(x: Float, y: Float, z: Float): Float {
        val dx = x - stand.foot.x; val dz = z - stand.foot.z
        return at(c * dx - s * dz, y - stand.foot.y, s * dx + c * dz)
    }
    private fun at(x: Float, y: Float, z: Float): Float { val d = sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)); return power * (1f - smooth((d - r0 * power) / ((r1 - r0) * power).coerceAtLeast(1e-3f))) }
    private fun far(x: Float, y: Float, z: Float) = sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz))

    /** How warm each facet is now, 0 night .. 1 ochre .. 2 amber, and which of the three it goes to. */
    private val warm = FloatArray(m.count); private val goal = ByteArray(m.count); private var restless = true
    /**
     * Lets every facet go to its step: amber where the eyes rest and the rock faces them, ochre round that and where it turns away, night beyond.
     * Always whole facets, so the light ends where the rock has its edges. One near a border keeps its step, or it would flicker with every breath.
     */
    private fun glow(dt: Float) {
        restless = false; val r = r1 * power; val step = 2f * dt / TURN
        for (f in 0 until m.count) {
            val o = f * 4; val x = mid[o] - px; val y = mid[o + 1] - py; val z = mid[o + 2] - pz; val reach = r + mid[o + 3]; val was = goal[f].toInt(); var to = 0
            if (power >= 0.05f && x * x + y * y + z * z < reach * reach) {
                val dx = ex - mid[o]; val dy = ey - mid[o + 1]; val dz = ez - mid[o + 2]; val face = (dx * m.normal[f * 3] + dy * m.normal[f * 3 + 1] + dz * m.normal[f * 3 + 2]) / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
                val near = 1f - max(0f, sqrt(x * x + y * y + z * z) - 0.4f * mid[o + 3]) / r
                to = if (near > 0.52f - (if (was == 2) KEEP else 0f) && face > 0.42f - (if (was == 2) KEEP else 0f)) 2 else if (near > 0.10f - (if (was >= 1) KEEP else 0f) && face > 0.05f - (if (was >= 1) KEEP else 0f)) 1 else 0
            }
            goal[f] = to.toByte(); val w = warm[f]; if (w == to.toFloat()) continue
            restless = true; warm[f] = if (w < to) min(to.toFloat(), w + step) else max(to.toFloat(), w - step)
        }
    }

    fun draw(to: Slim, fade: Float) {
        if (fade < 0.999f) return
        // Lifted toward the eye, all by the same way: facets that meet still meet, and no night shows between them.
        var ux = ex - px; var uy = ey - py; var uz = ez - pz; val ul = UP / sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.05f); ux *= ul; uy *= ul; uz *= ul
        for (f in 0 until m.count) {
            val w = warm[f]; if (w <= 0f) continue; if (to.full) return
            val t = (m.paint[f] * 4 + band[f]) * 3; val open = Tint.open(m.shade[f * 3]); val k = min(w, 1f); val l = max(0f, w - 1f)
            fun mix(q: Int): Float { val a = night[t + q] + (ochre[t + q] - night[t + q]) * k; return (a + (amber[t + q] - a) * l) * open }
            to.color(mix(0), mix(1), mix(2))
            for (c in 0..3) { val i = f * 9 + min(c, 2) * 3; root(to, c, m.pos[i] + ux, m.pos[i + 1] + uy, m.pos[i + 2] + uz) }
            to.done()
        }
    }
    private fun root(to: Slim, k: Int, x: Float, y: Float, z: Float) = to.point(k, stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z)
    /** The lit place, in the root's frame, and how wide the light is there. */
    fun spot(to: FloatArray) { to[0] = stand.foot.x + c * px + s * pz; to[1] = stand.foot.y + py; to[2] = stand.foot.z - s * px + c * pz; to[3] = r1 * power }

    private companion object { const val FAR = 2.5f; const val UP = 0.0010f; /** Seconds a facet takes from night to amber. */ const val TURN = 0.22f; /** How far past a border a facet keeps its step. */ const val KEEP = 0.05f
        /** The rule's light ends at 1.6 of its width and is enough at 0.4 of its strength: the share of that which the look has. */
        const val WALK = 1.36f; const val INNER = 0.86f }
}
