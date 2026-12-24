@file:Suppress("unused", "UNUSED_PARAMETER")
package android.util

/** Android's log for the PC: silent, or kept in [lines] by the thread that asked for it. */
object Log {
    val lines = ThreadLocal<ArrayList<String>?>()
    private fun say(m: String?): Int { lines.get()?.add(m ?: ""); return 0 }
    @JvmStatic fun i(t: String?, m: String?): Int = say(m)
    @JvmStatic fun w(t: String?, m: String?): Int = say(m)
    @JvmStatic fun w(t: String?, m: String?, e: Throwable?): Int = say(m)
    @JvmStatic fun e(t: String?, m: String?): Int = say(m)
    @JvmStatic fun e(t: String?, m: String?, x: Throwable?): Int = say(m)
    @JvmStatic fun d(t: String?, m: String?): Int = 0
    @JvmStatic fun v(t: String?, m: String?): Int = 0
}
