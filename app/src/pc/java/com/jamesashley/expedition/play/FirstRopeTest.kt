package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * How often a clumsy first pinch gets the first rope ([firstRope]), in each way a pinch comes in. Minutes, not seconds:
 *   bash tools/studio/first-rope.sh          all levels: 1000 on expedition 1, 200 on the others
 *   ROPES=100 LEVELS="1" bash tools/studio/first-rope.sh       STORY="1 Fingers 17,61": these line by line
 */
class FirstRopeTest {
    private class Sum(val name: String, val all: List<Tried>) {
        val within = all.count { it.ties in 1..2 && it.seconds <= 12f } * 100f / all.size
        override fun toString(): String {
            fun pc(n: Int) = "%.1f%%".format(n * 100f / all.size)
            val s = all.filter { it.ties > 0 }.map { it.seconds }.sorted()
            fun at(q: Float) = "%.1f".format(s.getOrElse((s.size * q).toInt().coerceAtMost(s.size - 1)) { -1f })
            return "| $name | ${all.size} | ${pc(all.count { it.took })} | ${pc(all.count { it.ties == 1 })} | ${pc(all.count { it.ties in 1..2 })} | **${"%.1f".format(within)}%** | ${at(0.5f)} | ${at(0.95f)} | ${pc(all.count { it.ties == 0 })} |"
        }
        /** The same for the hardest hands alone. */
        fun hard(): String {
            fun of(what: String, f: (Person) -> Boolean): String { val a = all.filter { f(it.who) }; return "$what ${Sum("", a).within.let { "%.1f%%".format(it) }} of ${a.size}" }
            return listOf(of("tips never nearer than 21 mm", { it.shut > .021f }), of("noise over 5 mm", { it.noise > .005f }), of("both", { it.shut > .021f && it.noise > .005f }), of("tips over 21 mm and noise under 3 mm", { it.shut > .021f && it.noise < .003f }), of("slow to open (over 0.45 s)", { it.opens > .45f }), of("eyes not known to the app", { !it.eyes }), of("reaches for the coil", { it.coil }), of("left-handed", { !it.right })).joinToString("; ")
        }
        fun causes(): String { val w = all.flatMap { it.why }; val first = all.mapNotNull { it.why.firstOrNull() }; return first.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.joinToString("; ") { it.key + " %.1f%%".format(it.value * 100f / all.size) } + "; who took another ledge: " + all.withIndex().filter { it.value.why.firstOrNull() == "took another ledge" }.take(6).joinToString(" ") { "${it.index}" } + " (attempts lost in all ${w.size}; a resting hand pulled in ${all.count { it.strange > 0 }})" }
    }

    @Test fun clumsyHands_getTheFirstRope() {
        System.getenv("STORY")?.takeIf { it.isNotBlank() }?.let { s -> val (l, w, n) = s.split(' '); val level = Levels.of(l.toInt()); val rock = Massif(level); for (i in n.split(',')) { println("person $i"); firstRope(level, rock, Way.valueOf(w), i.toInt(), story = true).story.forEach(::println) }; return }
        val many = System.getenv("ROPES")?.toIntOrNull() ?: 1000; val only = System.getenv("LEVELS")?.split(' ')?.mapNotNull { it.toIntOrNull() }
        val pool = Executors.newFixedThreadPool(2); val sums = ArrayList<Sum>(); val bad = ArrayList<String>()
        println("| Expedition, way | People | First pinch takes the rope | Tied at the first attempt | Within two attempts | Within two attempts and 12 s | Median s | 95th s | Never |\n|---|---|---|---|---|---|---|---|---|")
        for (level in Levels.all) {
            if (only != null && level.id !in only) continue
            val rock = Massif(level); val n = if (level.id == 1) many else many / 5
            for (way in Way.entries) {
                val all = (0 until n).map { i -> pool.submit(Callable { firstRope(level, rock, way, i) }) }.map { it.get() }
                val s = Sum("${level.id} ${way.name.lowercase()}", all); sums += s; println(s); System.out.flush()
                if (s.within < (if (way == Way.System) SYSTEM else GOAL)) bad += "${s.name} %.1f".format(s.within)
            }
        }
        pool.shutdown()
        println(); for (s in sums) println("- ${s.name}, first attempts lost: ${s.causes()}")
        println(); for (s in sums) println("- ${s.name}, within two attempts and 12 s: ${s.hard()}")
        println(); for (s in sums) println("seeds ${s.name}: " + s.all.withIndex().filter { it.value.ties !in 1..2 || it.value.seconds > 12f }.take(10).joinToString(" ") { "${it.index}" })
        assertEquals("[]", bad.toString())
    }

    private companion object {
        /** Percent with a rope within two attempts and 12 s. The brief's goal; and what the system's pinch must keep, of whose pinches the
         *  people here lose 3 in 14 by an assumption (Person.breaks): two in a row, so no goal, are 5 percent whatever the game does. */
        const val GOAL = 95f; const val SYSTEM = 90f
    }
}
