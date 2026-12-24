package com.jamesashley.expedition.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.jamesashley.expedition.kit.ui.Palette
import com.jamesashley.expedition.view.Paint

/*
 * The panels' colours are Paint's, plus darker or paler shades where lettering needs 4.5:1 on canvas: signal red as
 * text reaches only 3.9:1, so lettering and red buttons use TEXT_RED (5.1:1). The pure red stays for rules and art.
 */
private const val TEXT_RED = 0xFFB3241A
private const val INK_SOFT = 0xFF3D5470     // 6.0:1 on canvas
private const val CANVAS_LOW = 0xFFECDDB8   // foot of the paper
private const val PAPER_LIGHT = 0xFFF8F1DC  // the quiet buttons on canvas
private const val BRASS_DARK = 0xFF7D5B12   // 4.8:1 on canvas
private const val INK_LINE = 0x66152F4AL
private const val INK_HOVER = 0x12152F4AL    // kept faint: red lettering must still read over it
private const val INK_PRESSED = 0x1F152F4AL

/** The kit's theme colours for the poster look: the menu bar and the kit's own panels use them too. */
fun posterPalette() = Palette(
    ground = Color(Paint.CANVAS.argb), raised = Color(PAPER_LIGHT), line = Color(INK_LINE),
    accent = Color(TEXT_RED), accentDim = Color(Paint.RED.argb), text = Color(Paint.INK.argb), text2 = Color(INK_SOFT),
    warm = Color(BRASS_DARK), red = Color(TEXT_RED), tintTop = Color(Paint.CANVAS.argb), tintLow = Color(CANVAS_LOW),
    hover = Color(INK_HOVER), pressed = Color(INK_PRESSED), paper = true,
)

/** The title's picture: a sun, three peaks, a drooping rope and the six on it. Drawn to whatever room it is given. */
@Composable
internal fun PosterPicture(modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height
    drawCircle(Color(Paint.YELLOW.argb), h * 0.17f, Offset(w * 0.73f, h * 0.22f))
    peak(0.24f, 0.22f, 0.27f, Color(Paint.BLUE.argb))
    peak(0.76f, 0.34f, 0.24f, Color(Paint.STONE.argb))
    peak(0.50f, 0.02f, 0.27f, Color(Paint.INK.argb))
    // The rope: a parabola between two pegs, as straight pieces.
    fun on(t: Float) = Offset(w * (0.12f + 0.76f * t), h * (0.48f + 0.10f * t + 0.30f * 4f * t * (1f - t)))
    for (i in 0 until ROPE_PIECES) drawLine(Color(Paint.ROPE.argb), on(i / ROPE_PIECES.toFloat()), on((i + 1f) / ROPE_PIECES), 4.dp.toPx())
    for (t in floatArrayOf(0f, 1f)) drawCircle(Color(Paint.BRASS.argb), 5.dp.toPx(), on(t))
    Paint.parkas.forEachIndexed { i, p -> parka(p, on((i + 1f) / (Paint.parkas.size + 1)), 9.dp.toPx(), true) }
}

private const val ROPE_PIECES = 32

/** A snow-capped peak standing on the foot of the picture; [x], [top] and [half] are fractions of its width or height. */
private fun DrawScope.peak(x: Float, top: Float, half: Float, rock: Color) {
    val w = size.width; val h = size.height
    fun triangle(foot: Float, reach: Float, color: Color) = drawPath(Path().apply {
        moveTo(w * x, h * top)
        lineTo(w * (x + reach), foot)
        lineTo(w * (x - reach), foot)
        close()
    }, color)
    triangle(h, half, rock)
    triangle(h * (top + (1f - top) * CAP), half * CAP, Color(Paint.SNOW.argb))
}

private const val CAP = 0.28f

/** One climber's dot, ink-rimmed so that yellow and rose hold on canvas; hollow when [filled] is false. */
internal fun DrawScope.parka(paint: Paint, at: Offset, r: Float, filled: Boolean) {
    val rim = 2.dp.toPx()
    if (filled) {
        drawCircle(Color(paint.argb), r, at)
        drawCircle(Color(Paint.INK.argb), r, at, style = Stroke(rim))
    } else {
        drawCircle(Color(paint.argb), r - rim, at, style = Stroke(rim * 2f))
    }
}
