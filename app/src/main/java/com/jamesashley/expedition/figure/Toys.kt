package com.jamesashley.expedition.figure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The small things the seven take out while they wait: a kettle, a map, knitting. Built once from boxes, prisms and balls in the
 * poster's paints, millimetres round their own origin, and written into the same mesh as the figures. Nothing thinner than
 * 1.2 mm (art bible, section 4). Never changes; any thread may read it.
 */
class Toys(private val paints: Paints) {
    private inner class Shape(val name: String) {
        val pts = ArrayList<Float>(); val idx = ArrayList<Int>(); val plane = ArrayList<Float>(); val rgb = ArrayList<Float>()
        /** Four corners, counter-clockwise from outside; a triangle repeats its last. */
        fun quad(paint: Int, v: FloatArray) {
            val o = pts.size / 3; for (x in v) pts.add(x); for (k in 0..3) idx.add(o + k)
            val ax = v[3] - v[0]; val ay = v[4] - v[1]; val az = v[5] - v[2]; val bx = v[6] - v[0]; val by = v[7] - v[1]; val bz = v[8] - v[2]
            var x = ay * bz - az * by; var y = az * bx - ax * bz; var z = ax * by - ay * bx; val l = sqrt(x * x + y * y + z * z); x /= l; y /= l; z /= l
            var d = 1e9f; for (k in 0..3) d = minOf(d, v[k * 3] * x + v[k * 3 + 1] * y + v[k * 3 + 2] * z)
            plane.add(x); plane.add(y); plane.add(z); plane.add(d); for (q in 0..2) rgb.add(paints.linear[paint * 3 + q])
        }
        fun box(paint: Int, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Shape {
            quad(paint, floatArrayOf(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1)); quad(paint, floatArrayOf(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0))
            quad(paint, floatArrayOf(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1)); quad(paint, floatArrayOf(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0))
            quad(paint, floatArrayOf(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0)); quad(paint, floatArrayOf(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1)); return this
        }
        /** A board, [thick] to either side: [w0] half its width at [y0], [w1] at [y1]; its middle at [x], [z0] and [z1] to the front. */
        fun slab(paint: Int, w0: Float, y0: Float, w1: Float, y1: Float, z0: Float, z1: Float, thick: Float = 0.9f, x: Float = 0f): Shape {
            if (y1 < y0) return slab(paint, w1, y1, w0, y0, z1, z0, thick, x)
            val a = z0 + thick; val b = z1 + thick; val c = z0 - thick; val d = z1 - thick
            quad(paint, floatArrayOf(x - w0, y0, a, x + w0, y0, a, x + w1, y1, b, x - w1, y1, b)); quad(paint, floatArrayOf(x + w0, y0, c, x - w0, y0, c, x - w1, y1, d, x + w1, y1, d))
            quad(paint, floatArrayOf(x + w0, y0, a, x + w0, y0, c, x + w1, y1, d, x + w1, y1, b)); quad(paint, floatArrayOf(x - w0, y0, c, x - w0, y0, a, x - w1, y1, b, x - w1, y1, d))
            quad(paint, floatArrayOf(x - w1, y1, b, x + w1, y1, b, x + w1, y1, d, x - w1, y1, d)); quad(paint, floatArrayOf(x - w0, y0, c, x + w0, y0, c, x + w0, y0, a, x - w0, y0, a)); return this
        }
        /** Upright, [r0] wide at [y0] and [r1] at [y1], of eight sides. */
        fun drum(paint: Int, y0: Float, r0: Float, y1: Float, r1: Float, lid: Int = paint): Shape {
            val c = FloatArray(9) { cos(it * PI.toFloat() / 4) }; val s = FloatArray(9) { sin(it * PI.toFloat() / 4) }
            for (i in 0..7) quad(paint, floatArrayOf(c[i + 1] * r0, y0, s[i + 1] * r0, c[i] * r0, y0, s[i] * r0, c[i] * r1, y1, s[i] * r1, c[i + 1] * r1, y1, s[i + 1] * r1))
            for (i in 1..5 step 2) {
                quad(lid, floatArrayOf(r1, y1, 0f, c[i + 2] * r1, y1, s[i + 2] * r1, c[i + 1] * r1, y1, s[i + 1] * r1, c[i] * r1, y1, s[i] * r1))
                quad(paint, floatArrayOf(r0, y0, 0f, c[i] * r0, y0, s[i] * r0, c[i + 1] * r0, y0, s[i + 1] * r0, c[i + 2] * r0, y0, s[i + 2] * r0))
            }
            return this
        }
        /** Standing on the origin, [y1] high, wider at the top, of six sides, dark inside; no bottom. */
        fun pot(paint: Int, y1: Float): Shape {
            fun x(i: Int, r: Float) = cos(i * PI.toFloat() / 3) * r
            fun z(i: Int, r: Float) = sin(i * PI.toFloat() / 3) * r
            for (i in 0..5) quad(paint, floatArrayOf(x(i + 1, 2.1f), 0f, z(i + 1, 2.1f), x(i, 2.1f), 0f, z(i, 2.1f), x(i, 2.9f), y1, z(i, 2.9f), x(i + 1, 2.9f), y1, z(i + 1, 2.9f)))
            for (i in intArrayOf(0, 3)) quad(INK, floatArrayOf(x(i + 3, 2.9f), y1, z(i + 3, 2.9f), x(i + 2, 2.9f), y1, z(i + 2, 2.9f), x(i + 1, 2.9f), y1, z(i + 1, 2.9f), x(i, 2.9f), y1, z(i, 2.9f))); return this
        }
        fun ball(paint: Int): Shape {
            fun at(i: Int, j: Int, v: FloatArray, o: Int) { val a = i * PI.toFloat() / 3; val b = (j - 1.5f) * PI.toFloat() / 3; v[o] = cos(a) * cos(b); v[o + 1] = sin(b); v[o + 2] = sin(a) * cos(b) }
            for (i in 0..5) for (j in 0..2) { val v = FloatArray(12)
                if (j == 0) { at(0, 0, v, 0); at(i, 1, v, 3); at(i + 1, 1, v, 6); at(i + 1, 1, v, 9) }
                else if (j == 2) { at(0, 3, v, 0); at(i + 1, 2, v, 3); at(i, 2, v, 6); at(i, 2, v, 9) }
                else { at(i + 1, 1, v, 0); at(i, 1, v, 3); at(i, 2, v, 6); at(i + 1, 2, v, 9) }
                quad(paint, v) }
            return this
        }
        /** A flat piece that looks to +z, its corners in a round, counter-clockwise: the paint, and a rim of ink [edge] wide behind it. */
        fun flat(paint: Int, v: FloatArray, edge: Float = 1.3f): Shape {
            val n = v.size / 2; var mx = 0f; var my = 0f; for (i in 0 until n) { mx += v[i * 2] / n; my += v[i * 2 + 1] / n }
            for (lay in 0..1) { fun x(i: Int): Float { val d = v[i * 2] - mx; return v[i * 2] + if (lay == 0) (if (d > 0.01f) edge else if (d < -0.01f) -edge else 0f) else 0f }; fun y(i: Int): Float { val d = v[i * 2 + 1] - my; return v[i * 2 + 1] + if (lay == 0) (if (d > 0.01f) edge else if (d < -0.01f) -edge else 0f) else 0f }
                val z = lay * 0.9f; var i = 1; while (i < n - 1) { val j = minOf(i + 2, n - 1); quad(if (lay == 0) INK else paint, floatArrayOf(x(0), y(0), z, x(i), y(i), z, x(i + 1), y(i + 1), z, x(j), y(j), z)); i += 2 } }
            return this
        }
        /** One layer that looks to +z, its corners in a round, counter-clockwise, no hollows; [z] in front. */
        fun sheet(paint: Int, z: Float, vararg v: Float): Shape { val n = v.size / 2; var i = 1; while (i < n - 1) { val j = minOf(i + 2, n - 1); quad(paint, floatArrayOf(v[0], v[1], z, v[i * 2], v[i * 2 + 1], z, v[i * 2 + 2], v[i * 2 + 3], z, v[j * 2], v[j * 2 + 1], z)); i += 2 }; return this }
        /** A ring in the plane of x and y about (0, [y]) from [r0] to [r1], [thick] to either side, of ten pieces, every fifth [other]. */
        fun ring(paint: Int, other: Int, r0: Float, r1: Float, thick: Float, y: Float = 0f, z: Float = 0f): Shape {
            for (i in 0..9) { val a = i * PI.toFloat() / 5; val b = a + PI.toFloat() / 5; val c = cos(a); val s = sin(a); val e = cos(b); val f = sin(b); val p = if (i % 5 == 0) other else paint; val u = z + thick; val d = z - thick
                quad(p, floatArrayOf(c * r0, y + s * r0, u, c * r1, y + s * r1, u, e * r1, y + f * r1, u, e * r0, y + f * r0, u)); quad(p, floatArrayOf(c * r1, y + s * r1, d, c * r0, y + s * r0, d, e * r0, y + f * r0, d, e * r1, y + f * r1, d))
                quad(p, floatArrayOf(c * r1, y + s * r1, u, c * r1, y + s * r1, d, e * r1, y + f * r1, d, e * r1, y + f * r1, u)); quad(p, floatArrayOf(c * r0, y + s * r0, d, c * r0, y + s * r0, u, e * r0, y + f * r0, u, e * r0, y + f * r0, d)) }
            return this
        }
        /** A flat ring about ([x], [y]) that looks to +z at [z], from [r0] to [r1]; [under]: ([x], [y]) are to the left and to the front, and it looks down at height [z]. */
        fun hoop(paint: Int, x: Float, y: Float, z: Float, r0: Float, r1: Float, under: Boolean = false): Shape {
            for (i in 0..9) { val a = i * PI.toFloat() / 5; val b = a + PI.toFloat() / 5; val v = FloatArray(12); for (k in 0..3) { val g = if (k < 2) a else b; val r = if (k == 0 || k == 3) r0 else r1; v[k * 3] = x + cos(g) * r; v[k * 3 + (if (under) 2 else 1)] = y + sin(g) * r; v[k * 3 + (if (under) 1 else 2)] = z }; quad(paint, v) }
            return this
        }
        /** All of it so far, [k] times as thick. */
        fun thin(k: Float): Shape {
            for (i in 2 until pts.size step 3) pts[i] *= k
            for (i in 0 until plane.size step 4) { val z = plane[i + 2] / k; val l = sqrt(plane[i] * plane[i] + plane[i + 1] * plane[i + 1] + z * z); plane[i] /= l; plane[i + 1] /= l; plane[i + 2] = z / l; plane[i + 3] /= l }; return this
        }
        /** All of it so far, laid down: what was up is to the climber's left now. */
        fun laid(): Shape {
            for (i in 0 until pts.size step 3) { val y = pts[i + 1]; pts[i + 1] = pts[i + 2]; pts[i + 2] = pts[i]; pts[i] = y }
            for (i in 0 until plane.size step 4) { val y = plane[i + 1]; plane[i + 1] = plane[i + 2]; plane[i + 2] = plane[i]; plane[i] = y }; return this
        }
        /** All of it so far, further to the front. */
        fun moved(dz: Float): Shape { for (i in 2 until pts.size step 3) pts[i] += dz; for (i in 0 until plane.size step 4) plane[i + 3] += plane[i + 2] * dz; return this }
        /** [bright]: takes no shade, as a lamp's glass, or only its [first] faces; [least]: the light it gets at least. */
        fun done(bright: Boolean = false, least: Float = 0f, first: Int = 0) = Flesh(0, name, pts.toFloatArray(), idx.toIntArray(), plane.toFloatArray(), rgb.toFloatArray(), BooleanArray(idx.size / 4) { bright || it < first }, least)
    }

    /** Hob's things have his colour. */
    private val hob = paints.hob
    /** Of radius 1. */
    val ball = Shape("ball").ball(SNOW).done()
    /** The lamp on a hood, of radius 1. */
    val lamp = Shape("lamp").ball(YELLOW).done(true)
    /** Upright round its middle, flat to the front. */
    val heart = Shape("heart").box(RED, -3.4f, 0.4f, -0.9f, -0.5f, 3.0f, 0.9f).box(RED, 0.5f, 0.4f, -0.9f, 3.4f, 3.0f, 0.9f).box(RED, -3.4f, -0.8f, -0.9f, 3.4f, 1.6f, 0.9f).box(RED, -2.2f, -2.0f, -0.9f, 2.2f, -0.8f, 0.9f).box(RED, -1.0f, -3.2f, -0.9f, 1.0f, -2.0f, 0.9f).done()
    /** A thumb, up from the mitten's middle. */
    val thumb = Shape("thumb").box(INK, -1.4f, 0f, -1.4f, 1.4f, 7.2f, 1.4f).done()
    /** A knitted cap for a head 16 mm wide, its rim round the origin: red and white, a ball on top, as loud as a flag. */
    val cap = Shape("cap").drum(SNOW, -1.6f, 8.8f, 1.6f, 9.0f).drum(RED, 1.6f, 8.6f, 5.0f, 7.4f).drum(SNOW, 5.0f, 7.4f, 7.4f, 5.6f).drum(RED, 7.4f, 5.6f, 9.8f, 2.4f).box(SNOW, -2.7f, 9.0f, -2.7f, 2.7f, 14.0f, 2.7f).done()
    /** [Guest]: all of it but the arms, standing on the origin, 43 mm: fur, a face that smiles, big feet. And one arm, hanging from the origin. */
    val guest = Shape("guest").drum(SNOW, 2f, 11.5f, 14f, 13.0f).drum(SNOW, 14f, 13.0f, 30f, 10.5f).drum(SNOW, 30f, 10.5f, 39f, 8.4f).drum(SNOW, 39f, 8.4f, 43f, 4.0f).box(CANVAS, -6.6f, 24.6f, 6f, 6.6f, 35.6f, 11.2f)
        .box(INK, -4.4f, 30.0f, 11.0f, -2.2f, 33.0f, 11.8f).box(INK, 2.2f, 30.0f, 11.0f, 4.4f, 33.0f, 11.8f).box(INK, -1.8f, 26.2f, 11.0f, 1.8f, 27.3f, 11.7f).box(INK, -2.9f, 27.0f, 11.0f, -1.6f, 28.3f, 11.7f).box(INK, 1.6f, 27.0f, 11.0f, 2.9f, 28.3f, 11.7f)
        .box(RED, -6.2f, 27.4f, 11.0f, -4.4f, 29.0f, 11.5f).box(RED, 4.4f, 27.4f, 11.0f, 6.2f, 29.0f, 11.5f).box(SNOW, -7.0f, 34.4f, 8f, 7.0f, 37.4f, 12.2f)
        .box(STONE, -10.5f, 0f, -4f, -1.2f, 4.2f, 12f).box(STONE, 1.2f, 0f, -4f, 10.5f, 4.2f, 12f).done()
    val paw = Shape("paw").box(SNOW, -3.2f, -13f, -3.2f, 3.2f, 1.5f, 3.2f).box(STONE, -3.8f, -18f, -3.8f, 3.8f, -13f, 3.8f).done()
    /** The signs of [Strokes], round their middles, looking to +z: a ray, a bow beside a hand, a drop, a cloud, a jagged line. */
    val ray = Shape("ray").flat(YELLOW, floatArrayOf(-1.2f, -5f, 1.2f, -5f, 2.0f, 5f, -2.0f, 5f)).done(true)
    val bow = Shape("bow").flat(SNOW, floatArrayOf(0f, -6f, 2.4f, -6f, 4.6f, 0f, 2.2f, 0f)).flat(SNOW, floatArrayOf(2.2f, 0f, 4.6f, 0f, 2.4f, 6f, 0f, 6f)).done(true)
    val drop = Shape("drop").flat(ICE, floatArrayOf(-2.6f, -1.6f, -1.2f, -3.8f, 1.2f, -3.8f, 2.6f, -1.6f, 0f, 4.6f)).done(true)
    val puff = Shape("puff").flat(SNOW, floatArrayOf(-7f, -1f, -4f, -4.5f, 4f, -4.5f, 7f, -1f, 5f, 3.5f, 0f, 5.5f, -5f, 3.5f)).done(true)
    val jag = Shape("jag").flat(ICE, floatArrayOf(-1.2f, 4f, 1.2f, 4f, 2.8f, 9f, 0.4f, 9f), 1.1f).flat(ICE, floatArrayOf(0.4f, -1f, 2.8f, -1f, 1.2f, 4f, -1.2f, 4f), 1.1f).flat(ICE, floatArrayOf(-1.2f, -6f, 1.2f, -6f, 2.8f, -1f, 0.4f, -1f), 1.1f).done(true)
    /** Round a boot, twice as big as it: turn on turn, a bow on top, and a heart under the sole, for that is what is seen of a foot held up. No red cross: that sign is protected. */
    val bandage = Shape("bandage").drum(SNOW, -3.2f, 5.6f, -1.2f, 6.6f).drum(CANVAS, -1.2f, 6.9f, 0.4f, 6.9f).drum(SNOW, 0.4f, 6.6f, 3.6f, 5.2f).moved(1.6f).box(RED, -3.4f, -3.8f, 2.6f, -0.5f, -3.1f, 5.0f).box(RED, 0.5f, -3.8f, 2.6f, 3.4f, -3.1f, 5.0f).box(RED, -3.4f, -3.8f, 1.0f, 3.4f, -3.1f, 2.6f).box(RED, -2.2f, -3.8f, -0.4f, 2.2f, -3.1f, 1.0f).box(RED, -1.0f, -3.8f, -1.8f, 1.0f, -3.1f, -0.4f)
        .box(SNOW, -6.0f, 3.4f, 0.6f, -1.0f, 7.6f, 2.6f).box(SNOW, 1.0f, 3.4f, 0.6f, 6.0f, 7.6f, 2.6f).box(RED, -1.3f, 3.6f, 0.3f, 1.3f, 6.2f, 2.9f).done(least = 0.72f)
    /** Seen after a fall: four points. */
    val star = Shape("star").flat(YELLOW, floatArrayOf(0f, -5.2f, 1.9f, 0f, 0f, 5.2f, -1.9f, 0f)).flat(YELLOW, floatArrayOf(-5.2f, 0f, 0f, -1.9f, 5.2f, 0f, 0f, 1.9f)).done(true)
    /** A piece of rope as thick as the real ones, one long, upward ([Offer]); and its bound end. */
    val strand = Shape("strand").box(ROPE, -1.8f, 0f, -1.8f, 1.8f, 0.7f, 1.8f).box(WOOD, -1.6f, 0.7f, -1.6f, 1.6f, 1f, 1.6f).done()
    /** Hob's rope, coiled, its cut end hanging out of it: the strands apart and bare. */
    val coil = Shape("coil").ring(hob, SNOW, 9.2f, 13.0f, 1.7f, 0f, -1.5f).ring(hob, SNOW, 7.2f, 11.0f, 1.7f, 0.8f, 1.8f).box(INK, -1.9f, 6.6f, -3.8f, 1.9f, 14.2f, 4.2f)
        .slab(hob, 1.9f, -9f, 1.9f, -17f, 2.6f, 2.6f, 1.6f, 4.5f).slab(INK, 2.3f, -17f, 2.3f, -18.4f, 2.6f, 2.6f, 2.0f, 4.5f).slab(SNOW, 0.8f, -18.4f, 0.7f, -23.5f, 2.6f, 3.2f, 0.7f, 4.5f).slab(SNOW, 0.8f, -18.4f, 0.7f, -23f, 2.6f, 3.2f, 0.7f, 7.0f).slab(SNOW, 0.8f, -18.4f, 0.7f, -22.6f, 2.6f, 3.2f, 0.7f, 2.0f).done(least = 0.6f)
    /** Lies on the ground, the way out of the fall to -y: snow ploughed off the mountain by the seat of one who slid to a stop, two heels in it. */
    val skid = Shape("skid").flat(SNOW, floatArrayOf(-1.4f, -46f, 1.2f, -44f, 5.4f, -22f, 7.6f, 2f, 4.0f, 8f, -4.4f, 7.4f, -7.4f, 1f, -5.0f, -24f), 1.0f).box(STONE, -3.6f, -30f, 0.9f, -2.2f, 3f, 1.1f).box(STONE, 2.2f, -27f, 0.9f, 3.6f, 3f, 1.1f).done(true)
    val whip = Shape("whip").box(ROPE, -2.0f, 0f, -2.0f, 2.0f, 0.45f, 2.0f).box(INK, -2.4f, 0.45f, -2.4f, 2.4f, 0.85f, 2.4f).box(YELLOW, -2.0f, 0.85f, -2.0f, 2.0f, 1.3f, 2.0f).done()
    /** The spout goes to +x. */
    val kettle = Shape("kettle").drum(hob, -2.6f, 3.9f, 1.6f, 3.1f).drum(BRASS, 1.6f, 2.0f, 3.2f, 1.2f).box(hob, 3.2f, -0.6f, -0.8f, 6.6f, 1.2f, 0.8f).box(INK, -3.2f, 4.2f, -0.7f, 3.2f, 5.6f, 0.7f).box(INK, -3.4f, 1.2f, -0.7f, -2.0f, 5.6f, 0.7f).box(INK, 2.0f, 1.2f, -0.7f, 3.4f, 5.6f, 0.7f).done()
    /** Hob's, with its handle to +x; empty. */
    val mug = Shape("mug").drum(hob, -2.6f, 2.3f, 2.6f, 2.5f, INK).box(hob, 2.0f, 1.0f, -0.5f, 4.4f, 1.9f, 0.5f).box(hob, 3.5f, -1.2f, -0.5f, 4.4f, 1.0f, 0.5f).box(hob, 2.0f, -2.0f, -0.5f, 4.4f, -1.2f, 0.5f).done()
    /** The front of his ski, along y, its top side to +z, round the binding: his colour, one band of snow, a toe strap that stands up, a long tip that curls; and at the other end the bare wood where it snapped. */
    val half = Shape("half").slab(hob, 3.2f, -15f, 3.2f, 15f, 0f, 0f, 0.8f).slab(hob, 3.2f, 15f, 3.2f, 20f, 0f, 2.6f, 0.8f).slab(hob, 3.2f, 20f, 3.0f, 23.5f, 2.6f, 7.4f, 0.8f).slab(hob, 3.0f, 23.5f, 2.2f, 24.6f, 7.4f, 12.4f, 0.8f).slab(hob, 2.2f, 24.6f, 1.3f, 24.0f, 12.4f, 14.6f, 0.8f).slab(SNOW, 3.5f, 9.5f, 3.5f, 12.0f, 0f, 0f, 1.1f)
        .slab(WOOD, 1.1f, -15f, 0.1f, -21.0f, 0f, 0.4f, 0.7f, -2.4f).slab(WOOD, 0.9f, -15f, 0.1f, -17.6f, 0f, 0f, 0.7f, -0.2f).slab(WOOD, 1.1f, -15f, 0.1f, -23.0f, 0f, 0.9f, 0.7f, 2.2f)
        .box(BRASS, -2.6f, -5.0f, 0.6f, 2.6f, 3.0f, 1.3f).box(INK, -4.0f, -0.6f, 0.4f, -3.0f, 1.8f, 3.4f).box(INK, 3.0f, -0.6f, 0.4f, 4.0f, 1.8f, 3.4f).box(INK, -4.0f, -0.6f, 2.6f, 4.0f, 1.8f, 3.6f).done(least = 0.8f)
    /** [f]'s faces, [k] times as big round the origin, all in [paint]; and a thumb to the front, [thumb] 1, or to the back, -1, [long] mm. For a hand that differs from what the model has ([Marks]). */
    fun hand(f: Flesh, paint: Int, k: Float, thumb: Float, long: Float): Flesh {
        val b = Shape("hand"); var z = 0f; for (i in 2 until f.pts.size step 3) z = maxOf(z, kotlin.math.abs(f.pts[i]) * k)
        for (q in 0 until f.faces) { val v = FloatArray(12); for (c in 0..3) for (a in 0..2) v[c * 3 + a] = f.pts[f.idx[q * 4 + c] * 3 + a] * k; b.quad(paint, v) }
        val w = 1.25f; val in0 = z - 0.8f; val out = z + long; if (thumb > 0f) b.box(paint, -w, -1.2f, in0, w, 1.5f, out) else b.box(paint, -w, -1.2f, -out, w, 1.5f, -in0)
        return b.done()
    }
    /** A paint of the poster, for [hand]: a face's, wool, and climber [id]'s own. */
    val skin = paints.skin; val wool = YELLOW; fun own(id: Int) = paints.parkas[id]
    /** Two Left ([TwoLeft]): a ball of yellow wool, one millimetre in radius; its yarn, a millimetre long, up; and Evan's spare left mitten, upright round its middle, some thirteen high, on a gray string. */
    val woolBall = Shape("wool").ball(YELLOW).ring(BRASS, INK, 0.90f, 1.10f, 0.16f).done()
    val yarn = Shape("yarn").box(YELLOW, -1f, 0f, -1f, 1f, 1f, 1f).done(); val string = Shape("string").box(SNOW, -1f, 0f, -1f, 1f, 1f, 1f).done()
    val spare = paints.parkas[Figure.EVAN].let { p -> Shape("spare").drum(SNOW, -6.6f, 3.4f, -3.6f, 3.8f).drum(p, -3.6f, 3.0f, 0.4f, 4.3f).drum(p, 0.4f, 4.3f, 4.4f, 3.8f).drum(p, 4.4f, 3.8f, 6.4f, 1.8f).thin(0.62f).box(p, 3.0f, -2.6f, -1.5f, 7.0f, -0.4f, 1.5f).box(p, 4.6f, -0.4f, -1.5f, 7.0f, 2.8f, 1.5f).done() }

    /** An open mitten, palm to +z, its fingers down, the thumb out to the side; the origin is in its cuff, which has the climber's own colour and goes round the wrist. By climber, right and left. */
    val palmR = Array(6) { open(-1f, it) }; val palmL = Array(6) { open(1f, it) }
    private fun open(s: Float, id: Int): Flesh { fun f(vararg v: Float): FloatArray { if (s > 0f) return v; val n = v.size / 2; return FloatArray(v.size) { val k = n - 1 - it / 2; if (it % 2 == 0) -v[k * 2] else v[k * 2 + 1] } }
        return Shape(if (s > 0f) "palmL" else "palmR").flat(SNOW, f(2.4f, -1.8f, 2.4f, -5.8f, 5.6f, -8.4f, 7.6f, -8.2f, 8.0f, -6.2f, 5.4f, -2.8f), 0.7f)
            .flat(SNOW, f(-2.2f, -1.2f, -3.7f, -3.6f, -4.1f, -6.6f, -3.3f, -9.4f, -1.3f, -11.0f, 1.3f, -11.0f, 3.3f, -9.4f, 4.1f, -6.6f, 3.7f, -3.6f, 2.2f, -1.2f), 0.75f).moved(-0.6f)
            .drum(paints.parkas[id], -2.2f, 3.3f, 2.6f, 2.8f).done(first = 12) }
    /** Shadows on cloth ([Shadows]), standing on the origin, looking to the right: a hare without its ears, an ear up from the origin, a wolf's head and neck, its lower jaw from the hinge. */
    val hare = Shape("hare").sheet(INK, 0f, -5f, 9f, -3f, 4.5f, 3f, 3f, 10f, 4.5f, 13f, 9f, 11f, 14f, 5f, 17f, -2f, 15f).sheet(INK, 0f, -20f, 5f, -17f, 0f, 3f, 0f, 4f, 6f, -1f, 12f, -9f, 14f, -17f, 11.5f).sheet(INK, 0f, -24.5f, 6f, -22f, 3f, -19f, 4f, -18.5f, 8f, -21.5f, 9.5f).sheet(CANVAS, 0.5f, 6f, 10.2f, 8.4f, 10.2f, 8.4f, 12.8f, 6f, 12.8f).done()
    val ear = Shape("ear").sheet(INK, 0f, -2f, 0f, 2f, 0f, 3.2f, 8f, 2.2f, 16f, 0f, 18.5f, -2.2f, 16f, -3.2f, 8f).done()
    val wolf = Shape("wolf").sheet(INK, 0f, -27f, -3f, -7f, -3f, 0f, 11f, -8f, 27f, -18f, 25f, -24f, 12f).sheet(INK, 0f, -3f, 11f, 22f, 13.5f, 24.5f, 16f, 23f, 19f, 4f, 24.5f, -8f, 27f).sheet(INK, 0f, -18f, 23f, -9f, 26f, -17f, 38f).sheet(INK, 0f, -7f, 25f, 2f, 23f, -3f, 37f)
        .sheet(INK, 0f, 11f, 13f, 13f, 8f, 15f, 13f).sheet(INK, 0f, 17.5f, 13.5f, 19.5f, 9f, 21.5f, 14f).sheet(CANVAS, 0.5f, 1f, 18.5f, 8f, 17f, 7f, 20f).done()
    val jaw = Shape("jaw").sheet(INK, 0f, -6f, 1f, -3f, -7f, 12f, -6f, 20f, -2.5f, 20f, 0f, 4f, 0.5f).sheet(INK, 0f, 14f, -0.6f, 18f, -0.6f, 16f, 4f).done()
    val cup = Shape("cup").drum(RED, -2.0f, 1.7f, 2.0f, 2.5f, WOOD).done()
    /** Set out at the camp ([Cups]), standing on the origin, empty, plain, for there are seven of them: one of the six's, and Hob's. */
    val tin = Shape("tin").pot(RED, 5.2f).done(least = 0.6f); val hobTin = Shape("hob tin").pot(hob, 5.2f).done(least = 0.6f)
    /** Half a pancake, bitten into, upright round its middle, looks to +z. */
    val pancake = Shape("pancake").flat(WOOD, floatArrayOf(-5.2f, 2.2f, -4.4f, -0.8f, -2.0f, -2.8f, 2.0f, -2.8f, 4.4f, -0.8f, 5.2f, 2.2f), 1.2f).sheet(CANVAS, 1.4f, -3.6f, 1.4f, -2.8f, -0.6f, -1.2f, -1.6f, 1.2f, -1.6f, 2.8f, -0.6f, 3.6f, 1.4f).done(least = 0.8f)
    /** A strip sewn on, looks to +z: snow white with a dark rim, two dark stitches across it. */
    val patch = Shape("patch").sheet(INK, 0f, -4.5f, -2.3f, 4.5f, -2.3f, 4.5f, 2.3f, -4.5f, 2.3f).sheet(SNOW, 0.35f, -3.6f, -1.4f, 3.6f, -1.4f, 3.6f, 1.4f, -3.6f, 1.4f).sheet(INK, 0.6f, -2.5f, -1.4f, -1.6f, -1.4f, -1.6f, 1.4f, -2.5f, 1.4f).sheet(INK, 0.6f, 1.6f, -1.4f, 2.5f, -1.4f, 2.5f, 1.4f, 1.6f, 1.4f).done(least = 0.8f)
    /** Three turns of rope round a coat [rx] and [rz] mm to the sides and the front, for a climber of [size]: each turn a ridge, so that light and shade tell them apart; a knot with two ends. */
    fun belt(rx: Float, rz: Float, size: Float, orange: Boolean): Flesh {
        val main = if (orange) ROPE else STONE; val lay = if (orange) INK else SNOW; val b = Shape("belt"); val h = 1.2f * size
        fun x(c: Int, r: Float) = ROUND_X[c] * (rx + r)
        fun z(c: Int, r: Float) = ROUND_Z[c] * (rz + r)
        for (i in 0..2) { val y = 0.3f * size + i * h; val low = 0.1f * size; val out = (1.05f - 0.12f * i) * size; val top = if (i == 2) -0.6f * size else low
            for (j in 0..7) { val k = (j + 1) % 8; val p = if (orange) (if ((j + 3 * i) % 4 == 1) lay else main) else if ((j + i) % 2 == 1) lay else main
                // Of the gray one only the lowest turn has an under side: the two colors tell its turns apart, the orange one needs the shade.
                val under = i == 0 || orange; val e = if (under) y + h / 2 else y; if (under) b.quad(p, floatArrayOf(x(j, low), y, z(j, low), x(k, low), y, z(k, low), x(k, out), e, z(k, out), x(j, out), e, z(j, out)))
                b.quad(p, floatArrayOf(x(j, out), e, z(j, out), x(k, out), e, z(k, out), x(k, top), y + h, z(k, top), x(j, top), y + h, z(j, top))) } }
        val x = -0.60f * rx; val f = rz + 0.4f * size; val m = 0.3f * size + 1.5f * h; val s = size
        return b.box(ROPE, x - 1.25f * s, m - 1.2f * s, f, x + 1.25f * s, m + 1.2f * s, f + 1.6f * s).slab(ROPE, 0.55f * s, m - 0.9f * s, 0.55f * s, m - 4.2f * s, f + 0.8f * s, f + 1.2f * s, 0.5f * s, x - 1.0f * s).slab(ROPE, 0.55f * s, m - 0.9f * s, 0.55f * s, m - 3.2f * s, f + 0.8f * s, f + 1.2f * s, 0.5f * s, x + 0.9f * s).done(least = 0.45f)
    }
    /** One millimetre long, downward. */
    val tea = Shape("tea").box(WOOD, -0.6f, -1f, -0.6f, 0.6f, 0f, 0.6f).done()
    /** Open, its back to -y, the lines to be read from -z. */
    val book = open("book").done()
    private fun open(name: String) = Shape(name).box(CANVAS, -7.4f, -0.9f, -5.0f, 7.4f, 0f, 5.0f).box(INK, -1.2f, -1.4f, -5.2f, 1.2f, -0.2f, 5.2f).box(SNOW, -6.6f, 0f, -4.2f, -0.5f, 1.2f, 4.2f).box(SNOW, 0.5f, 0f, -4.2f, 6.6f, 1.2f, 4.2f)
    /** The Page ([ThePage]): the same book with a ring of tea on its cover; a pencil, upright round its middle, its point down; and a page out of it, looking to +z: written full, or with nothing on it but the ring. */
    val ringed = open("ringed book").hoop(WOOD, 4.2f, 0f, -1.0f, 1.7f, 2.8f, under = true).done()
    val pencil = Shape("pencil").box(YELLOW, -1.2f, -4.6f, -1.2f, 1.2f, 4.8f, 1.2f).box(CANVAS, -0.9f, -6.2f, -0.9f, 0.9f, -4.6f, 0.9f).box(INK, -0.5f, -7.6f, -0.5f, 0.5f, -6.2f, 0.5f).box(RED, -1.4f, 4.8f, -1.4f, 1.4f, 7.2f, 1.4f).done()
    private fun leaf(name: String) = Shape(name).box(INK, -5.9f, -7.4f, -0.5f, 5.9f, 7.4f, 0.1f).box(SNOW, -5.2f, -6.7f, 0.1f, 5.2f, 6.7f, 0.5f)
    val full = leaf("full page").let { for (i in 0..5) { val y = 4.9f - 1.9f * i; val x = if (i == 5) 0.6f else 4.0f - 0.7f * (i % 2); it.sheet(INK, 0.8f, -4.0f, y - 0.45f, x, y - 0.45f, x, y + 0.45f, -4.0f, y + 0.45f) }; it }.done(least = 0.8f)
    val stain = leaf("stained page").hoop(WOOD, 0.5f, 0.3f, 0.8f, 2.5f, 3.7f).done(least = 0.8f)
    /** The diary, shut, its cover with the ring to +z, on the coat of a climber of [size], its middle at ([x], [y], [z]) from the coat's own. */
    fun diary(size: Float, x: Float, y: Float, z: Float): Flesh {
        val f = Shape("diary").box(SNOW, -2.9f, -3.6f, -0.9f, 3.1f, 3.6f, 0.5f).box(CANVAS, -3.3f, -4.0f, 0.5f, 3.3f, 4.0f, 1.0f).box(INK, -3.7f, -4.0f, -1.0f, -2.9f, 4.0f, 1.1f).hoop(WOOD, 0.3f, 0f, 1.25f, 1.35f, 2.35f).done(least = 0.6f)
        for (i in f.pts.indices step 3) { f.pts[i] = f.pts[i] * size + x; f.pts[i + 1] = f.pts[i + 1] * size + y; f.pts[i + 2] = f.pts[i + 2] * size + z }
        for (i in f.plane.indices step 4) f.plane[i + 3] = f.plane[i + 3] * size + f.plane[i] * x + f.plane[i + 1] * y + f.plane[i + 2] * z
        return Flesh(Bone.Torso.ordinal, f.name, f.pts, f.idx, f.plane, f.rgb, f.shines, f.least)
    }
    /** In Front ([InFront]): a snowball of radius 1 with a dark rim, or it would be lost on the snow; Dot's yarn; a small lamp round its middle, whose glass takes no shade; and the light round it, which looks to +z. */
    val snowball = Shape("snowball").ball(SNOW).ring(INK, INK, 0.90f, 1.12f, 0.10f).done(least = 0.8f)
    val plum = Shape("plum").box(paints.parkas[Figure.DOT], -1f, 0f, -1f, 1f, 1f, 1f).done()
    val light = Shape("light").box(YELLOW, -2.3f, -2.6f, -2.3f, 2.3f, 2.4f, 2.3f).box(INK, -3.1f, -4.6f, -3.1f, 3.1f, -2.6f, 3.1f).box(INK, -3.1f, 2.4f, -3.1f, 3.1f, 3.8f, 3.1f).box(INK, -1.6f, 3.8f, -1.6f, 1.6f, 5.0f, 1.6f).box(INK, -0.6f, -2.6f, 2.2f, 0.6f, 2.4f, 2.8f).done(first = 6)
    val gleam = Shape("gleam").let { for (i in 0..7) { val a = i * PI.toFloat() / 4; val c = cos(a); val s = sin(a); val r0 = 6.6f; val r1 = if (i % 2 == 0) 10.4f else 9.0f; val w = 0.75f; it.sheet(YELLOW, 0f, c * r0 + s * w, s * r0 - c * w, c * r1 + s * w, s * r1 - c * w, c * r1 - s * w, s * r1 + c * w, c * r0 - s * w, s * r0 + c * w) }; it }.done(true)
    /** [light] on the coat of a climber of [size], its middle at ([x], [y], [z]) from the coat's own. */
    fun lit(size: Float, x: Float, y: Float, z: Float): Flesh { val f = light; val k = 0.85f * size
        val pts = FloatArray(f.pts.size) { f.pts[it] * k + (if (it % 3 == 0) x else if (it % 3 == 1) y else z) }; val plane = f.plane.copyOf(); for (i in plane.indices step 4) plane[i + 3] = plane[i + 3] * k + plane[i] * x + plane[i + 1] * y + plane[i + 2] * z
        return Flesh(Bone.Torso.ordinal, "lit", pts, f.idx, plane, f.rgb, f.shines, f.least) }
    /**
     * The Knot ([TheKnot]): a millimetre of pale rope, up, gray and white in turn; Evan's knot, an eight that stands round its middle and looks to +z, its two ends out of it up and down; such a rope with its knot for a throw, the
     * ends down; and the yarn he and Ada throw with.
     */
    val lace = Shape("lace").let { for (i in 0..2) it.box(if (i == 1) SNOW else STONE, -0.8f, i / 3f, -0.8f, 0.8f, (i + 1) / 3f, 0.8f); it }.done(least = 0.6f)
    private fun Shape.eight(y: Float, z: Float): Shape {
        for (s in intArrayOf(-1, 1)) { fun loop(r: Float) = FloatArray(16) { val a = (it / 2) * PI.toFloat() / 4 + PI.toFloat() / 8; if (it % 2 == 0) cos(a) * r * 1.12f else y + s * 1.95f + sin(a) * r }
            sheet(INK, z + 0.1f, *loop(2.9f)).sheet(if (s > 0) SNOW else STONE, z + 0.5f, *loop(2.3f)).sheet(INK, z + 0.8f, *loop(0.85f)) }
        return sheet(INK, z + 0.9f, -2.3f, y - 1.0f, -1.3f, y - 1.6f, 2.3f, y + 1.0f, 1.3f, y + 1.6f).sheet(STONE, z + 1.1f, -2.0f, y - 0.75f, -1.4f, y - 1.2f, 2.0f, y + 0.75f, 1.4f, y + 1.2f)
    }
    val eight = Shape("eight").eight(0f, 0f).done(least = 0.8f)
    val short = Shape("short rope").let { for (s in intArrayOf(-1, 1)) { fun leg(w: Float, y0: Float, y1: Float, z: Float, p: Int) { val x0 = s * (0.6f + 0.55f * (1f - y0)); val x1 = s * (0.6f + 0.55f * (1f - y1)); it.sheet(p, z, x1 - w, y1, x1 + w, y1, x0 + w, y0, x0 - w, y0) }
        leg(1.9f, 1f, -7.6f, -0.3f, INK); leg(1.2f, 1f, -2f, 0f, STONE); leg(1.2f, -2f, -4.6f, 0f, SNOW); leg(1.2f, -4.6f, -7f, 0f, RED) }; it }.eight(3.4f, 0.1f).done(least = 0.8f)
    val pine = Shape("pine").box(PINE, -1f, 0f, -1f, 1f, 1f, 1f).done(); val red = Shape("red").box(RED, -1f, 0f, -1f, 1f, 1f, 1f).done()
    /** [eight] on the coat of a climber of [size], with its two ends, its middle at ([x], [y], [z]) from the coat's own. */
    fun knotted(size: Float, x: Float, y: Float, z: Float): Flesh { val k = 0.72f * size
        val f = Shape("knotted").sheet(INK, -0.3f, -3.4f, -8.6f, -0.6f, -9.0f, 1.3f, -2f, -1.3f, -2f).sheet(INK, -0.3f, 0.8f, -7.6f, 3.4f, -7.0f, 1.3f, -2f, -1.0f, -2f).sheet(STONE, 0f, -2.7f, -8.0f, -1.2f, -8.2f, 0.7f, -2f, -0.7f, -2f).sheet(SNOW, 0f, 1.3f, -7.0f, 2.7f, -6.6f, 0.7f, -2f, -0.4f, -2f).eight(0f, 0f).done(least = 0.8f)
        for (i in f.pts.indices step 3) { f.pts[i] = f.pts[i] * k + x; f.pts[i + 1] = f.pts[i + 1] * k + y; f.pts[i + 2] = f.pts[i + 2] * k + z }; for (i in f.plane.indices step 4) f.plane[i + 3] = f.plane[i + 3] * k + f.plane[i] * x + f.plane[i + 1] * y + f.plane[i + 2] * z
        return Flesh(Bone.Torso.ordinal, f.name, f.pts, f.idx, f.plane, f.rgb, f.shines, f.least) }
    /** A pencil, a needle: upright, its lower end at the origin. */
    val needle = Shape("needle").box(WOOD, -0.6f, 0f, -0.6f, 0.6f, 11f, 0.6f).box(RED, -1.1f, 11f, -1.1f, 1.1f, 13.2f, 1.1f).done()
    /** The Strap ([Strap]). Dot's bedroll, lying across, round its middle: turquoise as nothing else of the six is, two straps round it, its end a pale coil. */
    val bedroll = roll("bedroll", 9.5f, 4.2f)
    private fun roll(name: String, half: Float, r: Float) = Shape(name).drum(SNOW, -half - 0.5f, r * 0.55f, -half, r * 0.6f).drum(hob, -half, r, half, r).drum(SNOW, half, r * 0.6f, half + 0.5f, r * 0.55f).drum(WOOD, -half * 0.58f, r + 0.35f, -half * 0.40f, r + 0.35f).drum(WOOD, half * 0.40f, r + 0.35f, half * 0.58f, r + 0.35f).laid().done()
    /** A darning needle, upright round its middle, with a big eye; its thread; and what it goes through. */
    val darn = Shape("darn").box(INK, -0.9f, -7f, -0.8f, 0.9f, 3.4f, 0.8f).box(INK, -2.2f, 3.4f, -0.8f, -1.0f, 7f, 0.8f).box(INK, 1.0f, 3.4f, -0.8f, 2.2f, 7f, 0.8f).box(INK, -2.2f, 7f, -0.8f, 2.2f, 8.4f, 0.8f).done()
    val thread = Shape("thread").box(BLUE, -1f, 0f, -1f, 1f, 1f, 1f).done()
    val band = Shape("band").box(CANVAS, -8f, -1.7f, -0.5f, 8f, 1.7f, 0.5f).box(BRASS, -8.8f, -2.2f, -0.8f, -7f, 2.2f, 0.8f).done()
    /** A sack with nothing in it, round its middle; and a teaspoon. */
    val sack = Shape("sack").drum(CANVAS, -5.5f, 4.2f, 1.5f, 4.6f).drum(CANVAS, 1.5f, 4.6f, 4.5f, 2.6f).drum(RED, 4.5f, 2.8f, 5.6f, 2.8f).drum(CANVAS, 5.6f, 2.6f, 7.8f, 4.0f, INK).thin(0.5f).done()
    val spoon = Shape("spoon").box(BRASS, -0.45f, -0.6f, -0.35f, 0.45f, 2.6f, 0.35f).box(BRASS, -1.1f, 2.6f, -0.45f, 1.1f, 4.8f, 0.45f).done()
    /** A piece of cloth sewn on the coat across the chest, for [Marks]: the middles [at] from one end to the other and the way across it, three floats each; [w] half its width. Pale, a dark rim, red stitches. */
    fun strap(at: FloatArray, side: FloatArray, w: Float): Flesh {
        val b = Shape("strap"); val n = at.size / 3
        for (lay in 0..1) for (i in 0 until n - 1) { val r = if (lay == 0) w + 0.7f * w / 2.4f else w; val o = lay * 0.35f; fun c(k: Int, s: Float, q: Int) = at[k * 3 + q] + side[k * 3 + q] * s * r + (if (q == 2) o else 0f)
            b.quad(if (lay == 0) INK else CANVAS, FloatArray(12) { val k = if (it / 3 == 0 || it / 3 == 3) i else i + 1; c(k, if (it / 3 < 2) -1f else 1f, it % 3) }) }
        for (i in 1 until n - 1) { fun c(u: Float, s: Float, q: Int) = at[i * 3 + q] + (at[i * 3 + 3 + q] - at[i * 3 + q]) * u * 0.10f + side[i * 3 + q] * s * w * 0.62f + (if (q == 2) 0.7f else 0f)
            b.quad(RED, FloatArray(12) { val v = it / 3; c(if (v == 0 || v == 3) -1f else 1f, if (v < 2) -1f else 1f, it % 3) }) }
        return b.done(least = 0.6f)
    }
    /** [bedroll] on the back of a coat for a climber of [size], its middle at ([y], [z]) from the coat's own. */
    fun carried(size: Float, y: Float, z: Float): Flesh { val f = roll("roll", 11f * size, 4.4f * size); for (i in 0 until f.pts.size step 3) { f.pts[i + 1] += y; f.pts[i + 2] += z }; for (i in 0 until f.plane.size step 4) f.plane[i + 3] += f.plane[i + 1] * y + f.plane[i + 2] * z; return Flesh(Bone.Torso.ordinal, f.name, f.pts, f.idx, f.plane, f.rgb, f.shines, f.least) }
    /** Eight millimetres of a scarf hanging down, striped. */
    val scarf = Shape("scarf").let { for (i in 0..3) it.box(if (i % 2 == 0) RED else SNOW, -3.4f, -2f * i - 2f, -0.6f, 3.4f, -2f * i, 0.6f); it }.done()
    /** Twelve millimetres of a yellow mitten on the needles ([Deed.Stitch]). */
    val knit = Shape("knit").box(YELLOW, -3.6f, -4f, -1.1f, 3.6f, 0f, 1.1f).box(BRASS, -3.6f, -5f, -1.0f, 3.6f, -4f, 1.0f).box(YELLOW, -3.6f, -9f, -1.1f, 3.6f, -5f, 1.1f).box(YELLOW, -2.6f, -11.5f, -1.0f, 2.6f, -9f, 1.0f).done()
    /** Upright, a route on both sides with a red cross at its end, up on the right. */
    val map = Shape("map").box(CANVAS, -9.5f, -6f, -0.6f, 9.5f, 6f, 0.6f).box(PINE, -7.8f, -4.6f, -0.9f, -3.4f, -3.0f, 0.9f).box(BLUE, -3.8f, -3.4f, -0.9f, -2.2f, 1.0f, 0.9f).box(BLUE, -2.4f, -0.6f, -0.9f, 3.4f, 1.0f, 0.9f)
        .box(RED, 3.6f, 1.8f, -1f, 8.2f, 3.3f, 1f).box(RED, 5.2f, 0.2f, -1.1f, 6.7f, 4.9f, 1.1f).done()
    /** The handle goes to -z, the middle of the pan is the origin. */
    val pan = Shape("pan").drum(INK, -0.9f, 4.8f, 0.9f, 5.8f, BRASS).box(INK, -0.8f, -0.6f, -11f, 0.8f, 0.8f, -5f).done()
    val cake = Shape("cake").drum(WOOD, -0.7f, 4.4f, 0.7f, 4.4f, CANVAS).done()
    /** Upright round its middle, its tip bent to the front; and the snapped one, standing on the origin. */
    val ski = Shape("ski").box(WOOD, -1.7f, -17f, -0.6f, 1.7f, 14f, 0.6f).box(WOOD, -1.7f, 14f, -0.2f, 1.7f, 16f, 1.4f).box(WOOD, -1.3f, 16f, 0.8f, 1.3f, 18f, 3.0f).box(INK, -2f, -2f, -0.9f, 2f, 1.4f, 1.5f).done()
    val stump = Shape("stump").box(WOOD, -1.7f, -1f, -0.6f, 1.7f, 15f, 0.6f).box(WOOD, -1.7f, 15f, -0.6f, -0.1f, 18.4f, 0.6f).box(INK, -2f, 9f, -0.9f, 2f, 12.4f, 1.5f).done()
    val wax = Shape("wax").box(YELLOW, -2f, -1.4f, -1f, 2f, 1.4f, 1f).done()

    /** Hob's first mitten, upright on its cuff; the one that is found later is the view's. */
    val mitten = Shape("mitten").drum(SNOW, -1.6f, 3.0f, 0.9f, 3.3f).drum(hob, 0.9f, 2.5f, 4.0f, 3.4f).drum(hob, 4.0f, 3.4f, 7.2f, 3.0f).drum(hob, 7.2f, 3.0f, 8.8f, 1.5f).thin(0.66f).box(hob, 2.4f, 2.0f, -1.2f, 4.6f, 5.6f, 1.2f).done()

    private companion object { // view/Paint.kt's order
        /** The corners of a coat, from its front left to the climber's left and round: parts of its half width and depth. */
        private val ROUND_X = floatArrayOf(-0.58f, 0.58f, 1f, 1f, 0.58f, -0.58f, -1f, -1f); private val ROUND_Z = floatArrayOf(1f, 1f, 0.45f, -0.45f, -1f, -1f, -0.45f, 0.45f)
        const val RED = 0; const val BLUE = 1; const val YELLOW = 2; const val PINE = 4; const val ROPE = 6; const val STONE = 7; const val SNOW = 8; const val CANVAS = 9; const val BRASS = 10; const val INK = 11; const val ICE = 12; const val WOOD = 14
    }
}

/**
 * What one climber has in hand this frame: [Toys], and one part of their own model that is elsewhere than it was made (the pack
 * sat on, the axe swung). Filled while the pose is made, placed once the bones are known. No allocation. Main thread only.
 * Example: `box.clear(); box.put(toys.cup, Toybox.LEFT, 0f, 1f, 0f); box.solve(...); box.write(batch, bones, 1f, 1f, 1f)`.
 */
internal class Toybox(private val rig: Rig) {
    private val what = arrayOfNulls<Flesh>(MOST); private val how = FloatArray(MOST * 8); private val hold = IntArray(MOST); private val m = FloatArray(MOST * 12)
    private var n = 0; private val mat = Mat(); private val to = FloatArray(12)
    /** The part that is not where it was made, or null; [away] then it is not drawn at all. */
    private var lent: Flesh? = null; private var away = false; private var kind = 0; private var k = 0f; private val at = FloatArray(6)
    val lentName: String? get() = lent?.name
    val count get() = n
    /** Her diary has a ring of tea on its cover ([Worn.ring]); and she has it in her hands. */
    var ringed = false
    val reads: Boolean get() { for (i in 0 until n) if (what[i] === rig.toys.book) return true; return false }
    /** The small lamp is in somebody's mitten. */
    val lights: Boolean get() { for (i in 0 until n) if (what[i] === rig.toys.light) return true; return false }
    /** The signs beside the figure: no things, and never in a hand. */
    val strokes = Strokes(rig, this)
    var signs = 0; private set
    private val sWhat = arrayOfNulls<Flesh>(SIGNS); private val sHow = FloatArray(SIGNS * 6); private val sM = FloatArray(SIGNS * 12)
    fun sign(f: Flesh, x: Float, y: Float, z: Float, ry: Float, rz: Float, s: Float) { if (signs >= SIGNS || s < 0.05f) return; sWhat[signs] = f; val o = signs * 6; sHow[o] = x; sHow[o + 1] = y; sHow[o + 2] = z; sHow[o + 3] = ry; sHow[o + 4] = rz; sHow[o + 5] = s; signs++ }

