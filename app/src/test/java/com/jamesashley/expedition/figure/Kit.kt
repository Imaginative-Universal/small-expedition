package com.jamesashley.expedition.figure

import java.io.File
import java.nio.ByteBuffer

/** What the figure tests share: the real models, in the poster's colours. */
internal object Kit {
    private val dir = listOf("app/src/main/assets/models", "src/main/assets/models").map(::File).first { it.isDirectory }
    val files: List<File> = dir.listFiles { f -> f.name.endsWith(".sxm") }!!.sortedBy { it.name }
    fun model(name: String) = Sxm.read(ByteBuffer.wrap(File(dir, "$name.sxm").readBytes()))
    /** view/Paint.kt's, which needs no SDK but lies in a folder that does. */
    val paints = Paints(intArrayOf(0xD62B1F, 0x1F6FC0, 0xFFC914, 0x8A4FB0, 0x1E9E5A, 0xF0629A, 0xFF7A00, 0x5E7487, 0xF8FAFB, 0xF0E2BF, 0xB58A2C, 0x152F4A, 0x9ED9E8, 0x8C9296, 0x9A5B34), intArrayOf(0, 1, 2, 3, 4, 5, 13))
    val rigs: List<Rig> by lazy { Rig.NAMES.mapIndexed { i, n -> Rig(i, model(n), paints) } }
}
