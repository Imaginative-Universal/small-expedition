package com.jamesashley.expedition.kit

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView

/**
 * Presses panel buttons the way the system does: touch events into the panel's own view, so autoplay goes through the
 * same button a player pinches. (Autoplay once called the button's action instead, and a title nobody could get past on
 * the headset passed every check.)
 */
object Press {
    private class Spot(val view: View, var at: Rect)
    private val spots = HashMap<String, Spot>()
    private val views = HashMap<String, View>()
    private val main = Handler(Looper.getMainLooper())

    /** Whether button [name] is on a panel now. */
    fun has(name: String) = name in spots

    /** Presses the middle of button [name] for [ms]; false when it is not there. */
    fun button(name: String, ms: Long = 60): Boolean {
        val s = spots[name] ?: run { Log.w(Kit.TAG, "press: no button '$name'"); return false }
        Log.i(Kit.TAG, "press: '$name' at ${s.at}")
        touch(s.view, s.at.center.x, s.at.center.y, ms)
        return true
    }

    /** Presses panel [id] at a point in its pixels. */
    fun panel(id: String, x: Float, y: Float, ms: Long = 60) { views[id]?.let { touch(it, x, y, ms) } }

    /** Presses each button in turn, [gap] ms apart, also while the menu has the scene paused. */
    fun row(vararg names: String, gap: Long = 1200, after: Long = 0) = names.forEachIndexed { i, n -> main.postDelayed({ button(n) }, after + gap * i) }

    private fun touch(v: View, x: Float, y: Float, ms: Long) {
        val t0 = SystemClock.uptimeMillis()
        fun send(action: Int) {
            val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), action, x, y, 0)
            e.source = InputDevice.SOURCE_TOUCHSCREEN
            v.dispatchTouchEvent(e); e.recycle()
        }
        send(MotionEvent.ACTION_DOWN)
        main.postDelayed({ send(MotionEvent.ACTION_MOVE) }, ms / 2)
        main.postDelayed({ send(MotionEvent.ACTION_UP) }, ms)
    }

    /** Put once in each panel, so [panel] can find it. */
    @Composable
    fun Panel(id: String) {
        val v = LocalView.current
        DisposableEffect(v) { views[id] = v; onDispose { if (views[id] === v) views.remove(id) } }
    }

    internal fun put(name: String, v: View, r: Rect) { val s = spots[name]; if (s != null && s.view === v) s.at = r else spots[name] = Spot(v, r) }
    internal fun drop(name: String, v: View) { if (spots[name]?.view === v) spots.remove(name) }
}

/** Names a button for [Press.button]. */
fun Modifier.pressName(name: String): Modifier = composed {
    val v = LocalView.current
    DisposableEffect(name, v) { onDispose { Press.drop(name, v) } }
    onGloballyPositioned { Press.put(name, v, it.boundsInRoot()) }
}
