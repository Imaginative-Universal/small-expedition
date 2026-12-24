package com.jamesashley.expedition.figure

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.math.abs

class RigTest {
    @Test fun read_everyModelFile_hasPartsAndFaces() {
        assertTrue(Kit.files.size >= 7)
        for (f in Kit.files) { val m = Sxm.read(ByteBuffer.wrap(f.readBytes())); assertTrue(f.name, m.parts.isNotEmpty() && m.parts.all { it.faces > 0 }) }
    }

    @Test fun read_brokenFile_isRefused() {
        val good = Kit.files.first().readBytes()
        for (bad in listOf(ByteArray(0), good.copyOf(good.size - 5), good + ByteArray(3), good.copyOf().also { it[0] = 0 }, good.copyOf().also { it[7] = 0x7F }))
            assertThrows(IllegalArgumentException::class.java) { Sxm.read(ByteBuffer.wrap(bad)) }
    }

    /** The rest pose must be the model: every corner where the file has it, for both sides. */
    @Test fun solve_restPose_givesTheModelBack() {
        for (r in Kit.rigs) {
            val s = Skeleton(r); val p = Pose(); p.rest()
            // Hands and feet at the model's own places, in the pose's units.
            for (l in 0..1) { p.hand(l == 1, r.palm[l * 3] / r.size, r.palm[l * 3 + 1] / r.size, r.palm[l * 3 + 2] / r.size); val b = (if (l == 0) Bone.BootL else Bone.BootR).ordinal * 3; p.foot(l == 1, r.pivot[b] / r.size, 0f, r.pivot[b + 2] / r.size) }
            s.solve(p, 0f, 0f, 0f, 0f, 0.001f)
            // An elbow may swing round the reach, to its own side.
            for (b in Bone.entries) if (b != Bone.ForeL && b != Bone.ForeR) for (q in 0..2) assertEquals("${Rig.NAMES[r.id]} $b $q", r.pivot[b.ordinal * 3 + q], s.bones[b.ordinal * 12 + q * 4 + 3] * 1000f, 0.12f)
            for (l in 0..1) { val b = (if (l == 0) Bone.ForeL else Bone.ForeR).ordinal; val out = FloatArray(3)
                Mat().at(s.bones, b * 12, r.palm[l * 3] - r.pivot[b * 3], r.palm[l * 3 + 1] - r.pivot[b * 3 + 1], r.palm[l * 3 + 2] - r.pivot[b * 3 + 2], out, 0)
                for (q in 0..2) assertEquals("${Rig.NAMES[r.id]} mitten $l $q", r.palm[l * 3 + q], out[q] * 1000f, 0.12f) }
            for (b in listOf(Bone.Torso, Bone.Head, Bone.ThighL, Bone.ShinR, Bone.BootL, Bone.Scarf3)) for (q in 0..2) assertEquals("${Rig.NAMES[r.id]} $b turned", 0.001f, s.bones[b.ordinal * 12 + q * 5], 0.00006f)
        }
    }

    @Test fun rig_measures_matchTheArtNotes() {
        val a = Kit.rigs[0]
        assertEquals(6.4f, a.hip, 0.05f); assertEquals(13.4f, a.shoulder, 0.05f); assertEquals(1f, a.size, 0.02f)
        assertEquals(7.4f, a.palm[0], 0.4f); assertEquals(6.0f, a.palm[1], 0.4f); assertEquals(2.6f, a.palm[2], 0.4f)
        assertEquals(0.85f, Kit.rigs[3].size, 0.02f); assertEquals(1.08f, Kit.rigs[1].size, 0.02f)
        for (r in Kit.rigs) { assertTrue(r.quads in 400..900); assertTrue("mirrored", abs(r.palm[0] + r.palm[3]) < if (r.id == 6) 1f else 0.001f) }
    }
}
