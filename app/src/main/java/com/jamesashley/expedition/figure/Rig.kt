package com.jamesashley.expedition.figure

import kotlin.math.pow
import kotlin.math.sqrt

/** The palette in linear light, three floats a paint, in the order of view/Paint.kt; [parkas] are paints by climber id. */
class Paints(srgb: IntArray, val parkas: IntArray) {
    private val all = srgb + intArrayOf(HOB, SKIN)
    val linear = FloatArray(all.size * 3) { ((all[it / 3] shr (16 - 8 * (it % 3)) and 255) / 255f).pow(2.2f) }
    /** Hob's own, on him and on everything of his that is found, and on nothing and nobody else: view/Paint's sixteenth, or as long as it has none the same colour here. */
    val hob = if (srgb.size > POSTER) POSTER else srgb.size
    /** Faces: warmer and lighter than canvas, which looks grey under a grey sky. */
    val skin = srgb.size + 1
    /** Snow: fur and cuffs, never part of a mitten. */
    val snow = 8
    /** Ink: boots. */
    val ink = 11
    /** Canvas: packs, or a back would be a dark patch. */
    val canvas = 9
    /** What they take out while they wait, one set for all. */
    val toys by lazy { Toys(this) }

    companion object { /** The poster's own colours. */ const val POSTER = 15; const val HOB = 0x22DCDC; const val SKIN = 0xFFEBCD }
}

/** The faces a head can wear, in the order of [Rig.faces]. */
enum class Face(val part: String) { Open("face_open"), Blink("face_blink"), Worry("face_worry"), Joy("face_joy"), Fright("face_fright"), Effort("face_effort") }

/** The bones of a climber. [up] is the index of the one it hangs on, -1 for the body itself. L is the climber's left, +x. */
enum class Bone(val up: Int) {
    Body(-1), Torso(0), Head(1), Pack(1), ArmL(1), ForeL(4), ArmR(1), ForeR(6), ThighL(0), ShinL(8), BootL(9), ThighR(0), ShinR(11), BootR(12),
    Scarf1(1), Scarf2(14), Scarf3(15),
    /** The hood's tip, the cap's, the bobble: swings on the head. */
    Tip(2),
    /** Fitz's lantern on its stick: swings on the pack. */
    Lamp(3);
    companion object { val N = entries.size }
}

/**
 * The faces that hang on one bone, ready to be turned and written: [pts] the different corners from the bone's pivot, mm;
 * [idx] four corners a face; [plane] unit normal and how far out it lies; [rgb] linear colour with the baked shade;
 * [shines] faces that take no light (the lantern's glass); [least] the light all of it gets at least, over [Light.floor].
 */
class Flesh(val bone: Int, val name: String, val pts: FloatArray, val idx: IntArray, val plane: FloatArray, val rgb: FloatArray, val shines: BooleanArray, val least: Float = 0f, /** Takes the sky's tint only in part: [Figure.write]. */ val skin: Boolean = false) {
    val faces get() = shines.size
    /** The middle of the box round it, from the bone's pivot. */
    val mid = FloatArray(3) { q -> var a = 1e9f; var b = -1e9f; for (i in q until pts.size step 3) { a = minOf(a, pts[i]); b = maxOf(b, pts[i]) }; (a + b) / 2f }
}

/**
 * One climber's figure, once a game: its flesh by bone, its faces, and the measures the poses go by, all read from the
 * model, so a changed model needs no changed code. [id] 0 Ada .. 6 Hob. In millimetres, feet at the origin, +z the front.
 * Never changes after it is made, so any thread may read it. Make it off the main thread.
 * Example: `val rig = Rig(0, Sxm.read(bytes), paints); val f = Figure(rig)`.
 */
class Rig(val id: Int, model: Sxm, paints: Paints) {
    /** Three floats a bone: where it turns, in the rest pose. */
    val pivot = FloatArray(Bone.N * 3)
    /** All of it; and without the pieces too small to see from a distance. */
    val flesh: List<Flesh>
    val far: List<Flesh>
    /** By [Face]; they hang on the head. A face the model lacks is the open one. */
    val faces: List<Flesh>
    /** Faces drawn at most, with the biggest face. */
    val quads: Int

