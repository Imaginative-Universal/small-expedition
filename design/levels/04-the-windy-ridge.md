# 4. The Windy Ridge

Sky: Noon, pale and hard, with white wind streaks. Time: 100 s. Ideas: Wind, Zip, Palm allowed. Six flags.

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
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -35 | 14 | 18 | Rock | start |
| gap | 12 | 15 | 14 | Rock | flag 1, over the notch |
| shelter | -9 | 21 | 10 | Rock | the calm two-rope way (leg 1) |
| fang | 32 | 17 | 14 | Rock | first step up |
| notch | 11 | 35 | 2 | Rock | sheltered stop, leg 2 |
| saddle | -18 | 41 | 9 | Rock | flag 2 |
| crest | -35 | 54 | 13 | Rock | flag 3, launch of the ride |
| lee | 31 | 37 | 8 | Rock | flag 4, end of the ride |
| horn | 9 | 53 | 11 | Rock | the calm way, legs 5 and 6 |
| brow | -11 | 59 | 3 | Rock | flag 5 |
| summit | 38 | 54 | 16 | Rock | flag 6 |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | gap | 0.74 | camp, gap | 0.49 | one long rope, held; or two by the shelter |
| 2 | saddle | 0.94 | gap, fang, saddle | 0.77 | the second rope is long; or two by the notch |
| 3 | crest | 0.34 | saddle, crest | 0.22 | short and steep |
| 4 | lee | 0.81 | crest, lee | 0.73 | a ride over the whole ridge; or saddle to lee on foot, long, in the wind |
| 5 | brow | 0.55 | lee, brow | 0.49 | one long rope, held; or two by the horn |
| 6 | summit | 0.61 | brow, summit | 0.53 | the same choice, with less to spare |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-gap 0.49. gap-fang 0.30. fang-saddle 0.98. saddle-crest 0.92. crest-lee zip, falls 17 over 66. lee-brow 0.94. brow-summit 0.61. gap-saddle 1.16 (too steep to walk). gap-notch 1.78 (too steep to walk). saddle-brow 2.04 (too steep to walk). lee-summit 1.71 (too steep to walk). also in leg 1: camp-shelter-gap, 0.51 m. also in leg 2: gap-fang-notch-saddle, 0.81 m. also in leg 5: lee-horn-brow, 0.50 m. also in leg 6: brow-horn-summit, 0.52 m.

- The choice of every leg but the third: one long rope that must be held in the gust, or two short ones the wind cannot take, for about the same rope (shelter, notch, horn). In leg 4: the ride, or a long walk in the wind.
- The horn is no trap any more. Standing far enough forward to cost too much, it hid the gap from the player.

## Beats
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
Diary: "His rope, cut. Something has gone wrong. Nobody said so."