    fun clear() { n = 0; signs = 0; lent = null; away = false }

    /** [hand] [LEFT], [RIGHT] or [NONE] (from between the feet); (x, y, z) from there in the pose's millimetres; turned by [rz], then [rx], then [ry]; [s] times as big, [sy] along its height. */
    fun put(f: Flesh, hand: Int, x: Float, y: Float, z: Float, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f, s: Float = 1f, sy: Float = s) {
        if (n >= MOST || s < 0.02f || sy < 0.02f) return
        what[n] = f; hold[n] = hand; val o = n * 8; how[o] = x; how[o + 1] = y; how[o + 2] = z; how[o + 3] = rx; how[o + 4] = ry; how[o + 5] = rz; how[o + 6] = s; how[o + 7] = sy; n++
    }
    /** Takes [f] of the model from its bone and puts its middle at (x, y, z) from [hand]; [part] 0..1 of the way there. */
    fun lend(f: Flesh?, hand: Int, x: Float, y: Float, z: Float, rx: Float, rz: Float, part: Float) { lent = f; kind = hand; k = part; at[0] = x; at[1] = y; at[2] = z; at[3] = rx; at[4] = rz }
    /** Moves [f] on its own bone: goggles before the eyes. */
    fun slip(f: Flesh?, y: Float, z: Float, rx: Float) { lent = f; kind = OWN; at[0] = 0f; at[1] = y; at[2] = z; at[3] = rx }
    fun hide(f: Flesh?) { lent = f; away = true }

