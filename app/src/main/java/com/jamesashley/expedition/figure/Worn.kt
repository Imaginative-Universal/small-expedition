package com.jamesashley.expedition.figure

/** Evan's right hand after the story Two Left (design/small-stories.md, B 3): his own mitten; none, while the story is open; Cora's yellow one; a second left one, whose thumb is on the wrong side. */
enum class Hand { Own, Bare, Knitted, Left }

/** What a climber wears for good because of what happened to them (design/story.md 4): a [belt] of rope, caught by the player's hand; [patches] on the hood, 0..2, for falls; on the right [hand]. */
data class Worn(val belt: Boolean = false, val patches: Int = 0, val hand: Hand = Hand.Own) { companion object { val NONE = Worn() } }
