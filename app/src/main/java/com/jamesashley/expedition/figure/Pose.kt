package com.jamesashley.expedition.figure

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A pose as a row of numbers that can be mixed one by one: millimetres and radians, for Ada's size, in a frame with the
 * feet at the origin, z the way the climber faces, x to their left. [Skeleton] turns it into bones.
 */
class Pose {
    val v = FloatArray(N)
    operator fun get(i: Int) = v[i]
    operator fun set(i: Int, x: Float) { v[i] = x }

    /** Stands upright, arms hanging, the way the model is made. */
    fun rest() {
        v.fill(0f)
        v[SQUASH] = 1f
        foot(false, 2.5f, 0f, 0f); foot(true, -2.5f, 0f, 0f)
        hand(false, 7.2f, 6f, 2f); hand(true, -7.2f, 6f, 2f)
    }
    /** The middle of a mitten; [k] mixes with where it was. */
    fun hand(right: Boolean, x: Float, y: Float, z: Float, k: Float = 1f) {
        val o = if (right) HAND_R else HAND_L
        v[o] += (x - v[o]) * k; v[o + 1] += (y - v[o + 1]) * k; v[o + 2] += (z - v[o + 2]) * k
    }
    /** Both mittens alike. */
    fun hands(x: Float, y: Float, z: Float, k: Float = 1f) { hand(false, x, y, z, k); hand(true, -x, y, z, k) }
    /** The middle of a sole; [tip] turns the toe down, [out] turns it outward. */
    fun foot(right: Boolean, x: Float, y: Float, z: Float, tip: Float = 0f, out: Float = 0f) {
        val o = if (right) FOOT_R else FOOT_L
        v[o] = x; v[o + 1] = y; v[o + 2] = z; v[o + 3] = tip; v[o + 4] = out
    }
    fun mix(from: Pose, k: Float) { for (i in 0 until N) v[i] = from.v[i] + (v[i] - from.v[i]) * k }
    fun set(from: Pose) { from.v.copyInto(v) }

    companion object {
        /** The hip against its rest height, and sideways, forward; the pelvis' turn. */
        const val HIP = 0; const val HIP_X = 1; const val HIP_Z = 2; const val HIP_TURN = 3
        /** The trunk over the hip: forward, to the left, round. */
        const val LEAN = 4; const val ROLL = 5; const val TWIST = 6
        /** The head against the figure, not the trunk: round to the left, up, sideways. */
        const val TURN = 7; const val NOD = 8; const val TILT = 9
        const val HAND_L = 10; const val HAND_R = 13; const val FOOT_L = 16; const val FOOT_R = 21
        /** All of it: off the ground; over head and heels, about its middle; to and fro about the origin; flat or tall. */
        const val HOP = 26; const val SPIN = 27; const val SWING = 28; const val SQUASH = 29
        /** The pack against the back. */
        const val PACK = 30
        /** How much more than [Skeleton.STRETCH] an arm may be pulled long: a mitten thrown up over the hood. */
        const val LONG = 31
        const val N = 32
    }
}

/**
 * Turns a [Pose] into one matrix a bone. Arms and legs are two bones each, bent to reach; a reach that is a little too
 * far stretches them, up to [STRETCH]. No allocation. One instance a climber, main thread only.
 */
class Skeleton(private val rig: Rig) {
    /** Twelve floats a bone ([Mat]'s layout): from the bone's own frame in millimetres into the mesh's in metres. */
    val bones = FloatArray(Bone.N * 12)
    private val m = Mat()
    private val root = FloatArray(12)
    private val a = FloatArray(3); private val b = FloatArray(3); private val n = FloatArray(3); private val w = FloatArray(3); private val c = FloatArray(3)
    private val restUp = FloatArray(12); private val restLow = FloatArray(12); private val restN = FloatArray(12)

