package com.jamesashley.expedition.figure

/**
 * What the party sees of the player, besides the eye: filled in once a frame, before [Cast.step], by whoever knows the hands (view/). What is not known
 * stays false, and then nobody does anything about it. Metres in the root's frame, hand 0 left, 1 right, three floats a hand. Changes nothing in the rules.
 * Example: `val p = cast.player; p.none(); p.tip(1, tip.x, tip.y, tip.z, pinch.closed); p.look(look.x, look.y, look.z)`.
 */
class Player {
    /** The tip of the forefinger, and whether that hand pinches (then it means a rope, not a climber). */
    internal val tip = FloatArray(6); internal val tipOn = BooleanArray(2); internal val shut = BooleanArray(2)
    /** The middle of the thumb; the way the fingers point, a unit vector. */
    internal val thumb = FloatArray(6); internal val thumbOn = BooleanArray(2); internal val ahead = FloatArray(6); internal val aheadOn = BooleanArray(2)
    internal val look = FloatArray(3); internal var looks = false

    /** Nothing is known: at the start of each frame. */
    fun none() { tipOn.fill(false); shut.fill(false); thumbOn.fill(false); aheadOn.fill(false); looks = false }
    fun tip(hand: Int, x: Float, y: Float, z: Float, closed: Boolean) { put(tip, hand, x, y, z); tipOn[hand] = true; shut[hand] = closed }
    fun thumb(hand: Int, x: Float, y: Float, z: Float) { put(thumb, hand, x, y, z); thumbOn[hand] = true }
    fun ahead(hand: Int, x: Float, y: Float, z: Float) { put(ahead, hand, x, y, z); aheadOn[hand] = true }
    /** Where they look, a unit vector. */
    fun look(x: Float, y: Float, z: Float) { look[0] = x; look[1] = y; look[2] = z; looks = true }
    private fun put(a: FloatArray, h: Int, x: Float, y: Float, z: Float) { a[h * 3] = x; a[h * 3 + 1] = y; a[h * 3 + 2] = z }
}
