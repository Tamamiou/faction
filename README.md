# Faction Engine

<p align="center">
  <img src="docs/logo-transparent.png" width="220" alt="Faction Engine logo">
</p>

A data-driven faction framework for NeoForge 1.21.1. Define factions, members, relations and targeting rules with data packs, plus a complete in-game editor and faction flags.

## 1.0.0 Overview

- Factions are fully data-driven and support multiple memberships and inheritance
- Hostile relations use priorities; targeting prefers higher priority and nearer targets
- Same-faction damage has a tolerance threshold before retaliation
- Built-in factions include Undead, Human, Pillager, Pig, Nether, End and Parasite groups
- In-game editor for members, parents, relations, flags and session logs
- 20×40 faction flag editor with held-banner import and local PNG/JPG import
- Creative-only Faction Wand opens the editor on right-click
- Creative and spectator players are never locked as faction targets
- Optional `FACTION_ONLY` mode lets faction relations take over target selection

## 1.0.1

- Fixed entity preview jitter caused by recreating preview entities every frame
- Fixed Iron's Spellbooks Ice Spider preview (zero normal vector)
- Firefly Swarm is an invisible spell projectile and is now marked as having no visible model

## 1.0.2

- Restored all mobs in the entity picker; removed the over-aggressive AI-goal filter
- Added `config/faction_entity_filter.json` with `filtered` and `force_include` lists
- Default filter hides Create: SA modules and spell projectile entities

## 1.1.0

- Entity preview now caches and ticks the preview entity, fixing animation jitter with resource packs and EMF
- Fixed Iron's Spellbooks Ice Spider, Twilight Forest Snow Guardian and Rising Zombie previews
- Corrected Create: SA filter IDs and added summoned swords and technical entities
- Added preview diagnostics for entities without a visible model
- Removed dead client code and obsolete 8×8 flag compatibility branches

## 1.1.1

- Added a Minecraft PE-font project logo
- Added a transparent logo for the README
- Embedded the logo in the mod jar and mod list

## What it does

- Factions are defined entirely by data packs.
- An entity can belong to multiple factions through `parents` inheritance.
- Relations have priorities; target selection picks the highest-priority hostile relation first.
- Faction mobs can target other faction mobs; non-combatants are not given a faction target goal.
- Attacking a faction member angers nearby members that share an `anger` faction.
- Same-faction attackers get a configurable tolerance (default 3 hits) before retaliation.

## Data pack layout

```
data/<namespace>/factions/<id>.json
data/<namespace>/faction_relations/<id>.json
```

File path becomes the faction ID. For example:

`data/example/factions/undead.json` → `example:undead`.

### Faction

```json
{
  "members": ["minecraft:zombie", "minecraft:husk"],
  "parents": ["example:undead"],
  "combatant": true,
  "anger": true,
  "auto_join": false,
  "join_requirements": [
    { "type": "item", "item": "minecraft:rotten_flesh", "count": 16 },
    { "type": "advancement", "advancement": "minecraft:story/kill_a_mob" }
  ]
}
```

- `members`: entity IDs.
- `parents`: faction IDs inherited by members.
- `combatant`: whether this faction's members may use the faction target goal / anger.
- `anger`: whether attacking a member angers nearby members sharing this faction.
- `auto_join`: if true, a player who meets requirements joins automatically (still refuses hostile factions).
- `join_requirements`: optional player-only requirements checked by `/faction join` and auto-join.
  - `item`: `item` + `count`
  - `advancement`: `advancement`

### Relations

```json
{
  "relations": [
    { "a": "example:human", "b": "example:undead", "type": "hostile", "priority": 100 },
    { "a": "example:bandit", "b": "example:good", "type": "hostile", "priority": 50 },
    { "a": "example:hunter", "b": "example:good", "type": "friendly", "priority": 10 }
  ]
}
```

- Relations are symmetric.
- `priority` is used for target selection; higher wins.
- Only hostile relations need to be listed; absence means neutral.

## Example data pack

See `docs/example-data/` (not loaded automatically).

## Commands

- `/faction` or `/faction query` — show your direct factions and inherited factions.
- `/faction join <faction>` — join a faction if requirements pass and it is not hostile to any faction you already have.
- `/faction leave <faction>` — leave a directly joined faction.
- `/faction editor` — open the in-game faction editor (requires cheat/admin permission level 2).

The editor can create/delete factions, rename them, add/remove entity members, set parent/rank, toggle combatant/anger/auto-join, manage hostile/friendly/neutral relations, draw/import flags, and show a session log. Saving writes `world/datapacks/faction_editor` and enables it automatically.

The creative-only **Faction Wand** (`faction:faction_wand`) opens the editor by right-clicking. It has no recipe or loot table, so it cannot be obtained in survival.

Players start with no faction. A player may join multiple non-hostile factions; inherited parent factions are considered when checking hostility.

## Config

`config/faction-common.toml`

- `enabled`
- `target_range`
- `anger_radius`
- `same_faction_tolerance` (default 3)
- `target_mode`:
  - `VANILLA_PLUS_FACTION` — keep vanilla targeting and add faction rules (default)
  - `FACTION_ONLY` — faction relations decide mob targets; non-faction entities keep vanilla behavior

## Notes

- Creative/spectator players are never locked as faction targets.
- A faction target only considers entities with faction data, plus factionless players in `FACTION_ONLY` mode.
- `combatant` is data-driven. Do not mark passive animals as combatants.
- Faction IDs are resolved at server resource reload; use `/reload` after editing data packs.
