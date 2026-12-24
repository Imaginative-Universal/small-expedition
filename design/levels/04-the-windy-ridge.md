# 4. The Windy Ridge

Sky: Noon, pale and hard, with white wind streaks. Time: 100 s. Ideas: Wind, Zip, Palm allowed. Three flags.

## The one idea
**Gusts come. Hold the rope. Pluck back whoever slips.**

First 20 seconds: the first flag is far across a notch, so the rope is long. As they cross, pennants stream, the rope pulses in the middle and Evan crouches. Pinch and hold: they walk on. Let it be: one slips and hangs kicking. Pinch him and lift.

Gusts run from the start of this level, not after flag 2 (provisional).

## Silhouette and peaks
A long knife ridge of leaning teeth, rising left to right.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| tooth 1 | -30, 23, -8 | -28, -6 | 15 |
| tooth 2 | -7, 51, -11 | -11, -9 | 17 |
| tooth 3 | 36, 65, -9 | 28, -7 | 22 |

```
 y
 64 |                                             [summit F3]
 54 |                              (horn)
 46 |            [saddle F2]
 40 |                             (notch)
 34 |                                             (fang)
 20 |              (shelter)
 16 |                               [gap F1]
 10 | [camp]
    +------------------------------------------------------ x
     -36         -14  -10          10  14        30  34
```

## Ledges
Final numbers, proven in the real rock 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -35 | 13 | 17 | Rock | start |
| gap | 12 | 16 | 15 | Rock | flag 1, over the notch |
| shelter | -9 | 21 | 10 | Rock | the calm two-rope way (leg 1) |
| fang | 33 | 33 | 9 | Rock | first step up |
| notch | 11 | 42 | 4 | Rock | sheltered stop, leg 2 |
| saddle | -16 | 50 | 10 | Rock | flag 2 |
| horn | 8 | 48 | 23 | Rock | tempting, in leg 3 |
| summit | 29 | 65 | 9 | Rock | flag 3 |

## Legs
| Leg | goal | coil (m) | way | rope used | wind |
|---|---|---|---|---|---|
| 1 | gap | 0.71 | camp, gap | 0.49 | one long rope, must be held |
| 2 | saddle | 0.96 | gap, fang, saddle | 0.81 | the second rope is long |
| 3 | summit | 0.53 | saddle, summit | 0.49 | one long rope, two gusts |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-gap 0.53. gap-fang 1.00. fang-saddle 0.84. saddle-summit 0.78. gap-saddle 1.48 (too steep to walk). gap-notch 2.46 (too steep to walk). also in leg 1: camp-shelter-gap, 0.51 m. also in leg 2: gap-fang-notch-saddle, 0.81 m. too dear in leg 3: saddle-horn-summit, 0.58 m.

- Wrong way: in leg 3, saddle to horn to summit looks safe (two short ropes) but needs 0.58. The coil has 0.53. It stops just short. Take it back.
- Short cut: none in rope. In leg 2 the notch costs the same as the one long rope, in two short ones the wind cannot take; in leg 1 the shelter does the same (0.51 m in all).

## Beats
| s | What happens | Hands | |
|---|---|---|---|
| 0 | Pennants flap. Dot's scarf stands straight out. | string camp to gap | |
| 8 | They start across. Warning: whistle, streaks from the left. | **pinch the rope and hold** | tension |
| 14 | Blow. Held: steady. Not held: the last one slips. | or pinch and lift | |
| 20 | Flag 1. Bram's pack was the sail all along; he shrugs. | - | joke |
| 26 | Saddle flag. | string gap to fang, then fang to saddle | |
| 40 | Gust from the right while they are on the long rope. | hold | |
| 52 | Flag 2. | string the last rope | |
| 62 | Gust. Held rope is calm. | hold | |
| 72 | Calm. Ada looks at the player and nods. | let go, rest hand | breath |
| 80 | Second gust, stronger, just as Cora reaches the middle. | **new pinch**; one pinch holds one gust | peak |
| 92 | Summit. Scarves all point the same way. Cut rope end flapping. | pinch it to wave | |

## Gaze and pinch only
Look at the rope and pinch and hold: it is steady. Look at a dangling climber, pinch, raise the hand a little. At most two hang at once.

## The find
`rope end` at `summit`, cut and frayed, flapping from a peg.
Diary: "Hob cut his rope here. He was in a hurry."
