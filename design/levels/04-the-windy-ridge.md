# 4. The Windy Ridge

Sky: Noon, pale and hard, with white wind streaks. Time: 100 s. Ideas: Wind, Zip, Palm allowed. Four flags.

## The one idea
**Gusts come. Hold the rope. Pluck back whoever slips.**

First 20 seconds: one long, easy rope to the first flag, at the foot of the ridge. As they cross, everything bends one way, the rope pulses, and somebody crouches. Pinch and hold: they walk on. Let it be: one slips and hangs kicking.

Gusts run from the start of this level, not after flag 2 (provisional).

## Silhouette and peaks
A long knife ridge of leaning teeth, rising left to right.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| tooth behind the saddle | -21, 58, -11 | -21, -9 | 24 |
| the summit | 25, 72, -10 | 25, -8 | 26 |
| the middle of the crest | 4, 56, -11 | 4, -9 | 20 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -32 | 8 | 19 | Rock | start |
| gap | 14 | 15 | 20 | Rock | flag 1: one long easy rope, the first gust |
| fang | 30 | 30 | 10 | Rock | flag 2, short, out of the wind |
| saddle | -21 | 43 | 10 | Rock | flag 3: the long hold, back along the crest |
| summit | 24 | 55 | 7 | Rock | flag 4: the last gust, the pluck |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | gap | 0.62 | camp, gap | 0.48 | first gust, 10 to 14 s after the start |
| 2 | fang | 0.40 | gap, fang | 0.24 | calm |
| 3 | saddle | 0.78 | fang, saddle | 0.55 | the long hold |
| 4 | summit | 0.62 | saddle, summit | 0.48 | the pluck |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-gap 0.61. gap-fang 0.98. fang-saddle 0.76. saddle-summit 0.72. gap-saddle 1.13 (too steep to walk). fang-summit 3.79 (too steep to walk).

- Five ledges, four ropes, one way: the three long ones cross the ridge one above the other, so the way never crosses itself (`Check`, "cross in the picture"). The old page had eleven ledges, and three strangers could not read it.
- Every long rope is over 0.48 m: a gust takes whoever is on it unless it is held. Gust from the same side each time: asked of the rules lane (`Weather` turns the side round every time).

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

The film's bot, careful: 77 s by hand, 63 s by gaze. Flags 3 to 6 are new; the beats below are the sketch's, and its flag 3 is now flag 6.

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
Diary: "His rope, cut. Something is wrong. Nobody said it out loud."
