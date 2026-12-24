# 5. The Night Climb

Sky: Night. The mountain is deep ink blue by paint; lit things are full colour. The real room is not darkened. Time: 100 s. Ideas: Night, Zip, Palm allowed. Three flags.

## The one idea
**They only walk where there is light, and your eyes carry the light.**

First 20 seconds: the sun is gone. A round pool of light lies wherever the player looks. Six pairs of eyes blink in the dark beside it. Look at them: there they are, and Fitz waves his brass lantern. String a rope. Look away halfway: they stop like statues, Dot on one foot. Look back: she finishes the step.

## Silhouette and peaks
One crooked horn that hooks over to the left.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| base | -8, 40, -10 | -6, -8 | 32 |
| hook | -4, 68, -6 | 14, -10 | 20 |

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
| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -30 | 8 | 20 | Rock | start, tent lamp |
| porch | 0 | 18 | 22 | Rock | flag 1 |
| step | 28 | 30 | 14 | Rock | way up on the right |
| hollow | -2 | 40 | 0 | Rock | hidden far back; the long way |
| gleam | 8 | 38 | 20 | Rock | **short cut**, one small glint |
| hook | 22 | 50 | 8 | Rock | flag 2 |
| fang | 34 | 62 | 20 | Rock | wrong way, pale, looks like the summit |
| well | -18 | 30 | 22 | Rock | bottom of the dark zip |
| chin | -36 | 46 | 12 | Rock | climb back up |
| tip | -14 | 64 | 6 | Rock | flag 3 |

## Legs
| Leg | goal | coil (m) | way | rope used | slack |
|---|---|---|---|---|---|
| 1 | porch | 0.50 | camp, porch | 0.32 | 0.18 |
| 2 | hook | 1.15 | porch, step, hollow, hook | 0.95 (short cut 0.77) | 0.20 |
| 3 | tip | 1.10 | hook, well, chin, tip | 1.05 (first is zip) | 0.05 |

Checks: camp-porch 0.63. porch-step 0.70. step-hollow 0.64. hollow-hook 0.65. step-gleam 0.59. gleam-hook 0.84. hook-well zip. well-chin 0.98. chin-tip 1.02.

- Wrong way: hook to fang. Its pale cap catches the eye. From there the summit costs too much rope.
- Short cut: step, gleam, hook. Only a player who sweeps the light over the face finds it.
- The hook's overhang must block a straight rope from hook to tip. If the rock cannot do this, leave it as a second short cut.

## Beats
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
`lantern` at `tip`, still lit.
Diary: "Hob's lantern, still lit. He is climbing without it."

## For the programmer
- Ropes can be tied to a ledge in the dark (provisional). A ledge brightens as the light nears.
- Riders on a zip do not freeze (provisional). A climber on the palm does not either.
- The flag planted keeps a small fixed pool of light, so the party is never lost (provisional).
- Light radius about 9 cm on the mountain (provisional).
