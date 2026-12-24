# /setup-engine — PicoSpatial

> Part of `/setup-engine`. `SKILL.md` names when to read this file. It replaces
> Sections 2 to 9 for a Kotlin game on the PICO Spatial SDK.

The Gradle project already exists (`make_game.py` made it), so nothing is
scaffolded here. This step only records what the repo already says. Do not run
Gradle, adb or the emulator, and do not search the web for a version: the version
is the one in the Gradle files.

**P1. Read the versions.** In `gradle/libs.versions.toml` read `spatialBom` (the
Spatial SDK), `kotlin` and `agp`. If the file or the key is missing, say
`NOT DETERMINED — <what was missing>` and leave `engine.version` as it is. Never
fill it from memory.

**P2. Write `project.yaml`.** The write follows `modes.automation` like any other.

```yaml
engine:
  name: PicoSpatial          # the capitals matter: any other spelling reads as unset
  version: "<spatialBom>"
  language: Kotlin
specialists:
  code: pico-spatial-specialist
  shader: pico-spatial-specialist
  ui: pico-spatial-specialist
  additional: []
```

Leave `commands.*` as they are if they are set. If they are not, copy the
PicoSpatial row of `.claude/engines/engines.tsv`.

**P3. Pin the reference.** In `docs/engine-reference/picospatial/VERSION.md` set
the Engine Version row to the same number, the Installed at pin time row to
`<spatialBom> (gradle/libs.versions.toml)`, and the date.

**P4. Check the import.** `CLAUDE.md` must import
`@docs/engine-reference/picospatial/VERSION.md`. Add the line if it is missing.

**P5. Verify.** Run `bash .claude/scripts/project-coherence.sh` and show its
output. Then go to Section 12.

`/test-setup` on PicoSpatial writes a README in `app/src/test/`, the evidence folder
and the smoke list, and no CI workflow.
