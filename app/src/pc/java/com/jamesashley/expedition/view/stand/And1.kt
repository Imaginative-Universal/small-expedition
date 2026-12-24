package android.util
object Log { fun i(t: String, m: String): Int { println(m); return 0 }; fun w(t: String, m: String, e: Throwable? = null): Int { println("W $m"); return 0 } }
