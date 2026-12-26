package com.jamesashley.expedition.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/** True inside a won result card's picture: there the wood-cut that stands in for the photograph is what Hob left ([FindArt]). */
internal val LocalWonCard = compositionLocalOf { false }
/** On the card of a climb that the dark ended: the picture is the same mountain at night. */
internal val LocalDuskCard = compositionLocalOf { false }

/**
 * Expedition [id]'s wood-cut picture (1..8; 0 Free Climb), filling [modifier] and cut at its edges; it is made for 100 x 60.
 * [climbed] false: printed in INK and tints of it on CANVAS.
 */
@Composable
fun Woodcut(id: Int, modifier: Modifier, climbed: Boolean = true) {
    val find = LocalWonCard.current && id in 1..8
    val dusk = LocalDuskCard.current
    val cuts = remember(id, climbed, find, dusk) { if (find) FindArt.picture(id) else if (dusk) Art.dusk(id) else if (climbed) Art.picture(id) else Art.unclimbed(id) }
    Cuts(cuts, Art.W, Art.H, modifier)
}

/** Draws [cuts], made for a [w] x [h] field, filling [modifier] and cut at its edges. */
@Composable
internal fun Cuts(cuts: List<Cut>, w: Float, h: Float, modifier: Modifier) {
    val paths = remember(cuts) {
        cuts.map { c ->
            val path = Path().apply {
                moveTo(c.pts[0], c.pts[1])
                for (i in 2 until c.pts.size step 2) lineTo(c.pts[i], c.pts[i + 1])
                if (c.line <= 0f) close()
            }
            Triple(path, Color(c.argb), if (c.line > 0f) Stroke(c.line, cap = StrokeCap.Round, join = StrokeJoin.Round) else null)
        }
    }
    Canvas(modifier) {
        val k = maxOf(size.width / w, size.height / h)
        clipRect {
            translate((size.width - w * k) / 2f, (size.height - h * k) / 2f) {
                scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    for ((path, color, stroke) in paths) if (stroke == null) drawPath(path, color) else drawPath(path, color, style = stroke)
                }
            }
        }
    }
}
