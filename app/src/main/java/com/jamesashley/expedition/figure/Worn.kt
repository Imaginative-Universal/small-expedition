package com.jamesashley.expedition.figure

/** What a climber wears for good because of what happened to them (design/story.md 4): a [belt] of rope, caught by the player's hand; [patches] on the hood, 0..2, for falls. */
data class Worn(val belt: Boolean = false, val patches: Int = 0) { companion object { val NONE = Worn() } }
