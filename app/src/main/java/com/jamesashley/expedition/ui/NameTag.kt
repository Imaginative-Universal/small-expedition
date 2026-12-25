package com.jamesashley.expedition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamesashley.expedition.kit.ui.Display
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.view.Paint
import com.pico.spatial.ui.design.Text

/**
 * The name beside a figure: ink on canvas, rimmed in climber [id]'s colour, nothing to press. A card of
 * [PanelSize.TAG_W] x [PanelSize.TAG_H] at [PanelSize.TAG_SCALE]. A thin ink line outside the rim holds the yellow one.
 */
@Composable
fun NameTag(name: String, id: Int) {
    val colour = Color((if (id in Paint.parkas.indices) Paint.parkas[id] else Paint.hob).argb)
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        Box(
            Modifier.fillMaxSize().background(Color(Paint.CANVAS.argb), RoundedCornerShape(12.dp)).border(2.dp, Ink.Text, RoundedCornerShape(12.dp))
                .padding(2.dp).border(6.dp, colour, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(name, fontSize = Type.SAY.sp, lineHeight = Type.line(Type.SAY).sp, fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text, maxLines = 1)
        }
    }
}
