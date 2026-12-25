# 3. A Helping Hand

Sky: Dusk (warm gold light, so the hand and the six glow by colour, not by light effects). Time: 90 s. Ideas: Palm, Zip allowed. Three flags.

## The one idea
**Your open palm is a ledge.**

First 20 seconds: the next flag is across open air. The coil is a frayed stub, and no rope could span the gap. Bram holds the stub up. All six look at the player's hands. A ghost palm shows the ride.

## Silhouette and peaks
Three thin separate spires with sky between them.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| left spire | -29, 70, -6 | -29, -4 | 24 |
| right spire | 24, 64, -8 | 25, -6 | 20 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -31 | 12 | 20 | Rock | start, on the left spire |
| turret | 14 | 16 | 21 | Rock | flag 1, first ride, over open air |
| knob | 36 | 28 | 12 | Rock | one rope, before the lift |
| crown | 22 | 51 | 11 | Rock | flag 2, too high for any rope |
| bell | -25 | 55 | 12 | Rock | flag 3, across the sky, the highest |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | turret | 0.05 | camp, turret | 0.00 | by hand: the coil is a stub and there is nothing between |
| 2 | crown | 0.40 | turret, knob, crown | 0.27 | a rope to the knob; from there too steep for any rope |
| 3 | bell | 0.25 | crown, bell | 0.00 | by hand |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): turret-knob 0.74. knob-crown 1.78 (too steep to walk). turret-crown 2.86 (too steep to walk).

- The rides are the only way where they are asked for: over open air with a stub of rope, straight up from the knob, and across the sky.

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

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
Diary: "His other mitten. His hands will be freezing. We should hurry."

## For the programmer
- Terrain: nothing but air between the camp and the turret, so that the gap is seen as one no rope can span.
- The dead-end check must count the palm as a way, or it will flag legs 1 and 3.
- Keep the peaks thin so there is no bare rock between spires for pegs or short ropes.
