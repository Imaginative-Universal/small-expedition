package com.jamesashley.expedition.kit

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.RoomData
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

/** The room's samples close to the player, and the map of what is level, solid and flat. */
class RoomTest {
    private val eye = Vector3(0.8f, 1.2f, -0.4f)
    /** The kit's furnished room inside a house of 14 x 14 m: far more surface than what is near. */
    private val house = Rooms.virtual() + Soup().also { s -> for (k in 0..3) s.box(0f, -0.1f - k * 0.05f, 0f, 7f, 0.01f, 7f) }.result()

    @Test fun test_samples_are_dense_near_the_player() {
        fun worst(d: RoomData): Float { val r = Random(1); return (0 until 400).maxOf { val x = 0.9f + r.nextFloat() * 0.6f; val z = -1.3f + r.nextFloat() * 0.3f; d.nearest(x, 0.75f, z, 0.5f); d.lastD } }
        val plain = worst(RoomData(house, "t", 40000)); val dense = RoomData(house, "t", 40000, eye); val near = worst(dense)
        println("furthest from a sample on the table: $plain m before, $near m now, ${dense.n} samples")
        assertTrue("$near", near < 0.045f); assertTrue(near < plain); assertTrue(dense.n < 200_000)
    }

    @Test fun test_nearest_with_the_finer_grid_is_the_nearest() {
        val d = RoomData(house, "t", 20000, eye); val r = Random(2)
        repeat(100) {
            val x = r.nextFloat() * 3 - 1.5f; val y = r.nextFloat() * 2; val z = r.nextFloat() * 3 - 1.5f
            var best = 0.3f
            for (i in 0 until d.n) { val a = d.pos[i * 3] - x; val b = d.pos[i * 3 + 1] - y; val c = d.pos[i * 3 + 2] - z; best = minOf(best, sqrt(a * a + b * b + c * c)) }
            val id = d.nearest(x, y, z, 0.3f); assertEquals(best, if (id < 0) 0.3f else d.lastD, 1e-4f)
        }
    }

    @Test fun test_ground_knows_table_wall_and_air() {
        val g = Ground(Rooms.virtual(), 0.6f, 1.06f, -0.4f)
        assertEquals("the table's top", 0.75f, g.level(1.3f, -1.2f, 0.8f, 0.1f), 0.001f)
        assertTrue("nothing level in the air", g.level(0.3f, -0.8f, 0.7f, 0.2f).isNaN())
        assertTrue(g.solidAt(1.3f, 0.75f, -1.2f)); assertTrue(!g.solidAt(0.4f, 0.9f, -0.7f))
        val back = g.faces.filter { it.nz > 0.99f && it.away in 1.55f..1.65f }
        assertEquals("the wall 1.6 m ahead, once", 1, back.size); assertTrue("${back[0].width}", back[0].width > 1.5f)
    }

    @Test fun test_ground_finds_a_narrow_top() {
        val s = Soup(); s.box(0f, 0f, -0.7f, 0.8f, 1.1f, 0.05f)
        val g = Ground(s.result(), 0f, 1.65f, 0f)
        assertTrue("10 cm deep, 1.6 m wide", g.cover(0f, -0.7f, 1.1f, 0f, 0.5f, 0.06f) == 1f)
    }

    /** The room told again in new objects is the same room; a point or a piece that moved by a millimetre is not. */
    @Test fun test_the_mark_goes_by_what_a_piece_holds() {
        fun at(x: Float) = com.pico.spatial.core.math.Transform(Vector3(x, 0f, 0f), com.pico.spatial.core.math.Quat(0f, 0f, 0f, 1f), Vector3(1f, 1f, 1f))
        fun points(y: Float) = listOf(Vector3(0f, y, 0f), Vector3(1f, 0f, 0f), Vector3(0f, 0f, 1f))
        val one = com.jamesashley.expedition.kit.platform.RoomScan.mark(at(1f), points(0f))
        assertEquals(one, com.jamesashley.expedition.kit.platform.RoomScan.mark(at(1f), points(0f)))
        assertTrue(one != com.jamesashley.expedition.kit.platform.RoomScan.mark(at(1.001f), points(0f)))
        assertTrue(one != com.jamesashley.expedition.kit.platform.RoomScan.mark(at(1f), points(0.001f)))
    }
}
