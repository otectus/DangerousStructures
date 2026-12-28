# Changelog

## [1.3.0] - 2026-12-05

Overhaul targeting correctness, dedicated-server performance on large modpacks, and
modpack integration compatibility.

### Fixed

- **Silent spawn failures in vanilla mob `FinalizeSpawn`.** `MobFactory` previously
  checked `ForgeEventFactory.onFinalizeSpawn(...) == null`, which Forge also returns
  whenever a mob's own `finalizeSpawn` returns `null` (common for vanilla Zombies,
  Creepers, Spiders, Blazes, and Slimes), counting normal spawns as "blocked by another
  mod". `MobFactory` now dispatches `PositionCheck` and `FinalizeSpawn` events directly,
  tracks inline replacement entities via `EntityJoinLevelEvent`, preserves deferred
  `SpecialMobs` replacements, and only records an external block on genuine cancellations.
- **Synchronous origin-chunk loading in `StructureDetection` and `Y = 0` start misses in
  `StructureIndex`.** `StructureDetection#matchIn` no longer calls `StructureManager#startsForStructure`
  (which loads unloaded origin chunks on every vanilla spawn check); it inspects loaded
  chunk references non-blockingly and consults `StructureIndex` for resolved large starts.
  `StructureIndex` now reads `ChunkStatus.STRUCTURE_STARTS` directly so structures whose
  vertical bounds do not cross `Y = 0` are still indexed, and bounds/drops out-of-range
  unloaded chunks in `drain` to eliminate discovery queue spinning.
- **Unreachable spawns and initial population timing.** `SpawnPositionFinder` now requires
  chunks to be actively entity-ticking (`isPositionTicking`) and reads blockstates from the
  loaded chunk once per column. `TickSpawnHandler` defers initial population until a
  non-spectator player is within `112` blocks, respects `doMobSpawning` and profile
  `spawn_interval`, and `StructureSpawner` enforces caps across initial population, skips
  positions beyond `128` blocks from active players, and only marks structures populated
  after placements succeed.
- **Open-air & profile precedence gaps.** `SpawnEventHandler` now respects resolved profile
  `open_air` settings on natural spawn interception (`SpawnPlacementCheck` / `PositionCheck`)
  and skips its own `ds_periodic` mobs on `PositionCheck`. `DangerousStructureRegistry`
  enforces profile `enabled: false` directly during classification, and `MobBehaviourHandler`
  honors `doMobLoot` before dropping elite bonus tables.
- **Mob selector fallback surprises.** Explicit empty `MONSTER` `spawn_overrides` lists
  are distinguished from absent overrides when `mobs.honorEmptySpawnOverrides = true`,
  and `mobs.dimensionSpecificMobs = true` no longer spills the global cross-dimension pool
  into biomes with zero eligible monster spawns.

### Added

- **`structures.villagePoiBufferSections` (`4`, range `0–8`):** Suppresses Dangerous Structures
  spawns and forced natural spawns inside dangerous structure wings that overlap nearby
  active village POIs.
- **`mobs.honorEmptySpawnOverrides` (`true`):** Respects explicit empty monster spawn override
  lists as intentionally peaceful.
- **`periodicSpawning.periodicSpawnType` (`NATURAL` or `REINFORCEMENT`):** Configurable
  `MobSpawnType` for mod-spawned entities so packs can use `REINFORCEMENT` to bypass
  natural-spawn boss conversion hooks while keeping Forge spawn events active.
- **Boss & structure tag coverage:** Added `#forge:bosses` and `#c:bosses` checks in
  `BossGuard`, expanded `#dangerousstructures:never_spawn`, `#dangerousstructures:never_dangerous`,
  and `#dangerousstructures:always_dangerous` (all optional `"required": false` entries), and
  updated `/ds why` / `/ds list` / `/ds spawn` diagnostics.

## [1.2.1] - 2026-09-02

Two data defects found by reading a modded client log, plus one gap in village coverage. No
behaviour changes beyond these; configs and worlds carry over untouched.

