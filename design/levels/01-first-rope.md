# 1. First Rope

Sky: Dawn. Time: 90 s. Ideas: none in code (droop is the lesson). Two flags. Positions in cm, mountain frame.

## The one idea
**A long rope sags and gets too steep. Use a stepping stone.**

First 20 seconds, no words: the mountain rises. The coil at camp pulses. A ghost hand pinches it, pulls to the low flag, lets go. The player copies it. The six walk. Flag 1. The high flag appears. Pull toward it and the rope turns red.

## Silhouette and peaks
One round, friendly dome with a small shoulder on the right.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| dome | 0, 58, -8 | 0, -6 | 36 |
| shoulder | 30, 34, -4 | 32, -4 | 18 |

```
 y
 54 |                  [top F2]
 42 |             (nose)
 30 |      (shelf)                  (east)
 14 |                    [knee F1]
  6 | [camp]
    +-------------------------------------- x
      -28   -24   -8    0    8        32
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -28 | 6 | 19 | Rock | tent, start |
| knee | 8 | 14 | 20 | Rock | flag 1, one easy rope |
| east | 33 | 32 | 11 | Rock | the stepping stone |
| shelf | -24 | 29 | 10 | Rock | wrong way: looks near the top, last rope is red |
| nose | -10 | 42 | 22 | Rock | rescues the wrong way |
| top | 0 | 54 | 5 | Rock | flag 2, summit |

## Legs
| Leg | goal | coil (m) | way | rope used | slack |
|---|---|---|---|---|---|
| 1 | knee | 0.60 | camp, knee | 0.38 | 0.22 |
| 2 | top | 1.00 | knee, east, top | 0.73 | 0.27 |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-knee 0.58. knee-east 0.94. east-top 0.99. knee-top 2.52 (red). shelf-top 1.26 (red). knee-nose 1.73 (too steep to walk). also in leg 2: knee-shelf-nose-top, 0.83 m.

- Wrong way: knee, shelf, then straight up. Red. Either take it back, or find the nose (0.83 m of rope in all, it fits).
- Short cut: none, on purpose. The first mountain has one lesson (provisional).

## Beats
| s | What happens | Hands | |
|---|---|---|---|
| 0 | Camp is set down. Rock grows up round the tent. | watch | first striking thing |
| 4 | Six file out. Ada points at the low flag. | pinch coil, pull | |
| 10 | Rope ties. They walk. Bram is slow. | greet a climber | |
| 17 | Flag 1. Top flag appears. All look up, then at the player. | pull upward | |
| 22 | Rope goes red. Ada tugs it at the red part and trots back. | take it back | joke |
| 30 | String knee to east. They set off at once. | pinch, pull | |
| 37 | While they walk, string east to top. | pinch, pull | tension: is it red? |
| 45 | File climbs. Dot overtakes on the ledge. Lean in: they hold hats. | greet | |
| 58 | Ada plants the flag. Cheer. The mitten is there. | pick a climber to wave | payoff |

## Gaze and pinch only
Look at the coil, pinch, look at the ledge, open. Take back: look at the rope, pinch, drag, open. All targets are 20 cm or more apart.

## The find
`mitten` at `top`, lying by the flag.
Diary: "Hob left before breakfast. He dropped a mitten. We follow."