    init {
        for (l in 0..3) {
            val i = FIRST[l] * 3; val j = i + 3; val p = rig.pivot; val end = if (l < 2) rig.palm else p; val e = if (l < 2) l * 3 else j + 3
            for (q in 0..2) { restUp[l * 3 + q] = p[j + q] - p[i + q]; restLow[l * 3 + q] = end[e + q] - p[j + q] }
            // The hinge, from the bend the model was made with; where it is straight the knee bends forward, the elbow back.
            for (q in 0..2) b[q] = restUp[l * 3 + q] + restLow[l * 3 + q]
            unit(b, 0); val s = restUp[l * 3] * b[0] + restUp[l * 3 + 1] * b[1] + restUp[l * 3 + 2] * b[2]
            for (q in 0..2) w[q] = restUp[l * 3 + q] - b[q] * s
            if (w[0] * w[0] + w[1] * w[1] + w[2] * w[2] < 0.01f) { w[0] = 0f; w[1] = 0f; w[2] = if (l < 2) -1f else 1f }
            hinge(b, 0, w[0], w[1], w[2], restN, l * 3)
            unit(restUp, l * 3); unit(restLow, l * 3)
        }
    }

    /** n = the unit normal of the bend: square to the way [d], bulging to (x, y, z). */
    private fun hinge(d: FloatArray, o: Int, x: Float, y: Float, z: Float, to: FloatArray, t: Int) {
        // Minus the way times the side it bulges to.
        to[t] = -(d[o + 1] * z - d[o + 2] * y); to[t + 1] = -(d[o + 2] * x - d[o] * z); to[t + 2] = -(d[o] * y - d[o + 1] * x)
        unit(to, t, 1f, 0f, 0f)
    }

    /** The figure's own frame into the mesh's: at (x, y, z) metres, turned by [yaw] (0: +z), [scale] metres a millimetre. */
    fun solve(p: Pose, x: Float, y: Float, z: Float, yaw: Float, scale: Float) {
        val u = rig.size; val piv = rig.pivot; val bo = bones
        m.one(root, 0); root[3] = x; root[7] = y; root[11] = z
        m.turnY(root, 0, yaw); m.scale(root, 0, scale, scale, scale)
        m.shift(root, 0, 0f, p[Pose.HOP] * u, 0f)
        if (p[Pose.SWING] != 0f) m.turnZ(root, 0, p[Pose.SWING])
        if (p[Pose.SPIN] != 0f) { val h = MIDDLE * u; m.shift(root, 0, 0f, h, 0f); m.turnX(root, 0, p[Pose.SPIN]); m.shift(root, 0, 0f, -h, 0f) }
        val q = p[Pose.SQUASH]; if (q != 1f) { val f = 1f / sqrt(q); m.scale(root, 0, f, q, f) }

        // The body and what hangs on it, still in the figure's frame.
        val body = 0; val torso = Bone.Torso.ordinal * 12; val head = Bone.Head.ordinal * 12; val pack = Bone.Pack.ordinal * 12
        m.one(bo, body); bo[3] = p[Pose.HIP_X] * u; bo[7] = piv[1] + p[Pose.HIP] * u; bo[11] = p[Pose.HIP_Z] * u
        m.turnY(bo, body, p[Pose.HIP_TURN]); m.turnZ(bo, body, p[Pose.ROLL] * 0.4f)
        bo.copyInto(bo, torso, body, body + 12)
        m.turnY(bo, torso, p[Pose.TWIST]); m.turnX(bo, torso, p[Pose.LEAN]); m.turnZ(bo, torso, p[Pose.ROLL] * 0.6f)
        m.one(bo, head); at(torso, Bone.Head, a, 0); bo[head + 3] = a[0]; bo[head + 7] = a[1]; bo[head + 11] = a[2]
        m.turnY(bo, head, p[Pose.TURN]); m.turnX(bo, head, -p[Pose.NOD]); m.turnZ(bo, head, p[Pose.TILT])
        hang(torso, Bone.Pack); m.turnX(bo, pack, p[Pose.PACK])

        for (l in 0..1) {
            val side = if (l == 0) 1f else -1f; val h = if (l == 0) Pose.HAND_L else Pose.HAND_R
            at(torso, if (l == 0) Bone.ArmL else Bone.ArmR, a, 0)
            c[0] = p[h] * u; c[1] = p[h + 1] * u; c[2] = p[h + 2] * u
            m.way(bo, torso, side * 0.75f, -0.4f, -0.5f, w, 0)
            limb(l, rig.upper, if (l == 0) rig.fore else rig.foreR, STRETCH + p[Pose.LONG])
        }
        for (l in 2..3) {
            val f = if (l == 2) Pose.FOOT_L else Pose.FOOT_R; val side = if (l == 2) 1f else -1f; val t = p[f + 3]; val out = p[f + 4] * side
            at(body, if (l == 2) Bone.ThighL else Bone.ThighR, a, 0)
            // A foot stands on its toe or its heel, not through the ground.
            val up = if (t > 0f) sin(min(t, 1.5f)) * TOE else sin(min(-t, 1.5f)) * HEEL
            c[0] = p[f] * u; c[1] = p[f + 1] * u + rig.ankle + up * u; c[2] = p[f + 2] * u
            m.way(bo, body, sin(out), 0f, 1f, w, 0)
            limb(l, rig.thigh, rig.shin, STRETCH)
            val boot = (FIRST[l] + 2) * 12
            m.one(bo, boot); m.at(bo, (FIRST[l] + 1) * 12, piv[boot / 4] - piv[boot / 4 - 3], piv[boot / 4 + 1] - piv[boot / 4 - 2], piv[boot / 4 + 2] - piv[boot / 4 - 1], a, 0)
            bo[boot + 3] = a[0]; bo[boot + 7] = a[1]; bo[boot + 11] = a[2]
            m.turnY(bo, boot, out + p[Pose.HIP_TURN] * 0.5f); m.turnX(bo, boot, t)
        }
        hang(torso, Bone.Scarf1); hang(Bone.Scarf1.ordinal * 12, Bone.Scarf2); hang(Bone.Scarf2.ordinal * 12, Bone.Scarf3)
        hang(head, Bone.Tip); hang(pack, Bone.Lamp)
        for (i in 0 until Bone.N) m.mul(root, 0, bo, i * 12, bo, i * 12)
    }

