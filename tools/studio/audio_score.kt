package com.jamesashley.expedition.audio

import java.io.File
import kotlin.math.pow
import kotlin.math.sin

/*
 * The score of the contest video (tools/studio/audio.sh score): the shots of production/contest/video.md in seconds, and for each what is heard, from the game's own music, voices and
 * sounds. Every cue counts from the start of its shot, so another cut needs only other numbers in [SHOTS]. Not part of the app.
 */
private val SHOTS = floatArrayOf(7.9f, 4.8f, 4.2f, 4.9f, 4.8f, 5.6f, 6.4f, 3.8f, 5.4f, 6.0f, 4.3f, 8.0f, 5.0f)
private val NAMES = arrayOf("The open hand, the outline, the mountain", "The first rope", "Up to the flag", "The zip line", "On the hand, over the gap", "The gust", "Night", "The ice falls", "Fitz in the basket", "Hob", "Home on one rope", "All seven on the hand", "Title")
/** With [room]: shots A and B of the list come first, the rope across the room and the look around. Here they are -1 and 0. */
private var room = false
private val FRONT = floatArrayOf(8f, 4f)
private fun start(shot: Int) = if (shot < 1) FRONT.take(shot + 1).sum() else (if (room) FRONT.sum() else 0f) + SHOTS.take(shot - 1).sum()
private fun long(shot: Int) = if (shot < 1) FRONT[shot + 1] else SHOTS[shot - 1]
private fun name(shot: Int) = when (shot) { -1 -> "A. The rope across the room"; 0 -> "B. The look around"; SHOTS.size -> "Title"; else -> "$shot. ${NAMES[shot - 1]}" }
/** Bars and beats of the theme, seconds; how long after the start of shot 12 its last eight bars begin, the tune whole. */
private const val BAR = 1.26f
private const val WHOLE = 0.74f
/** A film has its music further forward than the game, which has to leave room for the player; at the end it is all there is. */
private const val MUSIC = 1.6f
private const val ENDING = 2.4f

private class Cue(val at: Float, val snd: Sound, val gain: Float, val pan: Float, val rate: Float, val what: String)
private class Loop(val snd: Snd, val from: Float, val to: Float, val what: String, val gain: (Float) -> Float, val pan: (Float) -> Float, val rate: (Float) -> Float) { var id = 0 }

