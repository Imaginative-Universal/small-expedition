package android.util
object Log { fun e(t: String, m: String, x: Throwable? = null): Int { println("ERROR $m $x"); return 0 } fun i(t: String, m: String): Int { println(m); return 0 }; fun w(t: String, m: String, e: Throwable? = null): Int { println("W $m"); return 0 } }
