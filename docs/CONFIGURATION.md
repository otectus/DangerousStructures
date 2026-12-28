# Configuration

Dangerous Structures has one server configuration file generated on first world load:

| File | Location | Applies to | Reload behavior |
|---|---|---|---|
| Server config | `<world>/serverconfig/dangerousstructures-server.toml` | Server / singleplayer world | Hot-reloads automatically via Forge `ModConfigEvent.Reloading`, rebuilding config caches and resetting resolved structures in `StructureIndex`. |

To apply the same settings automatically to every newly created world, copy your configured `dangerousstructures-server.toml` into the instance's `defaultconfigs/` folder before creating worlds.

## Upgrading from 1.1.x and 1.2.0

Forge keeps values already written in an existing `dangerousstructures-server.toml` and drops unknown keys silently. Only newly generated configs receive new defaults.

| Version | Key | Change / Migration Note |
|---|---|---|
| `1.2.0` | `periodicSpawning.fireMode` | Replaced `sunlightImmunity` (`1.1.0`) and `fireImmunity` (`1.1.1`). New default is `SUNLIGHT_ONLY` (previously permanent Fire Resistance, equivalent to `FULL_FIRE_RESISTANCE`). Old `sunlightImmunity` / `fireImmunity` keys are ignored by Forge — set `fireMode` explicitly if upgrading. |
| `1.2.0` | `armor.armorOverwriteExisting` | Changed default from `true` to `false` so vanilla Hard-difficulty enchanted gear and other mods' equipment are preserved. |
| `1.2.0` | `other.dimensionMode` | Changed default from `ALLOWLIST` to `DENYLIST` so modded dimensions work out of the box. |
| `1.2.0` | `periodicSpawning.initialPopulationMemory` | Added with default `WORLD` (previously session-only). |
| `1.2.1` | `eliteSpawns.lootTable` | Default table moved from `dangerousstructures:entities/elite_bonus` to `dangerousstructures:gameplay/elite_bonus` to avoid mob-drop injection warnings. Existing `1.2.0` configs pointing to the exact string `dangerousstructures:entities/elite_bonus` are automatically redirected to `dangerousstructures:gameplay/elite_bonus` at roll time. |
| `1.3.0` | `structures.villagePoiBufferSections` | Added integer (`0–8`, default `4`) to protect village POIs against overlapping dangerous structures. |
| `1.3.0` | `mobs.honorEmptySpawnOverrides` | Added boolean (default `true`) to honor explicit empty `spawn_overrides` rather than falling back to biome/global pools. |
| `1.3.0` | `periodicSpawning.periodicSpawnType` | Added enum (`NATURAL` / `REINFORCEMENT`, default `NATURAL`) controlling the `MobSpawnType` passed by `MobFactory`. Also in `1.3.0`, initial population waits for a non-spectator player within `112` blocks, respects the structure cap, and enforces `minPlayerDistance` (for non-spectators). |

---

## `[general]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `enabled` | Boolean | `true` | Master enable/disable switch for the entire mod. |
| `autoDetectStructures` | Boolean | `true` | Automatically treat all registered structures (vanilla and modded) as dangerous. When `true`, `structureWhitelist` and `structureTagWhitelist` are ignored. |
| `includeVillages` | Boolean | `false` | When `false`, villages and towns are protected and never receive Dangerous Structures spawns or enhancements. Set `true` to treat villages like ordinary dungeons. |

