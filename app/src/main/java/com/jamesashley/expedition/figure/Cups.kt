package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * One cup too many (design/story.md 1): once Fitz is out of the tent seven cups stand at the front edge of the camp, six together and Hob's a little apart, in his color. Expeditions 1 to 8 only.
 * On the side the first rope does not leave by; clear of the tent, the coil and the middle, where the rope is tied. They stay as long as the mountain does. Changes nothing in the rules. Drawn
 * with one of the figures ([Figure.cups]). [step] allocates nothing. Main thread only. Example: `cups.step(run, dt, fade); figure.cups = cups`.
 */
internal class Cups(private val toys: Toys) {
    private val m = FloatArray(N * 12); private val mat = Mat(); private val x = FloatArray(N); private val y = FloatArray(N); private val z = FloatArray(N); private var of: Level? = null; private var yaw = 0f; private var fade = 1f
    /** Seconds since the first of them was put down, below 0 before. */
    var clock = -1f; private set
    val visible get() = clock > 0f && fade > 0.02f
    /** Where cup [i] stands, 6 is Hob's: x and z, metres. For tests and pictures. */
    fun atX(i: Int) = x[i]
    fun atZ(i: Int) = z[i]

    fun step(run: Run, dt: Float, fade: Float) {
        val level = run.level; val camp = run.anchors.firstOrNull(); if (level == null || camp == null || level.id !in 1..8) { clock = -1f; of = null; return }
        if (of !== level) { of = level; clock = -1f }; this.fade = fade
        if (clock < 0f) { val all = run.climbers; for (i in all.indices) if (all[i].id == Figure.FITZ && all[i].state != ClimberState.Tent) clock = 0f; if (clock < 0f) return; val b = run.basket; place(level, camp, b != null && abs(b.at.y - camp.at.y) < 0.05f && b.at.to(camp.at) < 0.09f) }
        clock += dt
        for (i in 0 until N) { val k = ((clock - WAIT - EVERY * i) / 0.18f).coerceIn(0f, 1f); val s = 0.001f * Figure.MAN * fade * k * (1f + 0.5f * (1f - k) * k); val o = i * 12
            mat.one(m, o); m[o + 3] = x[i]; m[o + 7] = y[i]; m[o + 11] = z[i]; mat.turnY(m, o, yaw + i * 0.9f); mat.scale(m, o, s, s, s) }
    }
    private fun place(l: Level, a: Anchor, basket: Boolean) {
        var ox = a.normal.x; var oz = a.normal.z; for (i in l.ledges.indices) if (l.ledges[i].key == a.key) { ox = l.ledges[i].out.x; oz = l.ledges[i].out.z }; yaw = atan2(ox, oz); val c = cos(yaw); val s = sin(yaw)
        // Away from the first rope.
        val first = l.legs.firstOrNull(); val to = first?.way?.firstOrNull() ?: first?.goal; var side = -1f; for (i in l.ledges.indices) if (l.ledges[i].key == to) { val q = l.ledges[i].at; if ((q.x - a.at.x) * c - (q.z - a.at.z) * s < 0f) side = 1f }
        // Before all who wait; where the basket stands there (7) or they sit round the lamp (night, 5) at the side's corner.
        val corner = basket || l.sky == Sky.Night; val mu = if (corner) CORNER_U else U; val mv = if (corner) CORNER_V else V
        for (i in 0 until N) { val u = side * (mu + if (i == 6) APART else (i % 3 - 1) * STEP); val v = mv + if (i == 6) 0.007f else (i / 3) * STEP; x[i] = a.at.x + c * u + s * v; y[i] = a.at.y; z[i] = a.at.z - s * u + c * v }
    }
    fun write(b: Batch, r: Float, g: Float, bl: Float) { if (visible) for (i in 0 until N) if (m[i * 12] != 0f || m[i * 12 + 2] != 0f) b.add(if (i == 6) toys.hobTin else toys.tin, m, i * 12, r, g, bl) }

    companion object {
        const val N = 7
        /** The middle of the six, to the side of the camp's middle and out from the face; from one to the next; Hob's from the middle of the six, toward the camp's middle. Metres. */
        private const val U = 0.036f; private const val V = 0.039f; private const val CORNER_U = 0.063f; private const val CORNER_V = 0.036f; private const val STEP = 0.0092f; private const val APART = -0.0195f
        /** Seconds from Fitz's coming out to the first cup, and from each to the next. */
        private const val WAIT = 0.8f; private const val EVERY = 0.16f
    }
}
