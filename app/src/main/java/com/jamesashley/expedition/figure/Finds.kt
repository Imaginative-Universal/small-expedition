package com.jamesashley.expedition.figure

/**
 * What Hob left behind has his colour ([Paints.hob]), not the flag's red nor the rope's orange that the models were made with: whoever has seen the mitten
 * on the first summit knows him on the last. Changes the model just read, before anything is made of it.
 * Example: `Finds.dye("mitten", Models.read(assets, "mitten"))`, which Models does by itself.
 */
object Finds {
    fun dye(name: String, m: Sxm) {
        val from = when (name) { "mitten" -> RED; "rope_cut" -> ROPE; "ski_broken" -> WOOD; "lantern_lit" -> BRASS; else -> return }
        // The ski's red band is snow now: the rest of it is his colour.
        for (p in m.parts) for (f in p.paint.indices) if (p.paint[f] == from) p.paint[f] = Paints.POSTER else if (name == "ski_broken" && p.paint[f] == RED) p.paint[f] = SNOW
    }
    private const val RED = 0; private const val ROPE = 6; private const val WOOD = 14; private const val BRASS = 10; private const val SNOW = 8
}