    /** Where the pivot of [i] is, on the bone at [up] of which it is a child. */
    private fun at(up: Int, i: Bone, out: FloatArray, o: Int) {
        val k = i.ordinal * 3; val j = i.up * 3; val p = rig.pivot
        m.at(bones, up, p[k] - p[j], p[k + 1] - p[j + 1], p[k + 2] - p[j + 2], out, o)
    }
    private fun hang(up: Int, i: Bone) {
        val o = i.ordinal * 12; at(up, i, w, 0); bones.copyInto(bones, o, up, up + 12); bones[o + 3] = w[0]; bones[o + 7] = w[1]; bones[o + 11] = w[2]
    }

    /** Two bones from [a] to [c], bulging to [w]; [l] 0, 1 the arms, 2, 3 the legs. */
    private fun limb(l: Int, up: Float, low: Float, most: Float) {
        for (q in 0..2) b[q] = c[q] - a[q]
        val far = unit(b, 0); val reach = up + low
        val d = far.coerceIn(max(up - low, low - up) + 0.3f, reach * 0.998f); val k = (far / reach).coerceIn(1f, most)
        val x = (up * up + d * d - low * low) / (2f * d); val h = sqrt(max(0f, up * up - x * x))
        // The side it bulges to, made square to the reach.
        val s = w[0] * b[0] + w[1] * b[1] + w[2] * b[2]
        for (q in 0..2) w[q] -= b[q] * s
        unit(w, 0, 0f, 0f, 1f)
        hinge(b, 0, w[0], w[1], w[2], n, 0)
        val i = FIRST[l] * 12
        for (q in 0..2) { val e = b[q] * x + w[q] * h; c[q] = (b[q] * d - e) / low; w[q] = e / up }
        m.aim(bones, i, restUp, l * 3, restN, l * 3, w, 0, n, 0, k, a[0], a[1], a[2])
        m.aim(bones, i + 12, restLow, l * 3, restN, l * 3, c, 0, n, 0, k, a[0] + w[0] * up * k, a[1] + w[1] * up * k, a[2] + w[2] * up * k)
    }
    companion object {
        /** How much longer an arm or a leg may get to reach its place. */
        const val STRETCH = 1.3f
        /** The middle of the body, which it turns about head over heels, mm. */
        private const val MIDDLE = 11f
        private const val TOE = 3.2f; private const val HEEL = 2.0f
        private val FIRST = intArrayOf(Bone.ArmL.ordinal, Bone.ArmR.ordinal, Bone.ThighL.ordinal, Bone.ThighR.ordinal)
    }
}