### Fixed

- **The elite bonus table lived on a path that invited mob-drop injection.** It was rolled with the
  chest parameter set but shipped as `dangerousstructures:entities/elite_bonus`, and mods that add
  drops to every mob key off exactly that `loot_tables/entities/` prefix. Botania appends its
  beheading pool there, whose conditions need `minecraft:last_damage_player` — a parameter the chest
  context does not carry — so every world load logged seven
  `Parameters [<parameter minecraft:last_damage_player>] are not provided in this context`
  validation warnings for a pool that could never have rolled. The table is now
  `dangerousstructures:gameplay/elite_bonus`, with identical contents.
  **A 1.2.0 config keeps working**: Forge never rewrites a value already present in the user's
  file, so `eliteSpawns.lootTable` still reads `dangerousstructures:entities/elite_bonus` there, and
  that exact string — and only that string — is redirected to the new id at roll time. A pack that
  deliberately points the config at its own `entities/`-path table is unaffected.
- **`#dangerousstructures:never_dangerous` was dropped whole when one referenced tag failed.** It
  listed `#minecraft:village` as a required reference. A third-party mod in the pack referenced a
  structure it does not ship, which made vanilla's own `minecraft:village` tag fail to build, which
  in turn took our tag with it — `Couldn't load tag dangerousstructures:never_dangerous as it is
  missing following references: #minecraft:village` — so every entry in it, including the ten
  village tags that had nothing to do with the failure, stopped protecting anything. The reference
  is now optional like the rest of the list, so a broken neighbour costs only the village entries
  instead of the whole tag. `#minecraft:village` is still consulted directly by `classify` at its
  own precedence level, so nothing about the intended ordering changes.
- **Underwater Village was left unprotected.** The mod names its seventeen structures after the
  buildings they are (`temple`, `library`, `fountain`, `tower`, `dungeon`, gates and houses), so
  none of them matched the village-name heuristic and the mod ships no structure tag to key off.
  All seventeen are now in `#dangerousstructures:never_dangerous`. `underwater_village:dungeon`
  is included, since it is a room inside the village rather than a separate dungeon; add it to
  `#dangerousstructures:always_dangerous` to make just that one hostile.
  This is the shape of gap the name heuristic cannot close on its own: the village is identified
  by the *mod*, not by any individual structure name, and matching on namespace is precisely what
  would break mods like Towns & Towers that ship both villages and pillager outposts.

## [1.2.0] - 2026-09-01

A performance and correctness release. The mod is now cheap enough to run in a heavily modded
pack, and several long-standing spawn bugs are fixed. It also adds a datapack profile system,
elite affixes, and a compatibility layer for mods that overlap with what this one does.

### Migration notes

Three defaults changed deliberately. Existing configs keep whatever they already have; new
configs get the new defaults.

- **`periodicSpawning.sunlightImmunity` / `fireImmunity` is now `periodicSpawning.fireMode`.**
  The new default is `SUNLIGHT_ONLY`, which stops undead burning in daylight but leaves lava,
  fire and Fire Aspect fully effective. Set `fireMode = "FULL_FIRE_RESISTANCE"` to restore the
  1.1.x behaviour. Configs from 1.1.0 that still use the old `sunlightImmunity` key are ignored
  silently, because Forge drops unknown config entries before the mod can see them.
- **`armor.armorOverwriteExisting` defaults to `false`.** Armor now fills only empty slots, so
  vanilla hard-difficulty enchanted gear and equipment applied by other mods survives. Previously
  it was always overwritten with unenchanted replacements. Mobs will visibly carry less
  mod-applied armor as a result; this is the bug fix, not a nerf.
- **`other.dimensionMode` defaults to `DENYLIST`.** Modded dimensions are now active without
  configuration. Set `dimensionMode = "ALLOWLIST"` to restore the old
  overworld/nether/end-only behaviour.

