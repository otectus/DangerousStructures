# Pack authors

Dangerous Structures supports datapack customization (`pack_format: 15` for Minecraft 1.20.1) through **structure profiles**, **structure/entity tags**, and an overridable **elite bonus loot table**. Any standard datapack location works (`<world>/datapacks/<pack>/`, Paxi's `config/paxi/datapacks/`, or Moonlight's `moonlight-global-datapacks/`), and changes apply live with `/reload`.

## Structure profiles

Structure profiles tune spawning per structure or per structure tag without editing server config.

**File path:**
```text
data/<your_namespace>/dangerousstructures/profiles/<profile_name>.json
```

### Schema reference

Every field except at least one matcher (`structures` or `structure_tags`) is optional. Omitted fields fall back to the server config.

| Field | Type | Default / Fallback | Notes |
|---|---|---|---|
| `structures` | `string[]` | `[]` | List of structure resource IDs (`"minecraft:fortress"`). Profile must specify `structures` and/or `structure_tags`. |
| `structure_tags` | `string[]` | `[]` | List of structure tag IDs without `#` (`"minecraft:village"`). |
| `priority` | `integer` | `0` | Merge order when multiple profiles match the same structure (highest wins per field; ties broken alphabetically by profile ID). |
| `enabled` | `boolean` | `true` | Set `false` to disable matching structures via profile (`ProfileManager.resolve` / `DangerousStructureRegistry` returns `Verdict.EXCLUDED_BY_PROFILE`, disabling **both** periodic/initial spawning and vanilla spawn interception/enhancement; annotated `[disabled by profile]` in `/ds list`). |
| `spawn_cap` | `integer` (`>= 1`) | `periodicSpawning.spawnCapPerStructure` | Base periodic mob cap before difficulty/size scaling. |
| `spawn_interval` | `integer` (`>= 20`) | `periodicSpawning.spawnInterval` | Base periodic spawn interval in ticks. |
| `max_pack_size` | `integer` (`>= 1`) | `periodicSpawning.maxPackSize` | Maximum periodic pack size. |
| `elite_chance` | `double` (`0.0–1.0`) | `eliteSpawns.spawnChance` | Elite roll chance applied to **both** periodic/initial spawns (`MobFactory`) and vanilla-intercepted natural spawns (`SpawnEventHandler#onFinalizeSpawn`) in matching structures. |
| `open_air` | `string` | `periodicSpawning.openAirSpawns` | `"NEVER"`, `"NIGHT_ONLY"`, or `"ALWAYS"` (case-insensitive). Invalid strings log a warning and fall back to config. |
| `initial_population_min` | `integer` (`>= 1`) | `periodicSpawning.initialPopulationMin` | Minimum initial population count (swapped if greater than max). |
| `initial_population_max` | `integer` (`>= 1`) | `periodicSpawning.initialPopulationMax` | Maximum initial population count. |
| `mobs` | `MobEntry[]` | `[]` | Non-empty list replaces structure overrides and biome pools whenever at least one entry is installed and passes `BossGuard.isSelectable`. Uninstalled entries are skipped automatically; if every entry is missing or rejected, selection falls through to structure/biome/global pools. |

Each object in `mobs` supports:

| Field | Type | Default | Notes |
|---|---|---|---|
| `entity` | `string` *(required)* | `—` | Entity resource ID (`"minecraft:blaze"`). Still filtered by `BossGuard.isSelectable`. |
| `weight` | `integer` | `1` | Selection weight (clamped to `>= 1` at spawn time; negative values log a warning). |
| `min_count` | `integer` | `1` | Minimum pack size (`>= 1`). |
| `max_count` | `integer` | `1` | Maximum pack size (`>= min_count`). |

### Priority and merging

When multiple profiles match the same structure, `ProfileManager.resolve` sorts them highest `priority` first (breaking ties by profile `ResourceLocation`) and takes the **first present value** for each field independently — including `mobs`, where the highest-priority profile with a non-empty `mobs` array provides the entire pool rather than concatenating lists. That lets a narrow high-priority profile override just `spawn_cap` or `mobs` on top of a low-priority tag profile without repeating shared settings. Invalid ranges or typos log warnings on `/reload` instead of crashing the datapack reload. Run `/ds profile` inside any dangerous structure to inspect matched profiles and effective merged values.

### Copy-pasteable profile examples

#### Nether Fortress custom mob pool (`nether_fortress.json`)

```json
{
  "structures": ["minecraft:fortress"],
  "priority": 10,
  "spawn_cap": 14,
  "spawn_interval": 160,
  "initial_population_min": 5,
  "initial_population_max": 9,
  "elite_chance": 0.06,
  "mobs": [
    { "entity": "minecraft:wither_skeleton", "weight": 6, "min_count": 1, "max_count": 3 },
    { "entity": "minecraft:blaze",           "weight": 4, "min_count": 1, "max_count": 2 },
    { "entity": "minecraft:skeleton",        "weight": 3, "min_count": 1, "max_count": 3 },
    { "entity": "minecraft:magma_cube",      "weight": 2, "min_count": 1, "max_count": 2 }
  ]
}
```

#### High-threat Ancient City (`ancient_city.json`)

