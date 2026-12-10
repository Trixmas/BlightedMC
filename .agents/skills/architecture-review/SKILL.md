---
name: architecture-review
description: Review software architecture, module boundaries, API contracts, and domain ownership against actual requirements and usage. Identify structural risks, unnecessary complexity, and opportunities to improve change locality. Rank recommendations by impact and migration cost. Read-only.
---

# Architecture Review

Evaluate whether the architecture fits the problem it solves and supports the changes it needs to accommodate. Optimize
for understandable contracts, cohesive responsibilities, safe evolution, and the simplest design that satisfies real
constraints.

## When to Use

- Reviewing an existing subsystem, package, or application architecture.
- Evaluating whether abstractions, boundaries, or public APIs earn their complexity.
- Investigating why changes require coordinated edits or repeatedly introduce defects.
- Assessing a proposed architectural decision against the existing system.
- Deciding whether to retain, simplify, consolidate, or replace a design.

For implementation defects in a change, use `code-review`. For behavior-preserving implementation cleanup, use
`code-simplification`.

## Principles

- **Requirements before patterns.** Evaluate actual behavior, consumers, constraints, and credible future requirements.
  Do not prescribe an architecture because it is fashionable.
- **Understand before changing.** Trace usage and recover the rationale for existing decisions. Complexity may encode a
  real constraint.
- **Prefer deep, cohesive modules.** Hide implementation decisions behind meaningful contracts. An abstraction earns its
  place through reduced caller burden, isolation, or explicit policy.
- **Optimize for change.** A domain rule should have a clear owner. Changes should be local where practical, and
  failures should have a bounded impact.
- **Evidence before recommendations.** Explain the concrete cost of a design and actively look for evidence that
  justifies it.
- **Remain read-only.** Do not edit, stage, commit, or push. Implementation requires a separate request.

## 1. Understand the system

Read the relevant code, repository instructions (`AGENTS.md`), tests, manifests, architecture decisions, and
documentation. Verify version-specific platform constraints when they affect a conclusion.

Establish:

- **Purpose:** behavior, requirements, and consumers.
- **Structure:** entry points, responsibilities, dependencies, and public contracts.
- **Ownership:** where state, invariants, and domain workflows live.
- **Constraints:** security, compatibility, lifecycle, scale, deployment, and operational requirements.

Trace representative workflows from entry point to outcome. Follow callers, dependency direction, state transitions, and
side effects where relevant. Inspect history when the reason for an unusual design is unclear.

For proposed changes, compare the proposal with the current architecture and identify what assumptions remain
unverified. If missing context materially affects a decision, state the assumption or ask a focused question.

## 2. Evaluate the architecture

Apply the lenses relevant to the system and its risks, not every lens mechanically.

| Lens                         | Review questions                                                                                                                                          |
|------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| Fit and simplicity           | Does the structure solve real requirements? Which abstractions reduce complexity, and which only redistribute it?                                         |
| Boundaries and dependencies  | Are responsibilities cohesive? Do dependency cycles, framework details, or implementation types couple otherwise independent modules?                     |
| Ownership and consistency    | Is there a clear source of truth? Do domain rules have one authoritative owner? Can competing writers violate invariants?                                 |
| API and developer experience | Are common operations obvious, contracts predictable, invalid usage difficult, and errors actionable? Are details hidden without limiting legitimate use? |
| Evolvability                 | How many unrelated areas must change for a realistic requirement? Can contracts evolve without breaking consumers?                                        |
| Reliability and security     | Are failures contained? Are trust boundaries, concurrency, retries, and recovery handled at appropriate architectural boundaries?                         |
| Performance and operability  | Do architectural choices create unnecessary I/O, coordination, resource use, or deployment and debugging burden?                                          |
| Testability                  | Can important behavior and architectural invariants be verified through stable interfaces?                                                                |

Use these techniques when they help:

- **Deletion test:** imagine removing a module. If its complexity disappears, it may be unnecessary. If the
  responsibility reappears in callers or a lost guarantee must be restored, the module may earn its place.
- **Call-site test:** sketch the common operation using the current and proposed API. Compare what callers need to know,
  not just implementation size.
- **Change scenario:** trace a credible requirement through the system. Identify which contracts, owners, and consumers
  would need to change.
- **Failure scenario:** trace a relevant failure and identify its propagation, recovery, and effect on invariants.

Prefer existing repository conventions and domain terminology. Similar syntax is not necessarily a shared domain rule. A
single implementation does not prove a seam is unnecessary. A deep module is not automatically better if it obscures
independent responsibilities or failure behavior.

## 3. Challenge and rank recommendations

For each candidate recommendation:

1. Locate the relevant implementation and actual consumers. Search indirect usage through configuration, dependency
   injection, serialization, reflection, or documented extension points when applicable.
2. Describe the concrete consequence: a fragile invariant, costly change, confusing contract, failure propagation, or
   avoidable operational burden.
3. Check counter-evidence: platform constraints, historical decisions, tests, external consumers, or planned
   requirements.
4. Compare the current design with the smallest viable alternative. Explain the trade-off, including what the
   alternative makes harder.
5. Estimate migration scope, compatibility risk, and the verification needed to establish that the alternative works.

Do not infer that a public API is unused because no internal callers were found. Report external usage as unknown unless
verified. Distinguish demonstrated defects from plausible risks and unresolved assumptions. Do not present an unverified
claim as a finding.

Classify recommendations:

- **Change:** demonstrated architectural cost or risk with a proportionate improvement.
- **Consider:** meaningful trade-off requiring a named condition, measurement, or owner decision.
- **Keep:** an existing decision whose benefits justify its complexity.

Prioritize Changes by impact and migration cost. Address serious correctness, security, or data-integrity risks first,
even when expensive. For other improvements, favor high-value, low-risk changes. Use High/Medium/Low impact and
Small/Medium/Large migration effort as approximate judgments, not precise scores.

Prefer deletion, reuse, and simplifying existing contracts before adding new abstractions. Introduce a boundary when it
meaningfully improves ownership, isolation, or change safety. Recommend incremental migration over a rewrite unless
evidence justifies replacement.

## 4. Report

Start with the architectural assessment: fits the requirements, targeted improvements recommended, structural risks
identified, or insufficient evidence. State the scope and relevant limitations. Report recommendations once, ordered by
priority. Use exact code locations and identify affected consumers. Keep the report proportional to the complexity and
risk of the system.

```text
## Architecture review: <area>
Assessment: <assessment and reason>
Scope: <system, workflows, consumers reviewed>

### 1. <recommendation>
Change · High impact · Medium migration
Evidence: <path:line, callers, observed constraint or cost>
Recommendation: <smallest viable alternative and trade-off>
Migration: <affected consumers, safe sequence, verification>

### Consider
- <trade-off, decision condition, or evidence needed>

### Keep
- <existing decision and why it earns its complexity>

### Coverage
- <areas and workflows inspected; checks actually performed>
- <unverified assumptions, external usage, skipped checks>
```

Omit empty recommendation sections. If the current architecture fits, say so and explain the evidence. Do not
manufacture a Keep item or recommendation. Ask only questions that materially change a decision.

## Verification

Before reporting, confirm that:

- Recommendations address actual requirements or a credible risk, not stylistic preferences.
- Each Change has traceable evidence and accounts for counter-evidence.
- Proposed alternatives improve the overall design rather than merely moving complexity.
- Compatibility, migration, and verification are addressed in proportion to the risk.
- Unknowns and unperformed checks are explicit.
- No code or repository state has been intentionally modified.