Everything else keeps its 1.1.1 behaviour by default, including the armor tier and piece counts.

### Performance

- **Structure discovery no longer runs every tick.** The main loop could never take its
  early-return because initial population defaults to enabled, so it rescanned every loaded
  chunk against every registered structure 20 times a second. In a pack with 45 structure mods
  that is tens of thousands of structure-manager lookups per player per tick. Discovery is now
  driven by chunk-watch events and drained with a per-tick budget.
- Chunk indexing reads `ChunkAccess#getAllReferences` (typically 0-3 entries) instead of asking
  about every registered structure, and rejects most chunks outright with
  `hasAnyStructureReferences`.
- Point-in-structure tests use `startsForStructure(ChunkPos, Predicate)` -- one chunk read
  rather than a loop over the whole structure registry. This runs on every vanilla spawn attempt.
- Spawn position scans no longer force-load chunks. They now check the chunk is loaded first,
  are clamped to world height, and stop after a configurable scan depth and hit count. A tall
  structure previously cost thousands of block reads per spawn cycle.
- Structure piece weighting is computed once per structure instead of re-summed on every attempt.
- Per-structure spawn schedules replace the single global timer, spreading load across ticks.

### Bug fixes

- **Spawn interval jitter was one-sided.** It could only ever lengthen the interval, despite the
  config documenting a two-sided spread. Now genuinely +/-25%, with a regression test.
- **The night spawn boost read the overworld clock for every dimension.** It now reads the
  dimension being processed, so it correctly never applies in the Nether or the End.
- **Population tracking was dimension-blind and session-only.** It was keyed on a bounding-box
  corner with no dimension, so structures at matching coordinates in different dimensions
  suppressed each other, and every server restart repopulated every structure. It is now keyed
  per dimension by structure id and origin chunk, and can persist to the world.
- **Pack members could spawn on rooftops the pack leader was rejected from**, because the
  nearby-floor search omitted the sky check the main scan applied. All three position searches
  now share one predicate.
- **Water mobs could spawn on dry land** and **tall mobs could suffocate inside ceilings**.
  Placement type and collision are now validated before a mob is added.
- **Armor overwrote existing equipment**, including vanilla enchanted hard-difficulty gear.
- **Elites never rolled on the vanilla spawn path**, so disabling periodic spawning silently
  disabled elites entirely.
- **Elite damage did nothing for skeletons, creepers and other ranged or explosive mobs**,
  because they have no attack-damage attribute. It is applied to outgoing damage instead.
- **API registrations only invalidated half the mod.** There were two independent caches of the
  dangerous-structure set; there is now one.
- **`/ds debug` with no argument failed** despite being documented as `[on/off]`. It now reports
  the current state.
- Elite XP is dropped as orbs instead of being handed directly to the player, so it respects the
  normal XP rules and works with mods such as Clumps.
- `mods.toml` was missing `displayTest`, so clients without the mod were rejected from servers
  running it, contradicting the advertised server-side-only support.

### Villages and towns are protected

Villages and towns are now genuinely off-limits, not merely skipped by auto-detection.

- **The village rule applies in every mode.** Previously it was checked only while
  `autoDetectStructures` was enabled, so a manual whitelist could quietly make villages
  dangerous.
