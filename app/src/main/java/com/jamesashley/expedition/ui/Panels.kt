package com.jamesashley.expedition.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamesashley.expedition.kit.pressName
import com.jamesashley.expedition.kit.ui.Display
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.kit.ui.Plate
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.view.Paint
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text

/** Panel sizes in dp. */
object PanelSize { const val TITLE_W = 560; const val TITLE_H = 340; const val RESULT_W = 620; const val RESULT_H = 460 }

/** By climber id (GDD rule 16). */
private val NAMES = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz")

/** A poster's lettering: bold, wide-spaced capitals in ink, over one signal-red rule. */
@Composable
private fun Heading(text: String, size: Int, spacing: Int) {
    Text(text, fontSize = size.sp, fontFamily = Display, fontWeight = FontWeight.Bold, color = Ink.Text,
        letterSpacing = spacing.sp, textAlign = TextAlign.Center, maxLines = 2)
    Box(Modifier.width(360.dp).height(4.dp).background(Color(Paint.RED.argb)))
}

/** The name, one line, the picture and Begin (pressed by autoplay as "begin"). */
@Composable
fun TitlePanel(begin: () -> Unit) {
    Plate(Modifier.fillMaxSize(), opens = false) {
        Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading("SMALL EXPEDITION", 40, 4)
            Text("Six climbers. Your room. One coil of rope.", fontSize = 20.sp, color = Ink.Text, maxLines = 1)
            PosterPicture(Modifier.fillMaxWidth().weight(1f))
            Button(onClick = begin, modifier = Modifier.pressName("begin").width(360.dp).height(68.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink.Cyan, contentColor = Ink.Ground),
            ) { Text("BEGIN", fontSize = 24.sp, fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = 6.sp) }
        }
    }
}

/**
 * The end of a run; [result] null: nothing to show yet. Autoplay presses "again" and "result/quit" (button names are
 * one list for all panels, and "quit" is the menu bar's).
 */
@Composable
fun ResultPanel(result: Result?, again: () -> Unit, quit: () -> Unit) {
    if (result == null) return
    val words = remember(result) { resultText(result) }
    Plate(Modifier.fillMaxSize(), opens = false) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            Heading(words.heading, 32, 2)
            Text(words.detail, fontSize = 22.sp, color = Ink.Text, maxLines = 1)
            RollCall(result.there)
            Button(onClick = again, modifier = Modifier.pressName("again").width(440.dp).height(80.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink.Cyan, contentColor = Ink.Ground),
            ) { Text("Restart", fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            Button(onClick = quit, modifier = Modifier.pressName("result/quit").width(240.dp).height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink.Text, contentColor = Ink.Ground),
            ) { Text("Quit", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Six parka-coloured dots with their names; filled for those who reached the highest flag. */
@Composable
private fun RollCall(there: BooleanArray) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        NAMES.forEachIndexed { i, name ->
            val on = there.getOrElse(i) { false }
            Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(40.dp)) { parka(Paint.parkas[i], Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f - 2.dp.toPx(), on) }
                Text(name, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) Ink.Text else Ink.Text2, maxLines = 1)
            }
        }
    }
}
