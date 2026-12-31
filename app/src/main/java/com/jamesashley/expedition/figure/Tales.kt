package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The small stories of single expeditions, told beside the rules and never in their way: 2, one looks down the zip line, one is pushed to the edge and ends up
 * round the tent's pole; 4, a cap that the wind takes from one head to the next, and a thumb up for the hand that holds the rope; 6, an ear on the ice, and the look back at the
 * hole; 7, whoever sits in the basket like a king, and those who reach, shove and cannot look. Decides only: [Cast] hands the parts out, [Plays] has the poses. Whoever the
 * rules want is let go in that very frame, and what is left of their way back is run. By climber id. Main thread only.
 */
internal class Tales {
    /** Plays a part now: they are shown standing, whatever cheers or looks the rules have for them. */
    val on = BooleanArray(N)
    val deed = arrayOfNulls<Deed>(N); val since = FloatArray(N); val role = IntArray(N)
    /** From where the rules have them, metres; walked on the way; which way they face, if [turned]; what it is about, metres. */
    val offX = FloatArray(N); val offY = FloatArray(N); val offZ = FloatArray(N); val walked = FloatArray(N); val turned = BooleanArray(N); val faceX = FloatArray(N); val faceZ = FloatArray(N); val aimX = FloatArray(N); val aimZ = FloatArray(N)
    /** Seconds of joy left for whoever was afraid of the zip line and has it behind them; afraid of it now. */
    val relief = FloatArray(N); val dread = BooleanArray(N)
    /** Pulls along at the basket's rope: [Figure.hauling] has the pose. */
    val hauls = BooleanArray(N)
    /** A thumb up to [thanks]. */
    val thumb = BooleanArray(N); var thanks: P3? = null; private set
    /** The basket goes down again, for long enough to be seen. */
    var slips = false; private set
    /** The cap: on whose head, -1 there is none; in the air to [catcher], seconds, -1 it is not; where, metres, and how far turned; seconds since it was caught. */
    var wearer = -1; private set
    var catcher = -1; private set
    var air = -1f; private set
    val cap = FloatArray(3); var spin = 0f; private set
    var caught = 9f; private set
    /** The same for whoever looks at it, null while it is on a head; and it is nearly there. */
    var flies: P3? = null; private set
    val near get() = air > flight - 0.45f

    /** The stories that need no certain expedition, and Free Climb's own. */
    val larks = Larks(this); /** 7: Fitz and his foot. */ val patient = Patient(this); /** Waves at the player on the way. */ val hail = BooleanArray(N); /** Pushed along by the wind: leans as they do anyway. */ val pushed = BooleanArray(N); private val squall = Squall(this)
    /** The rope held up to the player, before the first is tied. */ var offer: Offer? = null; /** The stories of a mountain with a choice of two ways; whose turn it is, asked when one begins; and the one this mountain tells. */ var stories: Array<Story> = emptyArray(); var due: () -> Int = { -1 }; val story: Story? get() { val l = stories; for (i in l.indices) if (l[i].tells) return l[i]; return null }; private var arrivals: (Int) -> Boolean = { false }
    internal val eyeX get() = ex; internal val eyeZ get() = ez
    internal fun arrives(id: Int) = arrivals(id)
    /** The cap is on [id]'s head from now on. */
    internal fun dress(id: Int) { if (air < 0f) wearer = id }
    /** Off the head it is on, to [id], in [long] seconds. */
    internal fun toss(id: Int, long: Float, figures: List<Figure>) { val f = figures.getOrNull(wearer) ?: return; if (air >= 0f || id == wearer) return; f.crown(from); catcher = id; air = 0f; flight = long; for (q in 0..2) cap[q] = from[q] }
    /** Puts [c] at (x, y, z), metres, at once. */
    internal fun put(c: Climber, x: Float, y: Float, z: Float) { offX[c.id] = x - c.at.x; offY[c.id] = y - c.at.y; offZ[c.id] = z - c.at.z }

    // The player's eye over the floor; the ledge a story plays on, and the way it looks out.
    private var ex = 0f; private var ez = 0f; private var ax = 0f; private var ay = 0f; private var az = 0f; private var ox = 0f; private var oz = 1f
    private val clock = FloatArray(N) { -1f }; private val done = BooleanArray(N); private val zipped = BooleanArray(N); private val lastWalked = FloatArray(N)
    private var up = 0f; private var falls = 0f; private var slipFor = 0f
    private var ice = -1; private var iceT = 0f; private var listener = -1; private var heard = 0; private var hole = -1; private var holeT = 9f; private var gone = 0
    private var held = 0f; private var blown = false; private var flight = 1f; private val from = FloatArray(3); private val to = FloatArray(3); private val firstUp = IntArray(2) { -1 }

