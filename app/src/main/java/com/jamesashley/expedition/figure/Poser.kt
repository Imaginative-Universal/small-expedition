package com.jamesashley.expedition.figure

/** What [Deeds] and [Rites] build their poses from: short words for the [Pose], and easing over time. Millimetres for Ada's size, radians. Main thread only. */
internal abstract class Poser(protected val rig: Rig, protected val p: Pose, protected val box: Toybox) {
    protected val toys = rig.toys
    protected fun hip(h: Float, z: Float = 0f, x: Float = 0f) { p[Pose.HIP] = h; p[Pose.HIP_Z] = z; p[Pose.HIP_X] = x }
    protected fun trunk(lean: Float, roll: Float = 0f, twist: Float = 0f) { p[Pose.LEAN] = lean; p[Pose.ROLL] = roll; p[Pose.TWIST] = twist }
    protected fun head(nod: Float, turn: Float = 0f, tilt: Float = 0f) { p[Pose.NOD] = nod; p[Pose.TURN] = turn; p[Pose.TILT] = tilt }
    protected fun feet(x: Float, z: Float = 0f, out: Float = 0.2f) { p.foot(false, x, 0f, z, 0f, out); p.foot(true, -x, 0f, z, 0f, out) }
    /** 0 before [a], 1 after [b], soft between. */
    /** A leap: 0 at 0 and 1, 1 half way, 0 outside. */
    protected fun arc(k: Float) = if (k <= 0f || k >= 1f) 0f else 4f * k * (1f - k)
    protected fun ramp(t: Float, a: Float, b: Float) = soft((t - a) / (b - a))
    /** 1 between [a] and [b], coming and going within [e]. */
    protected fun span(t: Float, a: Float, b: Float, e: Float = 0.25f) = soft((t - a) / e) * soft((b - t) / e)
    /** The pose before a second one is mixed over it. */
    protected val was = Pose()
    /** Here, here! On his toes, both arms over his head from side to side, a moment at each. */
    protected fun hail(t: Float) {
        val q = soft(kotlin.math.sin(t * 7.2f) * 1.9f) - soft(-kotlin.math.sin(t * 7.2f) * 1.9f); val up = ramp(t, 0f, 0.2f); p[Pose.HOP] = 5.5f * kotlin.math.abs(kotlin.math.cos(t * 7.2f)) * up; p[Pose.LONG] = 1.2f * up
        hip(0.5f * up, 0f, 0.8f * q * up); trunk(-0.04f, 0.17f * q * up); feet(3.8f, 0f, 0.3f); p.hand(false, 11.5f + 5.5f * q, 28.5f - 2.5f * q, 2f, up); p.hand(true, -11.5f + 5.5f * q, 28.5f + 2.5f * q, 2f, up); head(0.18f * up, 0f, 0.14f * q * up)
        box.strokes.joy(span(t % 2.4f, 0.1f, 1.5f, 0.14f), 11f)
    }
    protected fun sit() { p[Pose.HIP] = -4.4f; p[Pose.HIP_Z] = -1f; p.foot(false, 3.0f, 0f, 6.2f, -0.5f, 0.3f); p.foot(true, -3.0f, 0f, 6.2f, -0.5f, 0.3f) }
}
