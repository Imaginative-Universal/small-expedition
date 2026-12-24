package com.jamesashley.expedition.view

import android.content.Context
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.kit.scene.Pen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** The models of assets/models, read once each. [load] before use. */
internal class Shed(private val context: Context) {
    private val all = HashMap<String, Sxm>()
    /** Reads the files, away from the main thread. */
    suspend fun load(vararg names: String) = withContext(Dispatchers.IO) { for (n in names) if (n !in all) all[n] = Sxm.read(ByteBuffer.wrap(context.assets.open("models/$n.sxm").use { it.readBytes() })) }
    operator fun get(name: String): Sxm = all.getValue(name)
}

/**
 * Draws the parts of [m] that [only] names, in the pen's frame (millimetres), under the figures' light (ADR-0003's
 * direction, never under 0.35 as the art bible asks). [turn]: how far the frame is turned about +y against the light's.
 * A part named "glass" shines by itself in a lit lantern. [k] darkens all of it.
 */
internal fun Pen.model(m: Sxm, turn: Float = 0f, k: Float = 1f, only: (String) -> Boolean = { true }) {
    val c = cos(turn); val s = sin(turn); val was = shade; shade = false
    for (part in m.parts) {
        if (!only(part.name)) continue
        val glass = part.name == "glass"
        part.each { f, p, n ->
            val d = (c * n[0] + s * n[2]) * 0.4466f + n[1] * 0.7443f + (-s * n[0] + c * n[2]) * 0.4962f
            val v = k * if (glass) 1f else max(0.35f, 0.335f + 0.595f * d) * part.shade[f] / 200f
            paint(PAINTS[part.paint[f].coerceAtMost(PAINTS.size - 1)], v)
            quad(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11], n[0], n[1], n[2])
        }
    }
    shade = was
}
private val PAINTS = Paint.values()