    /** [elsewhere]: Hob's [Meeting] has them. [arriving]: still on the way out of the tent. [figures] as they stood in the last frame. The eye is over ([ex], [ez]); [player]: whose closed hand holds a rope. */
    fun step(run: Run, dt: Float, ex: Float, ez: Float, figures: List<Figure>, player: Player, elsewhere: Boolean, helper: Int, helped: Int, arriving: (Int) -> Boolean) {
        this.ex = ex; this.ez = ez; arrivals = arriving; val all = run.climbers; val level = run.level?.id ?: 0
        for (i in all.indices) { val n = all[i].id; if (n < N) { on[n] = false; dread[n] = false; thumb[n] = false; hauls[n] = false; hail[n] = false; pushed[n] = false; walked[n] = 0f; turned[n] = false } }
        fear(run, dt, all)
        val quiet = !elsewhere && run.result == null && run.still <= 0f && run.phase != Phase.Done; val still = quiet && run.gust.stage == GustStage.None && run.gustIn > 1f; val calm = still && run.phase != Phase.Camp
        val begs = plea.step(run, dt, all, still, player); val tries = balk.step(run, dt, all, still && !begs); val plays = (shadows?.step(run, dt, all, still && !begs && !tries) == true) or landfall.step(run, dt, all, still && !begs && !tries)
        val chosen = stories; for (i in chosen.indices) { val w = chosen[i]; val mine = w.plays; w.step(run, dt, all, still && !begs && !plays && !tries, due, !mine && (deed[w.lead] != null || deed[w.mate] != null || larks.busy)) }
        val toil = run.basket.let { it != null && away(run, all, it) }; larks.step(run, dt, all, still && !toil && !sneeze.on && !begs && !plays && !tries, helper, helped, figures); val lark = larks.kind
        if (calm && (level == 2 || lark == Lark.Brink) && (run.leg == 0 || clock[Figure.EVAN] >= 0f)) brink(run, dt, all, arriving)
        val b = run.basket; if (level == 7 && b != null && run.result == null) patient.step(run, dt, all, b, still, run.gust.stage != GustStage.None)
        load(run, dt, all, calm, lark == Lark.King, arriving)
        if (level == 6) { if (sneeze.step(run, dt, all, calm && holeT > 3.4f && lark == null && heard != 0 && (ice < 0 || iceT > 2.8f))) ice = -1 }
        if (calm && !begs) { if (!sneeze.on) listen(run, dt, all); gape(run, dt, all) }
        wind(run, dt, all, figures, player, level == 4 || lark == Lark.Cap, lark == Lark.Keep)
        if (quiet) squall.step(run, dt, all)
        offer?.step(run, dt, all, still && !begs && !plays && !tries, ex, ez)
        for (i in all.indices) { val c = all[i]; val n = c.id; if (n >= N) continue
            if (!on[n]) { deed[n] = null; clock[n] = -1f; if (n != Figure.DOT || !calm || figures.getOrNull(n)?.let { it.front ?: it.worn.front } != true || !ahead(run, c, dt)) home(c, n, dt, run.result == null) }
            if (relief[n] > 0f) relief[n] -= dt; lastWalked[n] = c.walked }
    }

    /** Dot after her own end of [InFront]: while no rope is tied from there she waits at a ledge's front rim, beside its middle, where the ring is. False: not now. */
    private fun ahead(run: Run, c: Climber, dt: Float): Boolean {
        if (!free(c) || arrives(c.id)) return false; val l = run.anchors; var a: Anchor? = null; for (i in l.indices) { val p = l[i].at; if (abs(p.y - c.at.y) < 0.02f && (p.x - c.at.x) * (p.x - c.at.x) + (p.z - c.at.z) * (p.z - c.at.z) < 0.09f * 0.09f) a = l[i] }
        if (a == null || a === l.firstOrNull()) return false; val r = run.ropes; for (i in r.indices) if (!r[i].fixed && (r[i].a === a || r[i].b === a)) return false
        stage(run, a); val x = atX(-0.030f, 0.040f); val z = atZ(-0.030f, 0.040f); if (go(c, x, c.at.y, z, WALK, dt)) toward(c, ex, ez, 1f); return true
    }

    /** Only the open palm helps, and they say so. */
    val plea = Plea(this)
    /** A rope that is no good, and why. */
    val balk = Balk(this)
    /** Dot and the lantern, at the camp of 5. */
    var shadows: Shadows? = null
    /** Evan and solid ground, on 1. */
    val landfall = Landfall(this)
    /** Bram has to sneeze, on the ice of 6. */
    val sneeze = Sneeze(this)

    // ---- who may

