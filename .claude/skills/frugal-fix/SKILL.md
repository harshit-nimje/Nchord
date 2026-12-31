---
name: frugal-fix
description: Token-frugal, procedure-driven fixing for any repository. Use when asked to fix a bug, change behaviour, or add a feature in a codebase — especially on a limited budget, a large repo, or a free tier. Reads the least it can, gives each big change its own pass, and verifies before claiming anything is done.
---

# Frugal fix

A fix costs tokens in three places: reading, thinking and re-reading. This skill keeps all three small and still
lands the change.

**Core rule: read to decide, not to understand.** You do not need to know the repo; you need to know the ten lines
that decide the edit.

## 0. Orient for under 2k tokens

1. If `CLAUDE.md` exists at the repo root, read it — it is the map. Do not explore what it already answers.
2. Otherwise, build the map cheaply and offer to save it as `CLAUDE.md`:
   ```bash
   git ls-files | head -200            # shape of the tree
   git ls-files '*.kt' '*.ts' '*.py' | xargs wc -l | sort -rn | head -15   # where the weight is
   ```
   Record: language, build/test command (package.json scripts, Makefile, CI file), entry point, the 5 biggest files.
3. Find the project's own check command now (CI file beats memory): `gradle …`, `npm test`, `pytest`, `cargo test`.
   You will need it in step 5, and it decides what "done" means.

## 1. Locate, do not read

- `rg -n "symbol|error text"` (or `grep -rn`) → file and line. Never `cat` a file to "get familiar".
- Read a window, not a file: `sed -n '2440,2600p' file` or `read_file(offset, limit)`. ±60 lines around the hit.
- One search per fact. If a search answered it, do not search again for reassurance.
- Do not read: generated code, lockfiles, fonts, images, build output, vendored libraries, other tests unless the
  failing one is named.
- If the user gave a patch, error or file list, trust it and go straight to those lines.

## 2. Write the plan before editing

Five lines, in the reply or a scratch file:

```
Change:  <one sentence, what the user will see>
Files:   <path — what changes, one per line>
Steps:   <2-6 ordered edits>
Check:   <the command that proves it>
Risks:   <what could break elsewhere>
```

If the ask is ambiguous in a way that changes the result (scope, format, which of two readings), ask **now** — one
message, all questions — before reading further. Guessing costs a whole redo.

## 3. One big change per pass

A **big change** is any of: more than one file, more than ~50 changed lines, a data model / migration / settings key,
a new screen, or a public signature change. Big changes get their own pass:

- **One big change at a time.** Do not start a second one until the first is edited, verified and reported. Interleaving
  two changes doubles the context and hides which edit broke the build.
- **Isolate the pass.** A fresh session (`/clear`) per big change, carrying only the plan from step 2. The plan is
  ~10 lines; the investigation that produced it was thousands.
- **Full attention means full verification.** Every file in the plan is edited, then the check runs, then the report.
  No "I'll also tidy this nearby" — unrelated findings go in the report under *Not checked*, not into the diff.
- **Small changes** (one line, one file, obvious) skip the ceremony — just do them.

## 4. Edit surgically

- `patch` with an exact `old_string` copied from what you read; if it does not match, re-read that window, do not retry
  blind.
- Match the file's existing style: naming, imports, comment density. No reformatting, no renames, no drive-by fixes.
- If the same cause appears in several places (a renamed function, a missing import, a copied bug), fix **all** of them
  in the same pass — a second round trip costs more than the extra edits.
- When a change spans layers (UI → state → storage), walk the layers in order and list them in the plan; a missed
  layer is the usual cause of "it doesn't work".

## 5. Verify like the user will

- Run the project's own check (step 0.3), not a mental simulation.
- If it cannot run here, say so plainly under *Not checked* and give the exact command and what to look for.
- Check the edges of every condition you touched: 0, empty, the boundary, the largest value.
- After the **last** edit, run the check once more. Any change after a check, even one line, invalidates it.
- Never report "fixed" for something that did not run.

## 6. Report in six lines

```
Found:   the cause (one line; skip for a new build)
Changed: file:line — what changed, one per file
Checked: the command that ran and passed
Not checked: what could not run, and how the user can test it
```

Nothing else. No summary of the file you read, no plan restated, no next steps you were not asked for.

## Context hygiene

| Situation | Do |
| --- | --- |
| Exploration would be long | Delegate it: "use a sub-agent to find every caller of X and return the list" — its reading never enters your context |
| Session past ~half the budget | `/compact` with the plan as the summary |
| New task | `/clear` — never carry the old diff |
| Tempted to print a file | Read the window you need |
| Tempted to re-read | You already have it; search your own notes first |
| Large output (logs, listings) | Pipe through `head`, `rg`, or a script that prints only the conclusion |

## Anti-patterns

- Reading the whole repo "to understand the architecture" — the map in `CLAUDE.md` already says where things are.
- Editing three unrelated things in one pass, then debugging which one broke the build.
- Restarting a fix from scratch after a failed check instead of reading the error and fixing that line.
- Claiming a check that never ran.
- Rewriting a file to change five lines: patch the five lines.
