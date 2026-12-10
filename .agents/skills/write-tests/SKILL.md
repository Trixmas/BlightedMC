---
name: write-tests
description: Add high-value tests for new, changed, or untested behavior. Derive cases from contracts and risks, verify meaningful assertions with targeted fault detection, and report actual results. Use when asked to add tests, improve test confidence, or cover missing behavior.
---

# Write Tests

Write tests that protect meaningful guarantees and detect regressions. Optimize for confidence, not test count or
coverage alone.

## Rules

- **Contract first.** Derive expected behavior from requirements, public interfaces, and consumer expectations—not the
  current implementation alone.
- **Every test earns its place.** Name the guarantee it protects and the failure it detects.
- **Behavior over implementation.** Prefer observable outcomes and stable contracts over incidental call sequences or
  internal structure.
- **Evidence over green checks.** Establish that important tests detect relevant failures; scale verification to risk.
- **Stay in scope.** Edit tests and fixtures only. Do not fix production defects here. Never stage, commit, or push
  without explicit authorization.

## 1. Understand the target

Identify the requested behavior, relevant consumers, invariants, and failure modes. Read the implementation, public
contracts, existing tests, applicable `AGENTS.md`, and test configuration. Resolve contradictory requirements before
encoding them as expectations.

Inspect `git status` and relevant diffs. Preserve existing user changes. Find the repository's test commands and run a
focused baseline when practical; record existing failures and any skipped checks. Reuse the installed framework,
fixtures, and test utilities. Do not introduce new dependencies or change production interfaces without separate
authorization.

## 2. Choose tests by risk

Start with the guarantees that matter most. Inspect existing coverage to avoid duplicate tests. Select applicable
scenarios rather than mechanically testing every category.

| Lens                 | Examples                                                         |
|----------------------|------------------------------------------------------------------|
| Core behavior        | Expected outcomes, domain invariants, meaningful variants        |
| Boundaries           | Empty, absent, malformed, duplicate, maximum, off-by-one, units  |
| Failure and recovery | Errors, partial writes, retries, rollback, cleanup               |
| Trust                | Authentication, authorization, validation, isolation             |
| State and time       | Valid and invalid transitions, expiry, concurrency, ordering     |
| Compatibility        | Serialization, migrations, public contracts, integration wiring  |
| User experience      | Keyboard interaction, focus, accessible names, critical journeys |

Choose the smallest test scope that can faithfully exercise the guarantee. Use unit tests for isolated logic,
integration tests for real boundary behavior, and end-to-end tests for consequential journeys that smaller tests cannot
establish. Do not substitute mocks for the integration behavior being tested.

Avoid trivial field access, generated code, framework behavior, and redundant assertions unless they protect a real
contract. Coverage can reveal unexplored paths; it is not itself a reason to add filler. No useful missing test is a
valid outcome.

## 3. Write readable, reliable tests

- Give each test a descriptive behavior name and one coherent scenario. Multiple assertions are appropriate when they
  establish the same guarantee.
- Arrange only the state needed, perform the action, and assert meaningful outcomes. Assert stable error codes,
  resulting state, persisted values, or contractual side effects where relevant.
- Derive expected values independently. Do not compute expectations with the same production logic. Use literal
  examples, independent oracles, or meaningful properties as appropriate.
- Prefer real dependencies when fast, deterministic, and isolated; otherwise use faithful fakes, stubs, or targeted
  mocks. Interaction assertions are appropriate when the interaction itself is required or prohibited by the contract.
- Use controlled clocks, seeded randomness, explicit synchronization, and bounded waits where needed. Avoid arbitrary
  sleeps and order-dependent tests. Clean up resources even on failure.
- Use parameterized tests for meaningful variants. Keep assertion logic simple and failure messages informative. Extract
  fixture helpers only when they improve comprehension.
- Avoid over-mocking, vacuous assertions, tautologies, oversized fixtures, and snapshots that lock in incidental
  details. A harmless refactor should not break a behavior test.

If a test exposes an existing production defect, retain the valid failing test, report the trigger and evidence, and
hand off to `patch-bug`. Never weaken an assertion to make a real defect pass. Do not silently bless current behavior
when it contradicts the contract.

## 4. Establish fault detection

For new behavior tests, identify the plausible defect each test should detect. For a known regression, reproduce the
original failure when the relevant pre-fix state is safely available.

Use the repository's configured mutation-testing tool when appropriate. Otherwise, selectively introduce a meaningful
fault for high-risk guarantees: remove an authorization guard, alter an expiry boundary, skip a write, or break an
invariant. Run the relevant test against the fault and verify that it fails for the expected reason, not because of
compilation, setup, or unrelated errors. Restore the original behavior and confirm the test passes.

**Mutation safety:** use a disposable workspace or an isolated mutation runner that includes the relevant current code
and tests. Never deliberately mutate production files in the user's working tree. Do not use shared or production data,
real external side effects, broad resets, or destructive cleanup. If safe isolation is unavailable, skip mutation and
disclose why. Verify that production files remain unchanged relative to the initial working-tree state, including
existing edits. Do not overwrite concurrent user changes.

A surviving mutation warrants investigation: it may be equivalent, outside the intended guarantee, or evidence of a weak
assertion. Strengthen tests for meaningful undetected faults; do not delete useful tests simply because an irrelevant
mutant survives. Record which cases were actually challenged. Do not claim mutation verification for tests that were not
exercised.

## 5. Verify

Run new tests, the affected suite, and relevant type-check/build/lint commands using the repository's established
tooling. Repeat or randomize order when shared state, concurrency, or flakiness is a realistic concern. Check the final
diff for unrelated edits and preserved production code.

Report actual results, including baseline failures, new failures, unavailable infrastructure, and important untested
behavior. A passing suite is not proof of complete coverage. Never claim a check passed unless it ran successfully.

## 6. Report

Use portable Markdown. Lead with the outcome, then show what the tests protect and the evidence of fault detection.
Group parameterized cases by guarantee. Avoid repeating information, exhaustive lists of trivial exclusions, or
arbitrary report limits.

Status:

- **Added and verified:** new tests and relevant checks passed; selected fault-detection checks succeeded, if
  applicable. State their scope.
- **Added, partly verified:** tests added, but important verification is incomplete or failed for an unrelated reason.
- **Found a bug:** a valid test demonstrates an existing production defect; production code remains unchanged.
- **Not completed:** tests could not be added or validated sufficiently to establish a useful result.
- **Nothing worth adding:** inspected behavior is already adequately protected or no meaningful test is warranted within
  scope.

### Report template

```markdown
## Tests: <target>

**Status: <status>**
<N tests added in `path/test`; concise scope>

### Guarantees tested

| Test | Protects against | Fault detection |
|---|---|---|
| `rejectsExpiredToken` | Expired tokens accepted | Guard removed → failed as expected |
| `preservesOwnership` | Ownership lost on reopen | Not run — reason |

### Verification

| Check | Result |
|---|---|
| `<focused command>` | PASS — N/N |
| `<affected suite command>` | FAIL — existing failure, details |
| Mutation testing | PASS — selected faults detected; scope |
| Production diff | Unchanged from initial state |

### Findings and limits

- <Failing regression: trigger, location, and handoff to `patch-bug`>
- <Important untested behavior or skipped check, and why>
```

Omit empty sections. For a small change, replace the guarantees table with a short paragraph. For no additions, state
what was inspected and why further tests add little value. Include actual commands and relevant file locations. A
skipped mutation check is not a failed test, but must not be presented as fault-detection evidence.
