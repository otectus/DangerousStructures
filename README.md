# Dangerous Structures

A Minecraft Forge mod that turns generated structures into hostile territory. Structures — vanilla and modded — become permanent mob hotbeds where hostile creatures spawn around the clock, regardless of light level or time of day.

## Documentation

Full guides for players, server owners, and modpack authors live in [`docs/`](docs/README.md):

- [Documentation Hub](docs/README.md) — full index of player and pack-maker guides
- [Getting Started](docs/GETTING_STARTED.md) — requirements, installation, and your first 10 minutes
- [Spawning & Difficulty](docs/SPAWNING_AND_DIFFICULTY.md) · [Village Protection](docs/VILLAGE_PROTECTION.md) · [Elites & Equipment](docs/ELITES_AND_EQUIPMENT.md)
- [Commands](docs/COMMANDS.md) · [Configuration](docs/CONFIGURATION.md) · [Compatibility](docs/COMPATIBILITY.md) · [Pack Authors](docs/PACK_AUTHORS.md) · [FAQ](docs/FAQ.md)

## Features

### Core
- **Automatic structure detection** — All registered structures (including modded) are dangerous by default
- **Villages and towns are protected** — Never made dangerous, and natural spawns inside them are blocked by default
- **Structure whitelist/blacklist** — Fine-grained control by ID or tag
- **Mob whitelist/blacklist** — Control which hostile mobs can spawn
- **Dimension filtering** — Allowlist, denylist, or all dimensions
- **Fully server-side** — No client installation required

### Spawning
- **Structure-native mob pools** — Reads each structure's own declared spawn list, so nether fortresses favour blazes and wither skeletons and modded dungeons get the mobs their authors intended
- **Structure piece-aware spawning** — Targets individual rooms and corridors instead of the full bounding box
- **Pack spawning** — Mobs spawn in groups matching vanilla pack sizes
- **Placement validation** — Water mobs stay in water, tall mobs do not suffocate
- **Hazard avoidance** — Skips lava and water positions
- **Difficulty scaling** — Spawn cap and interval scale with Easy/Normal/Hard
- **Initial population** — A group spawns the first time a structure is discovered

### Enhancement
- **Armor system** — Randomized armor with configurable tiers, weights, piece counts and drop chance
- **Elite mobs** — Rare enhanced mobs with boosted stats, glow, custom name and bonus XP
- **Elite affixes** — Eleven named affixes with distinct effects (opt-in)
- **Elite loot** — Datapack-controlled bonus drops
- **Sunlight handling** — Three modes, from none to full fire immunity

### Control
- **Structure profiles** — Per-structure tuning through datapack JSON
- **Boss guard** — Keeps modded bosses out of the spawn pool
- **Compatibility detection** — Warns about known conflicting mods and stands down where appropriate
- **Diagnostics** — `/ds why` explains exactly why spawning is or is not happening where you stand

## Requirements

| | Version |
|---|---|
| Mod | 1.3.0 |
| Minecraft | 1.20.1 |
| Forge | 47.2.0+ |
| Java | 17+ |

## Installation

