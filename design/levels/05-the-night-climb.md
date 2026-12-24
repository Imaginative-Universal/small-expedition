# 5. The Night Climb

Sky: Night. The mountain is deep ink blue by paint; lit things are full colour. The real room is not darkened. Time: 100 s. Ideas: Night, Zip, Palm allowed. Four flags.

## The one idea
**They only walk where there is light, and your eyes carry the light.**

First 20 seconds: the tent lamp lights the tent and no more, and the first rope leads out of it into the dark. They stop where the light stops. Look at them: they go on. Look away: six statues.

## Silhouette and peaks
One crooked horn that hooks over to the left.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| the horn | 3, 72, -9 | 3, -7 | 26 |
| left shoulder | -34, 55, -8 | -34, -6 | 22 |
| right shoulder | 26, 53, -9 | 26, -7 | 22 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -32 | 8 | 19 | Rock | start, tent lamp |
| porch | 13 | 13 | 21 | Rock | flag 1: the rope leaves the light of the tent |
| step | 35 | 25 | 14 | Rock | way up on the right |
| hook | 14 | 40 | 8 | Rock | flag 2 |
| well | -17 | 30 | 19 | Rock | flag 3, bottom of the dark zip |
| chin | -36 | 44 | 12 | Rock | climb back up |
| tip | 3 | 59 | 5 | Rock | flag 4, the highest |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | porch | 0.58 | camp, porch | 0.47 |  |
| 2 | hook | 0.68 | porch, step, hook | 0.53 |  |
| 3 | well | 0.50 | hook, well | 0.35 | zip into the dark |
| 4 | tip | 0.86 | well, chin, tip | 0.68 |  |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-porch 0.56. porch-step 0.75. step-hook 0.91. hook-well zip, falls 10 over 33. well-chin 0.89. chin-tip 0.77. well-tip 1.43 (red). porch-hook 2.20 (too steep to walk). hook-tip 1.78 (too steep to walk).

- The way does not cross itself any more: hollow, gleam and fang are gone.
- Straight up from the well to the tip is red; the chin is the way round.

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

The film's bot, careful: 63 s by hand, 49 s by gaze, and 12 to 13 s of only watching during the last ride. Flags 3 and 5 are new; the beats below are the sketch's.

| s | What happens | Hands / eyes | |
|---|---|---|---|
| 0 | Dark. The light follows the look. Eyes blink. | look around | first striking thing |
| 6 | Fitz raises his lantern. | string camp to porch; look back at them | |
| 14 | Look at the porch too long: all six are statues. | look back | joke |
| 22 | Flag 1. It lights one small circle for good. | sweep the face | |
| 28 | Search the black rock. Ledges appear as the light crosses them. The step comes out of the dark on the right. | look, then pinch | discovery |
| 38 | Hands string the next rope while the eyes stay on the walkers. | **both jobs at once** | best moment |
| 52 | Flag 2. | - | |
| 56 | The flag on the tip cannot be seen. Look up: **a second small lantern answers from high up.** | string hook to well | Hob is near |
| 62 | **Zip into the dark.** Gravity does not stop. Follow them with your eyes and the whole face slides past in your light. | follow | the big shot |
| 70 | Evan overshoots into black. Only his two eyes show, swinging. | look, then pinch | tension and joke |
| 76 | String chin, then the tip. | hands up, eyes on climbers | |
| 92 | Six gather round the lit lantern. Ada turns it to shine at the player. | look at it | payoff |

## Gaze and pinch only
Looking is both the light and the aim, so the two take turns: look at the far ledge and tie, then look back and they walk. Nobody falls while frozen, so there is no punishment. Without eye tracking the light follows the head.

## The find
`lantern` at `tip`, still lit.
Diary: "His lantern, still lit. He is out there in the dark."

## For the programmer
- Ropes can be tied to a ledge in the dark (provisional). A ledge brightens as the light nears.
- Riders on a zip do not freeze (provisional). A climber on the palm does not either.
- The flag planted keeps a small fixed pool of light, so the party is never lost (provisional).
- Light radius about 9 cm on the mountain (provisional).
