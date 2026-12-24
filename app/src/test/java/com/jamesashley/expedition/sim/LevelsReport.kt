package com.jamesashley.expedition.sim

import java.io.File

/**
 * Not a test: plays every expedition on its real rock, by hand and by gaze, and writes production/qa/levels-report.md for the
 * levels lane. bash tools/studio/simtest.sh RopeTest first (it compiles), then
 *   java -cp "build/simtest-<name>/classes;<kotlin-stdlib.jar>;<junit>" com.jamesashley.expedition.sim.LevelsReportKt [id ...]
 * Levels and rock are found by name, so that sim/ and its tests still compile without the other lanes' folders.
 */
object Real {
    private const val PACK = "com.jamesashley.expedition"
    @Suppress("UNCHECKED_CAST") val levels: List<Level> by lazy { val c = Class.forName("$PACK.levels.Levels"); c.getMethod("getAll").invoke(c.getField("INSTANCE").get(null)) as List<Level> }
    private val rocks = HashMap<Level, Any>()
    /** [level] standing at [stand] in its rock, with [room] round it. */
    fun rock(level: Level, stand: Stand, room: Surfaces = NoSurfaces): Surfaces {
        val c = Class.forName("$PACK.terrain.Massif"); val m = rocks.getOrPut(level) { c.getConstructor(Level::class.java).newInstance(level) }
        return c.getMethod("placed", Stand::class.java, Surfaces::class.java).invoke(m, stand, room) as Surfaces
    }
}
fun real(level: Level, gaze: Boolean, dt: Float = 1f / 60, leg: Int = 0): Bot {
    val s = Stand(FOOT, 0f, Base.Top); return Bot(Player(Trek(level.placed(s.foot, s.yaw), Real.rock(level, s), EYE, startLeg = leg), dt), gaze)
}
fun main(args: Array<String>) {
    val out = StringBuilder("# Every expedition, played by the simulation's bot\n\nWritten by `sim/LevelsReport.kt` (test tree) on each level's real `Massif`, by hand and by gaze only, with the page's way. A wait is time with nothing for the hands to do. Hands move at 0.4 m/s and each rope takes 1 s of looking.\n\n**Not built yet: Night, Ice, Haul, Hob.** Until they are, 5 and 7 are played without their idea and 6 and 8 cannot finish.\n\n| # | Name | by hand | by gaze | longest wait | ropes refused, and why |\n|---|---|---|---|---|---|\n")
    for (l in Real.levels) {
        if (args.isNotEmpty() && l.id.toString() !in args) continue
        val r = listOf(false, true).map { g -> val b = real(l, g); b to b.play(300f) }
        fun say(x: Pair<Bot, Boolean>) = x.first.let { b -> if (x.second) "%.0f s, %d up".format(b.p.run.time, b.p.run.result!!.count) else "**no**: leg ${b.p.run.leg + 1} at ${b.p.run.climbers.groupingBy { c -> b.p.run.anchors.minByOrNull { it.at.to(c.at) }!!.key.ifEmpty { "a peg" } }.eachCount()}" }
        val w = r.maxByOrNull { it.first.longest }!!.first; val no = LinkedHashMap<String, String>(); for ((b, _) in r) for ((k, v) in b.refused) no.putIfAbsent(k, v)
        val line = "| ${l.id} | ${l.name} | ${say(r[0])} | ${say(r[1])} | %.1f s (%s) | ${if (no.isEmpty()) "none" else no.entries.joinToString("; ") { "${it.key}: ${it.value}" }} |".format(w.longest, w.longestAt)
        out.append(line).append('\n'); println(line)
        for ((b, _) in r) println("    " + b.p.events.map { it.second }.groupingBy { it.javaClass.simpleName }.eachCount())
    }
    if (args.isEmpty()) File("production/qa/levels-report.md").writeText(out.toString())
}
