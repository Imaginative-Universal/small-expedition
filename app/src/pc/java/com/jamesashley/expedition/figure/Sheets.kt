package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Test
import kotlin.math.*

/**
 * Not checks but pictures, for a person to look at: shots/figures/<name>.png. Not named ...Test, so a plain run leaves
 * them out. `ONLY="sim figure" SIM_OUT=figure bash tools/studio/simtest.sh figure.Sheets`.
 */
class Sheets {
    /** A pose to look at: how to set it up, what to do each frame, when to look and from where. */
    private class Scene(val name: String, val state: ClimberState, val yaw: Float = 0.5f, val slope: Float = 0f, val rope: Boolean = false, val every: Float = 0.17f, val warm: Float = 1.2f, val moves: Boolean = false, val mid: Float = 0.013f, val span: Float = 0.052f, val each: Figure.(Float) -> Unit = {})

    private val dt = 1f / 72f
    private fun film(page: Shot, first: Int, next: Int, cols: Int, rig: Rig, sc: Scene, tag: String) {
        val f = Figure(rig); var t = 0f; val b = Batch(1000)
        f.state = ClimberState.Wait; f.faceX = 0f; f.faceZ = 1f; f.clock = 0f
        val ex = sin(sc.yaw) * 0.58f; val ez = cos(sc.yaw) * 0.58f; val v = if (sc.moves) (if (sc.state == ClimberState.Zip) 0.35f else 0.07f) else 0f
        fun go() { t += dt; f.state = sc.state; f.clock = t; f.slope = sc.slope; f.onRope = sc.rope; val at = v * t; if (sc.state != ClimberState.Zip) f.walked = at
            val tilt = 1f / sqrt(1f + sc.slope * sc.slope); f.place(0f, at * tilt * sc.slope, at * tilt); sc.each(f, t); f.step(dt, ex + f.x, 0.16f + f.y, ez + f.z) }
        for (i in 0 until 20) { f.place(0f, 0f, 0f); f.step(dt, ex, 0.16f, ez) }
        while (t < sc.warm) go()
        for (c in 0 until cols) {
            val e = page.open(f.x, f.y + sc.mid, f.z, sc.span, sc.yaw)
            if (sc.rope) { val l = 0.05f; val h = hypot(f.faceX, f.faceZ); val rx = f.faceX / h * l; val rz = f.faceZ / h * l; page.rod(f.x - rx, f.y - sc.slope * l, f.z - rz, f.x + rx, f.y + sc.slope * l, f.z + rz, 0.002f, 1f, 0.2f, 0.002f) }
            else if (sc.state != ClimberState.Fall || f.clock > 2f) if (sc.state != ClimberState.Fly) page.floor(f.x, f.y, f.z, 0.02f)
            b.begin(); b.eye(e[0], e[1], e[2]); f.write(b); page.draw(b); page.close(first + c * next, if (c == 0) "$tag ${sc.name}" else if (sc.name.length > 14) "" else "${f.face}")
            val until = t + sc.every; while (t < until) go()
        }
    }

