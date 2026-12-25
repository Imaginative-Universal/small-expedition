package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Scouts
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.platform.Joint
import com.jamesashley.expedition.kit.platform.PinchReader
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.*

/**
 * People at the guided look round the room, where everybody starts: joints -> HandPose, PinchReader -> CampPlacer.rests, the raft of the real [Scouts] that comes along with
 * the look, both hands. Some want the six, most of them only look about for twenty seconds. WHAT=LookStart bash tools/studio/first-rope.sh   PEOPLE=100   STORY="Talk 17"
 */
class LookStart {
    /** Palm, Stiff, Pinch: want the six. Look: pinches in the lap with the eyes on them; only "Start" hears that during the look round, so nobody may be taken. Lap: the hands lie as loose fists or half open. Talk: gestures, points at the furniture, turns a palm up beside
     *  the body, scratches the face, puts the fingers together. Curious: waves at the six and pokes at them with a finger, palm down. */
    enum class Who(val wants: Boolean) { Palm(true), Stiff(true), Pinch(true), /** The owner's hands as the headset saw them: a palm with fingers bent 0.23 to 0.36, a pinch out of half closed fingers. */ Owner(true), OwnerPinch(true), /** No hand is tracked: the system's own look-and-pinch on the six. */ NoHands(true), Look(false), Lap(false), Talk(false), Curious(false) }
    private class Went(val after: Float, val how: String, val doing: String)

    private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
    @Suppress("UNCHECKED_CAST") private fun <T> blank(c: Class<T>): T = unsafe.allocateInstance(c) as T
    private val byField = CampPlacer::class.java.getDeclaredField("by").also { it.isAccessible = true }

