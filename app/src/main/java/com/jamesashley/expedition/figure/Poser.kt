package com.jamesashley.expedition.figure

/** What [Deeds] and [Rites] build their poses from: short words for the [Pose], and easing over time. Millimetres for Ada's size, radians. Main thread only. */
internal abstract class Poser(protected val rig: Rig, protected val p: Pose, protected val box: Toybox) {
    protected val toys = rig.toys
    protected fun hip(h: Float, z: Float = 0f, x: Float = 0f) { p[Pose.HIP] = h; p[Pose.HIP_Z] = z; p[Pose.HIP_X] = x }
    protected fun trunk(lean: Float, roll: Float = 0f, twist: Float = 0f) { p[Pose.LEAN] = lean; p[Pose.ROLL] = roll; p[Pose.TWIST] = twist }
    protected fun head(nod: Float, turn: Float = 0f, tilt: Float = 0f) { p[Pose.NOD] = nod; p[Pose.TURN] = turn; p[Pose.TILT] = tilt }
    protected fun feet(x: Float, z: Float = 0f, out: Float = 0.2f) { p.foot(false, x, 0f, z, 0f, out); p.foot(true, -x, 0f, z, 0f, out) }
    /** 0 before [a], 1 after [b], soft between. */
    protected fun ramp(t: Float, a: Float, b: Float) = soft((t - a) / (b - a))
    /** 1 between [a] and [b], coming and going within [e]. */
    protected fun span(t: Float, a: Float, b: Float, e: Float = 0.25f) = soft((t - a) / e) * soft((b - t) / e)
    protected fun sit() { p[Pose.HIP] = -4.4f; p[Pose.HIP_Z] = -1f; p.foot(false, 3.0f, 0f, 6.2f, -0.5f, 0.3f); p.foot(true, -3.0f, 0f, 6.2f, -0.5f, 0.3f) }
}
