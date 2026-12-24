package com.jamesashley.expedition.kit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text

/**
 * A panel's heading: bold, wide-spaced lettering in the text colour over one rule in the accent (its bright form). The game's panels and the
 * kit's menu share it. [size] in sp, [spacing] between letters in sp. Stands in a column that centres its children.
 */
@Composable
fun Heading(text: String, size: Int = 30, spacing: Int = 4) {
    Text(text, fontSize = size.sp, fontFamily = Display, fontWeight = FontWeight.Bold, color = Ink.Text,
        letterSpacing = spacing.sp, textAlign = TextAlign.Center, maxLines = 2)
    Box(Modifier.width(360.dp).height(4.dp).background(Ink.CyanDim))
}
