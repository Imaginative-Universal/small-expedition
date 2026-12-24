package com.jamesashley.expedition.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/*
 * Renders every sound, every music part alone, every scene and one ride through the whole game to WAV, with the app's own code
 * (tools/studio/audio.sh runs it; audio_report.py measures what it writes). Not part of the app.
 */
fun main(args: Array<String>) {
    val dir = File(args[0]); listOf("sfx", "music").forEach { File(dir, it).mkdirs() }
    // Twice: the first is what a cold start costs, code not yet compiled by the JVM.
    var t = System.nanoTime()
    val band = Band().apply { tune() }; val tuned = (System.nanoTime() - t) / 1e6
    val cost = ArrayList<Pair<String, Double>>(); var audio = 0f
    t = System.nanoTime()
    val made = SOUNDS.map { s -> val a = System.nanoTime(); val pcm = s.render(); app(File(dir, "cache.wav"), s.seconds) { x, _ -> pcm[minOf(Math.round(x * RATE), pcm.size - 1)] }; cost += s.label to (System.nanoTime() - a) / 1e6; audio += s.seconds; pcm }
    File(dir, "cache.wav").delete()
    val all = (System.nanoTime() - t) / 1e6
    println("made cold, written as the app writes them: band %.0f ms, ${SOUNDS.size} sounds %.0f ms (%.1f s of audio), together %.0f ms".format(tuned, all, audio, tuned + all))
    println("slowest: " + cost.sortedByDescending { it.second }.take(8).joinToString { "%s %.0f".format(it.first, it.second) })
    val sheet = StringBuilder("file,level,loop,seconds\n")
    for ((i, s) in SOUNDS.withIndex()) { wav(File(dir, "sfx/${s.label}.wav"), made[i], 1); sheet.append("${s.label},${s.level},${if (s.seam > 0f) 1 else 0},${s.seconds}\n") }
    File(dir, "sfx.csv").writeText(sheet.toString())

    for (p in Part.values()) File(dir, "music/part_${p.name.lowercase()}.wav").let { f -> wav(f, play(Theme.PASS * 1.1f) { b, _ -> b.want(FloatArray(Part.values().size) { i -> if (i == p.ordinal) 1f else 0f }) }, 2) }
    for ((name, g) in scenes()) wav(File(dir, "music/scene_$name.wav"), play(Theme.PASS * 1.1f) { b, _ -> b.want(g) }, 2)
    // One ride: 12 s each, changes at awkward moments, a duck, and a restart at the summit.
    val ride = scenes(); val step = 12.3f; var last = -1
    var most = 0; var blocks = 0; val t0 = System.nanoTime(); val names = ride.keys.toList(); val long = step * names.size + 45f
    val pcm = play(long, Band().apply { tune() }) { b, s ->
        val k = (s / step).toInt().coerceAtMost(names.size - 1)
        if (k != last) { last = k; if (names[k] == "summit") b.cue(4.1f) }
        b.level = if (s % 20f in 5f..8f) 0.4f else 1f
        b.want(ride.getValue(names[k])); most = maxOf(most, b.busy); blocks++
    }
    println("ride: %s; at most $most notes at once; %.3f ms a block of %.1f ms".format(names.joinToString(" "), (System.nanoTime() - t0) / 1e6 / blocks, 512e3 / RATE))
    wav(File(dir, "music/ride.wav"), pcm, 2)
}

private fun scenes(): LinkedHashMap<String, FloatArray> {
    val out = LinkedHashMap<String, FloatArray>()
    fun put(name: String, set: Mood.() -> Unit) { out[name] = Mood().apply(set).gains.copyOf() }
    put("title") { title() }; put("camp") { show(Scene.Camp, 0) }
    for (n in intArrayOf(1, 3, 6)) put("climb$n") { show(Scene.Climb, n) }
    put("night") { show(Scene.Night, 6) }; put("storm") { show(Scene.Storm, 6) }; put("hob") { show(Scene.Storm, 7, hob = true) }
    put("summit") { show(Scene.Summit, 6) }; put("settled") { show(Scene.Summit, 6, passes = 1) }; put("dusk") { show(Scene.Dusk, 6) }
    return out
}

private fun play(seconds: Float, band: Band = Band().apply { tune() }, each: (Band, Float) -> Unit): FloatArray {
    val n = (seconds * RATE / 512).toInt(); val out = FloatArray(n * 1024); val block = FloatArray(1024)
    for (i in 0 until n) { each(band, i * 512f / RATE); band.render(block, 512); block.copyInto(out, i * 1024) }
    return out
}

/** What kit Sfx.wav does with each sound, so that the time counts it. */
private fun app(f: File, seconds: Float, g: (Float, kotlin.random.Random) -> Float) {
    val n = (RATE * seconds).toInt(); val r = kotlin.random.Random(1); val d = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until n) d.putShort((g(i / RATE.toFloat(), r).coerceIn(-1f, 1f) * 32000).toInt().toShort())
    f.writeBytes(d.array())
}

private fun wav(f: File, x: FloatArray, channels: Int) {
    val d = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    d.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(channels.toShort())
        .putInt(RATE).putInt(RATE * 2 * channels).putShort((2 * channels).toShort()).putShort(16).put("data".toByteArray()).putInt(x.size * 2)
    for (v in x) d.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
    f.writeBytes(d.array())
}