```json
{
  "structures": ["minecraft:ancient_city"],
  "priority": 20,
  "spawn_cap": 20,
  "spawn_interval": 120,
  "elite_chance": 0.15,
  "max_pack_size": 6,
  "initial_population_min": 8,
  "initial_population_max": 14
}
```

#### Disable a structure tag via profile (`disable_ocean_ruins.json`)

```json
{
  "structure_tags": ["minecraft:ocean_ruin"],
  "priority": 50,
  "enabled": false
}
```

#### Open-air surface towns when villages are enabled (`surface_towns.json`)

```json
{
  "structure_tags": ["minecraft:village"],
  "priority": 1,
  "open_air": "NIGHT_ONLY",
  "spawn_cap": 6,
  "spawn_interval": 400,
  "initial_population_min": 2,
  "initial_population_max": 4
}
```

## Structure exclusions and overrides

Dangerous Structures provides four datapack tags. All shipped entries use `"required": false` so missing optional mods never break tag loading.

| Tag | Path | Purpose |
|---|---|---|
| `#dangerousstructures:never_dangerous` | `data/dangerousstructures/tags/worldgen/structure/never_dangerous.json` | Protects listed structures/tags as towns/safe zones (`PROTECTED_VILLAGE`). |
| `#dangerousstructures:always_dangerous` | `data/dangerousstructures/tags/worldgen/structure/always_dangerous.json` | Forces hostile village-named structures to ignore village protection (still respects config blacklists and manual whitelists). |
| `#dangerousstructures:never_spawn` | `data/dangerousstructures/tags/entity_types/never_spawn.json` | Entities that Dangerous Structures will never select or force-allow (bosses, special entities). |
| `#dangerousstructures:never_enhance` | `data/dangerousstructures/tags/entity_types/never_enhance.json` | Entities that may spawn normally but never receive armor, fire resistance/sunlight handling, or elite status/affixes. |

### Example: making a hostile village dangerous (`always_dangerous.json`)

Place at `data/dangerousstructures/tags/worldgen/structure/always_dangerous.json`:

```json
{
  "replace": false,
  "values": [
    { "id": "underwater_village:dungeon", "required": false },
    { "id": "mymod:pirate_town", "required": false }
  ]
}
```

### Example: protecting a custom town structure (`never_dangerous.json`)

Place at `data/dangerousstructures/tags/worldgen/structure/never_dangerous.json`:

```json
{
  "replace": false,
  "values": [
    { "id": "mymod:friendly_outpost", "required": false }
  ]
}
```

### Example: keeping a modded boss or entity unspawnable / unenhanced

Place at `data/dangerousstructures/tags/entity_types/never_spawn.json`:

```json
{
  "replace": false,
  "values": [
    { "id": "mymod:custom_boss", "required": false }
  ]
}
```

Place at `data/dangerousstructures/tags/entity_types/never_enhance.json`:

```json
{
  "replace": false,
  "values": [
    { "id": "mymod:fragile_wisp", "required": false }
  ]
}
```

## Elite bonus loot table

Player-killed elites roll `eliteSpawns.lootTable` (default `dangerousstructures:gameplay/elite_bonus`) with `LootContextParamSets.CHEST` (`origin`, optional `this_entity`, optional `killer_entity`, and killer `luck`), provided the world's `doMobLoot` gamerule is `true` (`MobBehaviourHandler.dropEliteLoot`).

- Override the default table at `data/dangerousstructures/loot_tables/gameplay/elite_bonus.json`, or point `eliteSpawns.lootTable` in server config to your own table under `data/<namespace>/loot_tables/gameplay/...`.
- **Important:** Do **not** place custom elite bonus tables under `loot_tables/entities/` — mods that inject mob-drop pools (such as Botania) attach conditions requiring `minecraft:last_damage_player`, which `LootContextParamSets.CHEST` does not provide.

### Example `elite_bonus.json` override

Place at `data/dangerousstructures/loot_tables/gameplay/elite_bonus.json`:

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "bonus_rolls": 0,
      "entries": [
        {
          "type": "minecraft:item",
          "weight": 25,
          "name": "minecraft:emerald",
          "functions": [
            { "function": "minecraft:set_count", "count": { "min": 2.0, "max": 4.0 } }
          ]
        },
        {
          "type": "minecraft:item",
          "weight": 10,
          "name": "minecraft:diamond"
        },
        {
          "type": "minecraft:empty",
          "weight": 15
        }
      ]
    }
  ]
}
```

## Existing worlds and removal

- **Adding mid-playthrough:** Safe on existing saves. Already-discovered structures near players are indexed when chunks load and receive initial population once (unless `initialPopulationEnabled = false`).
- **World persistence data:** Populated structure start chunks are stored per dimension in `data/dangerousstructures_populated.dat` (`<world>/data/` for the Overworld, `<world>/DIM-1/data/` for the Nether, `<world>/DIM1/data/` for the End, and `<world>/dimensions/<namespace>/<path>/data/` for modded dimensions) when `initialPopulationMemory = WORLD`.
- **Removing the mod:** Safe without corrupting worlds. No custom blocks, items, or entities exist. Any surviving mobs spawned earlier retain vanilla scoreboard tags (`ds_periodic`, `ds_elite`, `ds_affix_<name>`), permanent attribute modifiers, or Glowing until killed/despawned, and `dangerousstructures_populated.dat` is harmlessly ignored.
