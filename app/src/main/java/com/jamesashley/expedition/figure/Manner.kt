package com.jamesashley.expedition.figure

/**
 * How each of the seven carries themselves (rope-and-party.md rule 16; art bible, section 4): the tuning values of the
 * poses. Lengths in millimetres for Ada's size, angles in radians.
 */
class Manner(
    /** Metres walked in two steps. */
    val stride: Float,
    /** How high the body bobs, how far it rocks to the side, how far it leans forward, how high a foot is lifted. */
    val bob: Float, val rock: Float, val lean: Float, val lift: Float,
    /** Leaves the ground at each step by this much. */
    val spring: Float,
    /** How far the arms swing, and how far out they are held. */
    val swing: Float, val wide: Float,
    /** The head's own way of being held: up is above 0. */
    val nod: Float,
    /** How fast idle things go. */
    val pace: Float,
) {
    companion object {
        val of = listOf(
            // Ada marches, chin up.
            Manner(0.019f, 0.9f, 0.07f, 0.10f, 2.4f, 0f, 4.6f, 7.4f, 0.14f, 1f),
            // Bram plods: half the rate, half as high again.
            Manner(0.030f, 1.7f, 0.20f, 0.24f, 2.2f, 0f, 3.0f, 8.6f, 0.02f, 0.55f),
            // Cora sways, arms wide.
            Manner(0.018f, 1.1f, 0.17f, 0.04f, 2.6f, 0.4f, 2.6f, 10.2f, 0.10f, 1.1f),
            // Dot runs on her toes, twice as quick.
            Manner(0.0115f, 0.8f, 0.09f, 0.16f, 2.6f, 1.5f, 3.6f, 8.8f, 0.16f, 1.9f),
            // Evan creeps, knees bent, holds his straps.
            Manner(0.015f, 0.6f, 0.07f, 0.26f, 1.7f, 0f, 0.6f, 4.9f, -0.10f, 1.2f),
            // Fitz strolls, leans back.
            Manner(0.021f, 1.0f, 0.12f, -0.08f, 2.4f, 0f, 3.6f, 8.0f, 0.10f, 0.8f),
            // Hob has long legs and long strides.
            Manner(0.026f, 1.3f, 0.10f, 0.08f, 3.2f, 0f, 5.0f, 7.8f, 0.08f, 0.9f),
        )
    }
}
