# Faction Engine

Data-driven faction relations for NeoForge 1.21.1.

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

The editor can create/delete factions, rename them, add/remove entity members, set rank, toggle combatant/anger/auto-join, and set hostile/neutral relations. Saving writes `world/datapacks/faction_editor` and enables it automatically.

Players start with no faction. A player may join multiple non-hostile factions; inherited parent factions are considered when checking hostility.

## Config

`config/faction-common.toml`

- `enabled`
- `target_range`
- `anger_radius`
- `same_faction_tolerance` (default 3)

## Notes

- A faction target goal only targets `Mob` entities, not players, unless anger sets a player target.
- `combatant` is data-driven. Do not mark passive animals as combatants.
- Faction IDs are resolved at server resource reload; use `/reload` after editing data packs.