    private var key: Any? = null
    private fun play(who: Who, seed: Int, story: Boolean = false): Went {
        val r = Random(seed * 15485863L + who.ordinal); fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
        val eye = P3(0f, 1.06f + f(-0.08f, 0.6f), 0f)
        val ctx = SceneContext(blank(android.content.ContextWrapper::class.java), blank(com.pico.spatial.core.ecs.Entity::class.java), blank(com.jamesashley.expedition.kit.audio.Sfx::class.java), blank(com.jamesashley.expedition.kit.platform.Walls::class.java)) { null }
        SceneContext::class.java.getDeclaredField("targets").let { unsafe.putObject(ctx, unsafe.objectFieldOffset(it), object : com.jamesashley.expedition.kit.PickTargets(ctx.root) { override fun put(key: Any, x: Float, y: Float, z: Float, r: Float) { this@LookStart.key = key } }) }
        ctx.eye = Vector3(eye.x, eye.y, eye.z); ctx.eyeHeight = eye.y; ctx.handsLive = who != Who.NoHands
        val placer = CampPlacer(ctx, RoomSurfaces(ctx), Levels.of(1)); val raft = Scouts(emptyList(), emptyList()); val lead = Lead(); val flags = Flags().also { it.take(Furniture(com.jamesashley.expedition.kit.platform.Rooms.virtual(), emptyList(), eye)) }; var hand = false; val main = if (r.nextFloat() < 0.1f) 0 else 1
        val pose = Array(2) { FakePose() }; val aim = Array(2) { FakePose() }; val err = Array(2) { Array(Joint.N) { FloatArray(3) } }; val out = FloatArray(2); val pinch = Array(2) { PinchReader() }; val noise = f(0.002f, 0.006f)
        fun lap(k: Int) = P3((if (k == 1) 1f else -1f) * f(0.08f, 0.25f), eye.y - f(0.48f, 0.62f), -f(0.12f, 0.30f))
        val at = Array(2) { lap(it) }; val from = Array(2) { at[it] }; val to = Array(2) { at[it] }; val way = FloatArray(2) { 1f }; val quick = FloatArray(2) { 1f }; val tips = BooleanArray(2); val doing = Array(2) { "rest" }; val left = FloatArray(2)
        fun set(k: Int, what: String, c: Float, thumb: Float, roll: Float, pitch: Float, touch: Float, goal: P3, s: Float) { val a = aim[k]; a.set(c, thumb); a.roll = (if (k == 1) 1f else -1f) * roll; a.pitch = pitch; a.touchK = touch; doing[k] = what; from[k] = at[k]; to[k] = goal; way[k] = 0f; quick[k] = s }
        fun rest(k: Int) = set(k, "rest", f(0.3f, 0.9f), f(0.3f, 0.9f), f(-0.3f, 0.5f), f(-0.6f, 0.2f), f(0f, 0.8f), lap(k), f(0.5f, 1f))
        for (k in 0..1) rest(k)
        val pi = PI.toFloat(); var t = 0f; var gaze = P3(0f, -0.2f, -1f).unit(); var goalLook = gaze; var lookIn = 0f; val comes = f(2f, 10f); var middle = P3.ZERO; var stage = 0; var wanted = -1f
        val bent = if (who.name.startsWith("Owner")) f(0.23f, 0.36f) else 0f
        val offX = f(-0.03f, 0.03f); val offY = f(-0.03f, 0.03f); val stiff = f(0.30f, 0.58f); val open = f(0.08f, 0.28f); val near = P3(f(-0.07f, 0.07f), -f(0.02f, 0.10f), f(-0.03f, 0.06f)); val pinched = P3(f(-0.05f, 0.05f), f(-0.03f, 0.03f), f(-0.02f, 0.04f))
        while (t < 20f || wanted >= 0f && t < wanted + 5f) {
            val dt = (1f / 82f) * f(0.8f, 1.25f); t += dt; ctx.time += dt
            // The eyes go about the room, and back to the six every now and then.
            lookIn -= dt; val fetch = (who.wants || who == Who.Look) && t > comes
            if (fetch) goalLook = (middle - eye + P3(0f, 0.02f, 0f)).unit() else if (lookIn <= 0f) { lookIn = f(0.4f, 2.2f); goalLook = if (r.nextFloat() < 0.35f && t > 0.5f) (middle - eye + P3(f(-0.1f, 0.1f), f(0f, 0.08f), 0f)).unit() else { val a = f(-1.4f, 1.4f); P3(-sin(a), f(-0.7f, 0.15f), -cos(a)).unit() } }
            gaze = (gaze + (goalLook - gaze) * (1f - exp(-dt / 0.08f))).unit(); val x = P3.UP.cross(gaze).unit(); val look = (gaze + x * offX + P3(0f, offY, 0f)).unit()
            ctx.look = Vector3(look.x, look.y, look.z); ctx.yaw = atan2(-gaze.x, -gaze.z); ctx.lookFromEyes = true
            lead.step(dt, eye, look, Lead.bearing(eye, P3(raft.middleX, raft.middleY, raft.middleZ)), flags, hand, false); lead.shown?.up = true
            raft.step(dt, eye, look, null, false, 1f, lead.to, lead.point); middle = P3(raft.middleX, raft.middleY + 0.014f, raft.middleZ)
            if (fetch) { val k = main
                if (stage == 0) { stage = 1; if (who == Who.Palm || who == Who.Stiff || who == Who.Owner) { val s = who == Who.Stiff; set(k, "palm", if (s) stiff else if (who == Who.Owner) bent else open, 0.05f, pi + (if (s) f(0.6f, 0.75f) else f(-0.35f, 0.35f)), f(-0.2f, 0.3f), 0f, middle + near, f(0.7f, 1.3f)) }
                    else if (who == Who.Pinch || who == Who.OwnerPinch) { tips[k] = true; set(k, "reach", 0.3f, 0.2f, 0f, 0.1f, 0f, middle + pinched, f(0.7f, 1.3f)) } else { tips[k] = true; aim[k].set(0.3f, 0.2f); aim[k].touchK = 0f; doing[k] = "open in the lap"; way[k] = 0f; quick[k] = 0.4f } }
                to[k] = if (who == Who.Palm || who == Who.Stiff || who == Who.Owner) middle + near else if (who == Who.Pinch || who == Who.OwnerPinch) middle + pinched else to[k]
                if (stage == 1 && way[k] >= 1f) { stage = 2; wanted = t; if (who == Who.NoHands) { ctx.pinch.press(key!!, "drag") }; if (tips[k]) { if (who == Who.OwnerPinch) { floatArrayOf(0.64f, 0.75f, 0.71f, 0.67f).forEachIndexed { i, c -> aim[k].curl[i] = c + bent - 0.3f }; aim[k].thumb = 0.4f; aim[k].touchK = 0.95f } else { aim[k].curl[0] = 0.42f; aim[k].touchK = 0.8f }; doing[k] = "pinch" } }
            } else if (!who.wants && who != Who.Look) for (k in 0..1) { left[k] -= dt; if (left[k] > 0f) continue; left[k] = f(0.8f, 3f); tips[k] = false
                if (who == Who.Lap) { left[k] = f(2f, 6f); rest(k) }
                else if (who == Who.Curious && r.nextFloat() < 0.5f) { if (r.nextBoolean()) set(k, "wave", 0.15f, 0.1f, f(0.8f, 1.6f), 1.2f, 0f, middle + P3(f(-0.2f, 0.2f), f(-0.05f, 0.1f), f(0.05f, 0.2f)), 0.6f)
                    else { tips[k] = false; set(k, "poke", 0.8f, 0.5f, f(-0.2f, 0.4f), 0f, f(0f, 0.3f), middle + P3(f(-0.1f, 0.1f), f(-0.02f, 0.06f), 0.09f), 0.8f); aim[k].curl[0] = 0.08f } }
                else when (r.nextInt(8)) { 0, 1 -> rest(k)
                    2 -> set(k, "talk", f(0.15f, 0.5f), 0.3f, f(0.3f, 1.8f), f(-0.2f, 0.6f), f(0f, 0.3f), P3((if (k == 1) 1f else -1f) * f(0.02f, 0.3f), eye.y - f(0.2f, 0.45f), -f(0.25f, 0.5f)), f(0.3f, 0.8f))
                    3 -> { val a = f(-1f, 1f); set(k, "point", 0.8f, 0.5f, f(-0.2f, 0.6f), 0.1f, 0f, P3(-sin(a) * 0.5f, eye.y - f(0.05f, 0.35f), -cos(a) * 0.5f), 0.6f); aim[k].curl[0] = 0.05f }
                    4 -> set(k, "well?", f(0.15f, 0.4f), 0.1f, pi + f(-0.5f, 0.3f), 0.1f, 0f, P3((if (k == 1) 1f else -1f) * f(0.15f, 0.4f), eye.y - f(0.25f, 0.45f), -f(0.25f, 0.45f)), 0.5f)
                    5 -> set(k, "face", 0.4f, 0.3f, 1.5f, 1.3f, f(0f, 0.5f), P3((if (k == 1) 1f else -1f) * 0.07f, eye.y - 0.08f, -0.12f), 0.6f)
                    6 -> set(k, "fingers together", 0.35f, 0.3f, f(0f, 1.2f), 0.2f, f(0.7f, 1f), P3((if (k == 1) 1f else -1f) * f(0.02f, 0.25f), eye.y - f(0.25f, 0.5f), -f(0.2f, 0.45f)), 0.5f)
                    else -> set(k, "fist", 0.95f, 0.8f, f(0f, 1.5f), 0.1f, 0f, P3((if (k == 1) 1f else -1f) * f(0.05f, 0.3f), eye.y - f(0.2f, 0.5f), -f(0.2f, 0.45f)), 0.5f) } }
            for (k in 0..1) {
                val p = pose[k]; val m = aim[k]; val q = 1f - exp(-dt / 0.12f); for (i in 0..3) p.curl[i] += (m.curl[i] - p.curl[i]) * q; p.thumb += (m.thumb - p.thumb) * q; p.roll += (m.roll - p.roll) * q; p.pitch += (m.pitch - p.pitch) * q; p.touch = 0; p.touchK += (m.touchK - p.touchK) * q
                way[k] = min(1f, way[k] + dt / quick[k]); val e = way[k].let { it * it * (3 - 2 * it) }; at[k] = from[k] + (to[k] - from[k]) * e; if (way[k] >= 1f) { from[k] = to[k] }
                val buf = ctx.jointPos; val b = k * Joint.N; p.wrist = Vector3(0f, 0f, 0f); FakeHand.write(p, buf, b, k == 0)
                val o = if (tips[k]) { val i = buf[b + Joint.tip(0)]!!; val u = buf[b + Joint.THUMB_TIP]!!; Vector3((i.x + u.x) / 2, (i.y + u.y) / 2, (i.z + u.z) / 2) } else buf[b + Joint.PALM]!!
                out[k] -= dt; if (out[k] < -0.3f && r.nextFloat() < dt / 8f) out[k] = f(0.1f, 0.4f)
                for (j in 0 until Joint.N) { val n = err[k][j]; val a = exp(-dt / 0.05f); for (i in 0..2) n[i] = n[i] * a + (r.nextGaussian() * noise / sqrt(3f) * sqrt(1 - a * a)).toFloat(); buf[b + j] = if (out[k] > 0f || who == Who.NoHands) null else buf[b + j]!!.let { Vector3(it.x - o.x + at[k].x + n[0], it.y - o.y + at[k].y + n[1], it.z - o.z + at[k].z + n[2]) } }
                ctx.poses[k].update(buf, dt); ctx.pinches[k] = pinch[k].read(dt, buf[b + Joint.tip(0)], buf[b + Joint.THUMB_TIP], buf[b + Joint.PALM], thing = ctx.atThing[k])
            }
            ctx.pinch.frame(dt); ctx.atThing.fill(false); placer.rests(middle); placer.update(dt); hand = ctx.poses.any { it.tracked && P3(it.palm.x, it.palm.y, it.palm.z).to(middle) < Across.LEAD_HAND }
            if (placer.held) { val how = byField.get(placer).toString(); val h = CampPlacer::class.java.getDeclaredField("hand").also { it.isAccessible = true }.getInt(placer); val d = if (h in 0..1) doing[h] else "?"
                if (story) println("%6.2f taken by $how, hand $h does \"$d\", %.2f m from the raft, look %.1f deg off it, tips %.0f mm; the hand arrived %.2f".format(t, if (h in 0..1) at[h].to(middle) else 0f, Math.toDegrees(acos((look dot (middle - eye).unit()).coerceIn(-1f, 1f)).toDouble()), (ctx.pinches[max(h, 0)]?.gap ?: 0f) * 1000, wanted))
                return Went(if (who.wants && t > comes) (if (wanted < 0f) 0f else t - wanted) else -2f - t, how, d) }
        }
        return Went(-1f, "", "")
    }

