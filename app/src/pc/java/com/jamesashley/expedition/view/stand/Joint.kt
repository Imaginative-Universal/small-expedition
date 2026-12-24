package com.jamesashley.expedition.kit.platform
object Joint { const val PALM = 0; const val WRIST = 1; const val THUMB_META = 2; const val THUMB_PROX = 3; const val THUMB_DIST = 4; const val THUMB_TIP = 5; const val N = 26; fun meta(f: Int) = 6 + f * 5; fun prox(f: Int) = 7 + f * 5; fun tip(f: Int) = 10 + f * 5 }
