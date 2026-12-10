---
name: bug-hunt
description: Proactively investigate latent software defects in a diff, module, or subsystem. Trace violated contracts, challenge hypotheses, reproduce failures when safe, and report actionable findings ranked by impact. Read-only.
---

# Bug Hunt

Find realistic ways the system can fail before users encounter them. Hunt observable defects, not style violations,
speculative risks, or opportunities to redesign working code.

Use `code-review` for general review, `architecture-review` for structural decisions, and `patch-bug` to remediate
established defects.

## 1. Understand what must hold

- Establish the target from the request and repository context. Read applicable `AGENTS.md`, requirements, relevant
  code, tests, callers, configuration, and dependency versions.
- Identify entry points, state transitions, trust boundaries, external dependencies, and consequential side effects.
- Identify the contracts and invariants: what must be true before, during, and after an operation? What must remain true
  when it fails or is repeated?
- Prioritize by impact and exposure: authorization, persistent data, shared state, concurrent operations, external I/O,
  and critical user journeys. Use recent changes and incident history as additional signals.

Distinguish documented requirements from inferred expectations. If intended behavior is ambiguous and determines whether
something is a defect, disclose the uncertainty rather than invent a contract.

## 2. Challenge the system

Trace complete operations across module, process, and storage boundaries. For each consequential path, examine relevant
failure modes:

| Failure mode            | What to investigate                                                                                              |
|-------------------------|------------------------------------------------------------------------------------------------------------------|
| Input and limits        | Missing, malformed, duplicate, empty, extreme values; overflow, units, encoding                                  |
| State and data          | Invalid transitions, stale reads, conflicting writers, partial writes, migration and serialization compatibility |
| Concurrency and time    | Races, lost updates, ordering, thread confinement, cancellation, expiry, clock assumptions                       |
| External dependencies   | Timeout, partial success, unavailable services, duplicate delivery, retry and recovery behavior                  |
| Resources and lifecycle | Leaks, unbounded growth, initialization, teardown, cleanup on failure                                            |
| Trust and security      | Authentication, authorization, tenant isolation, injection, unsafe rendering, sensitive data exposure            |
| Logic and contracts     | Incorrect conditions, missing cases, wrong values, violated platform or consumer guarantees                      |

Use these as investigative lenses, not a completion checklist. Follow evidence wherever it leads within the authorized
scope.

Ask what happens if an operation runs twice, concurrently, out of order, or fails after its first side effect. For
asynchronous workflows, trace the actual ordering and ownership of state. For transactional workflows, establish what is
atomic and what is not.

Inspect the most plausible production failure for the target explicitly. Do not equate unusual code with incorrect
behavior.

## 3. Establish evidence

For each candidate defect:

1. State the expected behavior and its source: requirement, public contract, invariant, or applicable platform
   guarantee.
2. Identify a realistic trigger: input, state, sequence, timing, or configuration.
3. Trace the trigger through callers, guards, dependencies, and side effects to the incorrect outcome. Identify the root
   cause, not just the symptom.
4. Try to invalidate the hypothesis. Search for upstream validation, constraints, locks, transactions, deduplication,
   alternate paths, tests, or version-specific guarantees. Verify the actual environment rather than assuming framework
   behavior.
5. Reproduce when safe and proportionate. Prefer a focused existing test or minimal isolated reproduction. Check that
   the observed failure matches the claimed cause.

Record the evidence as:

- **Reproduced:** observed in an executed test or isolated reproduction; report the command and result.
- **Demonstrated:** a complete code trace establishes the failure under verified conditions; no executed reproduction
  claimed.
- **Unverified:** a material assumption or missing evidence prevents a conclusion; report separately only when
  actionable.

Do not promote a hypothesis to a finding simply because it sounds plausible. A passing test is not proof against a
trigger it does not exercise. A missing test is not itself a defect. Merge symptoms that share one root cause.

## 4. Rank and report

Rank established defects by severity, then exposure. Severity reflects credible consequences, not the most alarming
imaginable outcome.

- **Critical:** credible severe data loss, exploitable security failure, or widespread service failure.
- **High:** consequential incorrect behavior in a realistic scenario.
- **Medium:** limited impact or a plausible edge-case failure.
- **Low:** small observable defect.

Describe exposure as common, conditional, or rare, with the necessary conditions. Do not invent probabilities.

### Report format

Write a Markdown report optimized for triage. Lead with the outcome and severity counts, then show defects in priority
order. Use headings, bold labels, inline code, and whitespace to separate findings. Do not wrap the entire report in a
code block.

- Give each defect a stable ID (`BUG-01`) and a title describing the observable failure, not the implementation smell.
- Put severity, evidence status, exposure, and the primary `path:line` immediately below the title. Link to code when
  supported by the environment.
- State the impact first. Combine the trigger and causal trace into a short evidence paragraph with precise locations.
  Keep the fix and regression scenario distinct.
- For a long causal trace, use a short numbered sequence. Include a command and observed result only for an executed
  reproduction.
- Report each root cause once. Avoid a second findings table that repeats the same information. Do not cap or hide
  material findings.
- End with coverage, verification, limitations, and actionable unresolved hypotheses. Omit empty optional sections.
  Never imply that unexamined code is clean.

Use this structure (example values are illustrative, not findings):

```markdown
# Bug hunt: Ticket creation

**2 defects established — 1 High · 1 Medium**

Scope: `src/tickets/` and its persistence callers

## Findings

### BUG-01 · Duplicate requests create two tickets

**High** · Demonstrated · Conditional exposure

`src/tickets/create.ts:42–57`

**Impact:** Duplicate tickets violate the one-ticket-per-key contract.

**Evidence:** Two requests with the same key overlap. Both pass the
existence check at `create.ts:42` before either inserts at `create.ts:57`.
The storage schema has no uniqueness constraint on the key.

**Fix:** Enforce uniqueness in storage and handle conflicts consistently.

**Regression:** Submit concurrent requests with the same key; assert one
persisted ticket and the expected response from each request.

---

### BUG-02 · <observable failure>

**Medium** · Reproduced · Common exposure

`<path:line>`

**Impact:** <concrete consequence>

**Evidence:** <trigger → causal trace → incorrect outcome>

**Reproduction:** `<command>` — <observed result>

**Fix:** <smallest credible remediation>

**Regression:** <test that fails before and passes after the fix>

## Coverage and verification

| Area | Scenarios examined | Verification |
|---|---|---|
| Ticket creation | Duplicate requests, concurrent writes | Static trace |
| Ticket closure | State transitions, repeated requests | Focused tests executed |

**Limitations:** <unexamined paths, unavailable evidence, checks not run>

## Open questions

- <unverified hypothesis, missing evidence, and how to resolve it>
```

The summary counts must match the findings actually reported. For no established defects, use **No defects established
in the reviewed scope**, omit Findings, and retain Coverage and verification. Include material limitations even when no
defects are found. A clean investigation does not prove absence of bugs.

## Safety and handoff

Read-only with respect to the repository: do not modify, stage, commit, or push files. Run only non-destructive checks
that respect this boundary. Use isolated scratch environments and synthetic data for reproductions; avoid production
systems, credentials, real user data, and destructive operations. Do not claim execution or verification that did not
occur.

When asked to fix a defect, hand its trigger, root cause, evidence, and regression scenario to `patch-bug`. Do not
implement fixes as part of this skill.