## `[structures]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `structureWhitelist` | List of ResourceLocations | `["minecraft:fortress", "minecraft:stronghold", "minecraft:monument"]` | Structure IDs treated as dangerous when `autoDetectStructures = false`. |
| `structureTagWhitelist` | List of ResourceLocations | `[]` | Structure tags treated as dangerous when `autoDetectStructures = false` (example: `"minecraft:village"`). |
| `structureBlacklist` | List of ResourceLocations | `[]` | Structure IDs never treated as dangerous. Applies in all modes and overrides auto-detection, whitelists, and `#dangerousstructures:always_dangerous`. |
| `structureTagBlacklist` | List of ResourceLocations | `[]` | Structure tags never treated as dangerous. Applies in all modes and overrides auto-detection and whitelists. |
| `excludeVillageLikeStructures` | Boolean | `true` | Enables the path-only village-name heuristic (`villageKeywords`) when `includeVillages = false`. |
| `villageKeywords` | List of non-blank Strings | `["village", "town", "hamlet", "homestead", "settlement"]` | Case-insensitive fragments matched against structure **paths** (separators `_`, `-`, `/`, spaces stripped; mod namespace ignored). `city` is intentionally excluded. |
| `preventNaturalSpawnsInVillages` | Boolean | `true` | Actively cancels vanilla `MobSpawnType.NATURAL` `MONSTER` spawns inside protected villages/towns. Raids, sieges, patrols, spawners, spawn eggs, and commands still work. |
| `villagePoiBufferSections` | Integer (`0–8`) | `4` | Extra chunk-section radius (`16×16×16` blocks per section) around active village POIs (beds, job sites, bells) where Dangerous Structures reclassifies overlapping dangerous structures as `PROTECTED` (`0` disables; only applies when `includeVillages = false`). |

## `[mobs]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `mobBlacklist` | List of ResourceLocations | `["minecraft:ender_dragon", "minecraft:wither"]` | Entity IDs excluded from forced spawning and natural spawn forcing (ignored if `mobWhitelist` is non-empty). Prefer `#dangerousstructures:never_spawn` for datapacks. |
| `mobWhitelist` | List of ResourceLocations | `[]` | If non-empty, only these entity IDs are selectable by Dangerous Structures (still subject to `MONSTER` category, `canSummon`, `#dangerousstructures:never_spawn`, and `maxSpawnableMaxHealth`). Takes priority over `mobBlacklist`. |
| `dimensionSpecificMobs` | Boolean | `true` | When `true`, periodic and initial spawning falls back to the current biome's monster list after checking profile pools and structure overrides, returning no spawn if the biome has none rather than leaking the global pool across dimensions. |
| `useStructureSpawnOverrides` | Boolean | `true` | Prefer a structure's own declared `MONSTER` spawn overrides (`getModifiedStructureSettings().spawnOverrides()`) before falling back to biome or global pools. |
| `honorEmptySpawnOverrides` | Boolean | `true` | Treat an explicit empty `MONSTER` spawn override list on a structure as intentionally peaceful instead of falling back to biome or global pools. |
| `maxSpawnableMaxHealth` | Double (`0.0–100000.0`) | `100.0` | Rejects any mob whose base `MAX_HEALTH` exceeds this threshold (memoized per session). Set to `0.0` to disable the health-based boss guard. |
| `respectSpawnRules` | Boolean | `false` | Enforces `SpawnPlacements.checkSpawnRules` (including vanilla light-level and block rules) during periodic/initial placement. Enabling largely defeats the mod's darkness bypass. |

## `[other]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `dimensionMode` | Enum (`ALLOWLIST`, `DENYLIST`, `ALL`) | `DENYLIST` | `ALLOWLIST`: only `allowedDimensions` are active; `DENYLIST`: all dimensions except `deniedDimensions` are active; `ALL`: every dimension is active. |
| `allowedDimensions` | List of ResourceLocations | `["minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"]` | Active dimensions when `dimensionMode = ALLOWLIST`. |
| `deniedDimensions` | List of ResourceLocations | `[]` | Excluded dimensions when `dimensionMode = DENYLIST`. |
| `bufferRadius` | Integer (`0–16`) | `0` | Extra blocks added around structure bounding boxes for point-in-structure detection (`0` = exact bounding box). |
| `debugLogging` | Boolean | `false` | Logs spawn overrides, periodic spawns, position failures, and indexing events to the server console. Effective debug state is `runtimeDebug \|\| debugLogging`, so setting this `true` keeps debug logging active even after `/ds debug false`. |

