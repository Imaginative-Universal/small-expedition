# 9. Free Climb

`Levels.free(seed, stage)`: id 0. Endless mountains. Same seed and stage give the same mountain.

## The run
- A run is a chain of mountains: stage 1, 2, 3 and on. Each has one to three flags.
- **Height** = the sum of the flag heights (above the foot) reached in the run.
- Each mountain has a daylight clock (`day`). Summit before dusk: the next mountain. Dusk first: the run ends. Nobody is hurt (provisional).
- The best height is kept and shown on the journal and the result card, with "mountains climbed". It survives leaving the app (provisional).

## Building one mountain
Do not scatter ledges at random. Chain tested pieces.

| Piece | Shape (rise, run in cm) | Idea |
|---|---|---|
| Hop | 8 to 16, 20 to 30 | none |
| Stepping stone | two hops; direct rope red | droop |
| Zip | drop 15 to 35, run 30 to 70 | Zip |
| Lift | rise 33 to 45, short coil | Palm |
| Long bridge | rise 0 to 10, run 46 to 55 | Wind |
| Dark search | a stepping stone set back at z -5 to 5 | Night |
| Ice stair | two or three ice hops, coil for one and a half | Ice |
| Hoist | haul, camp side to first flag | Haul |

Steps:
1. Start at camp on one side. Each piece goes toward the other side until x passes 25, then turns back. So the way winds.
2. Stay inside x -40 to 40, y 5 to 68, z -15 to 25. Ledges 20 cm apart. Palm, zip and bridge ends at z 10 or more.
3. Every leg: coil = sum of the way's ropes, times the slack below.
4. Add one decoy (snow ledge, or a high ledge whose last rope is red) and, from stage 3, one short cut that saves 0.15 m or more.
5. Prove it with the solver and bots. A mountain that fails is thrown out; try seed + 1000. After five tries use a hand-made expedition's layout, mirrored (provisional).

## Getting harder
| Stage | Ideas mixed | Flags | Coil slack | Other |
|---|---|---|---|---|
| 1 to 2 | one | 2 | 1.35 | no gusts unless the idea is Wind |
| 3 to 4 | two | 2 | 1.25 | gap between gusts 14 s |
| 5 to 7 | two | 3 | 1.18 | gap 12 s; ice 10 s |
| 8 and up | three | 3 | 1.10 | gap 10 s; ice 8 s; decoys 2 |

Never below slack 1.08, gust gap 10 s or ice 8 s. After stage 10 only the mix changes.

## Rules for mixing
- Never Ice with Haul in one leg.
- Night and Ice together only from stage 8.
- Palm lifts go in their own leg, with a coil too short for a peg.
- At most one Haul on a mountain.
- Each mountain shows its ideas on the card before it rises: small pictures, no words.
- No idea appears in Free Climb before the player has reached its expedition (provisional).

## Look
Sky by seed, in the order Dawn, Noon, Dusk, Night (only with Night), Storm (stage 8 up). Peaks: two or three, placed behind the ledges (z -14 to -6), tips just above the ledge they back.

## As built (`levels/Free.kt`)
- Tries again until the mountain stands before the same checker as the eight, rock included; after 60 tries expedition 1, 2, 4 or 7, mirrored. In 2,000 seeds that was never needed.
- One piece per leg: the haul first, the zip last. Decoys only where they fit. **Not built:** the short cut from stage 3.
- `day` is a slow reckoning of the climb times 1.5 (stages 1 to 2), 1.35 (3 to 4), 1.25 (5 to 7), 1.1 (8 up): the careful bot used at most 0.58 of it in 160 climbs.
- A `Level` cannot say the gap between gusts or how long ice holds: whoever starts the run must set those in `Tuning` by stage.
