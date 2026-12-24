package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What those on the player's hand are at. For logs, pictures and sound. */
enum class Aboard { /** Nobody is on it, or nothing in particular. */ None, /** Stepping on: the first tries it with a foot. */ Land, /** Too fast or too steep: they sit and hold on. */ Hold,
    /** Carried gently: legs over the edge, a look down. */ Ride, /** Near the player's face. */ Greet, /** The hand is still: Dot shows something. */ Show, /** Still for longer: they trust it and doze off. */ Doze }

/**
 * The party on the open palm, the player's or the carved one, told by bodies (rule Palm says who is on it and when they step on and off; this only says
 * how it looks, and lets go of everyone in the frame the rules want them). Where each stands is worked out from where the rules have them: millimetres on
 * the hand, glided to on foot. By climber id. [step] allocates only a place to look at. Main thread only. The poses: [Greets].
 */
internal class Aloft {
    var mode = Aboard.None; private set
    /** Seconds in it. */
    var modeT = 0f; private set
    /** Who is on it; how far each is from where the rules have them; walked on the way. */
    val on = BooleanArray(N); val offX = FloatArray(N); val offY = FloatArray(N); val offZ = FloatArray(N); val walked = FloatArray(N)
    /** They play something: [deed] [since] seconds; [wave]; [look]: at the player. Which way they face. */
    val busy = BooleanArray(N); val deed = arrayOfNulls<Deed>(N); val since = FloatArray(N); val role = IntArray(N); val wave = BooleanArray(N); val look = BooleanArray(N); val faceX = FloatArray(N); val faceZ = FloatArray(N)
    /** The player's eye, for those who look at it. */
    var eye = P3.ZERO; private set

    private var last: P3? = null; private var speed = 0f; private var vx = 0f; private var vz = 0f; private var still = 0f; private var going = 0f
    private var riders = 0; private var boarded = 9f; private var left = 9f; private var near = false; private var greets = 0; private var first = -1; private var firstT = 0f
    private var palmX = 0f; private var palmZ = 0f; private val wasX = FloatArray(N); private val wasY = FloatArray(N); private val wasZ = FloatArray(N); private val seen = BooleanArray(N)
    /** Came on while the first was still trying it. */
    private val boards = BooleanArray(N)
    // The hand's plane, metres: right and nearer as the player sees it; toward the thumb and along the fingers.
    private val r = FloatArray(3); private val d = FloatArray(3); private val s = FloatArray(3); private val f = FloatArray(3); private val to = FloatArray(3)

    /** Is [c] on the hand, and not in the basket? */
    fun rides(run: Run, c: Climber): Boolean { if (c.state != ClimberState.Ride || run.palm == null) return false; val b = run.basket; return b == null || c.at.to(b.at) > 0.05f }