internal fun score(dir: File, sheet: File, front: Boolean) {
    room = front; val file = sheet.nameWithoutExtension
    val cues = ArrayList<Cue>(); val loops = ArrayList<Loop>(); var shot = 1
    fun at(t: Float, snd: Sound, what: String, gain: Float = 1f, pan: Float = 0f, rate: Float = 1f) { cues += Cue(start(shot) + t, snd, gain, pan, rate, what) }
    fun many(ts: List<Float>, snd: Sound, what: String, gain: Float = 1f, pan: Float = 0f, rate: (Int) -> Float = { 1f }) = ts.forEachIndexed { i, t -> val k = TAKES[snd.slot]; at(t, if (k == null) snd else k[i % k.size], what, gain, pan + 0.08f * (i % 3 - 1), rate(i)) }
    fun loop(a: Float, b: Float, snd: Snd, what: String, gain: (Float) -> Float = { 1f }, pan: (Float) -> Float = { 0f }, rate: (Float) -> Float = { 1f }) { val s = start(shot); loops += Loop(snd, s + a, s + b, what, gain, pan, rate) }
    fun every(a: Float, b: Float, d: Float) = generateSequence(a) { it + d }.takeWhile { it < b }.toList()
    val hello = { who: Int -> Word.HELLO.by(who) }; val joy = { who: Int -> Word.JOY.by(who) }; val whoop = { who: Int -> Word.WHOOP.by(who) }

    if (room) {
        shot = -1; at(0.05f, Snd.GRAB, "the rope's end, in the hand"); at(0.35f, joy(3), "Dot cheers it on", 0.8f, -0.4f); loop(0.1f, 2.75f, Snd.PAYOUT, "the rope runs out", { 0.9f * sin(3.14f * it).coerceAtLeast(0f).pow(0.4f) }, { -0.4f + 0.8f * it }, { 0.75f + 0.2f * it })
        loop(1.3f, 2.9f, Snd.HUM, "it draws tight and hums", { 1.2f * it * it }, { 0.4f * it }, { 0.67f + 0.33f * it }); at(2.9f, Snd.CLINK, "tied", 1.1f, 0.4f); at(2.9f, Snd.TWANG, "the rope rings, on the D the tune begins with", 1.2f, 0.2f)
        for (i in 0..5) { val p = -0.4f + 0.05f * i; at(3.75f + 0.28f * i, Snd.SNAP, "six clip on", 1f, p); at(3.77f + 0.28f * i, Snd.BUD, "a bell for each, one step higher", 0.9f, p, 2f.pow(Roomside.STEPS[i] / 12f)); at(5.65f + 0.28f * i, Snd.PUFF, "they land", 0.5f, 0.4f, 1.1f) }
        at(3.85f, whoop(3), "Dot whoops", 0.9f, -0.3f); at(4.6f, joy(4), "Evan", 0.8f, 0f); at(5.2f, whoop(5), "Fitz whoops", 0.8f, 0.1f); loop(3.8f, 7.0f, Snd.ZIPLINE, "they slide over", { 0.7f }, { -0.4f + 0.8f * it }, { 0.85f + 0.25f * it }); at(5.0f, Snd.RISE, "the next mountain rises", 1f, 0.3f)
        shot = 0; loop(0f, 3.6f, Snd.CONTOUR, "contour lines run over the room", { 1.6f * sin(3.14f * it).coerceAtLeast(0f).pow(0.4f) }, { -0.4f + 0.8f * it }, { 0.95f + 0.15f * sin(5f * it) })
        for ((i, t) in listOf(1.2f, 2.5f).withIndex()) { val p = 0.6f * i - 0.3f; at(t, Snd.KNOCK, "a flag goes up", 0.8f, p, 1.1f); at(t + 0.05f, Snd.FLUTTER, "a flag goes up", 0.8f, p); at(t + 0.05f, Snd.BUD, "its bell", 1.6f, p, 2f.pow(Roomside.STEPS[i] / 12f)); at(t + 0.25f, joy(if (i == 0) 0 else 2), "a cheer", 0.7f, p) }
    }
    shot = 1; at(0.08f, hello(3), "Dot says hello", 1.2f, -0.1f); at(0.55f, hello(2), "Cora", 1f, 0.15f); at(1.0f, Snd.GIGGLE, "two giggle")
    many(listOf(2.0f, 2.05f, 2.11f, 2.16f, 2.22f, 2.27f), Snd.SKIN, "six hop off the hand", 0.8f) { 1.1f + 0.05f * it }; at(2.36f, Snd.PUFF, "the tent drops"); at(2.44f, Snd.POLES, "tent poles"); at(2.68f, Snd.CANVAS, "tent cloth")
    at(3.0f, Snd.RISE, "the mountain rises: nothing else for 3 seconds", 1.3f); at(6.05f, joy(3), "Dot cheers", 0.9f, -0.1f); at(6.25f, joy(0), "Ada cheers", 0.8f, 0.1f)
    shot = 2; at(0.6f, Snd.GRAB, "the pinch"); loop(0.65f, 2.45f, Snd.PAYOUT, "the rope runs out", { 0.75f * sin(3.14f * it).pow(0.5f) }, { 0.3f * it }, { 0.75f + 0.3f * it }); at(2.55f, Snd.CLINK, "tied", 1.1f, 0.3f); at(2.95f, Snd.CREAK, "the rope takes the weight", 1f, 0.15f)
    many(listOf(3.3f, 3.85f, 4.4f), Snd.SNAP, "they clip on"); many(every(3.5f, 4.8f, 0.31f), Snd.STEP, "steps", 0.8f)
    shot = 3; many(every(0.1f, 3.0f, 0.33f), Snd.STEP, "steps", 1f); at(0.8f, Snd.SNAP, "clip"); at(1.4f, Snd.CREAK, "rope", 1.1f); at(2.2f, whoop(0), "Ada whoops", 0.7f); at(3.2f, Snd.FLUTTER, "the flag"); at(3.2f, Snd.HORN, "the horn"); for ((i, w) in intArrayOf(3, 4, 1).withIndex()) at(3.45f + 0.17f * i, joy(w), "cheers", 0.8f, 0.2f * (i - 1))
    shot = 4; loop(0.2f, 4.5f, Snd.ZIPLINE, "the zip line, from far to near", { 0.35f + 0.75f * it * it }, { 0.6f * it - 0.2f }, { 0.85f + 0.35f * it }); at(0.5f, whoop(3), "Dot", 0.8f, -0.2f); at(1.7f, whoop(4), "Evan", 0.9f); at(2.9f, whoop(1), "Bram", 1f, 0.3f); at(4.5f, Snd.PUFF, "into the snow", 1f, 0.4f)
    shot = 5; many(listOf(0.3f, 0.75f, 1.2f), Snd.SKIN, "they step on the hand"); at(1.75f, Snd.OH, "up it goes: oh!"); at(3.5f, Word.THANKS.by(2), "Cora says thanks"); many(listOf(3.95f, 4.3f), Snd.STEP, "off the hand")
    shot = 6; at(0.05f, Snd.RUSH, "the wind comes", 1.1f, -0.5f); loop(0.3f, 4.6f, Snd.WIND, "wind", { 0.9f * sin(3.14f * it).coerceAtLeast(0f).pow(0.6f) }, { -0.4f + 0.5f * it }, { 0.9f + 0.25f * sin(6f * it) }); at(1.1f, Snd.GUST, "the gust", 1f, -0.3f); at(1.5f, Snd.STRAIN, "the rope groans"); at(2.1f, Snd.YELP, "Ada slips"); at(2.75f, Snd.CALL, "Ada calls for help"); at(3.75f, Snd.PAT, "caught", 1.3f); at(4.6f, Word.THANKS.by(0), "Ada says thanks")
    shot = 7; at(0.4f, Word.WORRY.by(4), "Evan, in the dark", 1f, -0.4f); at(1.3f, Snd.CHATTER, "his teeth chatter", 0.8f, -0.4f); at(3.0f, hello(4), "the light reaches him", 1f, -0.3f); many(every(3.5f, 6.2f, 0.45f), Snd.CRUNCH, "steps in the snow", 1f, -0.1f)
    shot = 8; at(0.25f, Snd.ICE_GROAN, "the ice groans", 1.1f); at(1.4f, Snd.ICE_CRACK, "it cracks", 1.2f); at(2.3f, Snd.ICE_FALL, "after a silence, it falls", 1.3f); at(3.1f, Snd.PHEW, "a sigh of relief")
    shot = 9; many(every(0.4f, 4.6f, 0.6f), Snd.RATCHET, "the basket, notch by notch", 1f, 0.2f) { 0.88f + 0.06f * it }; at(1.05f, Snd.HEAVE, "Bram pulls", 0.9f, -0.2f); at(2.85f, Snd.HEAVE, "and again", 0.9f, -0.2f, 0.94f); at(3.7f, Snd.SLURP, "Fitz sips tea", 1f, 0.2f); at(4.75f, joy(5), "Fitz cheers", 1f, 0.1f)
    shot = 10; loop(0f, 3.3f, Snd.WIND, "storm wind", { 0.75f * (1f - it * it) }, { -0.3f + 0.4f * it }, { 0.95f }); at(1.0f, Snd.HAIL, "Hob calls, alone", 1.1f, 0.2f); for ((i, w) in intArrayOf(0, 3, 2, 1, 5, 4).withIndex()) at(2.12f + 0.11f * i, joy(w), "the six answer", 0.9f, -0.3f + 0.08f * i)
    at(3.2f, Snd.WHISTLED, "he whistles his three notes", 1f, 0.15f); at(3.2f + HOB_SPEAKS, hello(6), "Hob says hello", 1.2f, 0.1f)
    shot = 11; loop(0.2f, 3.7f, Snd.ZIPLINE, "one rope home", { 0.55f }, { -0.3f + 0.6f * it }, { 0.85f + 0.25f * it }); at(0.5f, whoop(6), "Hob whoops", 1f); at(1.5f, whoop(3), "Dot", 0.7f, 0.2f); at(3.7f, Snd.PUFF, "down", 0.8f, 0.3f)
    shot = 12; many(List(7) { 0.35f + 0.09f * it }, Snd.SKIN, "seven step on the hand", 0.8f) { 1.2f - 0.05f * it }; at(3.0f, Snd.GIGGLE, "a giggle", 0.7f)

    val total = start(SHOTS.size) + SHOTS.last() + 1.0f; val desk = Desk(); val band = Deck(); val last = Deck(); val mood = Mood(); val still = start(10) + 3.2f; val whole = start(12) + WHOLE
    // What plays at [t], and how loud. The band is made LATE ahead, so it is asked for that much earlier.
    fun scene(t: Float) { val s = { n: Int -> start(n) }; when {
        t < s(1) -> mood.title(); t < s(2) -> mood.show(Scene.Camp, 0); t < s(3) -> mood.show(Scene.Climb, 3); t < s(5) -> mood.show(Scene.Climb, 6); t < s(5) + 2.4f -> mood.show(Scene.Camp, 0); t < s(6) -> mood.show(Scene.Climb, 6)
        t < s(6) + 4.4f -> mood.show(Scene.Storm, 6); t < s(7) -> mood.show(Scene.Climb, 4); t < s(9) -> mood.show(Scene.Night, 4); t < s(10) - 0.3f -> mood.show(Scene.Climb, 5); else -> mood.show(Scene.Storm, 6) } }
    fun level(t: Float): Float { val s8 = start(8); val s10 = start(10); return when { t in s8 + 1.3f..s8 + 3.0f -> 0.05f; t in start(5)..start(5) + 2.0f -> 0.55f; t in start(6) + 2.0f..start(6) + 3.8f -> 0.55f; t in s10 + 0.9f..s10 + 2.9f -> 0.45f; else -> 1f } }
    band.cue((if (room) 2.9f else 6.0f) + 0.464f, 0.02f); var opened = !room; var hob = false; var led = false; var ended = false; val none = FloatArray(Part.values().size)
    val f = (total * 60).toInt(); val all = FloatArray(f * (RATE / 60) * 2); val only = FloatArray(all.size); val todo = cues.sortedBy { it.at }.toMutableList()
    for (i in 0 until f) {
        val t = i / 60f; val n = RATE / 60 * 2
        while (todo.isNotEmpty() && todo[0].at <= t) { val c = todo.removeAt(0); if (desk.play(c.snd, c.snd.level * c.gain * Mix.sound, c.pan, c.rate, 0, false, 9) == 0) println("score: NOT HEARD: ${c.what} at ${c.at}") }
        for (l in loops) if (t >= l.from && t < l.to) { val x = (t - l.from) / (l.to - l.from); val v = l.snd.level * l.gain(x) * Mix.sound; if (l.id == 0) l.id = desk.play(l.snd, 0f, l.pan(x), l.rate(x), 0, true, 9); desk.volume(l.id, v * minOf(1f, (t - l.from) / 0.12f, (l.to - t) / 0.12f), l.pan(x)); desk.rate(l.id, l.rate(x)) } else if (t >= l.to && l.id > 0) { desk.stop(l.id); l.id = -1 }
        if (!opened && t >= start(1) - 0.467f) { opened = true; band.cue(6.467f, 0.2f) }
        if (!hob && t >= still - 0.7f) { hob = true; band.strike(Piece.HOB, 0.7f) }
        if (t >= still - 0.05f && t < still + 0.03f) band.cue(9999f, 0.12f)
        if (!led && t >= whole - 24 * BAR - 1f) { led = true; last.cue(whole - 24 * BAR - t, 0.02f) } // unheard until it is wanted: its last bars are the ones that are
        if (!ended && t >= whole + 8 * BAR - 0.15f) { ended = true; last.cue(9999f, 0.7f) }
        scene(t + 0.464f); band.feed(mood.gains, Mix.music * level(t))
        if (t < start(11) - 0.9f) last.feed(none, Mix.music) else { if (t + 0.464f < whole - 0.4f) mood.show(Scene.Home, 7, 0, true) else mood.show(Scene.Seven, 7); last.feed(mood.gains, Mix.music) }
        val m = FloatArray(n); band.mix(m); val m2 = FloatArray(n); last.mix(m2); for (k in 0 until n) m[k] = m[k] * MUSIC + m2[k] * ENDING; m.copyInto(only, i * n); val o = m.copyOf(); desk.mix(o, Array(3) { FloatArray(n) })
        val out = ((total - t) / 1.2f).coerceIn(0f, 1f); for (k in 0 until n) { o[k] *= out; only[i * n + k] *= out }; o.copyInto(all, i * n)
    }
    dir.mkdirs(); wav(File(dir, "$file.wav"), all); wav(File(dir, "$file-music.wav"), only)
    // The sheet.
    val music = listOf(-1 to "The title's music box starts as the rope is tied, at 2.9 s, on the same note.", 0 to "The music box goes on and stops at the cut.", 1 to "Nothing until the mountain stands at %.1f s. Then the theme starts: one zither.".format(start(1) + 6f), 2 to "Bass and more strings join as the climbers set off.", 3 to "The full band.", 4 to "The full band.", 5 to "Drops to one zither while the hand lifts them. The band is back at %.1f s.".format(start(5) + 2.4f), 6 to "Storm: a drum like a heartbeat and a low drone. The band returns once Ada is safe.", 7 to "Night: a few high glass notes.", 8 to "Stops at the crack. Silence until the ice has fallen.", 9 to "The band again, light.", 10 to "Storm, quieter under Hob's call. At %.1f s the storm stops and a music box plays his tune, for the first time with its fourth note.".format(still), 11 to "The theme on the way home, all instruments.", 12 to "At %.1f s all seven sing the theme.".format(whole), 13 to "The last chord lands at %.1f s and rings out.".format(whole + 7 * BAR))
    val b = StringBuilder("# Score for the contest video\n\nMade by `bash tools/studio/audio.sh score${if (room) " room" else ""}` from the shot list in `video.md`. It uses only the game's own music, voices, and sounds.\n${if (room) "This version starts with shots A and B. Without them, use `video-score.m4a`.\n" else "This version starts with shot 1. With shots A and B in front, use `video-score-room.m4a`.\n"}The mixed file is `$file.m4a`, %.0f seconds long. Times are seconds from the start of the video.\n\nIf a shot gets longer or shorter, change its length in `tools/studio/audio_score.kt` and run the command again: every cue moves with its shot.\nIf the emulator records the game's own sound, use this file for the music and the timing, not on top of that recording.\n\n".format(total))
    for (n in (if (room) -1 else 1)..SHOTS.size) { b.append("## ${name(n)} (%.1f to %.1f)\n\n".format(start(n), start(n) + long(n))); b.append("Music: ${music.first { it.first == n }.second}\n")
        val a = start(n); val z = a + long(n); val rows = (cues.filter { it.at >= a - 0.001f && it.at < z }.groupBy { it.what }.map { (w, l) -> Triple(l.minOf { it.at }, w, l) .let { it.first to "| %.1f%s | %s | `%s` |".format(it.first, if (l.size > 1) " to %.1f".format(l.maxOf { c -> c.at }) else "", w.replaceFirstChar { c -> c.uppercase() }, l.map { c -> (c.snd.of as Sound).label }.distinct().joinToString("`, `")) } } +
            loops.filter { it.from >= a - 0.001f && it.from < z }.map { it.from to "| %.1f to %.1f | %s | `%s` |".format(it.from, it.to, it.what.replaceFirstChar { c -> c.uppercase() }, it.snd.label) }).sortedBy { it.first }
        if (rows.isNotEmpty()) b.append("\n| Second | What you hear | Sound |\n|---|---|---|\n" + rows.joinToString("\n") { it.second } + "\n"); b.append("\n") }
    sheet.writeText(b.toString().trimEnd() + "\n"); println("score: %.1f s, ${cues.size} cues, at most ${desk.most} at once, ${desk.stolen} dropped; the tune whole at %.2f s, its last chord at %.2f s".format(total, whole, whole + 7 * BAR))
}
