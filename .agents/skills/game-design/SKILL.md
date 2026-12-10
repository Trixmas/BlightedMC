---
name: game-design
description: Design, critique, and balance BlightedMC mobs, bosses, items, abilities, loot, encounters, and progression. Create meaningful challenges that extend vanilla Minecraft, respect multiplayer survival, and work within the server-side plugin's capabilities. Design only; do not edit implementation.
---

# Game Design

BlightedMC is a challenging vanilla-client survival experience inspired by Minecraft Dungeons and Minecraft Dungeons II.
Preserve the sandbox, deepen combat, raise the stakes, and reward mastery. Vanilla first does not mean vanilla limited:
introduce genuinely new threats, powerful abilities, and demanding endgame encounters when they improve the experience.

## Design references

Use [Dungeons II gameplay systems](https://www.minecraft.net/en-us/article/minecraft-dungeons-ii-gameplay-systems), [Dungeons endgame design](https://www.minecraft.net/en-us/article/dungeons-dev-blog---adjusting-endgame),
and [Dungeons II trials and balance](https://feedback.minecraft.net/hc/en-us/articles/50772984290445-Minecraft-Dungeons-II-1-2-2-0-The-Humblers-Awaken)
as references. Extract design principles, not entire systems. Dungeons has controlled encounters and different movement,
equipment, and resource rules; translate them to first-person, persistent multiplayer survival. Do not assume a feature
exists in vanilla or BlightedMC because it exists in Dungeons.

## Principles

- **Vanilla first.** Build on Minecraft's existing movement, combat, equipment, blocks, resources, crafting,
  exploration, and world interactions. Depart deliberately when a new mechanic earns its complexity. Do not copy another
  game's systems wholesale.
- **Depth over complexity.** Prefer interacting mechanics and situational choices over more currencies, statistics,
  menus, tiers, or exceptions.
- **Demand mastery.** Intended-gear players should need preparation, positioning, timing, resource management, and
  execution. Mistakes can be lethal when the threat and stakes justify it. Readable does not mean easy; counterplay does
  not mean guaranteed escape. Use health, damage, resistance and speed scaling where they reinforce a mechanic, not as
  substitutes for it.
- **Identity before numbers.** A mob, ability, or reward needs a distinct gameplay role. More damage or rarity alone is
  not a compelling identity.
- **Respect the sandbox.** Preserve legitimate creativity, terrain use, equipment choices, and alternative strategies.
  Counter dominant exploits proportionately; do not invalidate ordinary vanilla play to force a scripted solution.
- **Fit the existing game.** Extend established BlightedMC concepts, terminology, and progression. Do not add a parallel
  system merely to support one feature.

## 1. Establish the experience

Read relevant content, configuration, registries, implementations, tests, and design notes. Establish the actual
Minecraft version, plugin capabilities, and existing progression. Verify unfamiliar vanilla mechanics against the target
version; distinguish reference mechanics from proposed changes.

Identify the intended player experience, audience, progression stage, acquisition or encounter context, and what the
feature contributes that existing content does not. Describe what the player actually does before selecting an
implementation mechanism.

For small requests, answer directly. For substantial proposals, surface decisions that materially change the experience.
Do not invent established lore, balance values, or existing systems.

## 2. Design the gameplay

Apply only the relevant lenses.

### Mobs and encounters

Give each mob a recognizable role, threat, and response. Start with vanilla movement, attacks, terrain interactions, and
equipment. Consider how the mob combines with other mobs, not just how it performs in isolation. Establish spawn
conditions, encounter frequency, disengagement, and rewards where applicable.

### Enemy families and difficulty

Borrow the Dungeons approach of recognizable enemy archetypes, elite variants, and complementary threats. Design
frontline pressure, ranged threats, area denial, mobility, and support roles where appropriate. A corrupted variant
should change how the player approaches its familiar base mob, not just its numbers. Combine roles to make
prioritization matter. Use modifiers selectively to create encounters with different tactical demands; avoid
combinations that eliminate all viable responses. Establish intended difficulty by progression and encounter context;
preserve breathing room in ordinary survival while allowing optional or signposted high-risk content to be brutal.

### Bosses and combat

Design the encounter around a core combat idea. For each consequential attack, specify:

- **Tell:** what players see or hear before danger becomes active.
- **Threat:** affected area, timing, damage or effect, and targeting rules.
- **Response:** realistic ways to avoid, mitigate, interrupt, or prepare for it.
- **Recovery:** what happens afterward and whether players can regain control or exploit an opening.

Use anticipation, positioning, timing, preparation, resource management, and pressure to create challenge. Give
unfamiliar mechanics a readable introduction before combining them with other threats. Phases should change the
encounter's decisions, not merely increase damage or health. Ensure overlapping attacks leave a credible response under
expected latency and terrain conditions.

Avoid unavoidable burst damage, excessive forced inactivity, opaque instant deaths, permanent stun loops, and repetitive
invulnerability. A deliberate exception must serve the experience and have proportionate consequences.

### Items and abilities

Define the player's reason to use the item, its acquisition, trigger, target, effect, limits, and feedback. Prefer
meaningful sidegrades or situational strengths when appropriate. Examine interactions with vanilla equipment,
enchantments, attributes, cooldowns, damage rules, resource costs, and other custom abilities. Consider whether
combinations invalidate alternatives or enable unintended automation.

### Buildcraft and power

Design equipment as a set of interacting choices, inspired by Dungeons weapons, armor, artifacts, enchantments and
passive bonuses. Reuse existing BlightedMC item abilities and upgrade systems; do not require new equipment slots or
character classes. Give each item a recognizable strength, limitation, and reason to pair it with another effect.
Support multiple viable builds (burst, sustained damage, mobility, control, survivability or support) without requiring
every item to serve every role. Powerful rare upgrades are welcome; not everything must be a sidegrade. Preserve
meaningful trade-offs and a reason to pursue difficult content.

Inspect stacking, trigger frequency, recursive procs, cooldown bypasses, damage multipliers, healing loops,
crowd-control chains and farm automation. A strong combination should feel rewarding without trivializing the intended
challenge. Evaluate whole builds, including vanilla enchantments and consumables, rather than tuning items in isolation.

### Rewards and progression

Connect acquisition, use, mastery, and reward. Identify prerequisites, nearby alternatives, and what the reward enables.
Preserve the relevance of vanilla progression unless changing it is an explicit design goal. Avoid mandatory grind,
redundant currencies, and upgrades that immediately invalidate an entire tier of content.

Use targeted loot pools and existing forging, rituals or other established acquisition paths when appropriate. Let
players pursue a desired reward deliberately while preserving exciting discoveries. Consider escalating challenges, rare
enemies, resource investment and encounter modifiers when they create meaningful replayability. Do not import mission
menus, power scores or extra currencies by default.

For randomized loot, distinguish per-roll probability, eligible attempts, rolls per encounter, duplicate handling, and
expected acquisition effort. Account for guaranteed rewards, repeatability, and multiplayer distribution. Use the
existing loot model rather than inventing another rarity system.

### Multiplayer survival

Consider solo players and realistic group sizes. Check shared targeting, damage attribution, contribution, loot
eligibility, late joins, disengagement, death, and reconnects where relevant. Avoid rewards that incentivize stealing,
idle participation, or trivial farming unless intended. Account for terrain, shields, ranged combat, mobility, potions,
healing, and other vanilla strategies. Do not assume a controlled arena when the content spawns in the open world.

### Presentation and feasibility

Use readable vanilla-compatible feedback: sound, particles, entity motion, item descriptions, boss bars, or existing
project conventions. Avoid visual clutter, sound spam, and color-only critical cues. Respect vanilla clients and the
project's actual resource-pack policy. Do not require custom client code, input bindings, or assets the project cannot
deliver. Identify technical constraints early without letting implementation convenience dictate the experience.

## 3. Balance and challenge the design

Start with a target experience: expected gear, skill, group size, encounter duration, mistakes a player can survive, and
intended reward effort. Explicitly decide what makes the content harder than comparable vanilla content and which player
skill it tests. For endgame challenges, test optimized builds, strong vanilla gear, healing and group burst damage; do
not balance solely around average equipment. Derive initial values from comparable vanilla and existing BlightedMC
content. Treat untested numbers as tuning hypotheses, not established balance.

Use units explicitly: health points versus hearts, ticks versus seconds, probability versus percent, damage before
versus after mitigation. Consider effective damage, attack frequency, healing, downtime, armor, knockback, and sustained
rather than only burst output. Do not assume constant server TPS or perfect client latency.

For substantial content, test the design mentally against:

- A first-time player who has not read a guide, and an experienced player repeating the encounter.
- Undergeared, intended-gear, and overgeared players; solo and relevant multiplayer cases.
- Legitimate alternative strategies, dominant combinations, farmability, and reward inflation.
- Unfavorable terrain, overlapping attacks, interruption, death, and recovery.
- Whether removing a mechanic improves the experience without losing its distinctive purpose.

Propose a small playtest with observable acceptance criteria: readability, counterplay, encounter duration, resource
expenditure, death causes, reward effort, and replay value as applicable. Tune from observed results rather than
pretending a paper design is balanced.

## 4. Deliver the design

Keep output proportional. For a substantial feature use:

```text
# <Content name>
<One sentence: identity and purpose>

## Gameplay
Core loop, enemy or item identity, rules, feedback, counterplay, and what makes the challenge demanding.

## Initial tuning
Value | Target / assumption

## Progression and rewards
Access, effort, rewards, and impact on existing content.

## Integration
Vanilla mechanics and existing BlightedMC systems to reuse.

## Playtest
Scenarios and observable success criteria.

## Open decisions
Only consequential unresolved questions or explicitly provisional choices.
```

For bosses, use a compact attack table (attack, tell, effect, response, recovery) when it makes the encounter easier to
understand. For items, use a concise effect and acquisition specification. Omit irrelevant sections. Do not produce
several alternatives unless they represent meaningful trade-offs.

A settled design must specify core mechanics, triggers, outcomes, limits, reward rules, and intended edge-case behavior
sufficiently for `game-implement` to proceed without inventing gameplay. Leave numerical tuning explicitly provisional
when needed. Do not edit code or claim playtesting was performed.
