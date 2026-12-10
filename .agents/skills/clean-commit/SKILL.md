---
name: clean-commit
description: Draft accurate commit messages and coherent commit plans from Git diffs. Follow repository conventions and preserve unrelated changes. Never stage or commit without explicit authorization.
---

# Clean Commit

One commit, one coherent purpose. Prefer meaningful history over artificial granularity.

## 1. Understand the change

- Read applicable AGENTS.md instructions.
- Inspect Git status, staged and unstaged diffs, and relevant untracked files.
- Default to staged changes when present. Do not silently include unrelated work.
- Read recent commit history to establish message conventions.
- Flag credentials, unintended generated files, unrelated changes, and suspicious binaries. Never propose committing
  secrets.
- Base every claim on the actual diff, not the intended implementation.

## 2. Choose commit boundaries

Keep implementation, tests, configuration, and documentation together when they serve the same purpose.

Split changes only when they have independently meaningful purposes and can be reviewed, applied, or reverted
separately.

Each proposed commit should leave the repository in a valid state. Identify dependencies between commits and overlapping
files that require partial staging.

Do not split by file type, application layer, package, or diff size alone.

## 3. Write the message

Follow repository conventions. Otherwise use:

    type(scope): imperative summary

- Describe the behavior change or engineering purpose.
- Use concise, imperative wording without a trailing period.
- Default to a maximum of 72 characters for the subject.
- Add a body only when the rationale, constraints, or migration requirements need explanation.
- Identify breaking changes and required consumer actions.
- Include issue references only when established.
- Never claim verification that did not occur.

Follow existing chain-numbering conventions. Number commits only when requested or when they form a deliberately ordered
series. Never number unrelated changes together.

## 4. Report

For one commit, return a single copy-ready message in a fenced text block.

For multiple commits, present the messages in dependency order, with a short scope description for each.

Mention excluded changes, partial-staging requirements, or safety concerns only when relevant.

Do not repeat the diff or explain obvious message choices.

## 5. Execution safety

Drafting is read-only.

Never stage, commit, amend, rebase, squash, or push without explicit authorization.

Before executing an authorized plan:

- Recheck status and diffs against the agreed scope.
- Preserve existing staged and unstaged user changes.
- Stage only authorized files or hunks.
- Verify the staged diff before each commit.
- Stop if unexpected changes or conflicts appear.
- Report resulting commit hashes and actual verification results.

Never use destructive Git operations to simplify the working tree.