    internal fun free(c: Climber) = c.id != balk.who && c.state == ClimberState.Wait && c.rope < 0 && c.walked == lastWalked[c.id]
    internal fun find(all: List<Climber>, id: Int): Climber? { for (i in all.indices) if (all[i].id == id) return all[i]; return null }
    /** [k] plays [d]; a new one starts its clock. */
    internal fun play(k: Int, d: Deed?, dt: Float, n: Int = 0) { on[k] = true; role[k] = n; if (deed[k] != d) { deed[k] = d; since[k] = 0f } else since[k] += dt }
    /** Goes to (x, y, z), metres, at [pace]; true once there. */
    internal fun go(c: Climber, x: Float, y: Float, z: Float, pace: Float, dt: Float): Boolean {
        val k = c.id; val gx = x - c.at.x - offX[k]; val gy = y - c.at.y - offY[k]; val gz = z - c.at.z - offZ[k]; val l = sqrt(gx * gx + gz * gz); val m = if (l < 1e-5f) 1f else min(1f, pace * dt / l)
        offX[k] += gx * m; offZ[k] += gz * m; offY[k] += gy * (if (l < 0.02f) min(1f, dt / 0.08f) else 0f); if (m < 1f) { walked[k] += l * m; face(k, gx, gz) }; return l * (1f - m) < 0.002f
    }
    private fun face(k: Int, x: Float, z: Float) { if (x * x + z * z > 1e-9f) { turned[k] = true; faceX[k] = x; faceZ[k] = z } }
    /** Toward (x, z), but so far round that the player sees the face: [open] of the way they look from. */
    internal fun toward(c: Climber, x: Float, z: Float, open: Float) {
        val k = c.id; val px = c.at.x + offX[k]; val pz = c.at.z + offZ[k]; val hx = x - px; val hz = z - pz; val h = sqrt(hx * hx + hz * hz).coerceAtLeast(1e-4f); val vx = ex - px; val vz = ez - pz; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(1e-4f)
        face(k, hx / h + open * vx / v, hz / h + open * vz / v); aimX[k] = x; aimZ[k] = z
    }
    /** The way back: on foot while nobody wants them ([stroll]), else at a run, however far it is. */
    private fun home(c: Climber, k: Int, dt: Float, stroll: Boolean) {
        if (offX[k] == 0f && offZ[k] == 0f && offY[k] == 0f) return
        if (stroll && free(c) && offY[k] < 0.004f) { if (go(c, c.at.x, c.at.y, c.at.z, WALK, dt)) { offX[k] = 0f; offY[k] = 0f; offZ[k] = 0f }; return }
        val m = 1f - min(1f, dt / 0.07f); val l = sqrt(offX[k] * offX[k] + offZ[k] * offZ[k]); offX[k] *= m; offY[k] *= m; offZ[k] *= m; walked[k] += l * (1f - m); if (l < 0.0005f) { offX[k] = 0f; offY[k] = 0f; offZ[k] = 0f }
    }
    /** Takes the ledge [a] for the stage: [u] to the right of its middle and [v] out from the rock are then [atX], [atZ]. */
    internal fun stage(run: Run, a: Anchor) { ax = a.at.x; ay = a.at.y; az = a.at.z; val l = run.level?.ledges; if (l != null) for (i in l.indices) if (l[i].key == a.key) { val o = l[i].out; val r = sqrt(o.x * o.x + o.z * o.z).coerceAtLeast(0.01f); ox = o.x / r; oz = o.z / r } }
    internal fun atX(u: Float, v: Float) = ax + oz * u + ox * v
    internal fun atZ(u: Float, v: Float) = az - ox * u + oz * v

    /** Something was at (x, z), metres: the nearest one points, the others by it look, and shrug. */
    internal fun spot(all: List<Climber>, x: Float, z: Float, dt: Float) {
        var who = -1; var least = 0.13f; for (i in all.indices) { val c = all[i]; if (c.id >= N || !free(c)) continue; val dx = c.at.x - x; val dz = c.at.z - z; val d = sqrt(dx * dx + dz * dz); if (d < least) { least = d; who = c.id } }
        for (i in all.indices) { val c = all[i]; if (c.id >= N || on[c.id] || !free(c) || arrives(c.id)) continue; val dx = c.at.x - x; val dz = c.at.z - z; if (dx * dx + dz * dz > 0.13f * 0.13f) continue; toward(c, x, z, if (c.id == who) 0.5f else 0.9f); play(c.id, if (c.id == who) Deed.Alarm else Deed.Shrug, dt) }
    }