    /** The feet at (x, y, z), turned by [yaw], [scale] metres a millimetre; [mittens]: left and right, metres. */
    fun solve(bones: FloatArray, mittens: FloatArray, x: Float, y: Float, z: Float, yaw: Float, scale: Float) {
        for (i in 0 until n) { val o = i * 8; val q = i * 12
            root(m, q, hold[i], mittens, x, y, z, yaw, scale); mat.shift(m, q, how[o] * rig.size, how[o + 1] * rig.size, how[o + 2] * rig.size)
            mat.turnY(m, q, how[o + 4]); mat.turnX(m, q, how[o + 3]); mat.turnZ(m, q, how[o + 5]); val s = how[o + 6] * rig.size; mat.scale(m, q, s, how[o + 7] * rig.size, s) }
        for (i in 0 until signs) { val o = i * 6; val q = i * 12; root(sM, q, NONE, mittens, x, y, z, yaw, scale); mat.shift(sM, q, sHow[o] * rig.size, sHow[o + 1] * rig.size, sHow[o + 2] * rig.size); mat.turnY(sM, q, sHow[o + 3]); mat.turnZ(sM, q, sHow[o + 4]); val s = sHow[o + 5]; mat.scale(sM, q, s, s, s) }
        val f = lent ?: return; val b = f.bone * 12
        if (kind == OWN) { bones.copyInto(to, 0, b, b + 12); mat.shift(to, 0, 0f, at[1], at[2]); mat.turnX(to, 0, at[3]); return }
        root(to, 0, kind, mittens, x, y, z, yaw, scale); mat.shift(to, 0, at[0] * rig.size, at[1] * rig.size, at[2] * rig.size)
        mat.turnX(to, 0, at[3]); mat.turnZ(to, 0, at[4]); mat.shift(to, 0, -f.mid[0], -f.mid[1], -f.mid[2])
        for (i in 0..11) to[i] = bones[b + i] + (to[i] - bones[b + i]) * k
    }
    private fun root(t: FloatArray, o: Int, hand: Int, mittens: FloatArray, x: Float, y: Float, z: Float, yaw: Float, scale: Float) {
        mat.one(t, o); if (hand == NONE) { t[o + 3] = x; t[o + 7] = y; t[o + 11] = z } else for (q in 0..2) t[o + 3 + q * 4] = mittens[hand * 3 + q]
        mat.turnY(t, o, yaw); mat.scale(t, o, scale, scale, scale)
    }

    fun write(b: Batch, r: Float, g: Float, bl: Float) {
        for (i in 0 until n) b.add(what[i]!!.let { if (ringed && it === rig.toys.book) rig.toys.ringed else it }, m, i * 12, r, g, bl)
        for (i in 0 until signs) b.add(sWhat[i]!!, sM, i * 12, 1f, 1f, 1f)
        val f = lent; if (f != null && !away) b.add(f, to, 0, r, g, bl)
    }

    companion object { const val LEFT = 0; const val RIGHT = 1; const val NONE = 2; private const val OWN = 3; private const val SIGNS = 5; private const val MOST = 5 }
}
