package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import com.pico.spatial.core.math.Vector3

/**
 * Who draws the climbers of a run. THE ONE PLACE where the figures of figure/ are swapped in for the slice's puppets: write
 * a cast that lets each `Figure` follow and step in [step], writes them into its own `Batch` in [draw] (and sends that to a
 * mesh of its own, not to the pen), and make it in [PeakView]'s `cast` instead of [PuppetCast]. Nothing else knows of puppets.
 */
internal interface Cast {
    /** Moves all of them on. */
    fun step(run: Run, t: Float, dt: Float, eye: Vector3)
    /** Draws them, [size] 0..1; [lit] says how much of the light a place gets at night (1 by day). */
    fun draw(pen: Pen, t: Float, eye: Vector3, size: Float, lit: (x: Float, y: Float, z: Float) -> Float)
    /** Where climber [id]'s waist is, metres, for the line between them. */
    fun waist(id: Int, to: FloatArray, o: Int)
    /** Where climber [id] is drawn, and whether a fall has come to rest there in this frame. */
    fun where(id: Int, to: FloatArray)
    fun landed(id: Int): Boolean
}

/** The slice's puppets, and a seventh for Hob. */
internal class PuppetCast : Cast {
    private val all = Array(7) { Puppet(it) }
    private var shown = 0
    override fun step(run: Run, t: Float, dt: Float, eye: Vector3) {
        val h = run.hover; shown = run.climbers.size
        for (i in 0 until shown) {
            val c = run.climbers[i]; val p = all[c.id]
            p.follow(c); p.windy = run.gust.stage != GustStage.None
            // Zip, Fly, Ride and Freeze are the figures'; until then the nearest the puppet knows.
            p.state = when (c.state) { ClimberState.Zip -> ClimberState.Dangle; ClimberState.Fly -> ClimberState.Fall; ClimberState.Ride -> if ((run.palm?.steady ?: 1f) < 0.5f) ClimberState.Crouch else ClimberState.Wait; ClimberState.Freeze -> ClimberState.Wait; else -> c.state }
            p.hover = h != null && h.target == Target.Climber && h.id == c.id
            p.step(t, dt, eye)
        }
    }
    override fun draw(pen: Pen, t: Float, eye: Vector3, size: Float, lit: (Float, Float, Float) -> Float) {
        for (i in 0 until shown) { val p = all[i]; pen.level = 0.45f + 0.55f * lit(p.x, p.y, p.z); p.draw(pen, t, eye, size) }
        pen.level = 1f; pen.reset()
    }
    override fun waist(id: Int, to: FloatArray, o: Int) = all[id].waist(to, o)
    override fun where(id: Int, to: FloatArray) { val p = all[id]; to[0] = p.x; to[1] = p.y; to[2] = p.z }
    override fun landed(id: Int) = all[id].landed
}
