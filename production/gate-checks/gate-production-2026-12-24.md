# Gate Check: Pre-Production → Production

**Date**: 2026-12-24
**Checked by**: gate-check skill (review mode lean, workflow standard, automation autonomous)
**What was checked**: the first playable slice, app code 81132bc
**Stage before and after**: Concept. This gate changes no stage.

## Verdict: FAIL

The slice runs from start to end on the emulator. The project is not ready for Production, because nothing is planned
after the slice, and no person has played it.

## Required Artifacts: 4 of 6 met

Required at workflow `standard`:

- [x] The MVP system design: `design/gdd/rope-and-party.md`, all 8 sections. The other MVP systems have no document of
  their own: the kickoff asked for one, for the core system; two have their contract in it.
- [x] `docs/architecture/architecture.md`
- [x] At least 3 ADRs: 4
- [x] The ADRs are Accepted: 4 of 4
- [ ] **First sprint plan in `production/sprints/`: MISSING**
- [ ] **Epics for the Foundation and Core layers: MISSING.** There is one epic, `rope-and-party`, in the Feature layer.
  Its stories 001 and 003 hold the Core work of the slice; the Foundation is the kit, which has no epic.

Recommended at this tier, all missing: control manifest, art bible, UX specs, HUD document, entity inventory, slice
report (`prototypes/`), playtest report.

## Quality Checks

- [x] The full core loop runs: title, three flags, wind, result, Restart. Runs r11-full, r11-wind, r11-wide, r11-dusk and
  r11-lean, every autoplay step of each script reached, 0 stuck, 0 crashes (`production/experiment-log.md`, 08:33-08:46)
- [x] Unit tests: 124 run, 0 failed, 0 skipped (08:24)
- [x] Nine stories closed, each naming its requirement and its ADR, each with pictures and log in `production/qa/evidence/`
- [x] All ADRs carry Engine Compatibility (6.2.8) and ADR Dependencies
- [x] `architecture.md` lists no open question
- [ ] `architecture.md`'s limit "0 gaps over 100 ms after the first 15 s": NOT MET on the emulator. Largest gap in each
  final run 321 to 506 ms (TD-011)
- [ ] Sprint plan names real stories: no plan
- [?] Frame rate 72: NOT ASSESSED. Only the headset can show it; the upload call alone takes 10 to 12 ms a frame on the
  emulator, against 13.9 ms for a whole frame (TD-012)
- [?] The core loop is fun: MANUAL CHECK NEEDED, pending owner headset review
- [?] A person plays it without help: MANUAL CHECK NEEDED, pending owner headset review
- [?] It explains itself within 2 minutes: MANUAL CHECK NEEDED, pending owner headset review
- [?] The rope feels good in the hand: MANUAL CHECK NEEDED, pending owner headset review
- [?] A player describes the intended fantasy unprompted: MANUAL CHECK NEEDED, pending owner headset review

The slice's validation block did not run, because nobody has played it. Its items are not assessed; they are not "no".

## Director Panel

Two of four directors were asked, as the workflow tier sets. **Not asked: creative-director and art-director.**

- **producer: NOT READY.** No sprint plan; after the slice there is one line in the systems index (zip lines, rope reuse,
  night camps, daily seeds). Everything open waits for one headset session. A placeholder plan would be worse than none.
- **technical-director: CONCERNS.** The architecture holds in the build. Open: the upload stalls and the steady upload
  cost, meshes that leak at each Restart (TD-002), leaving the app does not pause the game (TD-001), and real surfaces,
  which no run has ever used (TD-006).

Both looked at app code 269e45f or earlier. Two fixes came later (9446bfc and 81132bc); neither touches their findings.

## Blockers

1. **No sprint plan.** It depends on the owner's choice: stop at the slice, polish it, or extend it. Then `/sprint-plan`.
2. **No Foundation or Core epic.** If the game goes on: `/create-epics layer: foundation` and `/create-epics layer: core`.
   If it stops at the slice, this one falls away.
3. **NOT ASSESSED: nobody has played it, and nothing has run on the headset.** Fun, comfort, frame rate, hands, eyes,
   sound and real surfaces are all unknown.

## Recommendations

1. One headset session first, in this order: frame rate, upload time and stalls (`tools/emu/headset_perf.sh`); anchors on
   real surfaces; a real pinch, tracking loss, gaze, a rescue by hand; leaving the app and coming back; memory over 20
   Restarts; whether figures 3 cm tall can be told apart. Listen to the sounds in the same session.
2. Write it up with `/playtest-report`.
3. Then the owner decides: stop, polish or extend.
4. Fix TD-001 and TD-002 before anyone plays for long.

## Chain-of-Verification

1. *Are hard blockers kept apart from recommendations?* [TOOL ACTION: listed the folders again] `production/sprints` does
   not exist, and it is required at this tier. The control manifest, art bible and UX folder do not exist either, but they
   are only recommended at `standard`.
2. *Was any pass too lenient?* [TOOL ACTION: re-read `production/epics/index.md`] Yes. The epics item was first counted as
   met; the one epic is in the Feature layer. Moved to missing.
3. *Is a blocker missing?* [TOOL ACTION: compared the final logs with `architecture.md`] Its limit on frame gaps is not met.
   It is a target set by the lead, not a gate requirement, so it stays under the quality checks and TD-011.
4. *What is the shortest way to a pass?* A headset session with a playtest report; the owner's decision; a sprint plan
   with the missing epics. In that order.
5. *Does the failure point to a deeper design problem?* Not known. Nothing found so far says so, but the question that would
   show it, whether pulling a rope to a small party is fun, has not been put to a player.

Chain-of-Verification: 5 questions checked. Verdict unchanged (FAIL); one more unmet item found.
