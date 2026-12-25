package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Bone
import com.jamesashley.expedition.figure.Figure
import com.pico.spatial.core.math.Vector3
import kotlin.math.max
import kotlin.math.sqrt

/**
 * How far the climbers' bodies have gone since their mesh was last sent, as the eye sees it. The eye follows a body, not a swinging boot: a body that has
 * gone less than [STEP] may wait a frame. [seen] asks, [keep] remembers what was sent. Knows nothing of meshes; allocates nothing.
 */
internal class Stir {
    private val was = FloatArray(MOST * 3); private val there = BooleanArray(MOST); private var many = -1

    /** The longest way of a body, in radians seen from [eye]; [ALL] when somebody has come or gone. */
    fun seen(figures: List<Figure>, eye: Vector3): Float {
        if (figures.size != many || many > MOST) return ALL
        var most = 0f
        for (i in figures.indices) {
            val f = figures[i]; if (f.visible != there[i]) return ALL; if (!f.visible) continue
            val b = f.bones; val x = b[BODY + 3]; val y = b[BODY + 7]; val z = b[BODY + 11]; val o = i * 3
            val dx = x - was[o]; val dy = y - was[o + 1]; val dz = z - was[o + 2]; val ex = x - eye.x; val ey = y - eye.y; val ez = z - eye.z
            most = max(most, (dx * dx + dy * dy + dz * dz) / max(0.01f, ex * ex + ey * ey + ez * ez))
        }
        return sqrt(most)
    }

    /** What stands now has been sent. */
    fun keep(figures: List<Figure>) {
        many = figures.size
        for (i in 0 until minOf(many, MOST)) { val f = figures[i]; val b = f.bones; there[i] = f.visible; was[i * 3] = b[BODY + 3]; was[i * 3 + 1] = b[BODY + 7]; was[i * 3 + 2] = b[BODY + 11] }
    }

    companion object {
        const val ALL = 9f; private const val MOST = 16; private val BODY = Bone.Torso.ordinal * 12
        /** One pixel of the headset, radians: some 20 to a degree (reckoned from its data sheet, not measured). */ const val PIXEL = 0.05f / 57.29578f
        /** So far a body may be behind for one frame; and in the lighter setting, where frames are short. */ const val STEP = 3f * PIXEL; const val FEWER = 8f * PIXEL
    }
}
