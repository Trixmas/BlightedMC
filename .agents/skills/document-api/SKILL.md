---
name: document-api
description: Write or improve developer-facing API documentation grounded in actual contracts. Use for doc comments, public interfaces, endpoints, shared schemas, configuration, and reusable component APIs. Preserve implementation and verify documentation against the code.
---

# Document API

Document what consumers need to use an API correctly without reading its implementation. Prefer precise contracts over
comment coverage. A short accurate comment is better than a comprehensive misleading one.

## Scope

Use for API references and native doc comments, including library interfaces, server functions, HTTP endpoints,
callbacks, schemas, shared component props, events, and configuration. Write standalone references only when requested.
General tutorials, ADRs, changelogs, and unrelated maintainer comments are outside this skill.

Change documentation only. Do not modify signatures, schemas, annotations, runtime behavior, or unrelated code. Preserve
existing user edits. Never stage, commit, or push without authorization.

## 1. Understand the contract

- Read the requested declarations, implementations, applicable `AGENTS.md`, existing documentation, and neighboring
  examples. Inspect callers, tests, inherited contracts, schemas, authorization, error definitions, and dependency
  versions where they affect the documented behavior.
- Identify the intended audience and supported API boundary. An export or cross-file caller is a signal, not proof of a
  public contract. Respect the project's documentation coverage requirements.
- Separate supported guarantees from incidental implementation behavior. Check existing specifications and tests against
  the implementation. If they disagree, identify the discrepancy rather than silently promoting current behavior to a
  guarantee.
- Preserve useful existing information, terminology, qualifiers, and explicit exclusions from the user. Do not rewrite
  accurate prose merely for stylistic variety.

## 2. Write for the consumer

Start with a concise sentence describing the operation or abstraction in observable terms. Then include only information
the consumer needs and cannot reliably infer from the signature:

| Contract  | Document when relevant                                                           |
|-----------|----------------------------------------------------------------------------------|
| Inputs    | Meaning, units, defaults, ranges, formats, prerequisites, ownership              |
| Outputs   | Meaning, absence, ordering, pagination, lifetime, deliberate response subsets    |
| Failures  | Supported error types or codes, triggering conditions, recovery when established |
| Effects   | State changes, external operations, resource ownership, cleanup                  |
| Execution | Lifecycle, concurrency, cancellation, timing, idempotency, retry behavior        |
| Access    | Authentication and authorization requirements actually enforced                  |
| Evolution | Supported deprecations, replacements, compatibility constraints                  |

Use the language's native documentation format and the repository's conventions. Do not restate obvious signature
information unless required by the format or project. Use valid tags, links, exception types, and identifiers; avoid
duplicating type annotations that the documentation tool already derives. Use project terminology, descriptive words,
and consistent names.

For types and interfaces, explain the abstraction and obligations of consumers or implementers. For callbacks, clarify
invocation conditions and argument/result semantics when relevant. For schemas and component props, document non-obvious
field semantics rather than mechanically describing every field. For endpoints, describe access, request constraints,
observable effects, response and error contracts, and retry behavior where relevant. Include all supported actionable
errors required for the requested reference.

Add a minimal example when it clarifies usage, composition, or a common mistake. Use real signatures and supported
inputs. Do not invent example responses, error codes, or guarantees; illustrative values must be valid and clearly
illustrative.

### Example

Weak:

```typescript
/** Gets a ticket by its ID. */
```

Useful, assuming the contract establishes these behaviors:

```typescript
/**
 * Loads a ticket within the caller's guild.
 *
 * @returns The ticket, or undefined if no matching ticket exists.
 * @throws ForbiddenError If the caller cannot access the guild.
 */
```

The second comment conveys scoping, absence, and access semantics. Do not copy these guarantees into an API that does
not establish them.

## 3. Keep documentation proportional

- Explain the abstraction, not its implementation steps. Mention implementation details only when consumers depend on
  them, or when they explain a consequential constraint.
- Avoid filler, marketing language, obvious paraphrases, speculative promises, and redundant tags.
- Preserve established terminology, including conventional domain abbreviations permitted by the repository.
- Leave self-explanatory members alone unless the repository or requested reference requires complete coverage. Do not
  add a comment just because a declaration is public.
- Prefer a canonical description and cross-references over copying the same contract into multiple locations. Keep
  reference pages aligned with their source contracts.
- Do not use documentation to normalize a defective or ambiguous API. Describe established behavior accurately, qualify
  current behavior when necessary, and report material contract issues separately. Do not change the implementation to
  resolve them.

## 4. Verify

- Trace each non-obvious claim to the available contract, implementation, tests, or authoritative dependency
  documentation. Check defaults, units, nullability, access rules, errors, side effects, and retry guarantees that the
  edit mentions.
- Validate links, tags, examples, signatures, and error identifiers. Run existing documentation generation, doc lint, or
  relevant example checks when available and appropriate. Never execute examples against production or shared data
  without authorization.
- Compare the final changes with the initial working tree. Only requested documentation should have changed. Preserve
  existing modifications; never use broad resets or restores. If a format such as a Python docstring or documentation
  annotation affects runtime metadata or tooling, check that the requested documentation change does not inadvertently
  alter other behavior.
- Report checks as executed, failed, or not run. Do not claim examples compile or documentation builds successfully
  without verification.

## 5. Output

For pasted snippets, return the requested doc comments or documented snippet directly; omit unrelated code and routine
commentary. For repository edits, use a short Markdown report. Do not duplicate the documentation in the report.

```markdown
## API documentation: <target>

**Status:** Updated and verified | Updated, partly verified | No changes needed | Blocked

### Changes

- `<path:line>` — <contract clarified or documentation added>

### Verification

| Check | Result |
|---|---|
| Contract and references | <checked / limitation> |
| Documentation build | <pass / fail / not run: reason> |
| Implementation diff | <unchanged / issue> |

### Contract issues

- `<path:line>` — <discrepancy, consumer impact, unresolved decision>
```

Omit empty sections and irrelevant checks. If an issue prevents accurate documentation, state what is missing and
document only the established portion. Do not claim verification beyond the work performed.