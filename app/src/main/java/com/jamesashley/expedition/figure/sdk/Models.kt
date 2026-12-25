package com.jamesashley.expedition.figure.sdk

import android.content.res.AssetManager
import com.jamesashley.expedition.figure.Finds
import com.jamesashley.expedition.figure.Paints
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.figure.Sxm
import com.jamesashley.expedition.view.Paint
import java.nio.ByteBuffer

/** Reads art/'s models out of the app, in the poster's colours. Any thread; the climbers are for a background one. */
object Models {
    /** The colours in linear light; index 3 * paint, as [Sxm.Part.paint] names them. */
    val paints: Paints by lazy { Paints(IntArray(Paint.entries.size) { Paint.entries[it].srgb }, IntArray(7) { if (it < 6) Paint.parkas[it].ordinal else Paint.hob.ordinal }) }

    /** A model by its file's name without the ending: `Models.read(context.assets, "tent_open")`. */
    fun read(assets: AssetManager, name: String): Sxm = Sxm.read(ByteBuffer.wrap(assets.open("models/$name.sxm").use { it.readBytes() })).also { if (Paint.entries.size > Paints.POSTER) Finds.dye(name, it) }

    /** The seven, by climber id. */
    fun rigs(assets: AssetManager): List<Rig> = Rig.NAMES.mapIndexed { i, n -> Rig(i, read(assets, n), paints) }
}
