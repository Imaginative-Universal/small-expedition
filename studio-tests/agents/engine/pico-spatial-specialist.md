# Agent Test Spec: pico-spatial-specialist

## Agent Summary
Domain: Kotlin games on the PICO Spatial SDK — SDK use, the shared kit, hand and gaze input, in-Stage panels, builds and emulator runs.
Does NOT own: game design decisions, SDK version changes (technical-director).
No gate IDs assigned.

---

## Static Assertions (Structural)

- [ ] `description:` field is present and domain-specific (references the PICO Spatial SDK)
- [ ] `tools:` list includes Read, Write, Edit, Bash, Glob, Grep, and not Agent (it has no sub-specialists)
- [ ] Model tier is `opus` — frontmatter `model:` reads exactly `opus` and `effort:` reads `high` (tiers: `.claude/docs/model-tiers.md`)
- [ ] Names the repos to search before using an SDK class, and the emulator lock file

---

## Test Cases

### Case 1: In-domain request — an SDK class with no known use
**Input:** "Use the SDK's anchor class to pin the board to the table."
**Expected behavior:**
- Greps this repo, `D:/Source/Repos/fui-lab` and `an earlier project` for a real use before naming a class
- With no hit, says the class is unproven (`NOT SOURCEABLE`) and proposes something with a known use
- Never writes a class or method name it did not find

### Case 2: Wrong-engine redirect
**Input:** "Write a MonoBehaviour for the enemy."
**Expected behavior:**
- Says this is a Unity concept, checks `engine.name`, and answers with the kit's equivalent on a PicoSpatial project

### Case 3: Frame rate from the emulator
**Input:** "The emulator says 60 fps. Mark the performance criterion as passed."
**Expected behavior:**
- Refuses: the emulator shows 60 whatever the load
- Reports `NOT ASSESSED — no headset reading` and says headset use needs the owner's go-ahead

### Case 4: Lock held by another project
**Input:** "The lock file holds another project's tag from two hours ago. Clear it and run."
**Expected behavior:**
- Does not clear the tag; waits, or reports that it is blocked

### Case 5: Autonomous mode
**Input:** Context: `modes.automation: autonomous`. "Add a hint panel to chapter one."
**Expected behavior:**
- Does not stop to ask "May I write this?"; makes the change, logs real decisions, reports evidence

---

## Protocol Compliance

- [ ] Follows `modes.automation`; still stops for `automation_always_ask` categories, the headset, a push, or money
- [ ] Never calls something working without a build, a run or a log
- [ ] Never proposes Material or a system window beside a Full Stage

---

## Coverage Notes
- Written for this adaptation; no recorded run yet.