    /** Room for a story round (x, z), metres: whoever stands within [r] of it with nothing to do steps back, stays on the ledge of the [stage] and watches, [d] if given. After those who play in it. */
    internal fun clear(all: List<Climber>, x: Float, z: Float, r: Float, dt: Float, d: Deed? = null) {
        val vx = ex - x; val vz = ez - z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f)
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k >= N || on[k] || c.state != ClimberState.Wait || c.rope >= 0 || arrives(k) || abs(c.at.y - ay) > 0.02f) continue
            val hx = c.at.x - x; val hz = c.at.z - z; val h = sqrt(hx * hx + hz * hz); if (h > r + 0.012f) continue
            // As the player sees it: how far beside it, and how far before it. Beside is better than before or behind: there the outlines run into one.
            var side = (hx * vz - hz * vx) / v; var front = (hx * vx + hz * vz) / v; val s = if (side < 0f) -1f else 1f; if (abs(side) < r * 0.75f) side = s * r * 0.75f; front = front.coerceIn(-r, 0f); val l = sqrt(side * side + front * front); if (l < r) { side *= r / l; front *= r / l }
            val gx = x + (side * vz + front * vx) / v - ax; val gz = z + (-side * vx + front * vz) / v - az; val u = (gx * oz - gz * ox).coerceIn(-0.068f, 0.072f); val w = (gx * ox + gz * oz).coerceIn(-0.030f, 0.042f)
            val there = go(c, atX(u, w), c.at.y, atZ(u, w), 0.13f, dt); if (there) toward(c, x, z, 0.8f); play(k, if (there) d else null, dt) }
    }

    // ---- 2: the zip line

    /** Evan, wherever there is one: hands before his eyes to the rim, eyes shut on the rope, and beside himself when it is over. */
    private fun fear(run: Run, dt: Float, all: List<Climber>) {
        val c = find(all, Figure.EVAN) ?: return; val k = c.id
        when (c.state) {
            ClimberState.Zip -> { zipped[k] = true; dread[k] = true }
            ClimberState.Walk -> if (c.rope >= 0) { val r = rope(run, c.rope); if (r != null && r.zip) { val top = if (r.a.at.y > r.b.at.y) c.ropeT < 0.03f else c.ropeT > 0.97f; dread[k] = top && !zipped[k] } }
            else -> {}
        }
        if (zipped[k] && c.state != ClimberState.Zip && c.state != ClimberState.Fly && c.state != ClimberState.Held && c.state != ClimberState.Tent && c.state != ClimberState.Fall) { zipped[k] = false; relief[k] = RELIEF }
    }
    private fun rope(run: Run, id: Int): Rope? { val l = run.ropes; for (i in l.indices) if (l[i].id == id) return l[i]; return null }

    private fun brink(run: Run, dt: Float, all: List<Climber>, arriving: (Int) -> Boolean) {
        val camp = run.anchors.firstOrNull() ?: return; stage(run, camp)
        // Dot sees it first.
        val dot = find(all, Figure.DOT); if (dot != null && !done[dot.id]) { val k = dot.id
            if (clock[k] < 0f && free(dot) && !arriving(k)) clock[k] = 0f
            if (clock[k] >= 0f) if (dot.state != ClimberState.Wait || dot.rope >= 0) done[k] = true else { clock[k] += dt
                if (go(dot, atX(0.052f, 0.043f), ay, atZ(0.052f, 0.043f), RUNS, dt)) { toward(dot, atX(0.070f, 0.20f), atZ(0.070f, 0.20f), 0.5f); play(k, Deed.Down, dt); if (since[k] > 3.4f) { done[k] = true; on[k] = false } } else play(k, null, dt) } }
        // Bram means well.
        val evan = find(all, Figure.EVAN) ?: return; val bram = find(all, Figure.BRAM); val e = evan.id
        if (evan.state != ClimberState.Wait || evan.rope >= 0) { done[e] = true; clock[e] = -1f; return }
        val b = bram?.id ?: -1; val pushes = bram != null && !done[b] && bram.state == ClimberState.Wait && bram.rope < 0
        if (clock[e] < 0f) { if (done[e] || !free(evan) || arriving(e) || !pushes || !free(bram!!) || arriving(b)) return; clock[e] = 0f }
        val was = clock[e]; if (was < SHOVED && !pushes) clock[e] = SCARED else clock[e] += dt; val t = clock[e]
        // Seen from the side Dot stands before the two: then she has seen enough, and [clear] sends her out of the way.
        if (dot != null && !done[dot.id] && clock[dot.id] >= 0f && t < SHRUGGED && hides(dot, atX(-0.016f, 0.036f), atZ(-0.016f, 0.036f))) { done[dot.id] = true; on[dot.id] = false }
        if (pushes && t < SHRUGGED) { val q = ((t - MEET) / (SHOVED - MEET)).coerceIn(0f, 1f); val v = 0.019f + 0.011f * q
            val there = go(bram!!, atX(-0.016f, v), ay, atZ(-0.016f, v), if (t < MEET) 0.09f else 0.2f, dt)
            if (t < MEET || !there && t < SHOVED) play(b, null, dt) else if (t < SHOVED) { face(b, ox, oz); play(b, Deed.Push, dt) } else { toward(bram, ex, ez, 1f); play(b, if (t < SCARED) null else Deed.Shrug, dt) } }
        else if (pushes && t >= SHRUGGED) done[b] = true
        if (t < SHOVED) { val q = ((t - MEET) / (SHOVED - MEET)).coerceIn(0f, 1f); val v = 0.019f + 0.014f * Figure.MAN + 0.011f * q; go(evan, atX(-0.016f, v), ay, atZ(-0.016f, v), if (t < MEET) 0.11f else 0.2f, dt); if (t >= MEET) face(e, ox + 0.35f * oz, oz - 0.35f * ox); play(e, if (t < MEET) null else Deed.Pushed, dt) }
        else if (t < SCARED) { face(e, ox + 0.35f * oz, oz - 0.35f * ox); play(e, Deed.Brink, dt) }
        else { val x = atX(POLE_U - 0.0045f * Figure.MAN, POLE_V + 0.0080f * Figure.MAN); val z = atZ(POLE_U - 0.0045f * Figure.MAN, POLE_V + 0.0080f * Figure.MAN); if (go(evan, x, ay, z, 0.16f, dt)) { face(e, atX(POLE_U, POLE_V) - x, atZ(POLE_U, POLE_V) - z); aimX[e] = ex; aimZ[e] = ez; play(e, Deed.Post, dt) } else play(e, null, dt) }
        if (t < SHRUGGED) clear(all, atX(-0.016f, 0.036f), atZ(-0.016f, 0.036f), 0.044f, dt)
    }

    /** [c], where it is drawn, stands between the player and (x, z), metres, or so nearly that the outlines run into one. */
    private fun hides(c: Climber, x: Float, z: Float): Boolean {
        val hx = c.at.x + offX[c.id] - x; val hz = c.at.z + offZ[c.id] - z; val vx = ex - x; val vz = ez - z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f)
        return hx * vx + hz * vz > 0f && abs(hx * vz - hz * vx) / v < 0.045f
    }

    // ---- 7: the basket

    private fun load(run: Run, dt: Float, all: List<Climber>, calm: Boolean, king: Boolean, arriving: (Int) -> Boolean) {
        val b = run.basket; if (b == null) { slips = false; return }
        // Between one hand and the next it always gives a little: only what goes on is a slip.
        falls = if (b.up < up - 1e-5f) falls + dt else 0f; up = b.up; if (falls > 0.12f) slipFor = 0.55f else slipFor -= dt; slips = slipFor > 0f && b.up < 1f
        if (!calm || b.up >= 1f) return
        if (king && run.leg == 0 && b.up <= 0f && !b.held) { throne(run, dt, all, b.at, arriving); return }
        val far = away(run, all, b); if (b.up <= 0f && !far) return
        if (b.notch > notch + 0.01f) cheer = 0f else cheer += dt; notch = b.notch
        // Those above and those below, as far as the rules leave them standing: their cheer for a notch would hide the work.
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k >= N || on[k] || c.rope >= 0 || c.state != ClimberState.Wait && c.state != ClimberState.Cheer) continue
            if (offY[k] > 0f) offY[k] = max(0f, offY[k] - 0.25f * dt) // whoever sat on it is down again
            val dx = c.at.x - b.pulley.x; val dz = c.at.z - b.pulley.z; val high = b.pulley.y - c.at.y; val l = sqrt(dx * dx + dz * dz)
            if (high in 0.05f..0.20f && l < 0.17f) {
                // The three nearest to the edge go down on their knees at it, each side of where it will come up; the others pull along.
                val near = l < 0.09f; if (slips) { toward(c, b.at.x, b.at.z, 0.8f); play(k, Deed.Eek, dt, k); continue }
                if (near && stageAt(run, c)) { val u = (c.at.x - ax) * oz - (c.at.z - az) * ox; val side = if (u < -0.02f) -0.034f else if (u > 0.01f) 0.034f else -0.012f; val v = if (abs(side) < 0.02f) 0.030f else 0.041f
                    if (go(c, atX(side, v), c.at.y, atZ(side, v), RUNS, dt)) { toward(c, b.at.x, b.at.z, 0.45f); play(k, Deed.Reach, dt, k) } else play(k, null, dt) }
                else { go(c, c.at.x, c.at.y, c.at.z, RUNS, dt); toward(c, b.pulley.x, b.pulley.z, 0.6f); play(k, null, dt); hauls[k] = true } }
            else if (b.at.y - c.at.y > -0.02f && abs(c.at.x - b.at.x) + abs(c.at.z - b.at.z) < 0.30f && high > 0.2f) {
                val bx = c.at.x - b.at.x; val bz = c.at.z - b.at.z; val d = sqrt(bx * bx + bz * bz).coerceAtLeast(0.001f)
                if (slips) { toward(c, b.at.x, b.at.z, 0.8f); play(k, Deed.Eek, dt, k) }
                else if (b.at.y - c.at.y < 0.045f && d < 0.09f) { if (go(c, b.at.x + bx / d * 0.030f, c.at.y, b.at.z + bz / d * 0.030f, RUNS, dt)) { toward(c, b.at.x, b.at.z, 0.4f); play(k, Deed.Shove, dt, k) } else play(k, null, dt) }
                else { toward(c, b.at.x, b.at.z, 0.7f); play(k, Deed.Shade, dt, k) } }
            else if (far) afar(run, c, b, dt) }
    }
    private var notch = 0f; private var cheer = 9f
    /** Expedition 8: all of them are at the top but Hob, who sits in the basket: nothing is left but to get him up. */
    private fun away(run: Run, all: List<Climber>, b: Basket): Boolean {
        if (run.level?.id != 8 || run.still > 0f || find(all, Figure.HOB) == null || run.legGoal() == null) return false; val g = run.legGoal()!!
        for (i in all.indices) if (all[i].id != Figure.HOB && far(all[i].at, g.at) < 0.09f && kotlin.math.abs(all[i].at.y - g.at.y) < 0.02f) return true
        return false
    }
    /** The flag they are at or on the way to: the lowest that is not planted. */
    private fun Run.legGoal(): Anchor? { var best: Anchor? = null; val l = anchors; for (i in l.indices) { val a = l[i]; if (a.flag > 0 && !a.planted && (best == null || a.flag < best.flag)) best = a }; return best }
    /** On another ledge than the basket's: Dot counts, Evan and Ada lie at the edge and look for him, Bram, Cora and Fitz pull in the air for all they are worth. */
    private fun afar(run: Run, c: Climber, b: Basket, dt: Float) {
        val k = c.id; if (slips && (k == Figure.EVAN || k == Figure.DOT)) { toward(c, b.at.x, b.at.z, 1.2f); play(k, Deed.Eek, dt, k); return }
        if (!stageAt(run, c)) return
        // Side by side as the player sees them, whoever looks for him on the side the basket comes up.
        val vx = ex - ax; val vz = ez - az; val l = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); val nx = vx / l; val nz = vz / l; val s = if ((b.at.x - ax) * nz - (b.at.z - az) * nx > 0f) 1f else -1f
        val a = PLACES[k * 2] * s; val d = PLACES[k * 2 + 1]
        if (!go(c, ax + nz * a + nx * d, c.at.y, az - nx * a + nz * d, RUNS, dt)) { play(k, null, dt); return }
        when (k) {
            Figure.DOT -> { toward(c, b.at.x, b.at.z, 2.2f); play(k, Deed.Count, dt); since[k] = cheer }
            Figure.ADA, Figure.EVAN -> { toward(c, b.at.x, b.at.z, 0.7f); play(k, if (k == Figure.ADA) Deed.Reach else Deed.Shade, dt, k) }
            else -> { toward(c, b.pulley.x, b.pulley.z, 1.1f); play(k, null, dt); hauls[k] = true }
        }
    }
    internal fun stageAt(run: Run, c: Climber): Boolean { var best: Anchor? = null; var least = 0.12f; val l = run.anchors; for (i in l.indices) { val d = far(l[i].at, c.at); if (d < least) { least = d; best = l[i] } }; if (best != null) stage(run, best); return best != null }

    /** Before anybody has set out: Fitz finds the one place in this camp where one need not stand, and Bram finds out what it weighs. */
    private fun throne(run: Run, dt: Float, all: List<Climber>, at: P3, arriving: (Int) -> Boolean) {
        stage(run, run.anchors.firstOrNull() ?: return); val fitz = find(all, Figure.FITZ) ?: return; val f = fitz.id
        if (clock[f] < 0f && (!free(fitz) || arriving(f) || done[f])) return
        if (fitz.state != ClimberState.Wait || fitz.rope >= 0) { done[f] = true; return }
        if (clock[f] < 0f) clock[f] = 0f; clock[f] += dt
        if (go(fitz, at.x, at.y + ON_LOAD, at.z, 0.085f, dt)) { face(f, ox + 0.5f * oz, oz - 0.5f * ox); val vx = ex - at.x; val vz = ez - at.z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); face(f, faceX[f] + 1.4f * vx / v, faceZ[f] + 1.4f * vz / v); play(f, Deed.King, dt) } else { play(f, null, dt); return }
        val bram = find(all, Figure.BRAM) ?: return; val b = bram.id; if (done[b] || bram.state != ClimberState.Wait || bram.rope >= 0 || arriving(b) || since[f] < 0.4f) return
        val vx = ex - at.x; val vz = ez - at.z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f)
        // On the side away from the player, so that his face is over the rim.
        if (go(bram, at.x - oz * 0.034f, ay, at.z + ox * 0.034f, 0.08f, dt)) { face(b, oz + 0.3f * vx / v, -ox + 0.3f * vz / v); play(b, Deed.Heft, dt); if (since[b] > 3.0f) { done[b] = true; on[b] = false } } else play(b, null, dt)
    }

    // ---- 6: the ice

    /** Whoever is the first on a ledge that groans stamps, listens, and has news for the others. */
    private fun listen(run: Run, dt: Float, all: List<Climber>) {
        val l = run.anchors
        // First the hole behind them, then the next ice.
        if (ice < 0 && holeT > 3.4f) for (i in l.indices) { val a = l[i]; if (a.crack <= 0f || a.crack >= 0.7f || i < 31 && heard and (1 shl i) != 0) continue
            for (j in all.indices) { val c = all[j]; if (c.id < N && !on[c.id] && free(c) && near(a, c)) { ice = i; iceT = -HEARS; listener = c.id; if (i < 31) heard = heard or (1 shl i); break } }; if (ice >= 0) break }
        if (ice < 0) return
        val a = l.getOrNull(ice); val c = find(all, listener); iceT += dt; val t = iceT
        if (a == null || c == null || a.crack <= 0f || a.crack >= 0.7f || c.state != ClimberState.Wait || c.rope >= 0 || !near(a, c) || t > 4.4f) { ice = -1; return }
        if (t < 0f) return
        if (t < 0.7f) { toward(c, ex, ez, 1f); play(c.id, Deed.Stamp, dt) }
        else if (t < 2.3f) { val x = ex - c.at.x; val z = ez - c.at.z; toward(c, ex, ez, 0f); face(c.id, x * 0.35f - z * 0.94f, z * 0.35f + x * 0.94f); play(c.id, Deed.Ear, dt) }
        else { toward(c, a.at.x, a.at.z, 1.1f); play(c.id, Deed.Alarm, dt) }
    }
    internal fun far(a: P3, b: P3): Float { val x = a.x - b.x; val y = a.y - b.y; val z = a.z - b.z; return sqrt(x * x + y * y + z * z) }
    internal fun near(a: Anchor, c: Climber): Boolean { val x = a.at.x - c.at.x; val z = a.at.z - c.at.z; return x * x + z * z < 0.075f * 0.075f && abs(a.at.y - c.at.y) < 0.02f }

    /** A ledge has gone behind them: those who stand safe look at where it was, then at each other. */
    private fun gape(run: Run, dt: Float, all: List<Climber>) {
        val l = run.anchors; for (i in l.indices) { val bit = if (i < 31) 1 shl i else 0; if (l[i].crack >= 1f) { if (gone and bit == 0) { gone = gone or bit; heard = heard and bit.inv(); hole = i; holeT = 0f } } else gone = gone and bit.inv() }
        holeT += dt; val h = l.getOrNull(hole) ?: return; if (holeT > 3.4f) return
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k >= N || on[k] || c.state != ClimberState.Wait || c.rope >= 0 || c.walked != lastWalked[k] || near(h, c) || far(c.at, h.at) > 0.6f) continue
            val t = holeT - 0.08f * k; if (t < 0f) continue
            if (t < 1.6f) { toward(c, h.at.x, h.at.z, 0.45f); play(k, Deed.Gape, dt) }
            else { var o: Climber? = null; var least = 0.12f; for (j in all.indices) if (j != i) { val d = far(c.at, all[j].at); if (d < least) { least = d; o = all[j] } }; toward(c, ex, ez, 1f); if (o != null) { aimX[k] = o.at.x; aimZ[k] = o.at.z }; play(k, Deed.Phew, dt) } }
    }

    // ---- 4: the wind

    private fun wind(run: Run, dt: Float, all: List<Climber>, figures: List<Figure>, player: Player, blows: Boolean, worn: Boolean) {
        val g = run.gust; caught += dt; flies = null
        // Whoever holds a rope against it is thanked by the one nearest, and by the next: once for each time.
        var r: Rope? = null; if (g.stage != GustStage.None) for (i in run.ropes.indices) if (run.ropes[i].held) r = run.ropes[i]
        if (r == null) { held = 0f; firstUp.fill(-1); thanks = null } else { held += dt; if (held < 3f) thank(all, r, hand(r, player)) }
        if (!blows && !worn || run.result != null) { if (!blows && !worn) wearer = -1; if (air >= 0f) { air = -1f; if (catcher >= 0) wearer = catcher; catcher = -1 }; return }
        if (wearer < 0) wearer = Figure.BRAM
        if (g.stage == GustStage.None) blown = false
        if (air < 0f) { if (blows && g.stage == GustStage.Warn && g.clock > CAP && !blown) { blown = true; launch(all, figures, g.side) }; return }
        val f = figures.getOrNull(catcher); val c = find(all, catcher); air += dt
        if (f == null || c == null || !f.visible || !catches(c)) { catcher = next(all, figures, wearer, 0f, 0f); if (catcher < 0) { air = -1f; return } }
        figures[catcher].crown(to); val u = (air / flight).coerceIn(0f, 1f); val k = u * (1.4f - 0.4f * u)
        for (q in 0..2) cap[q] = from[q] + (to[q] - from[q]) * k; cap[1] += 0.055f * sin(PI.toFloat() * u) + 0.006f * sin(air * 9f) * (1f - u); spin = 7f * u * (1.6f - 0.6f * u) * (1f - u)
        flies = P3(cap[0], cap[1], cap[2])
        if (u >= 1f) { flies = null; wearer = catcher; catcher = -1; air = -1f; caught = 0f }
    }
    private fun thank(all: List<Climber>, r: Rope, h: P3) {
        if (held > 0.3f && firstUp[0] < 0) for (q in 0..1) { var least = 1f; for (i in all.indices) { val c = all[i]; if (c.id >= N || c.id == firstUp[0] || c.rope != r.id || c.state != ClimberState.Walk && c.state != ClimberState.Crouch) continue; val d = far(c.at, h); if (d < least) { least = d; firstUp[q] = c.id } } }
        thanks = h; for (q in 0..1) { val k = firstUp[q]; if (k < 0 || held <= 0.3f + 0.45f * q || held >= 2.0f + 0.45f * q) continue; val c = find(all, k); if (c != null && c.rope == r.id && (c.state == ClimberState.Walk || c.state == ClimberState.Crouch)) thumb[k] = true }
    }
    /** The hand that holds [r]: the player's, where it is known, else over the middle of the rope toward the eye. */
    private fun hand(r: Rope, p: Player): P3 {
        val m = r.at(0.5f); for (h in 0..1) if (p.tipOn[h] && p.shut[h]) return P3(p.tip[h * 3], p.tip[h * 3 + 1], p.tip[h * 3 + 2])
        return thanks ?: (m + P3(ex - m.x, 0f, ez - m.z).unit() * 0.05f + P3(0f, 0.05f, 0f))
    }
    private fun catches(c: Climber) = c.state == ClimberState.Wait || c.state == ClimberState.Walk || c.state == ClimberState.Cheer || c.state == ClimberState.Crouch
    private fun launch(all: List<Climber>, figures: List<Figure>, side: Int) {
        val f = figures.getOrNull(wearer) ?: return; val c = find(all, wearer); if (c == null || !f.visible || !catches(c)) return
        f.crown(from); val dx = from[0] - ex; val dz = from[2] - ez; val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
        // Side -1 blows from the left: toward the right as the player looks.
        catcher = next(all, figures, wearer, dz / l * side, -dx / l * side); if (catcher < 0) return
        figures[catcher].crown(to); val x = to[0] - from[0]; val y = to[1] - from[1]; val z = to[2] - from[2]; flight = 0.95f + 2.2f * sqrt(x * x + y * y + z * z); air = 0f; cap[0] = from[0]; cap[1] = from[1]; cap[2] = from[2]
    }
    /** The nearest with a hand free, down the wind ([wx], [wz]) first; -1: it stays where it is. */
    private fun next(all: List<Climber>, figures: List<Figure>, not: Int, wx: Float, wz: Float): Int {
        var best = -1; var least = 9f; for (i in all.indices) { val o = all[i]; if (o.id == not || o.id >= N || !catches(o) || figures.getOrNull(o.id)?.visible != true) continue
            val x = o.at.x - from[0]; val y = o.at.y - from[1]; val z = o.at.z - from[2]; val d = sqrt(x * x + y * y + z * z); if (d > 0.45f || d < 0.03f) continue
            val q = d + (if (x * wx + z * wz < 0f) 0.3f else 0f); if (q < least) { least = q; best = o.id } }
        return best
    }

    companion object {
        const val N = 7
        /** Metres a second: a stroll, a run. */
        private const val WALK = 0.07f; private const val RUNS = 0.12f
        /** Bram and Evan, seconds: both are there; at the edge; he has seen enough; and Bram has said so. */
        private const val MEET = 0.95f; private const val SHOVED = 2.1f; private const val SCARED = 2.9f; private const val SHRUGGED = 4.3f
        /** The tent's front pole on the camp's ledge, metres: PeakView.TENT_U, TENT_V and half the tent. */
        const val POLE_U = -0.040f; const val POLE_V = 0.001f
        /** Where each of the six works while Hob comes up, m: across the player's view toward the basket's side, and nearer to them. */
        private val PLACES = floatArrayOf(0.052f, 0.018f, -0.032f, 0.020f, -0.011f, 0.004f, 0.031f, 0.022f, 0.010f, 0.022f, -0.052f, 0.006f)
        /** Over the basket's floor, as Troop has it for whoever really rides. */
        const val ON_LOAD = 0.012f
        const val RELIEF = 2.8f
        /** From the groan to the first stamp, seconds: what was that? */
        private const val HEARS = 0.25f
        /** Seconds into the warning: the cap goes. */
        const val CAP = 0.8f
    }
}