1. Install [Minecraft Forge](https://files.minecraftforge.net/) for 1.20.1
2. Download the latest `dangerousstructures-x.x.x.jar` from [Releases](https://github.com/otectus/DangerousStructures/releases)
3. Place the JAR in your `mods/` folder
4. Launch the game — config generates on first world load

## Upgrading from 1.1.x and 1.2.x

Existing `dangerousstructures-server.toml` files keep values already written to disk; only newly generated configs or newly added keys receive the current defaults.

| Version | Setting | Change | Why |
|---|---|---|---|
| `1.2.0` | `periodicSpawning.fireMode` | Was permanent Fire Resistance → now `SUNLIGHT_ONLY` | Lava, fire and Fire Aspect work again |
| `1.2.0` | `armor.armorOverwriteExisting` | Was always overwrote → now `false` | Stops destroying vanilla enchanted gear and other mods' equipment |
| `1.2.0` | `other.dimensionMode` | Was overworld/nether/end only → now `DENYLIST` | Modded dimensions work with no setup |
| `1.2.1` | `eliteSpawns.lootTable` | Moved to `dangerousstructures:gameplay/elite_bonus` | Avoids mob-drop injection warnings (old default ID redirects automatically) |
| `1.3.0` | `structures.villagePoiBufferSections` | Added (`4`, range `0-8`) | Suppresses dungeon spawns overlapping nearby active village POIs |
| `1.3.0` | `mobs.honorEmptySpawnOverrides` | Added (`true`) | Honors explicitly empty structure `MONSTER` spawn lists as peaceful |
| `1.3.0` | `periodicSpawning.periodicSpawnType` | Added (`NATURAL` / `REINFORCEMENT`, default `NATURAL`) | Lets packs bypass natural-spawn boss conversion hooks while keeping Forge vetoes |

The 1.1.0/1.1.1-era `sunlightImmunity` and `fireImmunity` keys are ignored — Forge removes unknown config entries before the mod can read them, so set `fireMode` explicitly if you had customised them. In 1.3.0, initial population also respects `minPlayerDistance` (ignoring Spectator players), waits for a non-spectator player within `112` blocks, and honors the structure mob cap.

## Commands

All commands require OP level 2. Available under `/dangerousstructures` or the alias `/ds`.

| Command | Description |
|---------|-------------|
| `/ds status` | Mod status and config summary |
| `/ds why` | **Explain why spawning is or is not happening at your position** |
| `/ds info` | Which structures contain your position |
| `/ds list` | List nearby structures and whether they are dangerous |
| `/ds profile` | Show the datapack profile resolved for this structure |
| `/ds compat` | Report detected conflicting mods and what was done about them |
| `/ds spawns` | Spawn statistics, including spawns blocked by other mods |
| `/ds affixes` | List every elite affix and its weight |
| `/ds spawn` | Force one spawn cycle here, for testing |
| `/ds purge [radius]` | Remove mobs this mod spawned nearby |
| `/ds forget [radius]` | Clear population records so structures repopulate |
| `/ds validate` | Re-run config validation |
| `/ds reload` | Rebuild caches and the structure index |
| `/ds debug [true\|false]` | Show or toggle runtime debug logging (survives config reloads) |

## Configuration

Generated at `world/serverconfig/dangerousstructures-server.toml` on first world load.

### General

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `enabled` | Boolean | `true` | Master enable/disable |
| `autoDetectStructures` | Boolean | `true` | Treat all structures as dangerous. Whitelists are ignored when on. |
| `includeVillages` | Boolean | `false` | Make villages and towns dangerous like any other structure |

### Structure Filtering

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `structureWhitelist` | List | `["minecraft:fortress", ...]` | Structure IDs to make dangerous (manual mode only) |
| `structureTagWhitelist` | List | `[]` | Structure tags to include (manual mode only) |
| `structureBlacklist` | List | `[]` | Structure IDs to NEVER make dangerous (all modes) |
| `structureTagBlacklist` | List | `[]` | Structure tags to NEVER make dangerous (all modes) |
| `excludeVillageLikeStructures` | Boolean | `true` | Also protect structures whose *name* looks like a village or town |
| `villageKeywords` | List | `["village","town","hamlet","homestead","settlement"]` | Name fragments that mark a structure as a town |
| `preventNaturalSpawnsInVillages` | Boolean | `true` | Actively block natural hostile spawns inside protected towns |
| `villagePoiBufferSections` | Integer (0-8) | `4` | Chunk-section safety buffer around active village POIs inside overlapping structures (`0` disables) |

### Mob Filtering

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `mobBlacklist` | List | `["minecraft:ender_dragon", "minecraft:wither"]` | Mobs to exclude |
| `mobWhitelist` | List | `[]` | If non-empty, ONLY these mobs spawn |
| `dimensionSpecificMobs` | Boolean | `true` | Pick mobs from the current biome's spawn list (returns no spawn if empty instead of falling back globally) |
| `useStructureSpawnOverrides` | Boolean | `true` | Prefer a structure's own declared mob list |
| `honorEmptySpawnOverrides` | Boolean | `true` | Treat an explicitly empty structure `MONSTER` spawn list as intentionally peaceful |
| `maxSpawnableMaxHealth` | Double | `100.0` | Never spawn a mob with more base health than this (`0` disables) |
| `respectSpawnRules` | Boolean | `false` | Also apply light-level and biome spawn rules. Largely defeats the mod's purpose. |

### Other

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `dimensionMode` | Enum | `DENYLIST` | `ALLOWLIST`, `DENYLIST` or `ALL` |
| `allowedDimensions` | List | 3 vanilla dims | Active dimensions (ALLOWLIST mode) |
| `deniedDimensions` | List | `[]` | Excluded dimensions (DENYLIST mode) |
| `bufferRadius` | Integer (0-16) | `0` | Extra blocks around structure bounds |
| `debugLogging` | Boolean | `false` | Log each spawn to console |

### Periodic Spawning

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `enabled` | Boolean | `true` | Enable periodic forced spawning |
| `spawnInterval` | Integer (20-6000) | `200` | Ticks between spawn attempts |
| `spawnCapPerStructure` | Integer (1-64) | `8` | Max hostile mobs per structure |
| `maxPositionAttempts` | Integer (1-20) | `10` | Position attempts per cycle |
| `minPlayerDistance` | Integer (0-48) | `6` | Min distance from non-spectator players (applies to periodic spawns and initial population) |
| `chunkSearchRadius` | Integer (2-8) | `4` | Chunk radius for the discovery sweep on join |
| `randomizeInterval` | Boolean | `true` | Add +/-25% jitter |
| `useStructurePieces` | Boolean | `true` | Spawn within individual structure pieces |
| `weightPiecesByArea` | Boolean | `true` | Prefer larger pieces (rooms) |
| `useVanillaSpawnWeights` | Boolean | `true` | Respect spawn weight probabilities |
| `packSpawning` | Boolean | `true` | Spawn mobs in packs |
| `maxPackSize` | Integer (1-8) | `4` | Maximum pack size |
| `scaleCapByStructureSize` | Boolean | `false` | Scale cap by structure footprint |
| `mobsPerChunkArea` | Integer (1-16) | `3` | Mobs per 16x16 area (when scaling) |
| `maxScaledCap` | Integer (1-128) | `32` | Absolute max cap (when scaling) |
| `fireMode` | Enum | `SUNLIGHT_ONLY` | `NONE`, `SUNLIGHT_ONLY` or `FULL_FIRE_RESISTANCE` |
| `persistentMobs` | Boolean | `false` | Prevent spawned mobs from despawning |
| `nightSpawnMultiplier` | Double (1.0-4.0) | `1.0` | Night spawn rate multiplier |
| `openAirSpawns` | Enum | `NEVER` | `NEVER`, `NIGHT_ONLY` or `ALWAYS` |
| `initialPopulationEnabled` | Boolean | `true` | Spawn a group when a structure is first discovered |
| `initialPopulationMin` | Integer (1-16) | `3` | Minimum mobs for initial population |
| `initialPopulationMax` | Integer (1-32) | `6` | Maximum mobs for initial population |
| `initialPopulationMemory` | Enum | `WORLD` | `SESSION` or `WORLD` |
| `periodicSpawnType` | Enum | `NATURAL` | `NATURAL` or `REINFORCEMENT` (`MobSpawnType` for mod-spawned entities) |

> **`openAirSpawns` is the setting to check first if nothing spawns in open-air structures.** Under
> `NEVER`, any position that can see the sky is skipped, so open-air structures — ruins,
> outposts, surface structures (and towns if `includeVillages = true`) — receive no periodic or
> initial spawns at all. `NIGHT_ONLY` is usually what you want on a pack built mostly of surface
> structures.

### Performance

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `discoveryChunkBudget` | Integer (1-128) | `8` | Chunks scanned for structures per tick, per dimension |
| `resolveUnloadedStructureStarts` | Boolean | `true` | Allow loading a structure's origin chunk when out of view distance |
| `unloadedStartResolvesPerTick` | Integer (1-16) | `2` | Cap on those loads per tick |
| `maxColumnScanHeight` | Integer (8-384) | `48` | Max vertical blocks scanned per column |
| `maxFloorsPerColumn` | Integer (1-64) | `8` | Stop after this many valid floors per column |
| `initialPopulationScanAttempts` | Integer (1-200) | `50` | Column scans for the initial population pool |
| `nearbyFloorRetries` | Integer (1-32) | `8` | Attempts to place each extra pack member |
| `packSearchRadius` | Integer (1-16) | `4` | Horizontal radius for pack member positions |

### Armor

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `armorEnabled` | Boolean | `true` | Equip mod-spawned mobs with randomized armor |
| `armorChance` | Double (0.0-1.0) | `1.0` | Chance a mob receives any armor |
| `armorPiecesMin` / `armorPiecesMax` | Integer (0-4) | `4` / `4` | How many pieces to equip |
| `armorOverwriteExisting` | Boolean | `false` | Replace equipment the mob already has |
| `armorDropChance` | Double (0.0-1.0) | `0.085` | Drop chance per piece |
| `allowLeather` … `allowNetherite` | Boolean | all `true` except netherite | Tier pool |
| `tierWeights.*` | Integer (0-1000) | all `1` | Relative weight per tier |

All tier weights default to `1`, which makes every enabled tier equally likely — the pre-1.2.0
behaviour. For a gentler curve try leather `8`, chainmail `4`, iron `3`, gold `2`, diamond `1`.

### Elite Spawns

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `enabled` | Boolean | `false` | Enable elite mobs |
| `compatMode` | Enum | `AUTO` | `AUTO`, `FORCE_ON` or `FORCE_OFF` |
| `spawnChance` | Double (0.0-1.0) | `0.02` | Chance each spawn is elite |
| `healthMultiplier` | Double (1.0-10.0) | `2.0` | Elite health multiplier |
| `damageMultiplier` | Double (1.0-10.0) | `1.5` | Elite outgoing damage multiplier |
| `glowingEffect` | Boolean | `true` | Elites glow through walls |
| `namePrefix` | String | `"Elite"` | Name prefix |
| `nameMode` | Enum | `PREFIX` | `NONE`, `PREFIX`, `AFFIX` or `AFFIX_AND_PREFIX` |
| `nameVisible` | Boolean | `true` | Show the name tag through walls |
| `bonusXP` | Integer (0-500) | `20` | Bonus XP on death |
| `affixesEnabled` | Boolean | `false` | Give elites randomized affixes |
| `affixCountMin` / `affixCountMax` | Integer (0-8) | `1` / `2` | Affixes per elite |
| `affixBlacklist` | List | `[]` | Affix IDs to exclude |
| `lootTable` | String | `dangerousstructures:gameplay/elite_bonus` | Bonus loot table (legacy `entities/elite_bonus` auto-redirects) |

### Environmental Effects

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `applyDarknessEffect` | Boolean | `false` | Apply Darkness to players inside structures |
| `darknessAmplifier` | Integer (0-4) | `0` | Darkness amplifier |
| `playAmbientSounds` | Boolean | `false` | Play ominous cave sounds |
| `ambientSoundInterval` | Integer (40-2400) | `400` | Ticks between sounds |

### Difficulty Scaling

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `enabled` | Boolean | `true` | Enable difficulty scaling |
| `easyCapMultiplier` / `normalCapMultiplier` / `hardCapMultiplier` | Double (0.1-4.0) | `0.5` / `1.0` / `1.5` | Cap multipliers |
| `easyIntervalMultiplier` / `normalIntervalMultiplier` / `hardIntervalMultiplier` | Double (0.25-4.0) | `1.5` / `1.0` / `0.75` | Interval multipliers (lower = faster) |

## Villages and Towns Are Safe

By default this mod will **never** spawn mobs in a village or town, and goes further: it also
blocks vanilla's own natural hostile spawns inside them. Dungeons, fortresses, strongholds,
monuments, outposts and modded dungeon content are unaffected.

Three layers decide what counts as a town, because most village mods tag nothing:

1. **`#minecraft:village`** — vanilla villages, plus everything mods add to that tag.
2. **`#dangerousstructures:never_dangerous`** — a datapack tag shipped with the town tags and
   ids that sit outside `#minecraft:village`, such as `#towns_and_towers:town`, The Missing
   Villages' biome variants, Underground Villages, and Underwater Village.

   This layer exists for the case the heuristic cannot reach: a mod where the *mod itself* is
   the village, but no individual structure is named like one. Underwater Village is the
   example — its structures are called `temple`, `library`, `fountain`, `tower` and so on. The
   answer is to list them, not to start matching namespaces, which would break every mod that
   ships both villages and dungeons.
3. **A name heuristic** (`excludeVillageLikeStructures`) matching `villageKeywords` against the
   structure **path**. This catches town mods nobody has tagged.

> The heuristic matches the path, never the mod id. That distinction matters: a mod named
> `towns_and_towers` also ships pillager outposts, and those must stay dangerous.
>
> `city` is deliberately **not** a keyword, so ancient cities and end cities remain dungeons.

### Making a village-named structure dangerous again

Plenty of hostile content is village-named — bandit villages, occupied villages, ruined
villages. Add those to `#dangerousstructures:always_dangerous`, which overrides all three layers:

```json
{
  "replace": false,
  "values": [
    { "id": "dungeons_arise:bandit_village", "required": false }
  ]
}
```

The mod ships that tag pre-populated for When Dungeons Arise, Cataclysm, Ancient Villages and
a few others.

### Protection settings

| Setting | Effect |
|---|---|
| `includeVillages = false` (default) | This mod never spawns mobs, applies armor, or grants elite status in a town |
| `preventNaturalSpawnsInVillages = true` (default) | Vanilla's own natural monster spawns are blocked inside towns too |
| `villagePoiBufferSections = 4` (default, `0-8`) | Suppresses spawns inside dangerous structure wings within `4` chunk sections of active village POIs (beds, bells, job sites) |

`preventNaturalSpawnsInVillages` only affects **natural** spawns. Raids, zombie sieges,
pillager patrols, spawners, spawn eggs and commands all still work, so village mechanics stay
intact. Set it to `false` if you want vanilla night spawns back while still keeping this mod
out of towns.

Run `/ds why` inside a village to see exactly which rule is protecting it.

## Structure Profiles

Per-structure tuning through datapack JSON, so a pack author can override behaviour without
touching the server config. Profiles live at:

```
data/<your_namespace>/dangerousstructures/profiles/<name>.json
```

Any datapack works, including global loaders such as Paxi (`config/paxi/datapacks/`) and
Moonlight (`moonlight-global-datapacks/`). Changes apply on `/reload`.

```json
{
  "structures": ["minecraft:fortress"],
  "structure_tags": ["minecraft:village"],
  "priority": 10,
  "enabled": true,
  "spawn_cap": 12,
  "spawn_interval": 160,
  "max_pack_size": 5,
  "elite_chance": 0.08,
  "open_air": "NIGHT_ONLY",
  "initial_population_min": 4,
  "initial_population_max": 8,
  "mobs": [
    { "entity": "minecraft:blaze", "weight": 5, "min_count": 1, "max_count": 3 }
  ]
}
```

Only a matcher (`structures` or `structure_tags`) is required. Every other field is optional and
falls through to the server config when omitted. When several profiles match one structure they
are merged highest `priority` first, and the first profile to specify a field wins — so a
narrow, high-priority profile can override one broad tag-scoped profile without restating
everything.

A `mobs` pool replaces the structure and biome lists entirely. Entries naming an entity that is
not installed are skipped, so one datapack can cover several modpacks.

Mistakes are reported in the server log at load time rather than being silently ignored. Use
`/ds profile` in-game to see which profiles matched and what the merged result was.

Ready-made examples are in [`examples/profiles/`](examples/profiles).

## Modpack Compatibility

The mod detects known overlapping mods on startup, logs what it did, and reports it through
`/ds compat`. The policy is always to log and stand down, never to fight another mod.

| Mod | Interaction |
|---|---|
| **Apotheosis** | Already spawns named, glowing, geared elites. This mod's elite system stands down by default (`eliteSpawns.compatMode = AUTO`). |
| **Adaptive Performance Tweaks (Spawn)** | Caps and throttles spawns globally and will veto some spawns. Watch "Blocked by another mod" in `/ds spawns`; add affected mobs to APTweaks' own `allowList` if needed. |
| **Anti Mob Farm** | Reduces loot and XP after repeated kills in one chunk — exactly the pattern this mod encourages. Balance note only. |
| **Respawning Structures** | Also buffs mobs in structures. Use `/ds forget` after a structure regenerates so it repopulates. |
| **Mob Sunscreen** | Already governs mob sun-burning, so `fireMode` is redundant. Consider `fireMode = "NONE"`. |
| **Structure Essentials** | Rewrites structure placement. No action needed. |

### Boss protection

Modded bosses are frequently registered as ordinary monsters, which makes a naive "spawn any
hostile mob" rule dangerous. Three independent guards apply:

1. The entity tags `#dangerousstructures:never_spawn`, `#forge:bosses`, and `#c:bosses`. `#dangerousstructures:never_spawn` is editable by datapack and ships with defaults for Cataclysm, Bosses of Mass Destruction, Mowzie's Mobs, Ice and Fire, Block Factory's Bosses, BrassAmber BattleTowers, Iron's Spells 'n Spellbooks, and Alex's Mobs.
2. `maxSpawnableMaxHealth`, which catches unknown modded bosses automatically.
3. A `canSummon` check for entities that cannot be spawned by command at all.

A second tag, `#dangerousstructures:never_enhance`, marks mobs that may spawn but should not be
given armor or elite status.

## API

Other mods can interact via `DangerousStructuresAPI`:

```java
import com.otectus.dangerousstructures.api.DangerousStructuresAPI;

DangerousStructuresAPI.registerDangerousStructure(new ResourceLocation("mymod", "my_dungeon"));
boolean dangerous = DangerousStructuresAPI.isPositionDangerous(serverLevel, blockPos);
Set<ResourceLocation> registered = DangerousStructuresAPI.getApiRegisteredStructures();
DangerousStructuresAPI.unregisterDangerousStructure(new ResourceLocation("mymod", "my_dungeon"));
```

## How It Works

Three mechanisms work together.

**Structure discovery** is event-driven. Chunks are queued as players come into range of them
and drained with a per-tick budget. Each queued chunk is asked which structures it references —
usually none — rather than every registered structure being asked about every chunk. Resolved
structures are held in a per-dimension index and released when their last chunk unloads.

**Spawn interception** hooks Forge's `SpawnPlacementCheck` and `PositionCheck` to force-allow
hostile spawns inside dangerous structures, bypassing light level and time of day. Placement
type is still validated, so water mobs do not appear on dry land.

**Periodic reinforcement** gives each discovered structure its own schedule. When one is due,
the spawner picks a structure piece weighted by floor area, scans a column for a valid floor,
selects a mob from the structure's own spawn list, and places a pack.

Mobs spawned by either route are marked, so they are enhanced exactly once and can be identified
later by `/ds purge` and the affix behaviour hooks.

## Building from Source

```bash
git clone https://github.com/otectus/DangerousStructures.git
cd DangerousStructures
./gradlew build
```

The built JAR will be in `build/libs/`. Run `./gradlew test` for the unit suite.

## License

This project is licensed under the [GNU General Public License v3.0](LICENSE).
