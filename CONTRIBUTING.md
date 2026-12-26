## Commit Convention

Commits should communicate the intent of a change, remain easy to review, and provide a reliable history for both contributors and automated tooling. These conventions apply equally to manually written and agent-assisted contributions.

### Format

```text
<type>(<scope>): <description> [<part>/<total>] (<issue-id>)
```

- **Type:** the primary purpose of the change.
- **Scope:** the affected feature, module, or subsystem.
- **Description:** a concise, imperative summary of what changes.
- **Sequence:** the position within a series of related commits, when applicable.
- **Issue ID:** the associated Linear issue or subissue, when applicable.

Omit the sequence and issue ID when they do not apply.

### Commit types

| Type | Purpose |
| --- | --- |
| `feat` | Introduce or extend product functionality. |
| `fix` | Correct unintended behavior. |
| `refactor` | Restructure code without changing observable behavior. |
| `perf` | Improve runtime performance or resource usage. |
| `style` | Adjust code formatting without changing behavior or appearance. |
| `docs` | Add or update documentation. |
| `test` | Add, improve, or correct test coverage. |
| `build` | Update build tooling or dependencies. |
| `ci` | Update continuous integration or delivery workflows. |
| `chore` | Perform repository maintenance not covered by another type. |
| `revert` | Revert a previous change. |

Use `fix` or `feat` for changes to the actual user interface, rather than `style`.

### Commit messages

- Use lowercase types and meaningful, consistent scopes.
- Keep the subject concise, specific, and free of trailing punctuation.
- Describe the change itself, not the process used to implement it.
- Reference the most specific issue when working on a parent issue with subissues.
- Use the commit body to explain non-obvious decisions, trade-offs, or migration requirements.
- Mark breaking changes with `!` and explain the impact in a `BREAKING CHANGE:` footer.

```text
fix(grid): normalize fractional grid counts (MX-92)
perf(measure): batch layout reads during dragging
refactor(design): centralize image validation (MX-87)
```

### Commit series

A larger change may be split into a sequence of cohesive commits when doing so makes implementation and review easier.

```text
feat(measure): model box geometry [1/3] (MX-76)
feat(measure): resolve spatial relationships [2/3] (MX-76)
feat(measure): display contextual measurements [3/3] (MX-76)
```

Use sequence numbers for genuinely dependent changes, not unrelated commits sharing an issue. Keep intermediate commits buildable and testable wherever practical.

### Agent-assisted contributions

Contributors remain responsible for the correctness and quality of every submitted change, regardless of how it was produced.

Before committing, contributors and agents must:

- Read the relevant issue, acceptance criteria, and repository instructions.
- Inspect the staged diff and exclude unrelated changes, unintended generated artifacts, and secrets.
- Keep commits focused on a single logical change, including its regression tests.
- Run the relevant checks and verify observable behavior where applicable.
- Report verification limitations honestly. Never claim that checks passed if they were not run.
- Preserve existing work and avoid rewriting shared history without authorization.

Do not create a commit merely because an agent has completed a turn. Commit when a coherent, reviewable change is ready.

For further details, refer to [Conventional Commits](https://www.conventionalcommits.org/) and the [Angular Commit Message Guidelines](https://github.com/angular/angular/blob/22b96b9/CONTRIBUTING.md#-commit-message-guidelines).