- **Three layers decide what counts as a town**, because most village mods tag nothing:
  `#minecraft:village`; a new datapack tag `#dangerousstructures:never_dangerous`, shipped with
  the town tags that sit outside the vanilla one (`#towns_and_towers:town`, The Missing
  Villages' biome variants, Underground Villages, and others); and a name heuristic matching
  `villageKeywords` against the structure path.
- **The heuristic matches the path, never the namespace.** Matching the namespace would protect
  every structure from a mod named `towns_and_towers` -- including its pillager outposts, which
  are exactly the content that should stay dangerous. `city` is deliberately not a keyword so
  ancient cities and end cities remain dungeons.
- **`#dangerousstructures:always_dangerous`** overrides all of it, for deliberately hostile
  village-named content. Ships pre-populated for When Dungeons Arise bandit and mushroom
  villages, Cataclysm's abandoned and occupied villages, Ancient Villages, and Nova Structures'
  ruined town.
- **`preventNaturalSpawnsInVillages` (new, default true)** goes further and blocks vanilla's own
  natural hostile spawns inside protected towns. Only natural spawns are affected -- raids,
  zombie sieges, pillager patrols, spawners, spawn eggs and commands all still work, so village
  mechanics stay intact.
- Protection wins over danger on overlap, so a village embedded in or overlapping a larger
  dangerous structure stays safe.
- `/ds why` explains which rule is protecting a village, and `/ds list` distinguishes
  "protected village" from "excluded by config".

### Compatibility

- **Boss guard.** Selecting from every monster-category entity type is safe in vanilla but not
  in a pack with a dozen boss mods. Three layers now apply: the datapack-editable entity tag
  `#dangerousstructures:never_spawn`, a max-health threshold that catches unknown modded bosses,
  and a `canSummon` check. Ships with defaults covering Cataclysm, Bosses of Mass Destruction,
  Mowzie's Mobs, Ice and Fire and others.
- **Elite stats use attribute modifiers with stable UUIDs** instead of rewriting base values, so
  they compose with Apotheosis, ApothicAttributes, Scaling Health and similar rather than
  destroying their work.
- **Startup conflict detection** for Apotheosis, Adaptive Performance Tweaks (Spawn), Anti Mob
  Farm, Respawning Structures, Mob Sunscreen and Structure Essentials, reported in the log and
  through `/ds compat`. The policy is to log and stand down, never to fight another mod.
- With Apotheosis installed, the elite system stands down by default, since Apotheosis already
  produces named, glowing, geared elites at a higher rate. Override with
  `eliteSpawns.compatMode`.
- **Spawns vetoed by other mods are counted** and shown in `/ds spawns`. Spawn limiters cancel
  through the same event this mod fires, and before 1.2.0 that was invisible -- the mod simply
  appeared not to work.
- A new `#dangerousstructures:never_enhance` tag marks mobs that may spawn but should not be
  given armor or elite status.

### New features

- **Structure profiles.** Datapack JSON at
  `data/<namespace>/dangerousstructures/profiles/*.json` can override spawn cap, interval, pack
  size, elite chance, open-air behaviour, initial population size, and the mob pool itself, per
  structure or per structure tag. Profiles merge by priority, reload with `/reload`, and report
  their own mistakes in the log. Examples are in `examples/profiles/`.
- **Structure-native mob pools.** The mod now reads a structure's own declared spawn list, which
  is how vanilla makes nether fortresses favour blazes and wither skeletons. Modded structures
  get the mobs their authors intended, with no configuration. Forge structure modifiers are
  respected.
- **Elite affixes.** Eleven named affixes with distinct effects: Vigorous, Brutal, Swift,
  Armored, Unyielding, Regenerating, Resilient, Blazing, Venomous, Withering and Volatile.
  Weighted selection without replacement, configurable count, blacklistable individually.
  Off by default.
- **Elite loot.** Elites killed by a player roll a loot table, overridable by datapack at
  `dangerousstructures:entities/elite_bonus`.
- **Open-air spawn control.** `openAirSpawns` chooses whether sky-exposed positions are usable:
  `NEVER` (the previous behaviour), `NIGHT_ONLY` or `ALWAYS`. Under `NEVER`, open-air structures
  such as villages, outposts and surface towns receive no periodic spawns at all -- worth knowing
  if your pack is mostly surface structures.
- **World-persistent population memory**, so structures are not repopulated after every restart.
- New commands: `/ds why` (explains why spawning is or is not happening where you stand),
  `/ds profile`, `/ds compat`, `/ds affixes`, `/ds spawn`, `/ds purge`, `/ds forget`.

### Internal

- `TickSpawnHandler` went from 594 lines to a ~160-line dispatcher. The create-place-enhance-spawn
  chain, the column scan and the piece-weighting roll were each copy-pasted in two places; the
  duplication is what produced the rooftop pack-member bug, and it is now gone.
- Spawn timing and cap arithmetic take primitives instead of reading config statics, which is
  what makes them unit-testable.
- Test suite grew from 5 tests to 49, covering jitter bounds, cap scaling, piece weighting,
  affix selection, elite naming, population persistence round-trips, and profile parsing.
- Removed the dead datagen run configuration and generated-resources source directory, which
  referenced a provider that never existed.

## [1.1.1] - 2026-03-26

### Bug Fixes
- Fixed double armor and fire resistance application on periodic spawns — mobs spawned by the periodic/initial spawner were getting armor applied twice (once by the spawner, once by the event handler). Periodic-spawned mobs are now tagged to skip the event handler.
- Fixed elite mobs always persisting regardless of `persistentMobs` config — elites now respect the config like all other mobs
- Fixed `/ds info` displaying "128 block range" when the actual search radius is 64 blocks
- Fixed `/ds debug` toggle reverting silently on config reload — runtime debug flag now survives reloads (resets on server stop)

### Performance
- Optimized entity counting in periodic spawner — now uses `getEntitiesOfClass(Mob.class, ...)` instead of fetching all entities (items, XP orbs, arrows, etc.) and filtering
- Switched `/ds list` deduplication from `ArrayList.contains()` (O(n)) to `LinkedHashSet` (O(1))
- Increased `findNearbyFloor` retry count from 4 to 8, improving pack spawn success rate

### Config Changes
- **Breaking:** Renamed `sunlightImmunity` to `fireImmunity` — existing configs with `sunlightImmunity = false` will need to re-set `fireImmunity = false` (default `true` is unchanged)
- Added config comment to `useVanillaSpawnWeights` noting it only applies when `dimensionSpecificMobs` is enabled
- Added config comment to `minPlayerDistance` noting initial population ignores this setting
- Added config comment to `initialPopulationEnabled` noting it ignores `minPlayerDistance`

### New Features
- Added `/ds validate` command — re-runs config validation and reports issues in chat (unknown IDs, contradictory options, cross-option dependency warnings)
- Config validation now warns when `useVanillaSpawnWeights` is enabled but `dimensionSpecificMobs` is disabled
- Added debug logging for periodic spawn position failures (previously only incremented a stat counter silently)

### Code Quality
- Decomposed `TickSpawnHandler` (819 lines) into focused helper classes: `SpawnPositionFinder`, `MobSelector`, `MobEnhancer` (now 595 lines + 304 lines in helpers)
- Extracted 6 hardcoded magic numbers to named constants
- Simplified ambient sound timing logic from `tickCount % interval < 20` to `tickCount % interval == 0`
- Made `populatedStructures` set thread-safe (`ConcurrentHashMap.newKeySet()`)
- Added thread-safety documentation for spawn stat variables
- Made `DangerousStructuresAPI.getRegisteredStructuresInternal()` return an unmodifiable set
- Added unit tests for `SpawnPositionFinder.selectDistributedPositions()` (JUnit 5)

## [1.1.0] - 2026-03-25

### Bug Fixes
- Fixed hostile mobs spawning on Peaceful difficulty — both event-based and periodic spawning now correctly skip Peaceful
- Fixed mobs spawning on structure rooftops instead of inside — added sky exposure filter (`canSeeSky`) to exclude open-air positions
- Fixed armor and Fire Resistance not applying to periodic spawns — enhancements are now applied directly by the spawner rather than relying solely on event handler detection
- Fixed `minPlayerDistance` default of 16 blocks making interior spawns impossible in small structures — reduced to 6 blocks
- Fixed chunk force-loading in periodic spawner — no longer loads unloaded chunks when scanning for structures
- Fixed potential spawn duplication when other mods cancel `FinalizeSpawn` events — canceled spawns are now properly discarded
- Fixed structure caches not invalidating on `/reload` — datapack reloads now correctly clear all caches
- Fixed license mismatch between gradle.properties and mods.toml

### Spawning Improvements
- **Structure piece-aware spawning** — Mobs now spawn within individual structure pieces (rooms, corridors) instead of the full bounding box, dramatically improving spawn accuracy for large structures like Nether fortresses and strongholds
- **Column-based floor finding** — Replaced random Y coordinate picking with downward column scanning, greatly increasing the chance of finding valid spawn positions
- **Pack spawning** — Mobs now spawn in groups of 1-4 matching vanilla biome pack sizes, creating more natural encounters
- **Vanilla spawn weights** — Biome mob selection now respects vanilla spawn weight probabilities instead of uniform random
- **Hazard avoidance** — Spawn positions in or above lava and in water are automatically skipped
- **Minimum player distance** — Mobs won't spawn within 6 blocks of any player (configurable), preventing frustrating instant-spawn deaths
- **Spawn interval jitter** — Randomized +/-25% timing prevents synchronized spawn waves across structures
- **Multi-floor distribution** — Valid floors are collected per column and selected randomly, spreading spawns across multiple levels in multi-story structures
- **Early-exit entity counting** — Monster cap checks now exit as soon as the cap is reached instead of counting every entity
- **Fast-reject gate** — Structure detection now uses `hasAnyStructureAt()` as a cheap pre-check before per-structure iteration

### New Features
- **Initial population** — 3-6 mobs spawn throughout a structure the first time it's discovered each session, guaranteeing structures are populated on arrival (configurable min/max count)
- **Armor system** — Mod-spawned mobs are equipped with randomized armor from a configurable tier pool (leather through netherite) with configurable drop chance
- **Sunlight immunity** — Mod-spawned mobs receive permanent Fire Resistance, preventing undead from burning outside structures
- **Admin commands** — `/ds status`, `/ds info`, `/ds list`, `/ds reload`, `/ds debug [on/off]`, `/ds spawns` (requires OP level 2)
- **Difficulty scaling** — Spawn cap and interval automatically scale with game difficulty (configurable multipliers for Easy/Normal/Hard)
- **Elite mob spawns** — Rare enhanced mobs with boosted health, damage, glowing effect, custom name, and bonus XP on kill (opt-in, disabled by default)
- **Environmental effects** — Darkness effect and ambient cave sounds for players inside dangerous structures (opt-in, disabled by default)
- **Mob persistence** — Optional flag to prevent periodic-spawned mobs from despawning when players leave
- **Night spawn boost** — Configurable spawn rate multiplier that increases frequency at night
- **Structure size-based cap scaling** — Opt-in larger mob caps for larger structures based on footprint area
- **Spawn statistics** — Track spawn attempts, successes, cap rejections, and position failures via `/ds spawns`
- **Config validation** — Unknown structure IDs, mob IDs, and contradictory config options now produce warnings on server start

### API
- **Public mod API** — `DangerousStructuresAPI` class for other mods to register/unregister dangerous structures and query positions

### Configuration
- Added 25+ new config options across 4 new sections: Periodic Spawning (expanded), Difficulty Scaling, Environmental Effects, and Elite Spawns
- Configurable chunk search radius (was hardcoded to 4)
- Configurable max position attempts (was hardcoded to 5, now defaults to 10)
- Shared structure cache between StructureDetection and TickSpawnHandler

### Internal
- Centralized dangerous structure cache in `StructureDetection.getDangerousStructures()`
- Improved code organization with new `command`, `api`, and effect handler packages

## [1.0.0] - 2025-12-01

### Initial Release
- Automatic structure detection with village exclusion toggle
- Structure whitelist/blacklist by ID and tag
- Mob whitelist/blacklist with biome-specific option
- Periodic spawning for daytime surface spawns
- Dimension filtering
- Buffer radius for structure detection
- Server-side only — no client mod required
- Hot-reloadable server config
