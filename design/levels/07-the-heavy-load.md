# 7. The Heavy Load

Sky: Dusk. Time: 90 s. Ideas: Haul, Palm and Zip allowed. Five flags. `haul`: top = lip, bottom = camp, weight 1.

## The one idea
**Haul the stove up, hand over hand. Let go and it slips.**

First 20 seconds: six try to lift a stove twice their size. It does not move. A basket sits under it, a rope goes up through a pulley and hangs down at the front with a red handle. Pull the handle down. The basket rises a notch, clunk. Let go and it creeps back to the notch.

## Silhouette and peaks
A sheer square tower with a low apron at its feet.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| tower | -8, 67, -10 | -8, -8 | 24 |
| apron | 22, 30, -6 | 20, -4 | 24 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -30 | 8 | 18 | Rock | start, stove and basket |
| stair | 7 | 16 | 22 | Rock | flag 1 |
| lip | -12 | 31 | 13 | Rock | flag 2, the basket arrives |
| knob | 2 | 45 | 16 | Rock | **short cut** |
| gallery | 36 | 46 | 12 | Rock | the wide way up |
| window | -32 | 50 | 16 | Snow | wrong way |
| crown | -7 | 59 | 3 | Rock | flag 5, the highest, Hob's fire |
| hearth | 27 | 19 | 17 | Rock | flag 3, end of the ride |
| den | 15 | 32 | 7 | Rock | flag 4 |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | stair | 0.59 | camp, stair | 0.39 |  |
| 2 | lip | 0.45 | stair, lip | 0.26 | and the basket |
| 3 | hearth | 0.66 | lip, hearth | 0.42 | zip |
| 4 | den | 0.36 | hearth, den | 0.20 | strung while the last still ride |
| 5 | crown | 0.80 | den, gallery, crown | 0.73 | short cut by the knob |

Flag 2 counts only when the party **and** the basket are up (provisional).

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-stair 0.59. stair-lip 0.92. lip-hearth zip, falls 12 over 39. hearth-den 0.99. den-gallery 0.86. gallery-crown 0.74. lip-crown 2.62 (red). camp-lip 1.42 (too steep to walk). den-crown 1.43 (too steep to walk). also in leg 5: den-knob-crown, 0.42 m.

- Wrong way: the window. A soft white ledge, high on the left, looks like a step. It is snow. The rope will not tie and springs back.
- Short cut in the last leg: den, knob, crown instead of round by the gallery. Small ledge, two short ropes.
- The order changed on 2026-12-24: the ride comes in the middle and the climb ends on the highest ledge, under the tower, where the party is seen whole.

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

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

## Gaze and pinch only
Look at the handle, pinch, drag down, open. Repeat. One stroke is about 10 cm of drag; six strokes lift it (provisional). Slip back is slow: 3 s per notch.

## The find
`campfire` at `crown`, still warm, with a small kettle.
Diary: "A fire, still warm. He is close. Bram filled the kettle."
