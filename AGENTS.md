# Agent Guidelines

Engineering policy for every coding agent in this repository. Read applicable local instructions before making changes.

Build software that is correct, understandable, adaptable, and pleasant to consume. Favor clear ownership, stable
contracts, and local changes over speculative flexibility.

**MUST** and **NEVER** are requirements. **Prefer** defines the default when no stronger constraint applies. Design
principles require judgment grounded in actual usage.

## 1. Working in this repository

- Read the relevant code, callers, tests, and configuration before editing. Understand responsibilities, lifecycle,
  threading, and consumers.
- Inspect `git status` and `git diff` at the start of the task. Re-read target files before editing. Preserve all
  pre-existing work; NEVER reset, restore, or overwrite user changes to fit a plan.
- Do exactly what was requested. NEVER introduce unrelated refactors, renames, formatting, features, or documentation
  files. Small local cleanup of the affected construct is fine.
- Extend the existing domain concept. NEVER build a parallel implementation of an established responsibility.

Choose the first option that solves the problem correctly:

1. Build nothing.
2. Reuse existing code.
3. Use the standard library or platform.
4. Use an installed dependency.
5. Write the smallest clear implementation.

Delete before adding. Boring over clever. Three similar lines are better than the wrong abstraction. NEVER sacrifice
correctness, security, validation, thread-safety, accessibility, or data integrity for less code.

Use `// ponytail:` only when a deliberate trade-off needs explanation. Mark necessary complexity with
`// ponytail: kept` when a future reader might otherwise remove it.

```java
// ponytail: kept — entity state is confined to the main server thread.
```

## 2. API design

Design for the engineer consuming the interface, not the engineer implementing it. Public and package-visible
operations, events, commands, schemas, and configuration keys are interfaces with consumers. The rigor of their
contracts should reflect their exposure and stability requirements.

### Call-site first

Sketch the common call site before implementing or changing an interface. The operation, required inputs, and expected
outcome should be understandable without reading its implementation.

```java
punishments.add(player, PunishmentType.MUTE, reason);
```

- **Common case first.** Make ordinary usage obvious and short. Do not require callers to coordinate low-level details
  or supply information the API already owns.
- **Progressive disclosure.** Keep simple operations simple and demonstrated advanced operations possible. Introduce
  options, overloads, or builders only when they serve real usage.

```java
spawn(entity, location);

spawn(entity, location, options);
```

- **Make valid use easy.** Require necessary inputs, provide safe defaults, and use types to express meaningful
  constraints. Do not hide missing required inputs behind defaults.

```java
// Avoid contradictory mode flags.
review(application, Decision.ACCEPTED);
```

### Predictable contracts

- **One concept, one name.** Search existing terminology before introducing another term. Related APIs should use
  consistent verbs, input shapes, outcomes, and error semantics.
- **Explicit behavior.** Names must reflect observable effects. Do not hide mutations, scheduling, or lifecycle
  requirements behind apparently harmless operations.
- **Useful outcomes.** Return a domain result when callers need new state or must distinguish expected outcomes. `void`
  is valid when no meaningful result is needed. A boolean is valid for a genuinely binary result.
- **Actionable failures.** Use specific exception types or established outcome types. Communicate what failed, relevant
  safe context, and recovery guidance where applicable. NEVER expose secrets or sensitive input through errors.
- **Retry semantics.** Operations likely to be repeated should be idempotent where the domain permits it. Otherwise make
  duplicate behavior and retry constraints explicit.
- **Bounded behavior.** Expose limits, ordering, absence, and lifecycle guarantees when consumers depend on them. Bound
  potentially unbounded work or results where required by the workload.

### Small surface, meaningful ownership

Prefer package-private visibility unless a real consumer or framework contract requires wider access. Hide mutable
internals, storage layout, scheduler mechanics, and implementation details. NEVER expose mutable internal state
unintentionally.

An abstraction earns its place by owning a domain concept, invariant, policy, or meaningful isolation boundary. Do not
extract merely because syntax repeats. A useful interface hides complexity rather than distributing it among callers.

Keep shared domain workflows in one owner. Commands, listeners, and scheduled tasks should invoke the same domain
operation rather than independently enforce its rules. Entry points still own their input validation and authorization
responsibilities.

Extend the existing model when a real variant arrives. Prefer localized additions that preserve shared invariants. Do
not prebuild registries, factories, strategies, or extension points for hypothetical requirements.

### Compatibility and documentation

Before changing an interface, inspect its callers, implementations, configuration, serialized forms, and relevant
extension points.

- Prefer additive changes to established public contracts.
- Migrate known consumers together when a breaking internal change is necessary.
- Absence of internal callers does not establish absence of external consumers. Preserve compatibility or explicitly
  agree on a migration for externally consumed contracts.
