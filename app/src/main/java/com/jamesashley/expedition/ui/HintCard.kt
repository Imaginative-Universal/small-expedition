package com.jamesashley.expedition.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.kit.ui.Plate
import kotlinx.coroutines.delay

/** How long a frame stays, ms: the three have been seen in two seconds, and the last, the effect, stays a little. */
private const val FRAME_MS = 700L
private const val LAST_MS = 1300L

/**
 * One small wordless card, [PanelSize.HINT_W] x [PanelSize.HINT_H] dp, for a player who has done nothing for a while:
 * what a hand does ([gaze]: what eyes and a pinch do), in three frames that take turns. No buttons. When to show it,
 * where and for how long is the caller's.
 */
@Composable
fun HintCard(idea: Hint, gaze: Boolean) {
    val frames = remember(idea, gaze) { HintArt.frames(idea, gaze) }
    var frame by remember(idea, gaze) { mutableIntStateOf(0) }
    // By the clock, not Compose's frame clock: see the kit's Plate on panels that were parked.
    LaunchedEffect(idea, gaze) { while (true) { delay(if (frame == frames.size - 1) LAST_MS else FRAME_MS); frame = (frame + 1) % frames.size } }
    Plate(Modifier.fillMaxSize(), corner = 12.dp, opens = false) {
        Box(Modifier.fillMaxSize().padding(6.dp)) {
            Cuts(frames[frame], HintArt.W, HintArt.H, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().border(2.dp, Ink.Text, RoundedCornerShape(2.dp)))
        }
    }
}
