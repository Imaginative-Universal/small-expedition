## Technical Debt Register

Last updated: 2026-12-24
Total items: 11 | Estimated total effort: 7 S, 4 M

| ID | Category | Description | Files | Effort | Impact | Priority | Status | Added | Sprint |
|----|----------|-------------|-------|--------|--------|----------|--------|-------|--------|
| TD-001 | Architecture | Leaving the app (Stage paused) does not open the menu: daylight and sound loops may run on. Settle: a headset check of what the SDK calls when the Stage loses focus. | TheGame.kt, kit/Host.kt | S | High | — | Open | 2026-12-24 | Backlog |
| TD-002 | Performance | Meshes of an ended climb are not closed; each Restart bakes about 30 new small ones. Settle: `MeshResource.close()` after the root is removed, tried over 20 Restarts. | view/ClimbView.kt | S | Med | — | Open | 2026-12-24 | Backlog |
| TD-003 | Performance | The kit copies the whole scan on the main thread, up to four times in the first seconds: one dropped frame each. | kit room code | M | Low | — | Open | 2026-12-24 | Backlog |
| TD-004 | Code Quality | `Boards` in play/Grabber.kt repeats panel positions of Host.kt and TheGame.kt: a moved panel can mean a missed press. | play/Grabber.kt, kit/Host.kt, TheGame.kt | S | Low | — | Open | 2026-12-24 | Backlog |
| TD-005 | Test | Autoplay's drawn hand vanished for about 40 s in runs r4-wide and r6-wide. Likely cause, not proven: uploaded in the same frame as the moving mesh. Players never see that hand. | view/ClimbView.kt, view/Mitts.kt | S | Low | — | Open | 2026-12-24 | Backlog |
| TD-006 | Test | No anchor has ever sat on a real surface in a running app: 0 of 2 at every flag on the emulator. Shown by unit tests only - from story-003-mountain.md | play/RoomSurfaces.kt, sim/Mountain.kt | S | High | — | Open | 2026-12-24 | Backlog |
| TD-007 | Test | Lifting a slipped climber with the hand, not by gaze, is shown on this code only by a unit test; every r7 rescue was by gaze - from story-006-wind.md | play/Autoplay.kt | S | Med | — | Open | 2026-12-24 | Backlog |
| TD-008 | Code Quality | In 8 of 60 random rooms a stone's drawn edge covers a boot of a hanging climber; head and waist are clear in all - from story-006-wind.md | sim/Party.kt | M | Low | — | Open | 2026-12-24 | Backlog |
| TD-009 | Architecture | Flag 3 can snap only to walls: a table top above the eye counts as an underside - from story-003-mountain.md | sim/Mountain.kt, play/RoomSurfaces.kt | S | Low | — | Open | 2026-12-24 | Backlog |
| TD-010 | Code Quality | The art-director's polish list still open: six tiny climbers at flag 3, ledge rims that hide feet, faint wind streaks on a pale wall, heavy peg, mixed button lettering, coil close to the Menu button, mustard sun, result panel at the left edge of the view - from stories 007 and 009 | view/, ui/Panels.kt | M | Med | — | Open | 2026-12-24 | Backlog |
| TD-011 | Performance | Single frame gaps in every emulator run, the largest in each 178 to 397 ms (runs r7 and r8), some of them about two minutes in. In r7-dusk Android compacted all memory in the same 10 s: a likely cause, not proven. Open: whether the headset has them too - from story-009-figures.md | view/ClimbView.kt | M | High | — | Open | 2026-12-24 | Backlog |
