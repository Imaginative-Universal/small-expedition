package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tabletop
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The shadow the whole mountain throws over the real table: one thin sheet, its outline cut from the rock itself, ending where the table ends. It is long when the sun is low and draws in as it climbs.
 * Seen from the foot's middle in [ROUND] directions; reckoned once for a few heights of the sun, in between it is mixed. No light is claimed on anything: it only takes some away, like [Contact].
 */
internal class Umbra(rock: RockMesh, val sky: Sky, private val cz: Float) {
    private val far = FloatArray(KEYS * ROUND)
    init {
        // To the side the light does not come from, and a little toward the player: the light on the rock comes from in front, the paper sun stands behind it, and
        // exactly behind the mountain nobody in the chair would see it.
        val dx = if (Tones.toward(sky).x >= 0f) -ASIDE else ASIDE; val dz = sqrt(1f - ASIDE * ASIDE)
        val qx = FloatArray(3); val qz = FloatArray(3)
        for (k in 0 until KEYS) { val q = LONGEST * k / (KEYS - 1)
            for (f in 0 until rock.count) { if (rock.paint[f].toInt() == Paint.PINE.ordinal) continue
                for (i in 0..2) { val o = f * 9 + i * 3; val y = max(0f, rock.pos[o + 1]); qx[i] = rock.pos[o] + dx * q * y; qz[i] = rock.pos[o + 2] + dz * q * y - cz }
                for (i in 0..2) edge(k, qx[i], qz[i], qx[(i + 1) % 3], qz[(i + 1) % 3]) } }
    }
    /** Every direction that this side of a facet crosses learns how far out it is. */
    private fun edge(k: Int, ax: Float, az: Float, bx: Float, bz: Float) {
        val a = atan2(az, ax); var b = atan2(bz, bx) - a; if (b > TAU / 2) b -= TAU; if (b < -TAU / 2) b += TAU; val lo = min(a, a + b) / TAU * ROUND; val hi = max(a, a + b) / TAU * ROUND
        var i = kotlin.math.ceil(lo).toInt(); while (i <= hi) { val c = cos(TAU * i / ROUND); val s = sin(TAU * i / ROUND); val ux = bx - ax; val uz = bz - az; val d = c * uz - s * ux
            if (kotlin.math.abs(d) > 1e-7f) { val r = (ax * uz - az * ux) / d; val n = k * ROUND + Math.floorMod(i, ROUND); if (r > far[n]) far[n] = r }; i++ }
    }

    private val from = FloatArray(ROUND); private val stop = FloatArray(ROUND)
    /** Where the table is: from under the snow of the foot ([outline]) out to [table]'s edge, or a little way where that is unknown. */
    fun fit(outline: FloatArray, table: Tabletop?) {
        for (i in 0 until ROUND) { val r = outline[i * outline.size / ROUND]; from[i] = max(0f, r - 0.05f); if (r <= 0f) { stop[i] = 0f; continue }
            val c = cos(TAU * i / ROUND); val s = sin(TAU * i / ROUND); if (table == null) { stop[i] = r + Litter.NEAR; continue }
            var e = r; while (e < MOST && table.beyond(c * (e + 0.01f), cz + s * (e + 0.01f)) < -0.004f) e += 0.01f; stop[i] = e }
        // One spoke that is cut short by a corner would stand as a notch.
        for (i in 0 until ROUND) smooth[i] = min(stop[i], max(stop[(i + 1) % ROUND], stop[(i + ROUND - 1) % ROUND])); smooth.copyInto(stop)
    }
    private val smooth = FloatArray(ROUND)
    /** How far the shadow reaches in direction [i] when one metre of height throws [long] metres. */
    fun reach(i: Int, long: Float): Float { val u = (long / LONGEST).coerceIn(0f, 1f) * (KEYS - 1); val k = min(u.toInt(), KEYS - 2); val a = far[k * ROUND + i]; return min(stop[i], a + (far[(k + 1) * ROUND + i] - a) * (u - k)) }

    /** The sheet in the mountain's frame, metres. */
    fun draw(pen: Pen, long: Float) {
        pen.color(1f, 1f, 1f)
        for (i in 0 until ROUND) { val j = (i + 1) % ROUND; val a = reach(i, long); val b = reach(j, long); if (stop[i] <= 0f || stop[j] <= 0f || a <= from[i] && b <= from[j]) continue
            val c0 = cos(TAU * i / ROUND); val s0 = sin(TAU * i / ROUND); val c1 = cos(TAU * j / ROUND); val s1 = sin(TAU * j / ROUND); val a1 = max(a, from[i]); val b1 = max(b, from[j])
            pen.quad(c0 * from[i], UP, cz + s0 * from[i], c0 * a1, UP, cz + s0 * a1, c1 * b1, UP, cz + s1 * b1, c1 * from[j], UP, cz + s1 * from[j], 0f, 1f, 0f) }
    }

    companion object {
        const val ROUND = 144; private const val KEYS = 6; /** What a metre of height throws at most: a sun 24 degrees high. */ const val LONGEST = 2.2f; private const val MOST = 1.2f; private const val UP = 0.0007f
        private const val ASIDE = 0.985f; const val THIN = 0.27f; /** Metres a metre of height throws when the sun is up, by sky. */ fun usual(sky: Sky) = if (sky == Sky.Noon) 0.9f else if (sky == Sky.Dawn) 0.8f else 1.3f
        fun sunny(sky: Sky) = sky != Sky.Night && sky != Sky.Storm
        /** A morning's sun climbs for so long, seconds. */ const val MORNING = 40f
    }
}
