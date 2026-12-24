# 3. A Helping Hand

Sky: Dusk (warm gold light, so the hand and the six glow by colour, not by light effects). Time: 90 s. Ideas: Palm, Zip allowed. Three flags.

## The one idea
**Your open palm is a ledge.**

First 20 seconds: the party walks to the edge. The next flag is across open air. The coil is a frayed stub. Bram holds it up. All six look at the player's hands. Ada points at a hand, then at the gap. A carved ghost hand slides flat beside the ledge. When the player's hand comes near and flat, Ada puts one boot on it, tests it, and steps on. The rest follow one by one.

## Silhouette and peaks
Three thin separate spires with sky between them.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| left spire | -32, 47, 2 | -31, 3 | 13 |
| middle spire | 0, 20, 8 | 0, 6 | 11 |
| right spire | 22, 58, -5 | 23, -2 | 14 |

```
 y
 66 |                                 [crown F2]
 58 |     [bell F3]
 42 |              (bracket)
 30 |                                       (knob)
 18 |                      [turret F1]
 12 | [camp]
    +------------------------------------------------ x
     -32  -28     -14       2            16   30
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -32 | 12 | 20 | Rock | start, on the left spire |
| turret | 2 | 18 | 22 | Rock | flag 1, first ride |
| knob | 30 | 30 | 12 | Rock | one rope, before the lift |
| crown | 16 | 56 | 11 | Rock | flag 2, too high for any rope |
| bracket | -14 | 39 | 18 | Rock | wrong way, and a rest on the way over |
| bell | -31 | 50 | 22 | Rock | flag 3, across the sky, close to the player |

## Legs
| Leg | goal | coil (m) | way | why the hand is needed |
|---|---|---|---|---|
| 1 | turret | 0.05 | camp, turret | the coil cannot reach anything |
| 2 | crown | 0.40 | turret, knob, crown | rope to knob (0.32). Knob to crown rises 26 over 14: too steep for a rope. No rope left for a peg. |
| 3 | bell | 0.25 | crown, bell | 45 cm of air |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): turret-knob 0.70. turret-bracket 1.44 (red). knob-crown 1.99 (too steep to walk). turret-crown 2.31 (too steep to walk).

- Wrong way: turret to bracket. It looks like a stepping stone. The rope is red. It comes back.
- Short cut: skip the knob. Lift them from the turret straight to the crown on the palm (42 cm). One big brave ride.

## Beats
| s | What happens | Hands | |
|---|---|---|---|
| 0 | Six step out onto a spire top with nothing around it. Fitz sits down fast. | watch, try the coil | |
| 8 | Ada points at the player's hand. | hold it flat | |
| 12 | **First boot on the skin.** Ada looks up at the player. | hold still | the moment of the game |
| 15 | One by one. Cora waves. Dot bounces. Evan goes on hands and knees. Bram's pack makes him last. | move slowly | |
| 22 | Ride over the gap. Tilt the hand and all six sit and grab. | keep flat | joke, tension |
| 27 | Step off. Flag 1. Evan kisses the rock. | - | |
| 30 | Crown flag, far above. | string turret to knob | |
| 40 | They arrive. They look up, then at the hand. | palm to the knob | |
| 45 | **The lift.** Up past the player's eyes. Fitz looks over the edge and sits. | raise slowly | wonder |
| 55 | Flag 2. Bell flag appears, close to the player. | palm to crown | |
| 62 | **The crossing**, at face height, near enough to see them blink. They pick a side and all lean to look down. Lean in: they hold their hats. | carry slowly | closest look in the game |
| 78 | Step off at the bell. Each turns and waves at the hand before leaving it. Cora pats it. | hold for the goodbye | |
| 84 | Flag 3. The second mitten. | - | |

If the hand moves fast, they sit and nothing worse happens. If the hand is lost, they go back to the last ledge.

## Gaze and pinch only
Look at a ledge and pinch: the carved wooden hand goes there. They step on. Look at the next ledge and pinch: it glides over, slowly. They step off. Same ride, same reactions.

## The find
`mitten` (the other one) at `bell`, caught on a spike of rock.
Diary: "His other mitten. His hands will be freezing. Best hurry."

## For the programmer
- The dead-end check must count the palm as a way, or it will flag legs 1 and 3.
- Keep the peaks thin so there is no bare rock between spires for pegs or short ropes.
