package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What carries the six in place of the raft: a place with a way out of it and a heading. [at]: the middle of the palm's skin; [normal]: out of it; [ahead]: the way the fingers point;
 * [right]: which hand. Metres in the room; may be kept and changed from frame to frame. Knows no hand tracking: whoever draws fills it in.
 */
class Perch(var at: P3 = P3.ZERO, var normal: P3 = P3.UP, var ahead: P3 = P3(0f, 0f, -1f), var right: Boolean = true)

/**
 * The six before there is a mountain: the first thing the game shows. They stand round the folded tent where it waits, look at the player, wave and point
 * at it, ask for an open hand with their own flat mittens, and when none has come after [LIFT_AT] seconds Bram tries to lift the tent with Dot on top. Taken, three hang on to it and three run along below, where it would be put down; put down, they
 * jump clear, pull it up, cheer and go in: out of it they come when their mountain is there. An open palm ([Perch]) takes them all: the rolled tent lies along
 * it with Dot on top, the others sit and stand round it, hold on when it goes fast and show the way. A hand that is only near ([near]) they call over. Everything about it is given in metres in the room; whoever
 * draws the tent says each frame where it is ([step]) and draws [figures], the ground under them ([raft]) and the tent as they move it ([heave]).
 * Knows nothing of the SDK. [step] allocates only when the player's head or the tent has moved by a centimetre. Main thread only.
 * Example: `crew.step(dt, tent, held, hot, spot, turn, down, eye.x, eye.y, eye.z, fade); for (f in crew.figures) if (f.visible) draw.add(f)`.
 */
class Crew(rigs: List<Rig>) {
    val figures: List<Figure> = rigs.take(N).map { Figure(it) }
    /** What each wears for good, by climber id; read when it is set. */
    var worn: (Int) -> Worn = { Worn.NONE }; set(v) { field = v; for (f in figures) f.worn = v(f.id) }
    /** How much of the ground they stand on round the waiting tent is there, 0..1: [RAFT_U] by [RAFT_V] metres about the tent, its top at the tent's underside. */
    var raft = 0f; private set
    /** How far Bram has his end of the tent up, 0..1: turn it by [TILT] times that about its other end. */
    var heave = 0f; private set
    /** All of them are in the tent, or not there yet: nothing to draw. */
    val away get() = figures.none { it.visible }

    /** They stand on the player's open hand; they hold on there, because it goes fast or tips. For the view and the voices. */
    val aboard get() = palmed; var clings = false; private set
    /** Seconds since a hand came near that carries nothing yet, and they call it; below 0 while there is none. */
    var calls = -1f; private set
    /** How far the rolled tent has got onto the hand, 0..1; while above 0 draw it at ([packX], [packY], [packZ]), its origin, turned by [packTurn], [packBig] times its size. */
    var pack = 0f; private set
    var packX = 0f; private set
    var packY = 0f; private set
    var packZ = 0f; private set
    var packTurn = 0f; private set
    var packBig = BIG; private set

    private var palmed = false; private var right = true; private var palm = P3.ZERO; private var out = P3.UP; private var hand: P3? = null
    /** On the hand, one long: toward the thumb and along the fingers; how fast it goes, m/s, and since when it is slow; seconds since they went aboard, and holding on. */
    private val s = FloatArray(3); private val a = FloatArray(3); private var pace = 0f; private var slow = 0f; private var rode = 0f; private var clung = 0f; private var known = false; private var before = P3.ZERO; private var fromTurn = 0f

    /** Before each [step]: the middle of the hand that is nearest to the waiting tent, whatever it does, null for none. */
    fun near(at: P3?) { hand = at }

    /** Its [figures] have been somewhere else ([Scouts] moved them): from where they stand they hop to their places, and all clocks begin now. */
    fun join() { for (i in 0 until N) { val f = figures[i]; px[i] = f.x; py[i] = f.y; pz[i] = f.z; fx[i] = px[i]; fy[i] = py[i]; fz[i] = pz[i]; way[i] = Way.Raft; k[i] = 0f; long[i] = 0.42f + 0.05f * ORDER[i]; high[i] = 0.05f }; fresh = false; wait = 0f; raft = 1f }

