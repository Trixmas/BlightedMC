---
name: game-implement
description: Implement settled BlightedMC game content using existing Minecraft and plugin systems. Preserve gameplay contracts, server lifecycle, multiplayer correctness, and vanilla-client compatibility. Verify code and distinguish automated checks from in-game playtesting.
---

# Game Implement

Turn a settled design into working gameplay. Preserve the approved Dungeons-inspired challenge, combat identity and
equipment synergies within vanilla-client survival. Do not simplify away a demanding mechanic merely because
implementation is harder. Extend BlightedMC's existing systems rather than creating a parallel game engine. Follow
`AGENTS.md` for Java, API design, platform, scope, verification, and Git rules.

## 1. Establish the contract

Read the supplied design, issue, or explicit request. Identify triggers, effects, timing, targeting, feedback,
acquisition, rewards, and intended failure or interruption behavior as applicable. Read the actual code and
configuration, including relevant content and consumers. Establish the Minecraft and server API versions from the build;
do not assume Spigot, Paper, NMS, or client capabilities beyond what the repository supports.

Use existing conventions for minor implementation details. Do not silently invent major mechanics, change balance, add
rewards, or redesign progression. If a material decision is missing or impossible under the current platform, explain
the constraint and resolve it before implementing that part. Implement independent settled portions when appropriate.

## 2. Integrate with the game

Locate existing systems for entities, attacks, phases, abilities, items, loot, registries, spawning, recipes, rituals,
displays, configuration, and persistence when relevant. Read real call sites. Prefer a new content definition or
implementation of an existing concept over new infrastructure.

- Keep each gameplay rule with its responsible domain owner. Commands, events, and scheduled callbacks should invoke
  that owner rather than duplicate its rules.
- Use vanilla mechanisms where they express the intended behavior. Verify event semantics, damage and attribute
  behavior, and relevant API availability for the actual target.
- Preserve existing identifiers, persisted formats, registrations, item semantics, and shared contracts unless the
  approved design changes them. Check consumers before changing a shared system.
- Keep balance values near their content definition or in the existing configuration system. Do not introduce a
  configuration framework or expose every constant as an option.
- Use existing presentation conventions and supported assets. Keep visual feedback and gameplay state consistent;
  neither should imply behavior the other does not implement.

Introduce a new abstraction only when the current model cannot correctly express the approved behavior. Keep the
extension local and proportional; do not build for hypothetical future content.

## 3. Implement safe gameplay

Apply relevant checks to the feature, not a mandatory checklist for every item.

### Time, lifecycle, and state

Use explicit units for ticks, durations, health, damage, distances, and probabilities. Keep gameplay timing consistent
with the existing engine; distinguish simulation ticks from wall-clock deadlines when it matters. Preserve server thread
confinement and use existing scheduling facilities.

Define ownership and termination of tasks, temporary entities, displays, attachments, boss bars, listeners, and effects.
Handle death, despawn, unload, world changes, disconnect, cancellation, and plugin shutdown where they affect the
feature. Deferred callbacks must not assume targets remain valid. Cleanup must be safe to repeat and must not remove
resources owned by another feature.

Make phases, cooldowns, and attack transitions consistent. Prevent unintended overlapping attacks, duplicate rewards,
and stale callbacks using the existing lifecycle model. Do not introduce independent timers for behavior already
governed by that model.

### Combat and world interactions

Ensure telegraphs, active damage windows, targeting, hitboxes, and recovery match the design. Keep visual geometry and
actual hit detection aligned. Respect applicable damage cancellation, immunity, attribution, and vanilla mitigation
rules; bypass them only when the approved mechanic explicitly requires it. Avoid unintended recursive damage or ability
activation. For interacting item effects, verify trigger ordering, stacking rules, damage attribution, cooldown
ownership, caps, and whether secondary effects may trigger other effects. Preserve intentional synergies while
preventing accidental infinite loops or duplicated procs. Account for range, line of sight, dimensions, and target
validity when applicable.

Do not mutate unrelated blocks, inventories, or entities. Respect existing world protections and game-mode restrictions
where applicable. Do not force-load chunks, create unbounded scans, or perform expensive work for inactive encounters
without an established need.

### Rewards and multiplayer

Use the existing loot and attribution systems. Enforce eligibility, costs, and limits at the responsible boundary.
Handle repeat events, concurrent requests, inventory capacity, and interrupted operations without duplicate rewards or
lost items. For persistent rewards or resource transfers, use the project's established consistency guarantees; do not
claim atomicity across external operations without evidence.

Ensure multiplayer state is scoped correctly (player, encounter, entity, world, or shared system). Avoid unintended
cross-player cooldowns, duplicated damage, or one player's cleanup terminating another player's content.

## 4. Verify the feature

Run relevant builds and automated tests using repository conventions. Test the consequential rules through their public
contracts where practical: transitions, cooldown boundaries, target eligibility, loot selection, costs, repeated
activation, and cleanup. Use deterministic inputs or controlled randomness for logic tests; statistical sampling is not
a substitute for checking a loot algorithm's contract.

Inspect changed shared-system consumers and confirm the diff contains only intended changes. Verify that generated or
registered content uses the project's actual mechanisms. Do not make unrelated refactors to facilitate tests.

Use an isolated development server and test world when available and authorized. Test with the target client/server
versions and representative gear. For substantial combat or progression content, follow the design's playtest scenarios,
including multiplayer and interruption where relevant. Observe actual behavior rather than inferring it from a
successful build. Exercise elite modifiers and overlapping threats, optimized equipment combinations, high burst damage,
sustained healing, crowd control, terrain strategies and group scaling where relevant. Check whether the implementation
preserves the intended difficulty, not merely whether a player can complete the encounter. Record observed duration,
deaths, resource use and reward outcomes when useful for tuning. Do not modify live worlds, real inventories, or shared
player data for verification.

Distinguish:

- **Automated:** build, tests, or other checks actually executed.
- **Static:** contract and lifecycle paths inspected but not exercised.
- **In-game:** behavior observed on a running test server.

If a server or client is unavailable, state what remains unverified and provide the smallest useful manual playtest
procedure. A successful build establishes compilation, not gameplay correctness, fairness, or balance.

## 5. Report

Keep the report proportional. For substantive content changes:

```text
# <Content name>
Status: Implemented | Partially implemented | Blocked

## Gameplay
What was implemented, including any material deviations or provisional tuning.

## Integration
- `path:line` — existing system or new content extended.

## Verification
| Check | Result |
|---|---|
| Build | PASS / FAIL / NOT RUN |
| Relevant tests | PASS / FAIL / NOT RUN |
| In-game playtest | OBSERVED / NOT RUN |

## Playtest / open issues
Concrete remaining scenarios, design decisions, or limitations.
```

Omit empty sections; do not repeat the diff. State failures and blockers clearly. Never label untested gameplay as
verified or balanced. Do not silently change a design when implementation exposes a gameplay problem; report it and
return the decision to `game-design`.
