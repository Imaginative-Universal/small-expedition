package com.jamesashley.expedition.play

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.jamesashley.expedition.kit.Kit
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The summit photographs, one for each expedition (0: Free Climb), kept between launches in the app's own folder. They are
 * drawings of the party made by the game (view/Darkroom): nothing of the player's room is in them.
 */
class Album(context: Context) {
    private val folder = File(context.filesDir, "album")
    /** Expedition to picture, for the journal. */
    val pictures = mutableStateMapOf<Int, Bitmap>()

    suspend fun load() {
        val found = withContext(Dispatchers.IO) { (0..Trip.LAST).mapNotNull { e -> file(e).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.let { e to it } } }
        for ((e, b) in found) if (e !in pictures) pictures[e] = b
        Log.i(Kit.TAG, "album: ${found.size} photographs")
    }

    /** Pastes in [picture] of expedition [e]; the newest replaces the one before. */
    suspend fun keep(e: Int, picture: Bitmap) {
        pictures[e] = picture
        withContext(Dispatchers.IO) {
            try {
                folder.mkdirs(); val part = File(folder, "$e.part")
                part.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                // Whole or not at all: the game may be left at any moment.
                if (!part.renameTo(file(e))) Log.w(Kit.TAG, "album: photograph $e not kept")
            } catch (x: IOException) { Log.w(Kit.TAG, "album: photograph $e not kept", x) }
        }
    }

    private fun file(e: Int) = File(folder, "$e.png")
}