    /** The mittens' middles, left and right, in the rest pose. */
    val palm = FloatArray(6)
    /** From the shoulder to the elbow to the mitten's middle ([foreR] the right one: Hob has a bare hand); from the hip to the knee to the ankle. */
    val upper: Float; val fore: Float; val foreR: Float; val thigh: Float; val shin: Float
    /** The ankle over the ground; the hip over it in the rest pose; the shoulder and the head's joint. */
    val ankle: Float; val hip: Float; val shoulder: Float; val neck: Float
    /** The middle of the head and half its width, for a hand that holds a hat; the top of the figure. */
    val headMid: Float; val headHalf: Float; val top: Float
    /** How high the hood is over the neck, without what stands or hangs on it. */
    val crown: Float
    /** Size against Ada, by the shoulder over the hip: Dot 0.85, Bram 1.08. Poses are written for Ada. */
    val size: Float
    /** How far down the third link of the scarf ends, from its pivot. */
    val scarfEnd = FloatArray(3)
    val hasTip: Boolean; val hasLamp: Boolean
    val toys = paints.toys
    /** What it wears for good once [Worn] says so. */
    val marks: Marks
    /** The part of the model with this very name, or null: Dot has no pack. */
    fun part(name: String): Flesh? = flesh.firstOrNull { it.name == name }

