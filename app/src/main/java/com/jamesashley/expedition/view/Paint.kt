package com.jamesashley.expedition.view

import kotlin.math.pow

/**
 * The poster's twelve colours (design/gdd/rope-and-party.md, Visual/Audio Requirements) and nothing else. Written as sRGB;
 * [r], [g], [b] are linear light, which vertex colours need (ADR-0003). Panels use [argb].
 */
enum class Paint(val srgb: Int) {
    RED(0xD62B1F), BLUE(0x1F6FC0), YELLOW(0xFFC914), PLUM(0x8A4FB0), PINE(0x1E9E5A), ROSE(0xF0629A),
    ROPE(0xFF7A00), STONE(0x5E7487), SNOW(0xF8FAFB), CANVAS(0xF0E2BF), BRASS(0xB58A2C), INK(0x152F4A);

    val r = linear(srgb shr 16 and 255)
    val g = linear(srgb shr 8 and 255)
    val b = linear(srgb and 255)
    val argb: Long get() = 0xFF000000L or srgb.toLong()

    companion object {
        /** Parkas by climber id: Ada, Bram, Cora, Dot, Evan, Fitz. */
        val parkas = arrayOf(RED, BLUE, YELLOW, PLUM, PINE, ROSE)
    }
}

/** Outside the enum on purpose: its companion does not exist yet while the colours are made. */
private fun linear(c: Int) = (c / 255f).pow(2.2f)