    @Test fun peopleAtTheLookRound() {
        System.getenv("STORY")?.takeIf { it.isNotBlank() }?.let { val (s, n) = it.split(' '); for (i in n.split(',')) { println("person $i"); play(Who.valueOf(s), i.toInt(), true) }; return }
        val n = System.getenv("PEOPLE")?.toIntOrNull() ?: 100; val bad = ArrayList<String>()
        for (w in Who.entries) {
            val all = (0 until n).map { play(w, it) }; val got = all.filter { it.after >= 0f }.map { it.after }.sorted(); val early = all.withIndex().filter { it.value.after <= -2f }
            println("$w, $n people: " + (if (w.wants) "got the six %.0f%%, half within %.1f s, nine of ten within %.1f s; ".format(got.size * 100f / n, got.getOrElse(got.size / 2) { Float.NaN }, got.getOrElse(got.size * 9 / 10) { Float.NaN }) else "") +
                "taken without wanting it %.0f%% (${early.take(8).joinToString(" ") { "${it.index}" }}): ".format(early.size * 100f / n) + early.groupingBy { "${it.value.how}, ${it.value.doing}" }.eachCount())
            if (w.wants && got.size * 100f / n < 95f) bad += "$w ${got.size}"; // Talk and Curious do the very thing now and then, a palm or a pinch right at the six: that is heard.
            if (early.size * 100f / n > (when (w) { Who.Talk -> 10f; Who.Curious -> 30f; else -> 2f })) bad += "$w unwanted ${early.size}"
        }
        assertEquals("[]", bad.toString())
    }
}
