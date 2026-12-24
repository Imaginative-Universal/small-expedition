# The full game: how it is cut up

Written by the lead, 2026-12-24 11:10. Short on purpose. It replaces the solver of rope-and-party.md rule 10 and changes the
rules listed below; the rest of rope-and-party.md still holds. Brief: design/full-game-brief.md.

## Decisions

1. **A mountain is designed, not solved.** Each expedition is a `Level` (sim/Level.kt) in the mountain's own frame. The player
   puts it down on a real surface; it is the same climb in every room. So "no dead ends" is proven once per level.
2. **The ledges are rock.** `terrain/` (plain Kotlin, no SDK) makes one solid shape from a level's peaks and ledges, a mesh of
   it, and answers "nearest rock", "rock along this look", "does this rope pass through rock".
3. **Rope ends go on rock, on a ledge, or on a real surface; never in the air.** Let go in the air: within 10 cm of any of
   these the end shifts there (ledge first), otherwise the rope recoils, free. A new hold in bare rock or on a real surface is
   a peg: it costs `pegCost` (a real surface: nothing) and makes a small ledge. Air pegs, floating stones and the table of
   rule 10 are gone.
4. **No dead ends.** After every change of ropes the simulation asks whether a goal can still be reached with the rope left and
   the ropes that can come back. If not: the rope to take back pulses at once, and comes off by itself after 8 s. A too-steep
   rope comes off by itself after a climber has tugged it. Bots prove it for every level.
5. **Drawing stays as in ADR-0003** (moving things in one vertex-coloured mesh a frame, scenery baked). Measured on the headset
   2026-12-24: 0.30 ms a frame for 150 to 195 KB (10 to 19 ms on the emulator, which is the emulator's own wait). Budget: up to
   600 KB a frame, 2 ms of our own time. Nothing glows; colours are opaque.
6. **Hands:** the pinch is read from the fingertips (kit Hands.kt, TipPinch), the SDK's pinch only when tips are missing, and
   the system's own look-and-pinch drag when no hand is seen for 3 s. All three reach the simulation as the same commands.

## The mountain's size

About 0.9 m wide, 0.7 m high, 0.5 m deep. Camp ledge near the foot at the front. Tops and ledges between 0.05 and 0.70 m above
the foot. Standing on a table 0.45 m below the eye, a flag at 0.55 m is 0.10 m above the eye. Everything a hand must reach is in
the front half. Climbers are 3 cm; a ledge holds six (12 x 8 cm).

## Lanes and files (nobody edits another lane's files; ask the lead)

| Lane | Owns |
|---|---|
| Rules | `sim/` except Level.kt and Api.kt (frozen; ask), `app/src/test/.../sim/` |
| Levels | `levels/` (package `com.jamesashley.expedition.levels`, plain Kotlin), `design/levels/`, tests in `app/src/test/.../levels/` |
| Terrain and look | `terrain/` (plain Kotlin), `view/`, `design/art-bible.md`, tests in `app/src/test/.../terrain/` |
| Room and hands | `play/RoomSurfaces.kt`, `play/CampPlacer.kt`, `play/Grabber.kt`, `play/Palms.kt`, `kit/` |
| Models | `art/` (Blender scripts, previews), `app/src/main/assets/models/` |
| Sound | `audio/`, `app/src/main/assets/audio/` |
| Lead | everything else: `TheGame.kt`, `play/Climb.kt`, `play/Autoplay.kt`, `ui/`, contracts, builds, emulator, commits |

### What the lanes hand each other (frozen signatures)

```kotlin
// levels/Levels.kt
object Levels { val all: List<Level>; fun of(id: Int): Level; fun free(seed: Int, stage: Int): Level }   // mountain frame
// terrain/Massif.kt: built once per level, in the mountain's frame (heavy: call it off the main thread)
class Massif(level: Level) {
    val mesh: RockMesh                                    // quads and triangles, normals, paint index, baked shade; the view uploads it once
    fun depth(p: P3): Float                               // metres to the rock, negative inside
    fun placed(stand: Stand, room: Surfaces): Surfaces    // rock and room together, in the root's frame; Spot.room tells them apart
}
// play/CampPlacer.kt: the folded tent in the hand; also used to pick the mountain up between expeditions
class CampPlacer(ctx: SceneContext, room: RoomSurfaces) {
    fun update(dt: Float)                                 // reads ctx's hands, eyes and drag itself
    val tent: P3; val held: Boolean                       // where the folded tent is now
    val offer: Stand?                                     // where the mountain would stand if let go now (the view draws its footprint)
    val placed: Stand?                                    // set once let go
    fun suggest(): Stand                                  // the best place without asking: for autoplay, Restart and impatient players
}
// play/Palms.kt: open flat hand from the skeleton, or the carved hand by gaze; feeds Hands.palm
```

`sim/`, `levels/` and `terrain/` import nothing from Android, the kit or the SDK, so `tools/studio/simtest.sh` tests them in
seconds without Gradle. Only the lead runs Gradle and the emulator unless a brief says otherwise. Nobody commits but the lead.

## New rules, one line each (the rules lane writes them out in design/gdd/full-game-rules.md as it builds them)

- **Zip** (2): a rope that ends lower than it starts by at least a fifth of its run is a zip line downhill at any steepness; uphill
  it is an ordinary rope. The last rider does not brake: they shoot past the end and hang in a slow arc for some seconds; a pinch or a palm catches them, else they land in snow and trot back.
- **Palm** (3): a flat, open, slow hand near a ledge is a ledge. They step on one by one, ride, and step off at any ledge it touches.
  A tilted or fast hand makes them sit and hold on; a hand that is lost sets them back on the last ledge. By gaze: look at a place, pinch, and the carved wooden hand goes there.
- **Wind** (4): as rope-and-party.md rule 11.
- **Night** (5): they walk only where the lantern shines; it follows the look line (head when no eyes). Out of the light they stop, never slip.
- **Ice** (6): an ice ledge groans, cracks, then falls some seconds after the first boot; its ropes come back to the coil; whoever stands there jumps to the nearest rope or tumbles home. Ropes behind the party can always be taken back.
- **Haul** (7): a rope through a pulley; pull down in strokes, hand over hand; let go and it slips back slowly to the last notch.
- Expedition 8 mixes them, with Hob as the seventh climber (id 6).

## Order

M1: Level 1 on a placed mountain with everything in Decisions. M2: levels 2 to 4 and the new figures. M3: 5 to 8, story, journal.
M4: Free Climb, music, settings, the rest of "Done means". Then the improvement cycle until 09:00.
