# ADR-0001: Simulation in plain Kotlin with an event list

## Status
Accepted

(Accepted by the technical-director, 2026-12-24.)

## Date
2026-12-24

## Last Verified
2026-12-24

## Decision Makers
Lead, pico-spatial-specialist (SDK facts), technical-director (design review)

## Summary
The rules (ropes, party, gusts, daylight) are hard to check by eye on an emulator that shares one PC. They live in a package with no SDK import, step by elapsed time, and tell the rest what happened through a drained event list.

## Engine Compatibility
| Field | Value |
|---|---|
| **Engine** | PicoSpatial 6.2.8 |
| **Domain** | Core |
| **Layer** | Foundation |
| **Knowledge Risk** | LOW |
| **References Consulted** | `docs/architecture/sdk-facts.md`, `D:/Source/Repos/studio-experiment/capability-sheet.md` |
| **Post-Cutoff APIs Used** | Only those cited in `sdk-facts.md` |
| **Verification Required** | None |

## ADR Dependencies
| Field | Value |
|---|---|
| **Depends On** | None |

## Context
One emulator run costs two to five minutes and a shared lock; a JVM test costs seconds. The view, the sound and the autoplay all need the same facts.

## Decision
Package `sim` imports only the Kotlin standard library. It has its own `P3` vector, because the SDK's `Vector3` ties tests to the SDK. `Expedition` is the single owner of run state; `step(dt)` advances it; events are drained once a frame by the chapter. What others may read is the `Run` interface in `sim/Api.kt`, written first and then frozen (architecture.md, The contract).

### Implementation Guidelines
- `sim` must never import `com.pico`, `android` or `kit`.
- Every number a designer may tune must be in `Tuning`.
- Time must come only from `dt`; randomness only from the seed.
- Views and sound must never change sim state.
- `sim` must own every timer in the rules, including the 0.5 s tracking-loss grace: callers pass `at = null`, never a decision.
- `sim` must not call `android.util.Log`: it throws in JVM tests.
- Tests use JUnit 4 (`org.junit.Assert`) only; `kotlin.test` is not on the classpath.
- Unit tests go in `app/src/test/java/com/jamesashley/expedition/sim/`.

## Alternatives Considered
- *Entity components and SDK systems*: idiomatic, but untestable off the device. Rejected.
- *Callbacks into the view*: order bugs and hidden coupling. Rejected.

## Consequences
Good: tests in seconds, autoplay can read state. Bad: a small conversion between `P3` and `Vector3` at the border.

## GDD Requirements Addressed
All of `rope-and-party.md`; acceptance criterion 9.