    init {
        val parka = paints.parkas[id]
        fun need(n: String) = requireNotNull(model[n]) { "climber $id has no part $n" }
        fun put(b: Bone, p: FloatArray, side: Float = 1f) { pivot[b.ordinal * 3] = p[0] * side; pivot[b.ordinal * 3 + 1] = p[1]; pivot[b.ordinal * 3 + 2] = p[2] }
        val torso = need("torso"); val head = need("head"); val arm = need("upper_arm"); val fl = need("forearm"); val leg = need("thigh"); val sh = need("shin")
        put(Bone.Body, torso.pivot); put(Bone.Torso, torso.pivot); put(Bone.Head, head.pivot); put(Bone.Pack, (model["pack"] ?: torso).pivot)
        put(Bone.ArmL, arm.pivot); put(Bone.ArmR, arm.pivot, -1f); put(Bone.ThighL, leg.pivot); put(Bone.ThighR, leg.pivot, -1f); put(Bone.ShinL, sh.pivot); put(Bone.ShinR, sh.pivot, -1f)
        put(Bone.ForeL, fl.pivot); put(Bone.ForeR, fl.pivot, -1f)
        val s3 = need("scarf3"); put(Bone.Scarf1, need("scarf1").pivot); put(Bone.Scarf2, need("scarf2").pivot); put(Bone.Scarf3, s3.pivot)
        val tip = model.parts.firstOrNull { it.name == "head.tip" || it.name == "head.bobble" }; hasTip = tip != null; put(Bone.Tip, (tip ?: head).pivot)
        val lamp = model["pack.lantern"]; hasLamp = lamp != null; put(Bone.Lamp, (lamp ?: head).pivot)

        // The boot is the ink part of the shin: it gets a bone of its own, at the ankle.
        val boot = BooleanArray(sh.faces) { sh.paint[it] == paints.ink }
        var high = 0f; for (f in boot.indices) if (boot[f]) for (k in 0..3) high = maxOf(high, sh.pos[sh.face[f * 4 + k] * 3 + 1] + sh.pivot[1])
        ankle = if (high > 0f) high * 0.6f else 1.5f
        val foot = floatArrayOf(sh.pivot[0], ankle, sh.pivot[2] - 0.2f); put(Bone.BootL, foot); put(Bone.BootR, foot, -1f)

        val out = ArrayList<Flesh>()
        for (p in model.parts) {
            val base = p.name.substringBefore('.')
            when {
                base.startsWith("face_") -> {}
                p === tip -> out += flesh(Bone.Tip, p, 1f, null, parka, paints)
                p.name.startsWith("pack.lantern") -> out += flesh(Bone.Lamp, p, 1f, null, parka, paints)
                base == "torso" -> out += flesh(Bone.Torso, p, 1f, null, parka, paints)
                base == "head" -> { val face = BooleanArray(p.faces) { p.name == base && p.paint[it] == paints.canvas }
                    out += flesh(Bone.Head, p, 1f, BooleanArray(p.faces) { !face[it] }, parka, paints); if (face.any { it }) out += flesh(Bone.Head, p, 1f, face, parka, paints, true) }
                base == "pack" -> out += flesh(Bone.Pack, p, 1f, null, parka, paints)
                base == "scarf1" -> out += flesh(Bone.Scarf1, p, 1f, null, parka, paints)
                base == "scarf2" -> out += flesh(Bone.Scarf2, p, 1f, null, parka, paints)
                base == "scarf3" -> out += flesh(Bone.Scarf3, p, 1f, null, parka, paints)
                base == "upper_arm" || base == "forearm" || base == "thigh" -> {
                    val l = if (base == "upper_arm") Bone.ArmL else if (base == "forearm") Bone.ForeL else Bone.ThighL; val r = Bone.entries[l.ordinal + if (l == Bone.ThighL) 3 else 2]
                    out += flesh(l, p, 1f, null, parka, paints)
                    if (model["${base}_r"] == null) out += flesh(r, p, -1f, null, parka, paints)
                }
                base == "shin" -> for (s in floatArrayOf(1f, -1f)) {
                    out += flesh(if (s > 0) Bone.ShinL else Bone.ShinR, p, s, BooleanArray(boot.size) { !boot[it] }, parka, paints)
                    if (high > 0f) out += flesh(if (s > 0) Bone.BootL else Bone.BootR, p, s, boot, parka, paints)
                }
                base == "upper_arm_r" -> out += flesh(Bone.ArmR, p, 1f, null, parka, paints)
                base == "forearm_r" -> out += flesh(Bone.ForeR, p, 1f, null, parka, paints)
                base == "thigh_r" -> out += flesh(Bone.ThighR, p, 1f, null, parka, paints)
                else -> throw IllegalArgumentException("climber $id: no bone for the part ${p.name}")
            }
        }
        flesh = out.filter { it.faces > 0 }; far = Lighter.far(flesh, FAR_PIECE)
        val open = need(Face.Open.part)
        faces = Face.entries.map { flesh(Bone.Head, model[it.part] ?: open, 1f, null, parka, paints) }
        quads = flesh.sumOf { it.faces } + faces.maxOf { it.faces }

        // The mitten: what is not sleeve and not cuff.
        val sleeve = arm.paint[0]
        for (s in 0..1) {
            val p = if (s == 1) model["forearm_r"] ?: fl else fl; val lo = FloatArray(3) { 1e9f }; val hi = FloatArray(3) { -1e9f }
            for (f in 0 until p.faces) if (p.paint[f] != sleeve && p.paint[f] != paints.snow) for (k in 0..3) for (q in 0..2) { val v = p.pos[p.face[f * 4 + k] * 3 + q] + p.pivot[q]; lo[q] = minOf(lo[q], v); hi[q] = maxOf(hi[q], v) }
            for (q in 0..2) palm[s * 3 + q] = (lo[q] + hi[q]) / 2f
            if (s == 1 && p === fl) palm[3] = -palm[3]
        }
        fun far(a: FloatArray, ao: Int, b: FloatArray, bo: Int): Float { val x = a[ao] - b[bo]; val y = a[ao + 1] - b[bo + 1]; val z = a[ao + 2] - b[bo + 2]; return sqrt(x * x + y * y + z * z) }
        upper = far(pivot, Bone.ArmL.ordinal * 3, pivot, Bone.ForeL.ordinal * 3); fore = far(pivot, Bone.ForeL.ordinal * 3, palm, 0); foreR = far(pivot, Bone.ForeR.ordinal * 3, palm, 3)
        thigh = far(pivot, Bone.ThighL.ordinal * 3, pivot, Bone.ShinL.ordinal * 3); shin = far(pivot, Bone.ShinL.ordinal * 3, pivot, Bone.BootL.ordinal * 3)
        hip = leg.pivot[1]; shoulder = arm.pivot[1]; neck = head.pivot[1]
        size = (shoulder - hip) / ADA_CHEST
        val f = model[Face.Open.part]!!; var x = 0f; var y0 = 1e9f; var y1 = -1e9f; for (v in f.pos.indices step 3) { y0 = minOf(y0, f.pos[v + 1]); y1 = maxOf(y1, f.pos[v + 1]) }
        for (v in head.pos.indices step 3) if (head.pos[v + 1] in y0..y1) x = maxOf(x, head.pos[v])
        var crest = 0f; for (v in head.pos.indices step 3) crest = maxOf(crest, head.pos[v + 1]); crown = crest
        headMid = head.pivot[1] + (y0 + y1) / 2f; headHalf = x
        var t = 0f; for (p in listOfNotNull(head, tip)) for (v in p.pos.indices step 3) t = maxOf(t, p.pos[v + 1] + p.pivot[1]); top = t
        // The end of the last link: the middle of the corners farthest from its pivot.
        var d = 0f; for (v in s3.pos.indices step 3) d = maxOf(d, sq(s3.pos, v)); var n = 0
        for (v in s3.pos.indices step 3) if (sq(s3.pos, v) > d * 0.7f) { for (q in 0..2) scarfEnd[q] += s3.pos[v + q]; n++ }
        for (q in 0..2) scarfEnd[q] /= n.toFloat()
        val fr = model["forearm_r"] ?: fl; val sr = if (fr === fl) -1f else 1f; val bare = BooleanArray(fr.faces) { fr.paint[it] != sleeve && fr.paint[it] != paints.snow }
        val whole = flesh(Bone.ForeR, fr, sr, bare, parka, paints); val o = Bone.ForeR.ordinal * 3
        val round = FloatArray(whole.pts.size) { whole.pts[it] - (palm[3 + it % 3] - pivot[o + it % 3]) }
        val mitten = Flesh(whole.bone, "mitten", round, whole.idx, whole.plane, whole.rgb, whole.shines) // its planes are made anew in [Toys.hand]
        marks = Marks(flesh, headMid - neck, size, toys, id, mitten, flesh(Bone.ForeR, fr, sr, BooleanArray(bare.size) { !bare[it] }, parka, paints))
    }

