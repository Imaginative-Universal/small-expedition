# Game Concept: Small Expedition

> Derived from design/game-brief.md, which wins where they differ.

**Status**: Approved for the slice (autonomous, 2026-12-24)

## Elevator Pitch
Thumb-sized mountaineers climb your real room on the ropes you string for them by hand.

## Core Fantasy
You are the big, careful hands above a brave little party. You read your own room as a mountain, string a line between
two places with your fingers, and six people about 3 cm tall trust it and walk out over the drop.

## Core Loop
1. **Read** the way to the flag: what is too far, too steep, too windy.
2. **String** a rope: pinch, pull, let go. The party sets off along whatever exists.
3. **Keep them on it**: hold a rope steady in a gust, pluck back whoever slips.
4. **Summit**, cheer, and a higher flag appears, until dusk.

## Game Pillars
1. **Your hands string it.** The rope follows the fingers, droops as you pull, and catches with a clink. If a feature
   does not make the pinch-pull-release better, it waits. *Test: a stranger strings a rope in 30 s with no words.*
2. **The room is the mountain** *(derived)*. Real surfaces decide where camp, stones and flags stand and are the cheap
   places to tie to; where the room gives nothing, the game still works in the air. *Test: moving to another spot gives
   another climb; an empty room still plays.*
3. **Nobody waits** *(derived)*. The party moves as soon as any rope exists; the player always has a next thing to
   string, steady or save. *Test: no 10 s stretch with nothing for the hands to do.*
4. **Small people worth saving** *(derived)*. Six climbers with colour and manner; failure is soft, nobody dies.
   *Test: a player says something to a climber.*

### Anti-Pillars
- Not a physics toy or a building game: a rope is one verb with one rule (droop makes it steep), not a parts kit.
- Not a precision game: every end shifts to a good spot within 10 cm; nothing needs an arm held up.
- Not a reading game: no text tutorial, no numbers the player must work out.

## Visual Identity Anchor
A 1930s alpine poster built as a model-railway diorama in the air: flat confident colour, cream paper, deep glacier
blue, signal red, bright braided orange rope. Solid alpha-blended surfaces only; no glow, no additive light.

## Risks
| Risk | Answer in the slice |
|---|---|
| A bare hand cannot hit a small anchor in depth | 10 cm catch, magnet preview before release, gaze-and-pinch does it all |
| The headset finds little of the room | Every anchor has an in-air stand-in; the solver never fails |
| Watching replaces playing once the route is up (seen in the toy) | Three flags in one run, gusts that want a hand on the rope |
| "Too steep" is hard to judge by eye (seen in the toy) | The steep part of the rope is painted red *while pulling* |
| Real hands were never seen on these thresholds | `pose:` log each second; NOT VERIFIED until the owner's session |

## MVP Definition (this slice)
Title · 30 s wordless first summit · second flag (too steep for one rope, stepping stones) · third flag (long way, gusts,
rescue) · daylight and result · themed panel with Restart and Quit · sound for every action · autoplay by fake hands
and fake gaze through every step.

## Open Questions
- Does the pull feel good by hand? Only the owner's headset session can say.
- How many usable surfaces does a real room give within 1.5 m? Measured on the emulator's room only.
