package com.jamesashley.expedition.figure

import kotlin.math.cos
import kotlin.math.sin

/**
 * Small drawn signs beside a figure, as on a poster: for what a body of forty pixels cannot say. Flat, edged in ink, always square to the player, a handful of
 * faces each. Put while the pose is made, gone with it in the same frame. [you]: the way to the player's eye in the climber's own frame, radians. Main thread only.
 * Example: `strokes.sweat(t)` in each frame of a pose that costs an effort.
 */
internal class Strokes(rig: Rig, private val box: Toybox) {
    private val toys = rig.toys
    var you = 0f

    /** [u] to the player's right of the feet, [v] up, [w] toward the player, mm. */
    private fun at(f: Flesh, u: Float, v: Float, w: Float, s: Float, rz: Float = 0f) { val c = cos(you); val n = sin(you); box.sign(f, u * c + w * n, v, -u * n + w * c, you, rz, s) }

    /** Three rays over the head, [k] 0..1 long: hooray. [high]: how far off the ground they are. */
    fun joy(k: Float, high: Float = 0f) { if (k < 0.05f) return; for (i in -1..1) at(toys.ray, i * 10.5f, high + HEAD + 12.5f - 3.2f * i * i, 2f, 0.9f * k, -0.62f * i) }
    /** Two bows beside a mitten that waves, at ([u], [v]); [side] +1: to the player's right of it. */
    fun wave(k: Float, u: Float, v: Float, side: Float) { if (k > 0.05f) at(toys.bow, u + side * 7.5f, v, 2f, k, if (side > 0f) 0f else PI) }
    /** Three stars that go round the head, [high] over the ground: that hurt. */
    fun stars(k: Float, t: Float, high: Float) { if (k < 0.05f) return; for (i in 0..2) { val a = t * 5f + i * 2.0944f; at(toys.star, 16f * cos(a), high + 11f - 3f * sin(a), 9f * sin(a), k * (1.45f + 0.3f * sin(a))) } }
    /** Two drops, one after the other, off the head and down. */
    fun sweat(t: Float) { for (i in 0..1) { val q = (t * 1.15f + 0.5f * i) % 1f; val s = if (i == 0) 1f else -1f; at(toys.drop, s * (10f + 9f * q), HEAD + 4f + 16f * q * (1f - q) * 1.6f - 7f * q, 3f, 1f - 0.4f * q, -s * 0.5f) } }
    /** A cloud from ([u], [v]), grows and goes within a second from [t] = 0. */
    fun puff(t: Float, u: Float, v: Float, side: Float, big: Float = 1f) { if (t <= 0f || t >= 1f) return; val s = big * soft(t / 0.2f) * (1f - soft((t - 0.65f) / 0.35f)); at(toys.puff, u + side * 9f * soft(t), v + 4f * t, 5f, s, 0f) }
    /** A jagged line on either side: how cold it is. */
    fun shiver(k: Float, t: Float) { if (k < 0.05f) return; val j = if ((t * 11f).toInt() % 2 == 0) 0.8f else -0.8f; at(toys.jag, -14.5f + j, 13f, 1f, k); at(toys.jag, 14.5f + j, 13f, 1f, k) }

    private companion object { const val PI = 3.1415927f; const val HEAD = 21f }
}
