package com.jamesashley.expedition.figure

/** Evan's right hand after the story Two Left (design/small-stories.md, B 3): his own mitten; none, while the story is open; Cora's yellow one; a second left one, whose thumb is on the wrong side. */
enum class Hand { Own, Bare, Knitted, Left }

/** What a climber wears for good because of what happened to them (design/story.md 4): a [belt] of rope, caught by the player's hand; [patches] on the hood, 0..2, for falls; on the right [hand]; a wide [strap] across the chest, or a bed[roll] on the back, after the story The Strap (B 2); a [pencil] in the hood, or a [ring] of tea on the diary at her side, after The Page (B 1); waits in [front] of all, or has a small [lamp] on the coat, after In Front (B 4); Evan's [knot] on the coat, or Evan himself, who crosses with his goggles [high], after The Knot (B 5). */
data class Worn(val belt: Boolean = false, val patches: Int = 0, val hand: Hand = Hand.Own, val strap: Boolean = false, val roll: Boolean = false, val pencil: Boolean = false, val ring: Boolean = false, val front: Boolean = false, val lamp: Boolean = false, val knot: Boolean = false, val high: Boolean = false) { companion object { val NONE = Worn() } }