    /** The hand's plane: along the fingers, eased, for a joint trembles; and square to that, toward the thumb. The palm looks up: a right hand has its thumb on the right. */
    private fun lay(ahead: P3) {
        val q = ahead.x * out.x + ahead.y * out.y + ahead.z * out.z; val x = ahead.x - out.x * q; val y = ahead.y - out.y * q; val z = ahead.z - out.z * q; val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-4f)
        val e = if (known) 0.2f else 1f; a[0] += (x / l - a[0]) * e; a[1] += (y / l - a[1]) * e; a[2] += (z / l - a[2]) * e
        val m = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).coerceAtLeast(1e-4f); for (i in 0..2) a[i] /= m
        val k = if (right) 1f else -1f; s[0] = k * (a[1] * out.z - a[2] * out.y); s[1] = k * (a[2] * out.x - a[0] * out.z); s[2] = k * (a[0] * out.y - a[1] * out.x)
    }

    private enum class Way { Raft, Hang, Run, Ring, In, Palm }
    private val way = Array(N) { Way.Raft }
    /** Where each is, and where it was when it set out for the place it goes to now; [k] how much of that way is done, [long] seconds for all of it, [high] of the leap. */
    private val px = FloatArray(N); private val py = FloatArray(N); private val pz = FloatArray(N); private val fx = FloatArray(N); private val fy = FloatArray(N); private val fz = FloatArray(N)
    private val k = FloatArray(N) { 1f }; private val long = FloatArray(N) { 1f }; private val high = FloatArray(N); private val to = FloatArray(3)
    private var t = 0f; private var wait = 0f; private var fresh = true; private var warm = 0f; private var carried = 0f; private var big = BIG
    private var eye = P3.ZERO; private var goods = P3.ZERO

    /**
     * Once a frame. [tent]: the middle of its underside as it is drawn, bobbing and all. [held]: carried; [hot]: a pinch would take it now. [spot]: where its middle would stand if
     * it were let go, on the ground that is drawn there, null while there is none; [turn]: which way its door would look, radians. [down]: seconds since it was put
     * down on [spot], below 0 before. The player's eye; [fade] 0..1. [rising]: seconds since the mountain began to come, below 0 while they wait for it: until then they stay out and leap on
     * the snow all together, as if to wake it, whenever that ends; at [peak] its summit will be. NaN, whoever calls does not say: they go in after [IN_AT] seconds.
     * [perch]: the open hand they ride on, null while there is none; wins over [held].
     */
    fun step(dt: Float, tent: P3, held: Boolean, hot: Boolean, spot: P3?, turn: Float, down: Float, ex: Float, ey: Float, ez: Float, fade: Float = 1f, rising: Float = Float.NaN, peak: P3? = null, perch: Perch? = null) {
        palmed = perch != null && down < 0f; if (perch != null && palmed) { right = perch.right; palm = perch.at; out = perch.normal; lay(perch.ahead) }
        t += dt; if (abs(eye.x - ex) + abs(eye.y - ey) + abs(eye.z - ez) > 0.01f) eye = P3(ex, ey, ez); if (goods.to(tent) > 0.01f) goods = tent
        val set = down >= 0f && spot != null; val free = !held && !set && !palmed
        wait = if (free) wait + dt else 0f; carried = if (held && !palmed) carried + dt else 0f; warm = if (hot && free) warm + dt else 0f
        raft = (raft + if (free) dt / 0.25f else -dt / 0.15f).coerceIn(0f, 1f)
        val rides = palmed; ride(dt, rides, tent)
        val h = hand; val far = if (h == null || !free) 9f else h.to(tent); calls = if (far < (if (calls >= 0f) LEAVES else COMES)) max(0f, calls) + dt else -1f
        big += ((if (set) Figure.MAN else if (rides) ON_HAND else BIG) - big) * min(1f, dt / 0.15f)
        // The player's frame about the tent: right, and nearer.
        var nx = ex - tent.x; var nz = ez - tent.z; val l = sqrt(nx * nx + nz * nz).coerceAtLeast(1e-3f); nx /= l; nz /= l
        val lift = if (free) (wait - LIFT_AT).let { if (it < 0f) -1f else it % LIFT_EVERY } else -1f
        heave = if (lift < 0f || lift > LIFT) 0f else up(lift)
        val tc = kotlin.math.cos(turn); val tn = sin(turn)
        for (i in 0 until N) { val f = figures[i]
            val into = if (rising.isNaN()) down - IN_AT else if (down < UP) -1f else rising - BOO; val want = if (set) (if (into > (if (rising.isNaN()) IN_EACH else 0.5f * IN_EACH) * ORDER[i]) Way.In else Way.Ring) else if (free) Way.Raft else if (rides) Way.Palm else if (HANGS[i] || spot == null) Way.Hang else Way.Run
            if (fresh) { way[i] = want; k[i] = 1f } else if (want != way[i]) {
                // Out of the tent once more: from where it stood.
                if (way[i] == Way.In && f.state == ClimberState.Tent) { fx[i] = tent.x; fy[i] = tent.y; fz[i] = tent.z } else { fx[i] = px[i]; fy[i] = py[i]; fz[i] = pz[i] }
                way[i] = want; k[i] = 0f; long[i] = if (want == Way.Hang) 0.16f else if (want == Way.In) 0.32f else if (want == Way.Palm) 0.34f + 0.05f * ORDER[i] else 0.42f; high[i] = if (want == Way.Hang || want == Way.In) 0f else 0.05f
            }
            var fly = false
            when (way[i]) {
                Way.Raft -> { val a = AT[i * 2] * 0.001f; val d = AT[i * 2 + 1] * 0.001f; to[0] = tent.x + nz * a + nx * d; to[2] = tent.z - nx * a + nz * d; to[1] = tent.y + if (i == Figure.DOT) TOP + 0.012f * heave else 0f }
                Way.Hang -> { val a = HANG[i * 2] * 0.001f; val d = HANG[i * 2 + 1] * 0.001f; to[0] = tent.x + nz * a + nx * d; to[2] = tent.z - nx * a + nz * d; to[1] = tent.y - 0.002f }
                Way.Palm -> { val u = SEAT[i * 2] * 0.001f; val v = SEAT[i * 2 + 1] * 0.001f; val n = if (i == Figure.DOT) ON_ROLL else 0f
                    to[0] = palm.x + s[0] * u + a[0] * v + out.x * n; to[1] = palm.y + s[1] * u + a[1] * v + out.y * n; to[2] = palm.z + s[2] * u + a[2] * v + out.z * n }
                else -> { val o = if (way[i] == Way.Run) 1.3f else 1f; val a = (if (way[i] == Way.In) 0f else RING[i * 2] * o) * 0.001f; val d = (if (way[i] == Way.In) 34f else RING[i * 2 + 1] * o) * 0.001f
                    to[0] = spot!!.x + tc * a + tn * d; to[2] = spot.z - tn * a + tc * d; to[1] = spot.y }
            }
            val bx = px[i]; val bz = pz[i]
            if (k[i] < 1f) {
                k[i] = min(1f, k[i] + dt / long[i]); val s = soft(k[i]); fly = high[i] > 0f && k[i] < 1f
                px[i] = fx[i] + (to[0] - fx[i]) * s; py[i] = fy[i] + (to[1] - fy[i]) * s + high[i] * 4f * k[i] * (1f - k[i]); pz[i] = fz[i] + (to[2] - fz[i]) * s
            } else if (way[i] == Way.Run) {
                // After it, as fast as short legs go; if it is suddenly far off, in one leap.
                val dx = to[0] - px[i]; val dz = to[2] - pz[i]; val g = sqrt(dx * dx + dz * dz)
                if (g > FAR || abs(to[1] - py[i]) > 0.03f) { fx[i] = px[i]; fy[i] = py[i]; fz[i] = pz[i]; k[i] = 0f; long[i] = 0.42f; high[i] = 0.05f }
                else { val m = if (g < 1e-4f) 0f else min(1f, (PACE + 2f * g) * dt / g); px[i] += dx * m; pz[i] += dz * m; py[i] = to[1] }
            } else { px[i] = to[0]; py[i] = to[1]; pz[i] = to[2] }
            val gx = px[i] - bx; val gz = pz[i] - bz; val go = sqrt(gx * gx + gz * gz); val runs = !fresh && !fly && go > 0.04f * dt && (way[i] == Way.Run || way[i] == Way.In)
            if (runs) f.walked += go

            f.tight = true; f.place(px[i], py[i], pz[i]); f.big = big; f.fade = fade; f.wave = 0f; f.cheer = 0f; f.deed = null; f.pointing = null; f.gazing = null; f.clock = t; f.left = 1f
            // Toward the player, but for what they do.
            f.faceX = ex - px[i]; f.faceZ = ez - pz[i]
            when (way[i]) {
                Way.Hang -> { f.state = if (carried > 0.12f) ClimberState.Dangle else ClimberState.Wait; f.faceX = nz; f.faceZ = -nx }
                Way.Palm -> { f.state = ClimberState.Wait; if (fly) f.cheer = 1f else aboard(i, f, spot, peak) }
                Way.In -> { f.state = if (k[i] >= 1f) ClimberState.Tent else ClimberState.Wait; f.faceX = to[0] - px[i]; f.faceZ = to[2] - pz[i]; if (f.faceX * f.faceX + f.faceZ * f.faceZ < 1e-6f) { f.faceX = -tn; f.faceZ = -tc } }
                Way.Run -> { f.state = ClimberState.Wait; if (runs) { f.faceX = gx; f.faceZ = gz } else if (fly) f.cheer = 1f else if (i == Figure.CORA) f.wave = 1f else f.pointing = goods }
                Way.Ring -> { f.state = ClimberState.Wait
                    if (fly) f.cheer = 1f else if (down < UP) { f.deed = Deed.Pitch; f.deedT = down - 0.3f; f.deedN = i; f.faceX = spot!!.x - px[i]; f.faceZ = spot.z - pz[i] } else if (rising.isNaN()) f.cheer = 1f else outside(i, f, spot!!, tn, tc, down - UP, rising, peak) }
                Way.Raft -> { f.state = if (wait > POP * ORDER[i] || !fresh && f.size > 0f) ClimberState.Wait else ClimberState.Tent; if (fly) f.cheer = 1f else waiting(i, f, tent, lift) }
            }
        }
        fresh = false
        for (f in figures) f.step(dt, ex, ey, ez)
    }

    /** The hand they ride on: how fast, whether they had better hold on, and the tent's own way onto it. */
    private fun ride(dt: Float, on: Boolean, tent: P3) {
        val turn = kotlin.math.atan2(eye.x - tent.x, eye.z - tent.z)
        if (!on) { rode = 0f; pace = 0f; slow = 0f; clung = 0f; clings = false; known = false; pack = 0f; packTurn = turn; packBig = BIG; packX = tent.x; packY = tent.y; packZ = tent.z; return }
        if (known && dt > 1e-4f) pace += (palm.to(before) / dt - pace) * min(1f, dt / 0.10f); before = palm; known = true; rode += dt
        val fast = pace > (if (clings) SLOW else FAST) || out.y < (if (clings) 0.88f else 0.80f); slow = if (fast) 0f else slow + dt
        clings = fast || clings && slow < 0.35f; clung = if (clings) clung + dt else 0f
        if (pack == 0f) fromTurn = packTurn; pack = min(1f, pack + dt / 0.35f); val q = soft(pack)
        // Its middle is 4 mm beside its origin.
        packX = tent.x + (palm.x + a[0] * ROLL - tent.x) * q; packY = tent.y + (palm.y + a[1] * ROLL - tent.y) * q + 0.02f * 4f * pack * (1f - pack); packZ = tent.z + (palm.z + a[2] * ROLL - tent.z) * q
        // Whichever end is nearer: a roll has two.
        val pi = PI.toFloat(); var d = (kotlin.math.atan2(-a[2], a[0]) - fromTurn) % (2f * pi); if (d > pi) d -= 2f * pi; if (d < -pi) d += 2f * pi
        packTurn = fromTurn + d * q; packBig = BIG + (1f - BIG) * q
    }

    /** On the hand: hello! That way! And hold on tight. */
    private fun aboard(i: Int, f: Figure, spot: P3?, peak: P3?) {
        val gx = eye.x - px[i]; val gz = eye.z - pz[i]; val g = sqrt(gx * gx + gz * gz).coerceAtLeast(0.01f); val own = rode - 0.34f - 0.05f * ORDER[i]
        if (clings) { f.deed = Deed.Cling; f.deedT = clung; f.deedN = if (i == Figure.DOT) 3 else -1
            // Round the roll with both arms; Evan has the thumb.
            val k = if (i == Figure.EVAN) -1f else 1f; val u = SEAT[i * 2]; val v = SEAT[i * 2 + 1] - (if (abs(SEAT[i * 2]) > 20f) SEAT[i * 2 + 1] else 0f); val l = sqrt(u * u + v * v).coerceAtLeast(1f)
            if (i != Figure.DOT) { f.faceX = -k * (s[0] * u + a[0] * v) / l + 1.1f * gx / g; f.faceZ = -k * (s[2] * u + a[2] * v) / l + 1.1f * gz / g }; return }
        f.gazing = eye
        if (own < 1.3f) { f.wave = 1f; return }
        val aim = if (spot == null) null else goal(peak?.x ?: spot.x, spot.y + 0.05f, peak?.z ?: spot.z); val p = (own + i * 1.1f) % 4.8f
        val x = if (spot == null) 0f else spot.x - palm.x; val z = if (spot == null) 0f else spot.z - palm.z; val close = aim != null && x * x + z * z < CLOSE * CLOSE
        when {
            // Two sit on the edge of the hand and let their legs hang, until there is something to be seen.
            !close && (i == Figure.BRAM || i == Figure.CORA) -> { f.deed = Deed.Dangle; f.deedT = own - 1.3f; f.deedN = i; f.faceX = -s[0] + 0.55f * gx / g; f.faceZ = -s[2] + 0.55f * gz / g }
            aim != null && (close && p < 3.6f || !close && p < (if (i == Figure.ADA) 3.4f else 2.0f)) -> { val dx = aim.x - px[i]; val dz = aim.z - pz[i]; val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                f.gazing = null; f.pointing = aim; f.faceX = dx / l + 1.2f * gx / g; f.faceZ = dz / l + 1.2f * gz / g }
            p < 3.9f -> f.wave = 1f
        }
    }

    /** Nothing there yet but its outline: up and down on the snow, all six as one; and when it swells it throws them up. */
    private fun outside(i: Int, f: Figure, spot: P3, tn: Float, tc: Float, since: Float, rising: Float, peak: P3?) {
        val x = peak?.x ?: (spot.x - 0.30f * tn); val z = peak?.z ?: (spot.z - 0.30f * tc)
        if (rising >= 0f) { f.deed = Deed.Boo; f.deedT = rising - 0.02f * ORDER[i]; f.faceX += 0.5f * (x - px[i]); f.faceZ += 0.5f * (z - pz[i]); return }
        f.deed = Deed.Stamps; f.deedT = since; f.deedN = i
    }
    private var there = P3.ZERO
    private fun goal(x: Float, y: Float, z: Float): P3 { if (abs(there.x - x) + abs(there.y - y) + abs(there.z - z) > 0.01f) there = P3(x, y, z); return there }

    /** Round the tent: a greeting first, then "this!", again and again, never all the same. */
    private fun waiting(i: Int, f: Figure, tent: P3, lift: Float) {
        if (warm > 0f && warm < 1.1f) { f.cheer = 1f; return }
        if (i == Figure.BRAM && lift >= 0f && lift <= LIFT) { f.deed = Deed.Lift; f.deedT = lift; f.mateX = tent.x; f.mateZ = tent.z; f.faceX = tent.x - px[i] + 0.35f * (eye.x - tent.x); f.faceZ = tent.z - pz[i] + 0.35f * (eye.z - tent.z); return }
        f.gazing = eye; val own = wait - POP * ORDER[i]; if (own < 0.3f) return
        // A hand! Here, over here: they call it with both arms, and now and then look whether its giant has understood.
        val h = hand; if (calls >= 0f && h != null) { val c = calls - 0.05f * ORDER[i]; if (c < 0f) return; val q = c % 4.5f
            if (q < 3.6f) { f.deed = Deed.Come; f.deedT = q; f.deedN = i; f.gazing = if (q < 2.7f) h else eye; f.faceX = h.x - px[i] + 0.8f * (eye.x - px[i]); f.faceZ = h.z - pz[i] + 0.8f * (eye.z - pz[i]) } else f.wave = 1f; return }
        if (own < 1.9f) { f.wave = 1f; return }
        val p = (own - 1.9f + i * 1.3f) % 6.4f
        // Dot is on top of it: she waves for as long as anybody looks.
        if (i == Figure.DOT) { if (p < 3.4f) f.wave = 1f; return }
        // First of all the hand, all of them at once: look, like this, flat! Bram does not touch the tent until that has had its time.
        val ask = wait - ASKS_AT; if (ask in 0f..ASKS_TO) { val q = ask % 5.2f - 0.06f * ORDER[i]; if (q in 0f..3.6f) { f.deed = Deed.Please; f.deedT = q; f.deedN = if (i % 2 == 0) Plea.BOTH else Plea.PATS } else if (q > 3.6f) { f.deed = Deed.Come; f.deedT = q - 3.6f; f.deedN = i }; return }
        if (p < 1.8f && i % 2 == 0) { f.deed = Deed.Come; f.deedT = p; f.deedN = i } else if (p < 1.5f) f.wave = 1f else if (p in 2.2f..4.6f && i != Figure.BRAM) { f.gazing = null; f.pointing = goods }
    }

    companion object {
        const val N = 6
        /** Their size and the tent's, as long as it is not put down (view/CampView.kt draws it so). */
        const val BIG = 1.55f
        /** Half the raft's width and depth, metres, and the turn of the tent's end, radians. */
        const val RAFT_U = 0.185f; const val RAFT_V = 0.062f; const val TILT = 0.20f
        /** Seconds after it was put down when the poles are up; when the first goes in, and how long after that the next. */
        const val UP = 0.75f; const val IN_AT = 1.55f; const val IN_EACH = 0.10f
        /** So long they stand there when the mountain comes, seconds. */
        const val BOO = 0.27f
        /** The top of the folded tent, metres; the pace of those who run, m/s, and how far they jump rather than run. */
        private const val TOP = 0.035f; private const val PACE = 0.25f; private const val FAR = 0.30f
        private const val POP = 0.09f; private const val LIFT_AT = 14f; /** They ask for the hand from then on, for so long, seconds. */ private const val ASKS_AT = 1.9f; private const val ASKS_TO = 11.6f; private const val LIFT_EVERY = 6.5f; private const val LIFT = 3.6f
        /** Their size on the hand; the top of the roll there, and its origin before the palm's middle, metres. */
        const val ON_HAND = 1.2f; private const val ON_ROLL = 0.0245f; private const val ROLL = -0.002f
        /** They call a hand that is nearer to the tent than this, until it is further than that, metres; m/s: faster than this they hold on, until it is slower than that; so near the outline is all they see, metres. */
        private const val COMES = 0.40f; private const val LEAVES = 0.48f; private const val FAST = 0.32f; private const val SLOW = 0.17f; private const val CLOSE = 0.24f
        /** On the hand, by climber: from the palm's middle toward the thumb and along the fingers, mm. The roll lies along the fingers, 80 by 30; Evan stands at the thumb. */
        private val SEAT = floatArrayOf(4f, 60f, -29f, 24f, -29f, -11f, 0f, 4f, 30f, 14f, 6f, -47f)
        private val HANGS = booleanArrayOf(false, true, false, true, true, false)
        private val ORDER = intArrayOf(2, 1, 3, 0, 5, 4)
        /** By climber: to the right of the tent's middle and nearer to the player, mm; the same under it, for the hands; round the tent that stands, its door to the front. */
        private val AT = floatArrayOf(-124f, -8f, -86f, 8f, 92f, 10f, -6f, 0f, 160f, 8f, 128f, -10f)
        private val HANG = floatArrayOf(-30f, -30f, -44f, 34f, 30f, -30f, 8f, 62f, 58f, 30f, 0f, -40f)
        private val RING = floatArrayOf(-62f, 6f, -56f, 42f, 28f, 74f, -24f, 76f, 64f, 8f, 66f, 62f)
        /** The way up of the end of the tent, [t] seconds into [Deed.Lift]: it trembles, comes up all at once, and drops. */
        internal fun up(t: Float): Float = if (t < 0.6f) 0f else if (t < 1.5f) 0.18f + 0.10f * sin(t * 39f) else if (t < 2.05f) 0.18f + 0.82f * soft((t - 1.5f) / 0.3f) + 0.05f * sin(t * 31f) else (1f - (t - 2.05f) / 0.12f).coerceAtLeast(0f)
    }
}