- Do not introduce compatibility layers for internal interfaces with no compatibility obligation.

Names and types carry the obvious information. Public and reusable APIs receive useful Javadoc in accordance with
repository requirements: observable behavior, non-obvious inputs, absence, failures, side effects, threading, lifecycle,
and a usage example when necessary. Use `document-api` for documentation-focused work. Never promise incidental behavior
as a stable contract.

## 3. Code quality

### Naming

Use descriptive domain terms, whole words, and names no longer than 50 characters. For new project-owned names, the
allowed abbreviations are `id`, `url`, and `http`. Preserve externally imposed names, overridden signatures where
required, and established platform symbols.

- Avoid single-letter loop and lambda variables. Use names that express their role. Use `_` for intentionally unused
  variables when supported.
- Name classes by responsibility, not vague mechanism. Prefer `PunishmentRegistry` to `PunishmentManager`. NEVER
  introduce generic dumping grounds named `Utils`, `Helper`, `Common`, or `Misc`.
- Booleans read naturally as predicates: `isMuted`, `hasPermission`, `canSpawnAt`.
- Types use `PascalCase`, methods and variables `camelCase`, constants `UPPER_SNAKE_CASE`.

### Types

Let Java infer local types when the initializer makes the type and intent clear. Keep explicit interface types when they
communicate the intended abstraction. Method parameter and return types define the signature contract.

```java
var players = new ArrayList<Player>();
Map<EntityType, List<SpawnableEntity>> cache = createCache();

candidates.

forEach(candidate ->

spawn(candidate));
        if(event instanceof
CreatureSpawnEvent spawnEvent){

handleSpawn(spawnEvent);
}
```

- Prefer diamond inference, inferred lambda parameter types, and pattern matching to redundant types or casts.
- NEVER introduce raw types, unchecked casts, or warning suppressions without a verified need and a reason beside the
  usage. Validate untrusted values before narrowing them.
- Use records for immutable data carriers, enums or sealed types for genuinely closed domains, and classes for identity,
  mutable state, lifecycle, or framework requirements. Records are only shallowly immutable; protect mutable components
  when needed.
- Do not wrap primitives merely to appear strongly typed. Introduce domain types when they enforce meaningful
  constraints or prevent misuse.

### Control flow and simplicity

- Prefer early returns and cohesive methods. No nested ternaries; simple ternaries are fine when readable.
- Prefer exhaustive `switch` expressions or typed lookups for closed-set dispatch when they clarify alternatives.
  Independent guards are not a dispatch ladder.
- Name compound conditions by domain meaning when their intent is obscured. Do not extract trivial predicates to satisfy
  a numerical threshold.
- Name non-obvious thresholds, units, masks, and protocol values. Prefer established platform constants and enums.
  Self-explanatory literals are fine.
- Flatten deep nesting when it improves comprehension. Do not split cohesive methods to meet line limits.
- When extending an already problematic construct, improve the affected portion locally instead of layering on more
  complexity.
- Avoid boolean mode parameters; prefer explicit operations or a closed set of modes. Factual boolean values are valid.
- Avoid pass-through wrappers, speculative options, unused abstractions, unnecessary defensive branches, and generic
  utility classes. Stateless domain operations are valid when they have a clear responsibility.
- NEVER introduce dead code, commented-out implementations, unused imports or parameters, placeholder TODOs, debug
  prints, or emoji in code, comments, or commit messages. Required framework parameters are not dead code.
- Comment intent, constraints, and non-obvious decisions, not statements the code already explains. Use the repository
  logger, not `System.out.println`.

## 4. Modern Java

The Java release and compiler settings in `pom.xml` or the build configuration are the source of truth. Verify feature
and library availability against that target. NEVER introduce preview features unless explicitly enabled by the project.

Prefer language and standard library features when they improve clarity or correctness:

- Pattern matching for `instanceof` and `switch`; record patterns where useful.
- Records, sealed types, and switch expressions where they express the domain naturally.
- Text blocks for genuine multiline text; unnamed variables for intentionally unused values.
- `getFirst()` and `getLast()` when first or last access is intended; indexed access when the index matters.
- Immutable collection factories or snapshots when immutability provides a useful guarantee.

Use streams for clear transformations and aggregations. Prefer loops for early exits, stateful processing, or complex
branching. Do not introduce a feature just because it is modern.

Virtual threads do not relax Bukkit's threading requirements. Use them only for suitable isolated blocking work that
does not access thread-confined server state.

## 5. Spigot and server lifecycle

The platform is **Spigot, not Paper**. The build configuration defines the exact Spigot API and Minecraft target; the
JDK version does not.