    private val hangs = -0.008f
    private val scenes = listOf(
        Scene("wait", ClimberState.Wait, every = 0.8f), Scene("walk", ClimberState.Wait, 1.0f, moves = true, every = 0.05f), Scene("walk on rope", ClimberState.Walk, 1.0f, rope = true, moves = true, every = 0.05f),
        Scene("climb steep", ClimberState.Walk, 1.2f, 0.8f, true, 0.05f, moves = true, mid = 0.015f), Scene("tug", ClimberState.Tug, 1.0f, 1.3f, true, 0.12f, mid = 0.015f),
        Scene("crouch in wind", ClimberState.Crouch, 0.9f, 0.1f, true) { grip = 0.8f; windy = true; windX = 0.5f }, Scene("dangle", ClimberState.Dangle, 0.3f, rope = true, mid = hangs, every = 0.25f) { faceX = 1f; faceZ = 0.2f; left = 0.7f },
        Scene("held", ClimberState.Held, 0.3f, rope = true, mid = hangs) { faceX = 1f; faceZ = 0.2f }, Scene("fall", ClimberState.Fall, 0.6f, every = 0.08f, warm = 0.2f) { place(0f, -0.35f * it * it, 0f) },
        Scene("fallen", ClimberState.Fall, 0.4f, warm = 2.2f, every = 0.3f), Scene("cheer", ClimberState.Cheer, 0.3f, every = 0.13f, mid = 0.017f) { cheer = 1f }, Scene("wave", ClimberState.Wait, 0.3f, every = 0.1f) { wave = 1f },
        Scene("point", ClimberState.Wait, 0.7f, every = 0.3f) { pointing = P3(-0.20f, 0.20f, 0.10f) }, Scene("look at hand", ClimberState.Wait, 0.4f, every = 0.4f) { gazing = P3(0.08f * sin(it * 2.5f), 0.09f, 0.08f) },
        Scene("zip", ClimberState.Zip, 1.1f, -0.35f, true, 0.12f, moves = true, mid = hangs), Scene("fly", ClimberState.Fly, 0.6f, every = 0.25f, warm = 0.4f), Scene("ride", ClimberState.Ride, 0.4f, every = 0.4f) { steady = 1f },
        Scene("ride, tilting", ClimberState.Ride, 0.5f, every = 0.3f) { steady = 0.1f }, Scene("freeze", ClimberState.Freeze, 0.5f, every = 0.5f), Scene("wind on ledge", ClimberState.Wait, 0.6f) { windy = true; windX = 0.5f },
        Scene("lean in", ClimberState.Wait, 0.3f) { windy = true; windX = -0.13f; windZ = -0.43f }, Scene("ice groans", ClimberState.Wait, 0.4f, every = 0.25f) { crack = 0.15f }, Scene("ice breaks", ClimberState.Wait, 0.4f, every = 0.12f) { crack = 0.95f },
        Scene("haul", ClimberState.Wait, 0.6f, every = 0.15f) { hauling = true; hauled = (it * 0.12f) % 1f }, Scene("in the basket", ClimberState.Ride, 0.3f, every = 0.3f) { boxed = true }, Scene("in the basket, waves", ClimberState.Ride, 0.3f, every = 0.1f) { boxed = true; wave = 1f },
        Scene("steps on the palm", ClimberState.Ride, 0.4f, every = 0.06f, warm = 0.05f), Scene("summit, between cheers", ClimberState.Wait, 0.2f, every = 0.6f) { glad = true }, Scene("cheers walking", ClimberState.Walk, 0.8f, rope = true, moves = true, every = 0.08f, mid = 0.017f) { cheer = 1f },
        Scene("help up", ClimberState.Wait, 1.1f, every = 0.3f) { help = P3(0.002f, -0.002f, 0.013f) },
    )

    private fun poses(id: Int) { val c = 6; val p = Shot(c, scenes.size, 200); for ((i, s) in scenes.withIndex()) film(p, i * c, 1, c, Kit.rigs[id], s, Rig.NAMES[id]); p.save("poses_${Rig.NAMES[id]}") }

