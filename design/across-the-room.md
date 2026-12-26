# Across the room

Owner, 2026-12-24, after the first play on the headset: "I thought the game would include a guided scan of the room to
find the floor and furniture and then have me climb from furniture to furniture." A reviewer of cycle 3 said the
same: the room is only a stand. This page changes the brief (section "The mountain", points 1 and 3).

**Provisional choice (lead):** the eight mountains keep their layouts, which are proven winnable. Each one stands on
another piece of furniture, and the player ties the long rope that takes the party there. One climb that spans several
pieces of furniture at once is the larger version. It comes later, if this one works on the headset.

## 1. The guided scan (at the start, 6 to 20 s)

Owner, 2026-12-25: "for the opening, you can have a guide that leads the user to look around the room as a setup round -- or
subtly by having a story element to guide the player to look around. the game an earlier project does this already." Both are in:
the six are the guide, and Hob's tracks are the story. From an earlier project comes the way of leading: the guide goes to one side
and waits until the player has turned to it.

1. The six stand on their raft in front of the player and greet them. One line of text: "Help us find Hob's tracks." Its button says "Skip" until two places are found, then "Start".
   - **The raft leads** (`play/Lead.kt`). After 1.7 s it flies up to 38 degrees to one side, so it stays in view. One of the six calls, three point, and three wave the player over.
     When the player has turned to it (within 20 degrees for 0.45 s), it goes on to the nearest place that has no flag yet.
   - **Hob's tracks** (`play/Tracks.kt`). When the raft sets off for a piece of furniture, boot prints appear one by one from the raft to that place, each with a soft step.
     They go when the place has its flag.
   - **At a place** the raft waits 20 degrees beside the flag, so it never hides it.
   - **Room not known yet:** the raft leads to the left and then to the right, without prints. Turning the head is what shows the headset the room.
   - **Player does not follow:** after 4 s the raft comes back in front of them, and after 1.6 s it tries again. Nothing takes longer than before.
   - **A hand near the raft** (22 cm, for 4 s at most): the raft keeps still. A look alone never holds it.
2. Where the player looks, map contour lines run over the real surfaces the headset knows, floor first.
3. Every piece of furniture that can carry a mountain gets a small flag, a sound, and a cheer, when the player looks at it or has turned to the raft that waits there. A line counts them:
   "3 places to climb."
4. It ends when two places are found and the player has looked around, or 1.5 s after every flag there is has been seen (6 s at least), or after 20 s, or at once with a pinch on "Start".
   A room the headset already knows takes about 6 s.
5. Then the opening on the open hand, as now. The flags show where the six can be set down.

What the headset knows is the scan mesh and planes with labels. The game does not wait for more than it has: no second
place found means the game plays as it does today, on one place, or on a cloud.

## 2. The crossing (between two expeditions, 5 to 15 s)

1. After the summit card, the flag of the next place waves on another piece of furniture and the coil at the summit glows.
2. The player pinches the rope's end, carries it across the room to that flag, and lets go. They get up and walk if it is
   far. By gaze: pinch, look at the flag, let go.
3. The six slide across on the rope, over the real gap. The old mountain sinks and the next one rises where they land.
4. The next mountain is fitted to where the player stands when the rope is tied.

## Rules

- **Seated players.** If the player has not left their chair, only places they can reach by turning are offered. Nothing
  ever requires getting up.
- **Order of places.** Furniture first, for everybody: what is in reach by turning, then what the player walks over to. In each of
  these two groups a top at the height of the hands comes before a low one over which the mountain would be lifted, also when
  the low one is nearer; a top well under the eye before a higher one. Bare floor only when no furniture fits at all, about 1 m away, so that the whole
  mountain is in view. Never straight back while there is another piece of furniture; from the chair, while there is one in reach.
- **Out of reach.** The mountain is fitted to somebody who stands before that furniture. Once it has risen, "Walk over, or bring it here."
  stands on that side with the button "Bring it here". It goes when the player is near or takes a rope from afar. The button sets the
  same mountain where the last one stood, or at the best place in reach. The dusk waits until one of these happens.
- **Lifted on rock.** Where the top is too low for the hands, the mountain stands on rock that goes down to the real top. The rock
  grows as soon as the rope waits, so the six land on it; it sinks with the mountain. On a very small top, or where something stands
  on it, a cloud carries the mountain.
- **Height on arrival.** When the player stands near the mountain and has been still for 0.5 s with nothing taken yet, it is set once
  to a good height for their eyes, if it is more than 12 cm out. It sinks and rises again on the same spot. Never after something
  was taken, never twice, and not where the player put the mountain down by hand.
- **Where to.** The next flag is mostly out of view. From the first second dots of light run to it from the end of the rope, the six turn and point, and the flag calls every 3 s, all until it has been in view for 1 s.
- **No dead end.** 7 s without a rope: the ghost hand shows it, and it stays. 14 s: the six throw the rope themselves.
  A place that is lost by a new scan is replaced by the next one, last of all by the present one.
- **Nothing is hidden.** The rope is drawn over the real room and passes at least 10 cm clear of real things on the way.
- **Back in the chair.** When no rope has carried them to the next mountain and the player has gone from where the last one stood, the next one
  rises within their reach. On the headset Free Climb once began 3 m from a player who had sat down again.
- **Restart, Journal, Free Climb** use the same places. "Move the mountain" stays in the settings.

## Data (one tuning object, no bare numbers in the logic)

Smallest top 0.30 x 0.25 m; heights 0.0 to 1.3 m over the floor; two places at least 0.8 m apart; crossing 0.8 to 4 m.

## Done when

1. Over the 200 made-up rooms: how many places each has, no crossing that cannot be made, by hand and by gaze.
2. In the emulator's bedroom and living room the scan finds at least two places, seen in a film.
3. Expeditions 1 to 3 in one run on two or more pieces of furniture, by hand and by gaze, no wait over 10 s.
4. The first summit still comes within 90 s of the launch.
5. On the headset (owner): the flags stand on real furniture, and the walk with the rope is fun.
