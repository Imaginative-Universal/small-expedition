# 7. The Heavy Load

Sky: Dusk. Time: 90 s. Ideas: Haul, Palm and Zip allowed. Five flags. `haul`: top = lip, bottom = camp, weight 1.

## The one idea
**Haul the stove up, hand over hand. Let go and it slips.**

First 20 seconds: six try to lift a stove twice their size. It does not move. A basket sits under it, a rope goes up through a pulley and hangs down at the front with a red handle. Pull the handle down. The basket rises a notch, clunk. Let go and it creeps back to the notch.

## Silhouette and peaks
A sheer square tower with a low apron at its feet.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| tower | -8, 68, -10 | -8, -8 | 24 |
| apron | 22, 30, -6 | 20, -4 | 24 |

```
 y
 64 |                [crown F2]
 50 |  ~window~
 48 |                                   (gallery)
 46 |                       (knob)
 32 |           [lip F1]
 20 |                       (stair)
  6 | (camp)                                    ~ = snow, no tie
    +------------------------------------------------ x
     -32 -30    -10  -8    6                26
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -30 | 7 | 18 | Rock | start, stove and basket |
| stair | 6 | 20 | 22 | Rock | flag 1 |
| lip | -12 | 31 | 12 | Rock | flag 2, basket arrives |
| knob | 6 | 48 | 19 | Rock | **short cut** |
| gallery | 26 | 48 | 18 | Rock | the wide way up |
| window | -32 | 50 | 16 | Snow | wrong way |
| crown | -8 | 59 | 4 | Rock | flag 3 |
| hearth | 35 | 26 | 17 | Rock | flag 4, end of the ride |
| den | 15 | 34 | 4 | Rock | flag 5, Hob's fire |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | stair | 0.60 | camp, stair | 0.39 |  |
| 2 | lip | 0.45 | stair, lip | 0.23 | and the basket |
| 3 | crown | 0.94 | lip, gallery, crown | 0.82 | short cut by knob 0.49 |
| 4 | hearth | 0.75 | crown, hearth | 0.57 | zip |
| 5 | den | 0.31 | hearth, den | 0.25 | strung while the last still ride |

Flag 2 counts only when the party **and** the basket are up (provisional).

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-stair 0.72. stair-lip 0.74. lip-gallery 0.83. gallery-crown 0.67. crown-hearth zip, falls 33 over 45. hearth-den 0.57. lip-crown 3.22 (red). camp-lip 1.45 (too steep to walk). also in leg 3: lip-knob-crown, 0.49 m.

- Wrong way: the window. A soft white ledge, high on the left, looks like a step. It is snow. The rope will not tie and springs back.
- Short cut: lip, knob, crown. Small ledge, two short ropes, nearly half the rope saved.

## Beats
The film's bot, careful: 50 s by hand, 41 s by gaze. Flags 1, 4 and 5 are new; the beats below are the sketch's, and the ride down is part of the way now. Still short: a second load needs a second `Haul` in `Level`.

| s | What happens | Hands | |
|---|---|---|---|
| 0 | Five push the stove. Fitz sits on it. | watch | joke |
| 6 | The red handle swings. | **pull down, stroke 1** | |
| 12 | Clunk. Let go: it slips. All six gasp. | other hand takes it | tension |
| 18 | String camp to stair while the basket rests on its notch. | one rope | |
| 25 | String stair to lip. | one rope | |
| 30 | Climbers lean over the lip and cheer each stroke. | strokes 3 to 6 | rhythm |
| 45 | Basket tips over the lip. The stove lands. Flag 1. | - | payoff |
| 50 | Evan lights it. Six warm their mittens. | greet one | rest, short |
| 56 | Leg 2. Try the window, or find the knob. | string | |
| 76 | Flag 2. A fire ring, still warm. | - | |
| 84 | Optional: zip from crown down to the stair for fun, one free rope (provisional). | string, catch | |

## Gaze and pinch only
Look at the handle, pinch, drag down, open. Repeat. One stroke is about 10 cm of drag; six strokes lift it (provisional). Slip back is slow: 3 s per notch.

## The find
`campfire` at `den`, still warm, with a small kettle.
Diary: "A fire, still warm. He is close. Bram filled the kettle."