    @Test fun posesOfAda() = poses(0)
    @Test fun posesOfEvan() = poses(4)
    /** Every state and its variants, two moments each, for all seven: the page to look at after a change. */
    @Test fun states() { val p = Shot(14, scenes.size, 104); for ((i, s) in scenes.withIndex()) for (id in 0..6) film(p, i * 14 + id * 2, 1, 2, Kit.rigs[id], s, Rig.NAMES[id]); p.save("states") }
    /** The party on a summit ledge as seen from 0.7 m, at the emulator's own scale (its 0.7 m gave some 100 pixels for 45 mm) and three times as big, second by second after the flag. */
    @Test fun summit() {
        val c = Cast(Kit.rigs); val b = Batch(6000); val at = listOf(-0.055f to 0.012f, 0f to 0.014f, 0.045f to 0.012f, -0.032f to -0.014f, 0.022f to -0.014f, 0.065f to -0.012f)
        val men = List(6) { CastTest.Man(it, ClimberState.Cheer, P3(at[it].first, 0f, at[it].second)).apply { cheer = 1f } }; val run = CastTest.Fake(men); run.result = com.jamesashley.expedition.sim.Result(3, BooleanArray(7) { true }, 0.4f, 90f, false)
        val big = Shot(3, 4, 480); val small = Shot(3, 4, 160); var t = 0f
        for (i in 0 until 12) { while (t < 0.5f + i * 0.75f) { t += dt; if (t > 2f) for (m in men) { m.state = ClimberState.Wait; m.cheer = 0f }; c.step(run, dt, 0f, 0.16f, 0.68f) }
            for (p in listOf(big, small)) { val e = p.open(0f, 0.012f, 0f, 0.16f, 0f, 0.2f, 0.7f); p.floor(0f, 0f, 0f, 0.09f); b.begin(); b.eye(e[0], e[1], e[2]); for (f in c.figures) f.write(b); p.draw(b); p.close(i, "%.2f s".format(t)) } }
        big.save("summit"); small.save("summit_small")
    }
    /** Everyone in every pose, as small as in the game. */
    @Test fun small() { val p = Shot(21, scenes.size, 60); for ((i, s) in scenes.withIndex()) for (id in 0..6) film(p, i * 21 + id * 3, 1, 3, Kit.rigs[id], s, ""); p.save("small") }
    /** One pose, all seven, large. */
    @Test fun seven() { for (n in listOf("wait", "cheer", "walk", "zip", "wave", "dangle", "freeze", "fly", "point", "crouch in wind")) { val s = scenes.first { it.name == n }; val p = Shot(7, 4, 200); for (id in 0..6) film(p, id, 7, 4, Kit.rigs[id], s, Rig.NAMES[id]); p.save("seven_$n") } }

    /** The seven from behind, as they mostly are, and a hand given over a rim. */
    @Test fun backs() { val p = Shot(7, 2, 110); val b = Batch(3000)
        for (r in 0..1) for (id in 0..6) { val f = Figure(Kit.rigs[id]); f.state = if (r == 0) ClimberState.Wait else ClimberState.Walk; f.onRope = r == 1; f.slope = 0.5f; f.faceX = 0.3f; f.faceZ = -1f
            for (i in 0..80) { f.walked += 0.001f; f.step(dt, 0f, 0.2f, 0.6f) }
            val e = p.open(0f, 0.014f, 0f, 0.052f, 0f); if (r == 1) p.rod(-0.012f, -0.02f, 0.04f, 0.012f, 0.02f, -0.04f, 0.002f, 1f, 0.2f, 0.002f) else p.floor(0f, 0f, 0f, 0.02f)
            b.begin(); b.eye(e[0], e[1], e[2]); f.write(b); p.draw(b); p.close(r * 7 + id, Rig.NAMES[id]) }
        p.save("backs") }
    @Test fun hand() { val p = Shot(5, 1, 260); val b = Batch(3000); val c = Cast(Kit.rigs)
        val top = CastTest.Man(5, at = P3(0f, 0f, 0f)).apply { facing = P3(0f, 0f, -1f) }; val on = CastTest.Man(1, ClimberState.Walk).apply { rope = 1; slope = 0.8f }; val run = CastTest.Fake(listOf(top, on, CastTest.Man(3, at = P3(0.024f, 0f, 0.01f))))
        for (i in 0 until 5) { for (k in 0 until 26) { val g = (i * 26 + k) / 130f; val z = -0.050f + 0.042f * g; on.at = P3(0f, z * 0.8f, z); on.walked = z * 1.3f + 1f; c.step(run, dt, 0.55f, 0.16f, -0.2f) }
            val e = p.open(0.004f, 0.004f, -0.008f, 0.085f, 1.9f); p.floor(0f, 0f, 0.022f, 0.024f); p.rod(0f, -0.048f, -0.06f, 0f, 0f, 0f, 0.002f, 1f, 0.2f, 0.002f)
            b.begin(); b.eye(e[0], e[1], e[2]); for (f in c.figures) f.write(b); p.draw(b); p.close(i, "a hand up") }
        p.save("hand") }
}
