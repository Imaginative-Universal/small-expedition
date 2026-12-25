package com.jamesashley.expedition.sim

import kotlin.math.sqrt

/**
 * Where the player looks when only the face tells (full-game-rules.md, "Without eye tracking"): a face points beside what the eyes are
 * on, always about the same way. Whoever takes a thing means that thing, so each pinch shows by how much; that holds for the
 * rest of the pull, and what ropes that were tied have shown holds from then on. Offsets are tangents to the right and up.
 */
internal class Face(private val tu: Tuning) {
    private var x = 0f; private var y = 0f
    /** What the pinch of the pull that runs has shown. */
    private var px = 0f; private var py = 0f; private var pulls = false
    /** The last measured, by [measure]. */
    private var mx = 0f; private var my = 0f

    /** The look that is meant by the face's [l]. */
    fun meant(l: P3): P3 {
        val a = if (pulls) px else x; val b = if (pulls) py else y; if (a == 0f && b == 0f) return l
        val k = sqrt(l.x * l.x + l.z * l.z); if (k < LEVEL) return l
        // To the right: (-z, 0, x) / k; up: across both.
        val rx = -l.z / k; val rz = l.x / k; val ux = -l.x * l.y / k; val uz = -l.z * l.y / k
        return P3(l.x + rx * a + ux * b, l.y + k * b, l.z + rz * a + uz * b).unit()
    }
    private fun measure(eye: P3, l: P3, at: P3): Boolean {
        val k = sqrt(l.x * l.x + l.z * l.z); if (k < LEVEL) return false
        val dx = at.x - eye.x; val dy = at.y - eye.y; val dz = at.z - eye.z; val f = dx * l.x + dy * l.y + dz * l.z; if (f <= 0f) return false
        mx = (dz * l.x - dx * l.z) / k / f; my = (dy * k - (dx * l.x + dz * l.z) * l.y / k) / f
        val far = sqrt(mx * mx + my * my); val most = kotlin.math.tan(Math.toRadians(tu.gazeFace.toDouble())).toFloat(); if (far > most) { mx *= most / far; my *= most / far }; return true
    }
    /** A pull begins at [at], with the face along [l]. */
    fun takes(eye: P3, l: P3, at: P3) { if (measure(eye, l, at)) { px = mx; py = my; pulls = true } }
    /** It has ended in a rope to [at]: both ends were meant, if they show about the same; else one of them was a mistake. */
    fun ties(eye: P3, l: P3, at: P3) { if (pulls && measure(eye, l, at) && sqrt((px - mx) * (px - mx) + (py - my) * (py - my)) <= ALIKE) { x += ((px + mx) / 2 - x) * LEARNS; y += ((py + my) / 2 - y) * LEARNS } }
    fun ends() { pulls = false }
    /** A rope has shown the offset. */
    val taught get() = x != 0f || y != 0f

    private companion object { /** How much of what a rope has shown is believed; a look nearly straight up or down has no right and left. */ const val LEARNS = 0.7f; /** 4 degrees. */ const val ALIKE = 0.07f; const val LEVEL = 0.2f }
}
