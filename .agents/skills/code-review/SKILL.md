---
name: code-review
description: Review code, diffs, pull requests, or implementations for correctness, security, simplicity, API design, performance, and repository standards. Report prioritized, evidence-backed findings without modifying files. Use for initial reviews and verification of subsequent fixes.
---

# Code Review

Review code as something that must work in production, be understood by another engineer, and evolve without unnecessary
cost.

The goal is better code health, not perfect code. Be rigorous about consequences and pragmatic about implementation
choices.

## Principles

- **Evidence over intuition.** Trace findings to actual code, contracts, or reproducible behavior.
- **Impact over syntax.** Judge severity by consequences, not the number of branches or lines.
- **Simplicity over speculation.** Prefer existing solutions and the smallest design that meets the requirements.
- **Contracts over implementation.** Evaluate what callers must know and what behavior they can rely on.
- **Verification over confidence.** Passing tests are evidence, not proof of overall correctness.
- **Signal over volume.** Report issues worth addressing. Do not manufacture findings.

This is a review-only skill. Do not edit, stage, commit, or apply fixes unless explicitly asked. Run safe verification
commands only; preserve the working tree and avoid external side effects.

## 1. Understand the change

Before forming an opinion:

1. Establish the scope: requested files, pasted code, or diff. Respect an explicit comparison range. For a branch
   review, use its merge-base with the default branch and account for relevant staged, unstaged, and untracked changes.
   State what was reviewed.
2. Read the requirements, PR description, or issue when available. If absent, infer only what the code and existing
   contracts support.
3. Read applicable `AGENTS.md`, domain terminology, project conventions, and dependency versions.
4. Inspect the changed code and relevant surrounding logic. Trace affected callers, contracts, data flows, and tests.

Start with the overall design, then inspect implementation details. Increase scrutiny with blast radius,
irreversibility, public exposure, and expected lifetime. Prioritize security, persistence, concurrency, and public
contracts in large changes. Disclose incomplete coverage.

Review changes and their consequences, including existing constructs extended by the change. Do not report unrelated
legacy issues unless the user requested a broader review. For explicit file or module reviews, the named scope is the
baseline.

## 2. Review the code

Use these lenses, not a mandatory sequence of independent passes. Apply those relevant to the change.

### Correctness and reliability

- Does the implementation satisfy the requirements without adding unrelated behavior?
- Are invariants preserved across normal paths, invalid inputs, failures, retries, and state transitions?
- Check ordering, concurrency, cancellation, lifecycle, resource cleanup, numeric limits, and time boundaries where
  relevant.
- For closed sets, verify dispatch handles all valid cases. For open sets or external inputs, verify unknown values are
  handled deliberately.
- Trace integrations rather than assuming a locally correct function makes the system correct.

### Security and data integrity

- Validate untrusted inputs at entry points. Verify authentication, authorization, tenant isolation, and ownership at
  the point of action.
- Check injection, unsafe rendering, secrets, sensitive logs, destructive operations, and external requests.
- Inspect transaction boundaries, partial failures, retries, and migration safety where data is written.
- A type assertion is not runtime validation. Do not accept casts or defaults that conceal invalid input.

Never recommend removing safeguards to make code shorter.

### Design and API quality

Review interfaces with the care expected of a production SDK. Read the call site before judging the implementation.

- **Clarity:** Names express domain intent. Inputs, results, side effects, errors, and constraints are understandable
  without reading internals.
- **Depth:** An abstraction should hide meaningful complexity, enforce policy, or isolate change. Apply the deletion
  test: does removing it eliminate complexity or merely transfer it to callers?
- **Locality:** Related invariants and domain operations have a clear owner. Different entry points should not
  independently implement the same workflow.
- **Predictability:** Similar operations follow consistent naming, input shapes, outcomes, and error conventions.
- **Type safety:** Group related inputs when useful; model mutually exclusive states explicitly. Prefer named options
  over ambiguous positional arguments. Use factual booleans where appropriate.
- **Contracts:** Return meaningful results when callers need them. Keep storage and vendor internals behind stable
  interfaces where coupling would be costly. Make failure and retry semantics explicit.
- **Compatibility:** Trace consumers of changed public interfaces, schemas, and configuration. Verify migrations,
  defaults, and backward compatibility where required.

Prefer composition and direct operations over speculative extension points. An interface with one implementation is not
inherently wrong; a wrapper without a useful responsibility is a candidate for removal. Do not introduce layers merely
to satisfy a design pattern.

### Simplicity and maintainability

Look for unnecessary concepts, not just excessive lines:

- Branching or nesting that obscures a decision, lifecycle, or invariant.
- Repeated dispatch that would be clearer as a switch or typed lookup.
- Compound conditions whose domain meaning is difficult to recover.
- Repeated business rules that can drift independently.
- Dead code, redundant wrappers, speculative abstractions, and duplicated existing utilities.
- Ambiguous names, unexplained behavioral constants, and inconsistent domain terminology.
- Functions mixing unrelated responsibilities or helpers that fragment cohesive logic.

These are investigation signals, not automatic findings. Explain the specific readability, maintenance, or correctness
cost before requesting a change. Prefer deleting unnecessary complexity over relocating it. Use the
`code-simplification` skill when a separate refactoring task is requested.

Respect explicit repository rules even when their violation is small. Cite the applicable rule; classify its impact
separately. Leave automated formatting to the configured tools. A `ponytail` comment may explain a trade-off, but cannot
excuse a violated contract or safety requirement.

### Performance and user experience

When relevant, inspect work performed per request, render, event, or tick:

- Unbounded queries, loops, queues, caches, payloads, and resource lifetimes.
- N+1 queries, redundant I/O, excessive allocation, blocking work, and unnecessary rendering.
- UI loading, empty, error, and disabled states; keyboard operation, focus, accessible names, and contrast.
- Dependency cost, compatibility, and documented behavioral changes for upgrades.

Trace the hot path and establish a plausible workload before flagging a performance problem. Do not invent benchmark
results or recommend premature optimization.

### Tests and documentation

- Do tests exercise meaningful observable behavior, including regression, failure, and authorization paths when
  applicable?
- Would the tests fail if the implementation were wrong? Check assertions, fixtures, and mocks rather than test count
  alone.
- Are public contracts, operational instructions, and migration requirements documented where needed?

Prefer behavioral tests over implementation coupling. Do not demand tests or documentation that add no meaningful
assurance.

## 3. Verify findings

Before reporting a candidate:

1. Identify the affected location and the relevant input, execution path, consumer, invariant, or repository rule.
2. Trace the consequence: incorrect behavior, security exposure, broken contract, or concrete engineering cost.
3. Search for counter-evidence: upstream guards, type guarantees, callers, tests, and version-specific framework
   behavior.
4. Keep the finding only if it survives. State material assumptions. If evidence is insufficient, ask a focused question
   or disclose the verification gap instead.
5. Merge findings with the same root cause. Suggest the smallest reasonable correction.

Run relevant tests, type checks, builds, or static analysis when safe and available. Inspect failures before attributing
them to the change. Never claim a check passed if it was not run. Distinguish observed failures from static reasoning.

Treat generated code like any other untrusted implementation. Pay particular attention to plausible but nonexistent
APIs, unchecked assumptions, copied logic, weak tests, and changes outside the requested scope.

## 4. Report

Lead with the merge recommendation and prioritize actionable findings by impact.

| Severity | Meaning                                                                                                                     |
|----------|-----------------------------------------------------------------------------------------------------------------------------|
| Blocker  | Credible severe security, data integrity, availability, or core functionality failure; change cannot safely merge.          |
| Major    | Material correctness, compatibility, requirement, contract, or maintainability defect that should be resolved before merge. |
| Minor    | Concrete but limited quality or maintainability issue; fix or explicitly accept.                                            |
| Nit      | Optional, low-cost improvement with negligible risk.                                                                        |

Do not derive severity from syntax alone. Consider likelihood, blast radius, reversibility, and the repository's merge
requirements. Explicitly merge-blocking repository rules must be resolved.

Use this format:

```text
Verdict: Changes requested — 1 Major, 1 Minor
Scope: <range, files, or pasted code>

[Major] Short description — path/file:42
<What is wrong, how it is reached, and why it matters.>
Fix: <Smallest reasonable correction.>

[Minor] Short description — path/file:80
<Concrete maintenance cost and suggested improvement.>

Verification: <checks run and results; material gaps>
Questions: <only unresolved decisions that affect the review>
```

- **Blocked:** at least one Blocker.
- **Changes requested:** at least one Major or unresolved merge-blocking rule.
- **Ready with notes:** only non-blocking findings.
- **Ready:** no actionable findings and no material verification gap preventing a recommendation.
- **Incomplete:** insufficient access, context, or verification to make a responsible merge recommendation. Still report
  confirmed findings and known risks.

Use the most specific verdict supported by the evidence; confirmed merge-blocking defects take precedence over
incomplete coverage. Include exact file and line references where available. For pasted code, identify the relevant
symbol or expression. Include a short snippet only when it clarifies the fix. Omit empty sections. Do not duplicate
findings in a summary table, add a quality score, or recap the entire diff. Keep feedback about code, not its author.

## Re-review

Inspect the fixes and affected behavior, not the entire original review unless requested. Mark prior findings resolved,
still open, or obsolete. Report newly introduced issues and rerun relevant verification when possible. Recompute the
verdict from remaining issues and verification gaps.
