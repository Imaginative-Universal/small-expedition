# /story-done at `modes.automation: autonomous`

Read only when the `automation` line reads `autonomous`. Nobody is there to answer, so
every ask in `SKILL.md` is settled here, by evidence. Every check in Phases 1 to 6 still
runs. Never write that a person said, approved or played something.

**Log** each choice below with
`bash .claude/hooks/yaml-helper.sh log_decision "story-done" "<decision point>" "<options>" "<chosen>" "<reason>" "<category>"`.

## Which story

The path given, else the checkpoint's Current task, else the first `In Review`, else the
first `In Progress` story. None: report it and stop.

## Phase 3: criteria that would be asked

Settle each from what you opened, never from reading the code:

- **COVERED:** a test you know passed (its `picospatial:pass` or the runner's result from
  this story's `/dev-story` run); a retained picture you opened that shows it; a log line
  or autoplay step in the retained log that shows it happened. Name which.
- **DEFERRED — pending owner headset review:** feel, comfort, real hands, passthrough,
  scale, frame rate on the headset. It does not block.
- **UNTESTED:** none of those covers it. It is not DEFERRED because checking it is work:
  the Phase 1 table decides whether it blocks.

## Phase 4: the visual sign-off

A Visual/Feel story still needs its picture in `production/qa/evidence/[story-slug]/`.
Someone must **look at it now**: you, or `art-director` (look) or `qa-lead` (criteria)
through `Agent`. Give an agent the picture paths and the criteria, not your opinion. Then
write `production/qa/evidence/[story-slug]-evidence.md`:

```markdown
# Evidence: [story title]

**Pictures**: [paths]
**Looked at by**: [lead session | art-director agent | qa-lead agent], [date]
**What it shows**: [what was seen, criterion by criterion, in plain words]
**What it does not show**: [each criterion no picture covers]

## Sign-Off
| Role | Name | Date | Signature |
|------|------|------|-----------|
| Agent review | [who looked] | [date] | [x] Reviewed |
| Owner | | | Deferred — pending owner headset review |
```

That record stands in for the `[x] Approved` rows, and `pending owner headset review` does
not block. Never tick an approval for the owner. No picture, or a picture that contradicts
a criterion: BLOCKED, as in any mode.

## Phase 5: own calls

List them as in any mode. Keep each one that fits the brief and the design, log it, and
record it as `kept by the lead, pending owner headset review`. One that contradicts them is
a BLOCKING item. `NOT ASSESSED — no changed files to read` stays NOT ASSESSED.

## Phase 6: review

- `skill-gates=skip`: do not ask whether `/code-review` ran. Look for its report or its
  result in this session. Found: Reviewed by is `/code-review ([its verdict])`. Not
  found: `self, no independent review`.
- LP-CODE-REVIEW returned CONCERNS: a finding that breaks a criterion, the GDD or an ADR
  is BLOCKING; log the rest as accepted, advisory.

## Phase 7: close or leave open

- **COMPLETE or COMPLETE WITH NOTES:** close it and log the decision. Advisory deviations
  also go in the tech-debt register. The run evidence must be on disk and have been opened
  in this run; if not, the verdict was not COMPLETE.
- **BLOCKED or NOT ASSESSED:** never close it, and do not ask. Leave the status, write the
  fix in the checkpoint, and log it. The next step is `/dev-story [path]` with that fix.
  After a third failed close of the same story, set it aside: add the reason under
  `**Open questions:**` in the checkpoint and go on to a story that does not depend on it.
- **Commit:** when the user's instructions for this session or `AGENTS.md` say to commit as
  you go, commit the story's files as step 7 of the close gives it. Otherwise do not
  commit: say `Commit: not made — no instruction to commit`. Never push.

## Phase 8

Name the next story and start it with the Skill tool, or, at the end of the sprint or the
slice, start the close-out sequence. `/gate-check` is the last step.