    private fun sq(a: FloatArray, o: Int) = a[o] * a[o] + a[o + 1] * a[o + 1] + a[o + 2] * a[o + 2]

    /** The [only] faces of a part, on the bone, mirrored in x for [side] -1; equal corners are kept once. */
    private fun flesh(bone: Bone, p: Sxm.Part, side: Float, only: BooleanArray?, parka: Int, paints: Paints, skin: Boolean = p.name.startsWith("face_")): Flesh {
        val o = bone.ordinal * 3; val pts = ArrayList<Float>(); val seen = HashMap<Triple<Int, Int, Int>, Int>()
        val fs = (0 until p.faces).filter { only == null || only[it] }
        val idx = IntArray(fs.size * 4); val plane = FloatArray(fs.size * 4); val rgb = FloatArray(fs.size * 3)
        val shines = BooleanArray(fs.size) { p.name.endsWith(".glass") }
        // The sack itself is cream whatever its model has; straps, bedroll and pockets stay.
        val sack = if (p.name == "pack" && fs.isNotEmpty()) fs.groupingBy { p.paint[it] }.eachCount().maxByOrNull { it.value }!!.key else -1
        for ((i, f) in fs.withIndex()) {
            for (k in 0..3) {
                val v = p.face[f * 4 + if (side < 0f) 3 - k else k] * 3
                val x = (p.pos[v] + p.pivot[0]) * side - pivot[o]; val y = p.pos[v + 1] + p.pivot[1] - pivot[o + 1]; val z = p.pos[v + 2] + p.pivot[2] - pivot[o + 2]
                idx[i * 4 + k] = seen.getOrPut(Triple(Math.round(x * 500), Math.round(y * 500), Math.round(z * 500))) { pts.add(x); pts.add(y); pts.add(z); pts.size / 3 - 1 }
            }
            val v = p.face[f * 4] * 3; val a = idx[i * 4] * 3
            plane[i * 4] = p.nor[v] * side; plane[i * 4 + 1] = p.nor[v + 1]; plane[i * 4 + 2] = p.nor[v + 2]
            // How far out: the nearest corner, so a face that is not quite flat is never left out too soon.
            var d = 1e9f; for (k in 0..3) { val c = idx[i * 4 + k] * 3; d = minOf(d, pts[c] * plane[i * 4] + pts[c + 1] * plane[i * 4 + 1] + pts[c + 2] * plane[i * 4 + 2]) }
            plane[i * 4 + 3] = d
            val own = if (p.paint[f] == Sxm.PARKA) parka else p.paint[f]
            val c = (if (p.paint[f] == sack) paints.canvas else if (skin && own == paints.canvas) paints.skin else if (id == Figure.HOB && (own == RED || own == FELT)) paints.hob else own) * 3; val k = p.shade[f] / 200f
            for (q in 0..2) rgb[i * 3 + q] = paints.linear[c + q] * k
        }
        return Flesh(bone.ordinal, p.name, pts.toFloatArray(), idx, plane, rgb, shines, if (skin) FACE_LIGHT else 0f, skin)
    }

    companion object {
        val NAMES = listOf("ada", "bram", "cora", "dot", "evan", "fitz", "hob")
        /** The smallest piece a far figure keeps, corner to corner, mm. */
        private const val FAR_PIECE = 6f
        /** A face is never in the shade: at 0.7 m it is some 30 pixels high, and dark eyes on dull skin are lost. The sky's tint still falls on it. */
        private const val FACE_LIGHT = 0.95f
        /** What Hob's model has for his parka and for his cap. */
        private const val RED = 0; private const val FELT = 13
        /** From Ada's hip to her shoulder. */
        private const val ADA_CHEST = 7f
    }
}