## `[periodicSpawning]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `enabled` | Boolean | `true` | Enables per-structure periodic reinforcement spawning. |
| `spawnInterval` | Integer (`20–6000`) | `200` | Base ticks between periodic spawn attempts (`20` ticks = `1` second). Can be overridden per structure by profiles. |
| `spawnCapPerStructure` | Integer (`1–64`) | `8` | Base maximum `MONSTER` entities allowed inside a structure's bounding box before periodic spawning skips it. |
| `maxPositionAttempts` | Integer (`1–20`) | `10` | Random floor/piece attempts per periodic spawn cycle before giving up. |
| `minPlayerDistance` | Integer (`0–48`) | `6` | Minimum distance in blocks from any non-spectator player in the dimension (`0` disables). Enforced on **both** periodic spawns (leader and pack members) and initial population in `1.3.0`. *(Note: the generated TOML comment still mentions an older 1.1.1 note, but `StructureSpawner.runInitialPopulation` enforces this distance.)* |
| `chunkSearchRadius` | Integer (`2–8`) | `4` | Chunk radius around each player seeded for structure discovery on login, respawn, dimension change, or `/ds reload` (clamped to the server's `viewDistance + 1`), and used by `/ds list`. |
| `randomizeInterval` | Boolean | `true` | Applies symmetric `±25%` jitter to computed periodic spawn intervals (clamped `>= 20` ticks). |
| `useStructurePieces` | Boolean | `true` | Picks inside individual `StructurePiece` boxes instead of the full structure bounding box. |
| `weightPiecesByArea` | Boolean | `true` | Weights piece selection by horizontal floor area (`XSpan * ZSpan`) when `useStructurePieces = true`. |
| `useVanillaSpawnWeights` | Boolean | `true` | Uses spawn weights from profiles, structure overrides, and biome lists. When `false`, eligible entries are picked uniformly. |
| `packSpawning` | Boolean | `true` | Spawns groups matching `SpawnerData` min/max counts; when `false`, spawns `1` mob per attempt. |
| `maxPackSize` | Integer (`1–8`) | `4` | Maximum mobs spawned in a single periodic pack. |
| `scaleCapByStructureSize` | Boolean | `false` | Computes `(xSpan / 16 + 1) * (zSpan / 16 + 1) * mobsPerChunkArea` and takes `min(maxScaledCap, max(difficultyScaledCap, scaled))`. |
| `mobsPerChunkArea` | Integer (`1–16`) | `3` | Mobs per `16x16` chunk area unit when `scaleCapByStructureSize = true`. |
| `maxScaledCap` | Integer (`1–128`) | `32` | Upper limit for structure-size-scaled caps. |
| `fireMode` | Enum (`NONE`, `SUNLIGHT_ONLY`, `FULL_FIRE_RESISTANCE`) | `SUNLIGHT_ONLY` | `NONE`: no sun protection; `SUNLIGHT_ONLY`: clears sky-exposed daytime sun ignition on `ds_periodic` mobs while leaving fire/lava intact; `FULL_FIRE_RESISTANCE`: permanent Fire Resistance effect. |
| `persistentMobs` | Boolean | `false` | Calls `mob.setPersistenceRequired()` on `MobFactory`-spawned mobs so they never despawn. Can cause entity accumulation in long-running worlds. |
| `nightSpawnMultiplier` | Double (`1.0–4.0`) | `1.0` | Divides the difficulty-scaled spawn interval when `level.isNight()` is true in that dimension (`2.0` = twice as fast at night). |
| `openAirSpawns` | Enum (`NEVER`, `NIGHT_ONLY`, `ALWAYS`) | `NEVER` | Controls whether sky-exposed floor blocks are valid for **both** periodic/initial spawns and vanilla natural spawn interception (`SpawnEventHandler`). Set `NIGHT_ONLY` or `ALWAYS` for surface structures without roofs. |
| `initialPopulationEnabled` | Boolean | `true` | Spawns an initial distributed group the first time an eligible structure is discovered and a non-spectator player comes within `112` blocks. Respects `minPlayerDistance`, the structure's effective cap, `128`-block point range, and protected village/POI exclusions. |
| `initialPopulationMin` | Integer (`1–16`) | `3` | Minimum mobs targeted by initial population. (Swapped automatically if greater than `initialPopulationMax`.) |
| `initialPopulationMax` | Integer (`1–32`) | `6` | Maximum mobs targeted by initial population. |
| `initialPopulationMemory` | Enum (`SESSION`, `WORLD`) | `WORLD` | `WORLD` persists populated structure records per dimension in `<world>/.../data/dangerousstructures_populated.dat`; `SESSION` resets on server stop. |
| `periodicSpawnType` | Enum (`NATURAL`, `REINFORCEMENT`) | `NATURAL` | `MobSpawnType` passed to Forge spawn events by `MobFactory`; set `REINFORCEMENT` to bypass natural-only surface boss/conversion hooks while honoring vetoes. |

## `[performance]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `discoveryChunkBudget` | Integer (`1–128`) | `8` | Maximum queued chunks inspected for structure references per tick, per dimension. |
| `resolveUnloadedStructureStarts` | Boolean | `true` | Allows loading out-of-view-distance `StructureStart` origin chunks when a large structure reaches into player range. |
| `unloadedStartResolvesPerTick` | Integer (`1–16`) | `2` | Maximum unloaded origin-chunk lookups allowed per tick per dimension when `resolveUnloadedStructureStarts = true`. |
| `maxColumnScanHeight` | Integer (`8–384`) | `48` | Maximum vertical blocks scanned downward per column when searching for valid floor positions. |
| `maxFloorsPerColumn` | Integer (`1–64`) | `8` | Maximum valid floor positions collected per column scan before stopping early. |
| `initialPopulationScanAttempts` | Integer (`1–200`) | `50` | Number of column scan attempts used to build the candidate floor pool for initial population. |
| `nearbyFloorRetries` | Integer (`1–32`) | `8` | Placement search attempts around the pack leader for each additional pack member. |
| `packSearchRadius` | Integer (`1–16`) | `4` | Horizontal radius (blocks, `±1` Y) searched around the pack leader for pack members. |

## `[armor]` and `[armor.tierWeights]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `armorEnabled` | Boolean | `true` | Equips eligible mod-spawned and structure-intercepted mobs with randomized armor. |
| `armorChance` | Double (`0.0–1.0`) | `1.0` | Probability that an eligible mob rolls for armor pieces. |
| `armorPiecesMin` | Integer (`0–4`) | `4` | Minimum armor slots to equip. (Swapped automatically if greater than `armorPiecesMax`.) |
| `armorPiecesMax` | Integer (`0–4`) | `4` | Maximum armor slots to equip. |
| `armorOverwriteExisting` | Boolean | `false` | If `false`, only empty equipment slots are filled, preserving vanilla Hard enchanted gear and modded equipment. |
| `armorDropChance` | Double (`0.0–1.0`) | `0.085` | Per-piece drop chance set on equipped armor (`0.085` matches vanilla; `0.0` disables drops). |
| `allowLeather` | Boolean | `true` | Include leather armor in the weighted tier pool. |
| `allowChainmail` | Boolean | `true` | Include chainmail armor in the weighted tier pool. |
| `allowIron` | Boolean | `true` | Include iron armor in the weighted tier pool. |
| `allowGold` | Boolean | `true` | Include gold armor in the weighted tier pool. |
| `allowDiamond` | Boolean | `true` | Include diamond armor in the weighted tier pool. |
| `allowNetherite` | Boolean | `false` | Include netherite armor in the weighted tier pool. |
| `tierWeights.leather` | Integer (`0–1000`) | `1` | Selection weight for leather pieces (`0` excludes tier). |
| `tierWeights.chainmail` | Integer (`0–1000`) | `1` | Selection weight for chainmail pieces (`0` excludes tier). |
| `tierWeights.iron` | Integer (`0–1000`) | `1` | Selection weight for iron pieces (`0` excludes tier). |
| `tierWeights.gold` | Integer (`0–1000`) | `1` | Selection weight for gold pieces (`0` excludes tier). |
| `tierWeights.diamond` | Integer (`0–1000`) | `1` | Selection weight for diamond pieces (`0` excludes tier). |
| `tierWeights.netherite` | Integer (`0–1000`) | `1` | Selection weight for netherite pieces (`0` excludes tier). |

## `[environmentalEffects]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `applyDarknessEffect` | Boolean | `false` | Applies `MobEffects.DARKNESS` (`40` ticks, ambient) every second (`20` ticks) to players standing inside a dangerous structure. |
| `darknessAmplifier` | Integer (`0–4`) | `0` | Amplifier for Darkness (`0` = Darkness I, `1` = Darkness II, etc.). |
| `playAmbientSounds` | Boolean | `false` | Plays `SoundEvents.AMBIENT_CAVE` to players inside dangerous structures. |
| `ambientSoundInterval` | Integer (`40–2400`) | `400` | Ticks between ambient cave sounds (checked on `player.tickCount % 20 == 0` and `player.tickCount % ambientSoundInterval == 0`, so multiples of `20` align cleanly). |

## `[eliteSpawns]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `enabled` | Boolean | `false` | Opt-in toggle for elite mob variants. |
| `compatMode` | Enum (`AUTO`, `FORCE_ON`, `FORCE_OFF`) | `AUTO` | `AUTO`: disables DS elites when Apotheosis is loaded; `FORCE_ON`: runs DS elites alongside Apotheosis; `FORCE_OFF`: disables DS elites completely. |
| `spawnChance` | Double (`0.0–1.0`) | `0.02` | Base chance (`2%`) each eligible mob spawns as an elite (overridden per structure for **both** periodic/initial and vanilla-intercepted spawns via profile `elite_chance`). |
| `healthMultiplier` | Double (`1.0–10.0`) | `2.0` | Elite max health multiplier applied via `MULTIPLY_BASE` `AttributeModifier`. |
| `damageMultiplier` | Double (`1.0–10.0`) | `1.5` | Outgoing damage multiplier applied in `LivingHurtEvent` (applies to melee, ranged, and explosion damage). |
| `glowingEffect` | Boolean | `true` | Applies Glowing outline to elite mobs. |
| `namePrefix` | String | `"Elite"` | Prefix string used when `nameMode` is `PREFIX` or `AFFIX_AND_PREFIX`. |
| `nameMode` | Enum (`NONE`, `PREFIX`, `AFFIX`, `AFFIX_AND_PREFIX`) | `PREFIX` | How plain-text custom elite names are constructed. |
| `nameVisible` | Boolean | `true` | Sets `mob.setCustomNameVisible(...)` on named elites. |
| `bonusXP` | Integer (`0–500`) | `20` | Extra XP added to `LivingExperienceDropEvent` (dropped as orbs). |
| `affixesEnabled` | Boolean | `false` | Grants randomized affixes from the 11 `EliteAffix` values. Has no effect if `eliteSpawns.enabled = false`. |
| `affixCountMin` | Integer (`0–8`) | `1` | Minimum number of distinct affixes rolled per elite. (Swapped automatically if greater than `affixCountMax`.) |
| `affixCountMax` | Integer (`0–8`) | `2` | Maximum number of distinct affixes rolled per elite. |
| `affixBlacklist` | List of ResourceLocations | `[]` | Affix IDs to exclude (e.g., `"dangerousstructures:volatile"`). Run `/ds affixes` for all IDs. |
| `lootTable` | String | `"dangerousstructures:gameplay/elite_bonus"` | Loot table rolled with `LootContextParamSets.CHEST` when killed by a player (`""` disables; `dangerousstructures:entities/elite_bonus` auto-redirects). |

## `[difficultyScaling]`

| Key | Type / Range | Default | Effect |
|---|---|---|---|
| `enabled` | Boolean | `true` | Scales periodic spawn cap and spawn interval by world difficulty (Peaceful always skips spawning). |
| `easyCapMultiplier` | Double (`0.1–4.0`) | `0.5` | Periodic cap multiplier on Easy. |
| `normalCapMultiplier` | Double (`0.1–4.0`) | `1.0` | Periodic cap multiplier on Normal. |
| `hardCapMultiplier` | Double (`0.1–4.0`) | `1.5` | Periodic cap multiplier on Hard. |
| `easyIntervalMultiplier` | Double (`0.25–4.0`) | `1.5` | Spawn interval multiplier on Easy (higher = slower). |
| `normalIntervalMultiplier` | Double (`0.25–4.0`) | `1.0` | Spawn interval multiplier on Normal. |
| `hardIntervalMultiplier` | Double (`0.25–4.0`) | `0.75` | Spawn interval multiplier on Hard (lower = faster). |