    /**
     * Moves it on by [dt]. ([bx], [bz]): where each would be without this, metres, on the palm's height ([c.at] or a summit scene's place). [scene]: a summit's scene is on, which only a
     * hand too fast, or, once [quiet], the player's face interrupts. [big]: their size.
     */
    fun step(run: Run, dt: Float, ex: Float, ey: Float, ez: Float, player: Player, bx: FloatArray, bz: FloatArray, scene: Boolean, quiet: Boolean, big: Float) {
        val p = run.palm; val all = run.climbers; var n = 0
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k >= N) continue
            val now = rides(run, c)
            if (now && !on[k]) { if (n == 0 && riders == 0) { first = if (seen[k]) k else -1; firstT = 0f } }
            // Wanted elsewhere: nothing holds them, not for a frame.
            if (!now) { free(k); wasX[k] = c.at.x; wasY[k] = c.at.y; wasZ[k] = c.at.z; seen[k] = c.state != ClimberState.Tent }
            if (now && !on[k]) boards[k] = firstT < HOPS && seen[k]
            on[k] = now; if (now) n++ }
        if (p == null || n == 0) { riders = 0; last = null; speed = 0f; still = 0f; going = 0f; near = false; greets = 0; boarded = 9f; left = 9f; set(Aboard.None, dt); return }
        if (kotlin.math.abs(eye.x - ex) + kotlin.math.abs(eye.y - ey) + kotlin.math.abs(eye.z - ez) > 0.005f) eye = P3(ex, ey, ez)
        boarded += dt; left += dt; firstT += dt; if (n > riders) boarded = 0f else if (n < riders) left = 0f; riders = n
        val was = last; last = p.at; val e = 1f - exp(-dt / 0.10f)
        if (was != null && dt > 1e-4f) { vx += ((p.at.x - was.x) / dt - vx) * e; vz += ((p.at.z - was.z) / dt - vz) * e; speed += (p.at.to(was) / dt - speed) * e }
        if (speed < STILL) { still += dt; if (still > 0.8f) going = 0f } else { still = 0f; going += dt }
        palmX = p.at.x; palmZ = p.at.z; val up = p.normal; val far = sqrt(sq(ex - p.at.x) + sq(ey - p.at.y - 0.02f) + sq(ez - p.at.z)); near = if (near) far < AWAY else far < NEAR
        frame(p.hand, p.wooden, up, ex - p.at.x, ez - p.at.z, player)

        val want = when {
            p.steady < 0.5f || mode == Aboard.Hold && (p.steady < 0.7f || speed > 0.35f) -> Aboard.Hold
            scene -> if (quiet && near && (mode != Aboard.Greet || modeT < GREETS)) Aboard.Greet else if (mode == Aboard.Greet && near && modeT > GREETS) Aboard.None else Aboard.None
            left < 1f -> Aboard.None
            boarded < 0.9f || first >= 0 && firstT < 1.5f -> Aboard.Land
            near -> nearby()
            going > 0.5f -> Aboard.Ride
            mode == Aboard.Show && still > 0f && modeT < SHOWS -> Aboard.Show
            still > DOZES -> Aboard.Doze
            still > REWARD && still < REWARD + SHOWS -> Aboard.Show
            mode == Aboard.Ride && still < 1.2f -> Aboard.Ride
            else -> Aboard.None
        }
        // A scene that has had its greeting goes on until the hand has been away.
        if (scene && mode == Aboard.Greet && modeT >= GREETS) greets = 1; if (!near) greets = 0
        set(if (scene && want == Aboard.Greet && greets > 0) Aboard.None else want, dt)
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k < N && on[k]) one(c, k, p.at, dt, bx[k], bz[k], big, player, p.hand, p.wooden) }
    }
    /** Near the face: a greeting; if the hand stays, something to see; then again they look; and at last they doze off. */
    private fun nearby(): Aboard = when (mode) {
        Aboard.Greet -> if (modeT < GREETS) Aboard.Greet else if (still < 0.5f) Aboard.Greet else if (greets++ % 2 == 0) Aboard.Show else Aboard.Doze
        Aboard.Show -> if (modeT < SHOWS && still > 0f) Aboard.Show else Aboard.Greet
        Aboard.Doze -> if (still > 0f) Aboard.Doze else Aboard.Greet
        else -> Aboard.Greet
    }
    private fun set(m: Aboard, dt: Float) { if (m != mode) { mode = m; modeT = 0f } else modeT += dt }

    private fun one(c: Climber, k: Int, at: P3, dt: Float, bx: Float, bz: Float, big: Float, player: Player, hand: Int, wooden: Boolean) {
        var a = 0f; var b = 0f; var own = false; var want: Deed? = null; var u = r; var v = d; var pace = PACE; var out = 0f; wave[k] = false; look[k] = false; var n = 0
        when (mode) {
            Aboard.None, Aboard.Land -> {}
            Aboard.Hold -> { own = true; u = s; v = f; pace = 0.30f; want = Deed.Cling; n = k; a = HOLD[k * 2]; b = HOLD[k * 2 + 1]
                // Evan has the thumb to himself, wherever it is.
                if (k == Figure.EVAN) { n = -1; if (!wooden && player.thumbOn[hand]) { val x = player.thumb[hand * 3] - at.x; val y = player.thumb[hand * 3 + 1] - at.y; val z = player.thumb[hand * 3 + 2] - at.z
                    a = ((x * s[0] + y * s[1] + z * s[2]) * 1000f / big - 11f).coerceIn(14f, 40f); b = ((x * f[0] + y * f[1] + z * f[2]) * 1000f / big).coerceIn(-30f, 30f) } } }
            Aboard.Ride -> { own = true; u = s; v = f; a = RIDE[k * 2]; b = RIDE[k * 2 + 1]
                if (k == Figure.CORA || k == Figure.DOT) { want = Deed.Dangle; out = 1f }
                else if (k == Figure.EVAN) { // creeps to the edge, looks down, and wishes he had not
                    val t = modeT % OVER_EVERY; val at2 = min(ramp(t, 0.8f, 1.9f), 1f - ramp(t, 3.15f, 3.4f)); a -= 17f * at2; if (t in 1.9f..4.8f) { want = Deed.Over; out = 1f; pace = 0.20f } else if (t > 0.8f && t < 1.9f) out = 1f } }
            Aboard.Greet -> { own = true; a = FACE[k * 2]; b = FACE[k * 2 + 1]; look[k] = true
                val turn = greets / 2 % 2
                when (k) { Figure.CORA -> if (modeT > 0.9f) want = Deed.Peer else wave[k] = true
                    Figure.DOT -> if (modeT > 0.9f) want = if ((modeT < 3.2f) == (turn == 0)) Deed.Kiss else Deed.Salute else wave[k] = true
                    Figure.FITZ -> if (modeT > 0.8f) want = Deed.Lamp
                    Figure.EVAN -> want = Deed.Shy
                    Figure.ADA -> if (modeT in 0.5f..2.3f) want = Deed.Salute else wave[k] = modeT > 2.6f
                    else -> wave[k] = modeT > 0.15f * k && modeT < 4f } }
            Aboard.Show -> { own = true; a = SHOW[k * 2]; b = SHOW[k * 2 + 1]; if (k == Figure.DOT) { if (modeT > 0.3f) want = Deed.Handstand } else { n = 1 + k; if (modeT > 0.4f) want = Deed.Clap } }
            Aboard.Doze -> { own = true; a = DOZE[k * 2]; b = DOZE[k * 2 + 1]; n = k; want = Deed.Doze }
        }
        // To there, on foot.
        var gx = 0f; var gy = 0f; var gz = 0f
        if (own) { val m = 0.001f * big; gx = at.x + (u[0] * a + v[0] * b) * m - bx; gy = at.y + (u[1] * a + v[1] * b) * m - c.at.y; gz = at.z + (u[2] * a + v[2] * b) * m - bz }
        val dx = gx - offX[k]; val dy = gy - offY[k]; val dz = gz - offZ[k]; val l = sqrt(dx * dx + dy * dy + dz * dz); var there = true
        if (l > 1e-5f) { val m = min(1f, pace * dt / l); offX[k] += dx * m; offY[k] += dy * m; offZ[k] += dz * m; if (m < 1f) walked[k] += l * m / big; there = l * (1f - m) < 0.004f }
        faceX[k] = d[0]; faceZ[k] = d[2]
        when {
            // Out over the little finger, but so that the face is seen; or at each other, or at the thumb.
            out > 0f -> { faceX[k] = -s[0] + 0.55f * d[0]; faceZ[k] = -s[2] + 0.55f * d[2] }
            mode == Aboard.Hold -> { val i = if (k == Figure.EVAN) 1f else 0f; faceX[k] = i * s[0] + 0.7f * d[0] - (1f - i) * 0.02f * (u[0] * a + v[0] * b); faceZ[k] = i * s[2] + 0.7f * d[2] - (1f - i) * 0.02f * (u[2] * a + v[2] * b) }
            mode == Aboard.Ride && k == Figure.ADA && speed > STILL -> { faceX[k] = vx + 0.25f * speed * d[0]; faceZ[k] = vz + 0.25f * speed * d[2] }
            mode == Aboard.Show && k != Figure.DOT -> { faceX[k] = 0.5f * d[0] - 0.02f * r[0] * a; faceZ[k] = 0.5f * d[2] - 0.02f * r[2] * a }
        }
        if (!there && l > 0.008f && mode != Aboard.Hold) { faceX[k] = dx; faceZ[k] = dz }
        if (mode == Aboard.Hold || there) {} else if (mode != Aboard.Greet || k == Figure.CORA) want = null
        busy[k] = own || l > 0.002f
        if (mode == Aboard.Land) want = land(c, k)
        if (want != deed[k]) { deed[k] = want; since[k] = 0f } else since[k] += dt; role[k] = n
    }

    /** The first of them: stands on the rock still, one foot out on the skin; then a hop, and a wave to the others. The rules have them on the hand all the while. */
    private fun land(c: Climber, k: Int): Deed? {
        if (k != first) { // the others wait for the verdict
            if (first >= 0 && boards[k] && firstT < HOPS + 0.3f) { val q = soft((firstT - HOPS + 0.1f) / 0.4f); busy[k] = true; offX[k] = (wasX[k] - c.at.x) * (1f - q); offY[k] = (wasY[k] - c.at.y) * (1f - q) + 0.010f * sin(PI.toFloat() * q); offZ[k] = (wasZ[k] - c.at.z) * (1f - q); faceX[k] = c.at.x - wasX[k]; faceZ[k] = c.at.z - wasZ[k] }
            return null
        }
        busy[k] = true; faceX[k] = c.at.x - wasX[k] + 0.012f * d[0]; faceZ[k] = c.at.z - wasZ[k] + 0.012f * d[2]
        if (speed > 0.12f && firstT < TRIES) firstT = TRIES
        if (firstT < HOPS) { val q = soft((firstT - TRIES) / (HOPS - TRIES)); val h = 0.012f * sin(PI.toFloat() * q)
            // To the rim where the hand is, so that the foot is on it.
            val x = palmX - wasX[k]; val z = palmZ - wasZ[k]; val l = sqrt(x * x + z * z).coerceAtLeast(1e-3f); val e = max(0f, l - EDGE) / l * ramp(firstT, 0f, 0.2f); if (firstT < 0.2f) walked[k] += max(0f, l - EDGE) * min(1f, 0.016f / 0.2f)
            offX[k] = (wasX[k] + x * e - c.at.x) * (1f - q); offY[k] = (wasY[k] - c.at.y) * (1f - q) + h; offZ[k] = (wasZ[k] + z * e - c.at.z) * (1f - q); return if (firstT < TRIES && firstT > 0.16f) Deed.Toe else null }
        if (firstT < 1.5f) { wave[k] = true; faceX[k] = wasX[k] - c.at.x + 0.05f * d[0]; faceZ[k] = wasZ[k] - c.at.z + 0.05f * d[2] }
        return null
    }

    private fun free(k: Int) { busy[k] = false; deed[k] = null; offX[k] = 0f; offY[k] = 0f; offZ[k] = 0f; wave[k] = false; look[k] = false; if (first == k) first = -1 }

    private fun frame(hand: Int, wooden: Boolean, n: P3, nx: Float, nz: Float, player: Player) {
        flat(d, nx, 0f, nz, n); flat(r, nz, 0f, -nx, n)
        if (!wooden && player.aheadOn[hand]) flat(f, player.ahead[hand * 3], player.ahead[hand * 3 + 1], player.ahead[hand * 3 + 2], n) else { f[0] = -d[0]; f[1] = -d[1]; f[2] = -d[2] }
        // The palm looks up: a right hand has its thumb on the right.
        val k = if (wooden || hand == 1) 1f else -1f; s[0] = k * (f[1] * n.z - f[2] * n.y); s[1] = k * (f[2] * n.x - f[0] * n.z); s[2] = k * (f[0] * n.y - f[1] * n.x)
    }
    /** (x, y, z) laid into the plane across [n], one long. */
    private fun flat(o: FloatArray, x: Float, y: Float, z: Float, n: P3) { val q = x * n.x + y * n.y + z * n.z; o[0] = x - n.x * q; o[1] = y - n.y * q; o[2] = z - n.z * q; val l = sqrt(sq(o[0]) + sq(o[1]) + sq(o[2])).coerceAtLeast(1e-4f); for (i in 0..2) o[i] /= l }
    private fun sq(x: Float) = x * x
    private fun ramp(t: Float, a: Float, b: Float) = soft((t - a) / (b - a))

    companion object {
        const val N = 7
        /** Metres from the eye: here they notice the player, and from there on no longer. */
        const val NEAR = 0.35f; const val AWAY = 0.41f
        /** m/s: slower than this a hand is still. Seconds: a hand that has been still so long gets a show, so long, and later sleepers; how long they greet. */
        const val STILL = 0.05f; const val REWARD = 3.2f; const val SHOWS = 3.4f; const val DOZES = 9.5f; const val GREETS = 5f
        private const val PACE = 0.11f; private const val OVER_EVERY = 6.5f; private const val TRIES = 0.62f; private const val HOPS = 0.86f
        /** From the palm's middle to where one stands who tries it, metres. */
        private const val EDGE = 0.047f
        /** By climber, mm from the middle of the palm. Toward the thumb and along the fingers: */
        private val HOLD = floatArrayOf(-15f, 14f, 3f, 12f, -17f, -3f, 1f, -5f, 28f, -2f, -8f, -20f, 11f, -20f)
        private val RIDE = floatArrayOf(8f, 24f, 12f, 2f, -33f, 13f, -33f, -11f, -15f, 34f, -4f, -22f, 20f, -24f)
        /** To the player's right and nearer: */
        private val FACE = floatArrayOf(-33f, -6f, 7f, -9f, 2f, 30f, -25f, 17f, 36f, -17f, 28f, 17f, -13f, -19f)
        private val SHOW = floatArrayOf(-34f, 6f, -5f, -19f, -21f, -9f, 0f, 22f, 15f, -12f, 33f, 6f, -8f, -37f)
        private val DOZE = floatArrayOf(-22f, -9f, 0f, 0f, 14f, 7f, -14f, 7f, 9f, -14f, 24f, -9f, -8f, -17f)
    }
}
