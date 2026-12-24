# 5. The Night Climb

Sky: Night. The mountain is deep ink blue by paint; lit things are full colour. The real room is not darkened. Time: 100 s. Ideas: Night, Zip, Palm allowed. Five flags.

## The one idea
**They only walk where there is light, and your eyes carry the light.**

First 20 seconds: the sun is gone. A round pool of light lies wherever the player looks. Six pairs of eyes blink in the dark beside it. Look at them: there they are, and Fitz waves his brass lantern. String a rope. Look away halfway: they stop like statues, Dot on one foot. Look back: she finishes the step.

## Silhouette and peaks
One crooked horn that hooks over to the left.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| base | -9, 43, -11 | -7, -9 | 32 |
| hook | 5, 70, -5 | 13, -9 | 20 |

```
 y
 64 |          [tip F3]                                    (fang)
 62 |
 50 |                                             [hook F2]
 46 | (chin)
 40 |                     (hollow)   (gleam)
 30 |             (well)                               (step)
 18 |                          [porch F1]
  8 |      (camp)
    +------------------------------------------------------------ x
     -36  -30 -18  -14    -2   0      8             22  28  34
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -32 | 6 | 21 | Rock | start, tent lamp |
| porch | -3 | 11 | 21 | Rock | flag 1 |
| step | 31 | 19 | 16 | Rock | way up on the right |
| hollow | -2 | 33 | 3 | Rock | hidden far back; the long way |
| gleam | 10 | 31 | 22 | Rock | **short cut**, one small glint |
| hook | 23 | 37 | 8 | Rock | flag 2 |
| fang | 36 | 52 | 14 | Rock | flag 5, end of the last ride, pale |
| well | -16 | 27 | 20 | Rock | flag 3, bottom of the dark zip |
| chin | -35 | 43 | 12 | Rock | climb back up |
| tip | 10 | 59 | 5 | Rock | flag 4 |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | porch | 0.52 | camp, porch | 0.30 |  |
| 2 | hook | 1.24 | porch, step, hollow, hook | 1.01 | short cut by gleam 0.80 |
| 3 | well | 0.62 | hook, well | 0.43 | zip into the dark |
| 4 | tip | 0.95 | well, chin, tip | 0.76 |  |
| 5 | fang | 0.52 | tip, fang | 0.29 | zip |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-porch 0.46. porch-step 0.58. step-hollow 0.75. hollow-hook 0.41. hook-well zip, falls 10 over 41. well-chin 0.98. chin-tip 0.81. tip-fang zip, falls 7 over 28. well-tip 1.37 (red). hook-fang 1.19 (too steep to walk). hook-tip 1.78 (too steep to walk). step-hook 1.70 (too steep to walk). porch-gleam 1.66 (too steep to walk). gleam-tip 1.82 (too steep to walk). also in leg 2: porch-step-gleam-hook, 0.81 m.

- Wrong way: hook to fang. Its pale cap catches the eye. From the hook it is too steep; the way there is a last ride down from the tip.
- Short cut: step, gleam, hook. Only a player who sweeps the light over the face finds it.
- A straight rope from hook to tip is too steep, by the numbers and not by the rock.

## Beats
The film's bot, careful: 63 s by hand, 49 s by gaze, and 12 to 13 s of only watching during the last ride. Flags 3 and 5 are new; the beats below are the sketch's.

| s | What happens | Hands / eyes | |
|---|---|---|---|
| 0 | Dark. The light follows the look. Eyes blink. | look around | first striking thing |
| 6 | Fitz raises his lantern. | string camp to porch; look back at them | |
| 14 | Look at the porch too long: all six are statues. | look back | joke |
| 22 | Flag 1. It lights one small circle for good. | sweep the face | |
| 28 | Search the black rock. Ledges appear as the light crosses them. A tiny glint at gleam. | look, then pinch | discovery |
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
`lantern` at `fang`, still lit.
Diary: "His lantern, still lit. He is out there in the dark."

## For the programmer
- Ropes can be tied to a ledge in the dark (provisional). A ledge brightens as the light nears.
- Riders on a zip do not freeze (provisional). A climber on the palm does not either.
- The flag planted keeps a small fixed pool of light, so the party is never lost (provisional).
- Light radius about 9 cm on the mountain (provisional).
