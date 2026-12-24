package com.jamesashley.expedition.audio

import java.io.File
import java.io.RandomAccessFile

/**
 * The version of the recipe: a checksum of all samples of all [SOUNDS]. Sounds kept by an app with another one are thrown away.
 * SoundTest fails when a sound has changed and this has not, and says the new value.
 */
internal const val RECIPE = 0xcb4e1e70.toInt()

/**
 * The finished sounds as WAV files in the app's cache, so that only the first launch has to make them. A file is written beside its
 * place and then moved there, so one that is there is whole; the system may empty the cache at any time, then they are made again.
 */
internal class Store(private val cache: File, recipe: Int = RECIPE) {
    private val dir = File(cache, "%s%08x".format(FOLDER, recipe))

    /** The file of [s], or null if it is not there or not whole. */
    fun find(s: Sound): File? {
        val f = File(dir, "${s.label}.wav")
        val whole = runCatching {
            f.length() > HEAD && RandomAccessFile(f, "r").use { r -> r.seek(HEAD - 4L); Integer.reverseBytes(r.readInt()) + HEAD == f.length().toInt() }
        }.getOrDefault(false)
        return if (whole) f else null
    }

    /** Makes [s] and keeps it. Slow. Throws when the disk will not have it. */
    fun make(s: Sound): File {
        dir.mkdirs()
        val part = File(dir, "${s.label}.part"); val f = File(dir, "${s.label}.wav")
        part.writeBytes(wav(s.render()))
        if (!part.renameTo(f)) { f.delete(); check(part.renameTo(f)) { "cannot write ${f.name}" } }
        return f
    }

    /** Takes away what older versions of the game left: other recipes' folders and the files of before there were folders. */
    fun tidy() {
        cache.listFiles()?.forEach { f ->
            if (f.isDirectory && f.name.startsWith(FOLDER) && f != dir) f.deleteRecursively()
            else if (f.isFile && f.name.startsWith("expedition_") && f.name.endsWith(".wav")) f.delete()
        }
    }

    companion object {
        private const val FOLDER = "sounds-"
        const val HEAD = 44

        /** [x] as a mono 16-bit WAV, as loud as the kit's Sfx writes them. */
        fun wav(x: FloatArray): ByteArray {
            val b = ByteArray(HEAD + x.size * 2); var at = 0
            fun word(s: String) { for (c in s) b[at++] = c.code.toByte() }
            fun int(v: Int) { for (k in 0..3) b[at++] = (v shr (8 * k)).toByte() }
            fun short(v: Int) { b[at++] = v.toByte(); b[at++] = (v shr 8).toByte() }
            word("RIFF"); int(36 + x.size * 2); word("WAVE")
            word("fmt "); int(16); short(1); short(1); int(RATE); int(RATE * 2); short(2); short(16)
            word("data"); int(x.size * 2)
            for (v in x) { val s = (v.coerceIn(-1f, 1f) * 32000f).toInt(); b[at++] = s.toByte(); b[at++] = (s shr 8).toByte() }
            return b
        }
    }
}
