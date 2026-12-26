# Claude Code Game Studios -- Game Studio Agent Architecture

Indie game development managed through 28 coordinated Claude Code subagents.
Each agent owns a specific domain, enforcing separation of concerns and quality.

## Technology Stack

- **Engine**: PICO Spatial SDK (`engine.name: PicoSpatial`), version in `gradle/libs.versions.toml`
- **Language**: Kotlin
- **Version Control**: Git with trunk-based development
- **Build System**: Gradle wrapper, one build at a time (`commands.build` in `project.yaml`)
- **Asset Pipeline**: files in `app/src/main/assets/`; 3D models per `D:/Source/Repos/3D-ASSET-WORKFLOW.md`

> **Note**: `pico-spatial-specialist` is the one engine specialist. There are no Godot,
> Unity or Unreal agents here; examples for those engines in the docs do not apply.

## PICO game rules

- **`AGENTS.md` in the repo root wins.** `make_game.py` wrote it; it holds the game brief
  and this machine's rules. Read it first. Where it and this framework disagree, follow it.
- **`D:/Source/Repos/CLAUDE.md` applies too**: public SDK APIs only, SpatialUI and no
  Material, the emulator lock, one Gradle build at a time, no claim without evidence.
- **Design has a cap: 3 hours from the brief.** By then the design documents for the first
  playable slice are finished and building starts. Unfinished documents are cut, not
  extended. Write the start time in `production/session-state/active.md`.
- **Evidence goes in `production/qa/evidence/<story>/`**: pictures copied there from
  `shots/` and looked at. How: `.claude/docs/run-and-observe.md`, "PicoSpatial". The
  emulator shows 60 fps whatever the load, so frame rate counts only from the headset.
- **Always the owner's decision, in every automation mode:** using the headset,
  spending money or paid credits, deleting files. Pushing finished work to `origin main` is
  allowed (AGENTS.md, "Machine rules"). A refusal by `settings.json` or by the push check is
  the rule working: do not look for a way round. When nobody answers, put the question in
  `active.md`, leave that step undone and go on with other work.

## Project Structure

@.claude/docs/directory-structure.md

## Engine Version Reference

<!-- ENGINE-REFERENCE-IMPORT: the line under this comment is engine-specific,
     and there is none until an engine is set. /setup-engine, the grow's record
     step and /project-settings (engine.name) write
     @docs/engine-reference/<engine>/VERSION.md here for the chosen engine. Skills
     that need the pinned version read that file on demand either way. -->

@docs/engine-reference/picospatial/VERSION.md

## Technical Preferences

`project.yaml` at the repo root is the primary config store — engine, specialists,
naming, platform, performance, modes. Skills resolve it via `resolve_config`
(see `.claude/docs/config-resolution.md`).

`.claude/docs/technical-preferences.md` is the **legacy fallback**, read on demand
when a key is absent from `project.yaml`. It is not imported here: before
`/setup-engine` runs it is almost entirely `[TO BE CONFIGURED]` placeholders, and
after it runs `project.yaml` holds the real values.

## Coordination Rules

@.claude/docs/coordination-rules.md

## Collaboration Protocol

**This project sets `modes.automation: autonomous`** (`project.yaml`): agents decide, write
the files their task needs without asking, and log each decision in
`production/session-logs/decision-log.md`. The categories in
`modes.automation_always_ask` and the owner's decisions above still ask. Details:
`.claude/docs/automation-modes.md`.

In `collaborative` mode every task follows **Question -> Options -> Decision -> Draft ->
Approval**, and the first three rules below apply; the others always do:

- Agents MUST ask "May I write this to [filepath]?" before using Write/Edit tools
  (exempt: `active.md` appends, agent memory, a subagent's new file at the path
  its orchestrating skill named; see `.claude/rules/agent-memory.md`)
- Agents MUST show drafts or summaries before requesting approval
- Multi-file changes require explicit approval for the full changeset
- No commits without user instruction
- A skipped or dismissed question is not an answer: act on nothing, re-ask in
  plain text and wait
- Started outside this file's folder? Warn first: hooks, deny rules and the
  ask-first mode load only when Claude Code starts here

See `docs/COLLABORATIVE-DESIGN-PRINCIPLE.md` for full protocol and examples.

> **First session?** Say "make me a game" (`/prototype`), or run `/start` to begin
> the guided onboarding flow.

## Coding Standards

@.claude/docs/coding-standards.md

## Context Management

Read `.claude/docs/context-management.md` on demand — it is a reference, not
session context. Two of its conventions are load-bearing and cited by name
elsewhere in the repo, so they are restated here rather than lost:

- **`production/session-state/active.md` is the session checkpoint.** The file is
  the memory, not the conversation. Read it first after any compaction, crash, or
  `/clear`.
- **Helpers in `.claude/scripts/` emit observations, never verdicts.** A script
  that scores or judges will eventually contradict a mode or override it cannot
  see. (Cited by `artifact-check.sh` and `adr-dep-graph.sh`.)
