package com.jamesashley.expedition.view

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.jamesashley.expedition.ui.Woodcut

/**
 * The result card's picture: the photograph from [PeakView.photograph], or the wood-cut of expedition [id] while there is
 * none. Fits ResultPanel's `photo`: `photo = { m -> Snapshot(photo.value, id, m) }`.
 */
@Composable
fun Snapshot(photo: Bitmap?, id: Int, modifier: Modifier) {
    if (photo == null) { Woodcut(id, modifier); return }
    val image = remember(photo) { photo.asImageBitmap() }
    Image(image, contentDescription = "The party at the summit", modifier = modifier, contentScale = ContentScale.Crop)
}