- MUST verify new or changed Bukkit/Spigot API usage against the actual dependency. NEVER assume Paper-only APIs,
  events, or schedulers are available.
- NEVER introduce a deprecated API when a supported replacement exists. When no replacement exists, document the reason
  beside the usage.
- Keep Bukkit state and thread-confined operations on the main server thread. Isolate asynchronous I/O and computation;
  return through the Bukkit scheduler before accessing server state that requires it.
- Respect lifecycle ownership. Cancel lifecycle-bound tasks when their owner is destroyed or the plugin shuts down.
  Recheck relevant player, entity, world, and plugin state when asynchronous work completes; do not assume earlier state
  is still valid.
- Prefer the public Spigot API to NMS. When internals are unavoidable, keep them behind the existing project-owned
  abstraction. NEVER introduce mapping, remapping, or reobfuscation workflows, or infer Minecraft versions from NMS
  package names.

## 6. Correctness, security, and performance

### Validation and state

Validate untrusted input at entry points, including commands, configuration, packets, and player-supplied values.
Enforce authorization before protected actions. Keep domain invariants with their owning abstraction; do not repeat
checks an established trusted contract already guarantees.

Java types do not by themselves establish non-nullability. Do not remove guards without proving the relevant invariant.

- Document or annotate nullable public API values. Prefer `Optional` for ordinary absence in project-owned return
  contracts; NEVER use it for fields or parameters. Respect externally imposed signatures.
- Nullable locals are valid when they express local lazy initialization. Do not create helpers just to remove this
  pattern.
- Preserve consistency across state changes and external effects. Consider partial failure, repeated execution,
  ordering, and concurrency when relevant.

### Errors and resources

NEVER silently swallow failures. Propagate or translate errors at the appropriate boundary, preserving useful context
and causes. Recover, retry, or log and continue only when the operation explicitly supports that outcome and state
remains valid. Do not use blanket catches or fallbacks to conceal defects.

Release owned resources and cancel owned tasks on relevant failure and lifecycle paths. Keep secrets and sensitive user
content out of logs, errors, and committed files.

### Performance

Correct and readable first. Avoid obvious unbounded work, unnecessary repeated I/O, and avoidable copies or allocations
when ownership is already clear. A small allocation is not inherently a problem. Measure before introducing
optimizations that make code harder to understand. Use immutable snapshots when they protect a real contract.

## 7. Testing and verification

Read existing tests and follow their conventions. Test observable behavior through meaningful interfaces, not incidental
implementation details.

Prioritize authorization and validation, domain invariants, consequential state transitions, realistic edge cases, and
failure behavior. Add a focused regression test for bug fixes whenever practical.

Run relevant tests, build, and applicable checks before finishing. Inspect the final diff for unrelated changes and
accidental modifications to user work. NEVER claim a check passed unless it actually ran successfully; distinguish
failures, skipped checks, and existing failures. Report important limitations instead of hiding them.

Use specialized skills when applicable rather than duplicating their workflows here:

| Skill                 | Responsibility                                                |
|-----------------------|---------------------------------------------------------------|
| `code-review`         | Review implementation quality and merge risks.                |
| `architecture-review` | Evaluate boundaries, contracts, and architectural trade-offs. |
| `code-simplification` | Reduce complexity while preserving behavior.                  |
| `bug-hunt`            | Investigate latent defects without editing production code.   |
| `patch-bug`           | Diagnose and fix verified defects with regression protection. |
| `write-tests`         | Add meaningful, independently verified tests.                 |
| `document-api`        | Document consumer-facing contracts accurately.                |
| `clean-commit`        | Draft coherent commit plans and messages.                     |

Use these skills when available. They do not override repository constraints or expand the user's requested scope.

## 8. Version control

NEVER stage, commit, amend, rebase, squash, or push without explicit authorization. For commits, present the exact
message and staging scope, then wait for approval. Drafting messages and inspecting diffs are read-only.

Preserve unrelated staged and unstaged work. Recheck the approved scope and inspect the staged diff before committing.
NEVER use destructive Git operations to clean up the working tree.

## Before finishing

- [ ] Scope respected; existing code and user changes preserved.
- [ ] New code follows naming, type, and control-flow conventions without speculative abstractions.
- [ ] Changed interfaces have clear call sites, domain ownership, explicit contracts, and compatible consumers or an
  agreed migration.
- [ ] Validation, authorization, error handling, state consistency, and resource ownership are preserved.
- [ ] Java and Spigot features verified against the actual target; threading and lifecycle constraints respected.
- [ ] Relevant checks executed; failures and verification gaps disclosed accurately.
- [ ] Final diff contains no unrelated changes; no unauthorized Git operations performed.