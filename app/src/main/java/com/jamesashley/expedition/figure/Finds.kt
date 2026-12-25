package com.jamesashley.expedition.figure

/**
 * What Hob left behind has his colour ([Paints.hob]), not the flag's red nor the rope's orange that the models were made with: whoever has seen the mitten
 * on the first summit knows him on the last. Changes the model just read, before anything is made of it.
 * Example: `Finds.dye("mitten", Models.read(assets, "mitten"))`, which Models does by itself.
 */
object Finds {
    fun dye(name: String, m: Sxm) {
        val from = when (name) { "mitten" -> RED; "rope_cut" -> ROPE; "ski_broken" -> WOOD; "lantern_lit" -> BRASS; else -> return }
        for (p in m.parts) for (f in p.paint.indices) if (p.paint[f] == from) p.paint[f] = Paints.POSTER
    }
    private const val RED = 0; private const val ROPE = 6; private const val WOOD = 14; private const val BRASS = 10
}
