# Spawning and difficulty

Dangerous Structures uses an event-driven structure index combined with three coordinated spawning systems so dungeons stay threatening without scanning every chunk every tick.

## How structures are discovered and indexed

Instead of scanning every loaded chunk against the full structure registry every tick, Dangerous Structures indexes structures lazily:

1. **Chunk watch events** (`ChunkWatchEvent.Watch`) and player join/dimension-change/respawn sweeps (`chunkSearchRadius`, default `4` chunks, clamped to the server's `viewDistance + 1`) queue nearby chunk coordinates into a per-dimension `StructureIndex`.
2. **Budgeted drain:** Every server tick, up to `discoveryChunkBudget` (default `8`) queued chunks per dimension are inspected via `ChunkAccess#getAllReferences()`. Most chunks reference zero structures and exit immediately. Out-of-range unloaded chunks are dropped immediately, and borderline unloaded chunks are retried at most `40` times so discovery never busy-loops. Structures disabled by a matching datapack profile (`enabled: false`) are skipped during indexing.
3. **Large-structure start resolution:** If a structure extends into a player's range while its origin (`StructureStart`) chunk is outside view distance, `resolveUnloadedStructureStarts` (default `true`, capped at `unloadedStartResolvesPerTick = 2` per tick) reads the `STRUCTURE_STARTS` status of the origin chunk so large modded dungeons (including structures that do not cross `Y = 0`) are discovered cleanly from their outer edges without loading full chunks on the spawn-event path.
4. **Cleanup on unload:** When all chunks referencing a structure unload, the `ActiveStructure` entry is removed from memory.

All checks respect `bufferRadius` (default `0`, range `0–16` blocks) when testing whether a position lies inside a structure's bounding box, and ignore any dimension rejected by `dimensionMode` (default `DENYLIST`, which enables all vanilla and modded dimensions unless listed in `deniedDimensions`).

## The three spawning systems

On **Peaceful** difficulty, all three systems stop completely — no initial population, no periodic spawns, and no vanilla spawn interception or enhancement. Initial population and periodic spawning also pause when the `doMobSpawning` gamerule is `false` or when no players are in the dimension.

### 1. Initial population

The first time an indexed dangerous structure is ticked with `initialPopulationEnabled = true` (default):

![Armed skeleton guards standing watch inside a sandstone Desert Pyramid entrance](/screenshots/docs/dangerous-structures/desert-temple-armed-guards.webp "Desert Temples populate with armed guardian patrols scaled by structure tier.")

- Dangerous Structures checks `PopulationTracker` to see whether `(structureId, startChunkPos)` in that dimension has already been populated.
- Under the default `initialPopulationMemory = WORLD`, populated structures are saved per dimension in world data (`dangerousstructures_populated`) so restarting the server does not repopulate already-cleared dungeons. Switching to `SESSION` forgets populated flags on server stop. Use `/ds forget [radius]` to clear nearby flags manually.
- It scans up to `initialPopulationScanAttempts` (`50`) columns across structure pieces, collects valid floor blocks, filters out positions that are `PROTECTED` (overlapping villages or `villagePoiBufferSections` POI buffers), beyond `128` blocks from active non-spectator players, or closer than `minPlayerDistance` (`6` blocks by default) to any non-spectator player, and picks between `initialPopulationMin` (`3`) and `initialPopulationMax` (`6`) spots using a **round-robin across scanned piece columns + farthest-point** distribution (`SpawnPositionFinder.selectDistributedPositions`) so mobs spread across rooms rather than stacking in one corner.
- **Initial population gate:** Initial population waits until a non-spectator player is within `112` blocks of the structure bounding box, marks the loaded `ActiveStructure` checked in memory so empty open-air structures do not rescan every tick, respects the structure's effective cap, and writes to `PopulationTracker` only when placements succeed (or existing monsters already fill the cap).

### 2. Vanilla spawn interception

Whenever Minecraft attempts a natural `MobCategory.MONSTER` spawn (`MobSpawnType.NATURAL`) inside a dangerous structure's bounding box (plus `bufferRadius`):

- `SpawnPlacementCheck` and `PositionCheck` (at `EventPriority.HIGH`) force `ALLOW` for any selectable monster passing [Boss Guard](COMPATIBILITY.md#boss-guard) and the resolved `open_air` sky rule, bypassing normal light-level and time-of-day restrictions (`PositionCheck` skips mobs already tagged `ds_periodic` by Dangerous Structures).
- `FinalizeSpawn` applies Dangerous Structures enhancements (armor, fire behavior, and the resolved structure profile `elite_chance`) once to vanilla-spawned monsters inside dangerous structures, skipping mobs in `#dangerousstructures:never_enhance` and skipping mobs already tagged `ds_periodic` by the mod's own spawner.

### 3. Periodic reinforcement

Each indexed dangerous structure tracks its own independent spawn timer (`ActiveStructure.nextSpawnTick`):

- On first discovery, the initial timer is staggered randomly between `1` and `periodicSpawnInterval` ticks (`200` ticks = 10 seconds by default) so structures discovered together do not fire on the same tick.
- When the timer triggers (`StructureSpawner.runPeriodic`):
  1. It counts `MobCategory.MONSTER` mobs inside the structure's bounding box (early-exiting as soon as the cap is reached). If `existing >= cap`, the cycle stops and increments the `Cap rejections` counter in `/ds spawns`.
  2. Otherwise, up to `maxPositionAttempts` (`10`) times, it picks a position inside the structure, verifies it is not `PROTECTED` (village/POI buffer), lies within `128` blocks of an active non-spectator player, and has no non-spectator player closer than `minPlayerDistance` (`6` blocks by default), then picks a mob entry and spawns a pack of up to `maxPackSize` (`4`) mobs within `packSearchRadius` (`4` blocks horizontally, `±1` Y, `nearbyFloorRetries = 8`) using `periodicSpawnType` (`NATURAL` default, or `REINFORCEMENT`). Pack members also apply the `128`-block range, `PROTECTED`, and `minPlayerDistance` checks.
  3. Once at least one mob spawns, the cycle ends and schedules the next timer.

## How mobs are chosen

Both initial population and periodic spawning select mobs via `MobSelector.pickForStructure` in this strict fallback order:

1. **Datapack structure profile `mobs` pool:** If one or more matching [structure profiles](PACK_AUTHORS.md#structure-profiles) define a non-empty `mobs` list and at least one entry is installed and passes `BossGuard.isSelectable`, that pool replaces structure and biome pools entirely. Entries for entities not installed in the pack are skipped; if every entry is missing or rejected, selection falls through to step 2.
2. **Structure's native spawn overrides (`useStructureSpawnOverrides = true`):** Reads `structure.getModifiedStructureSettings().spawnOverrides()` for `MobCategory.MONSTER` (respecting Forge structure modifiers; `PIECE`-scoped overrides apply only when the position lies inside a structure piece). With `honorEmptySpawnOverrides = true` (default), an explicit empty monster list stops selection rather than falling through to biome or global mobs.
3. **Biome monster spawn list (`dimensionSpecificMobs = true`):** Falls back to the monster spawn list of the biome at the spawn position when a structure declares no override; returns no spawn if that biome has no eligible monsters rather than falling through globally.
4. **Global monster pool:** Used only when `dimensionSpecificMobs = false` and none of the above produced an eligible mob — selects uniformly from `mobWhitelist` (if non-empty) or all `MobCategory.MONSTER` entities passing Boss Guard, with a fallback pack size of `1–2`.

All weighted pools obey `useVanillaSpawnWeights` (default `true`; setting `false` makes every eligible mob in the active pool equally likely), and every candidate must pass [Boss Guard](COMPATIBILITY.md#boss-guard) (`MobCategory.MONSTER`, `canSummon()`, not in `#dangerousstructures:never_spawn`, allowed by `mobWhitelist`/`mobBlacklist`, and base max health `<= maxSpawnableMaxHealth`).

## Placement, pieces, and open-air rules

- **Piece-aware spawning (`useStructurePieces = true`):** Rather than picking random coordinates anywhere inside the outer structure bounding box (which includes empty air around L-shaped fortresses or strongholds), the spawner chooses one of the structure's pieces (`StructurePiece`). With `weightPiecesByArea = true`, pieces are weighted by floor footprint (`XSpan * ZSpan`) so large rooms are chosen more often than narrow 1-block corridors.
- **Top-down column floor scan:** Each column scans downward from `min(piece.maxY, worldMaxY - 1)` to `max(piece.minY, worldMinY + 1)`, stopping after `maxColumnScanHeight` (`48`) blocks or `maxFloorsPerColumn` (`8`) valid floors. Multiple floors per column allow multi-story dungeons to populate every level.
- **Valid floor requirements (`SpawnPositionFinder.isValidFloor`):**
  - Chunk is already loaded and actively entity-ticking (`isPositionTicking`, never force-loading chunks during spawning).
  - Block below has a sturdy upper face (`isFaceSturdy(UP)`).
  - Spawn block and block above are air.
  - Block below is **not lava**; spawn block is **not water**.
  - `SpawnValidator.isPositionOk` checks `NaturalSpawner.isSpawnPositionOk` for the mob's `SpawnPlacements.Type` (so aquatic mobs do not spawn on dry floors and land mobs follow placement rules), and `SpawnValidator.fitsAt` verifies `noCollision` and `checkSpawnObstruction` so tall mobs like Endermen do not suffocate in low ceilings. If `respectSpawnRules = true`, vanilla's full `SpawnPlacements.checkSpawnRules` (including darkness checks) is also enforced.
- **Sky exposure (`openAirSpawns`):** Checked against the exact spawn coordinate (`level.canSeeSky(pos)`):
  - `NEVER` (default): Sky-exposed positions are skipped. Roofed interiors work, while completely open-air ruins, courtyards, and surface towns receive no periodic or initial spawns.
  - `NIGHT_ONLY`: Sky-exposed positions are allowed only when `level.isNight()` is true in that dimension.
  - `ALWAYS`: Sky-exposed positions are always allowed.

## Difficulty scaling, structure size, night boost, and jitter

![Two-level stone brick dungeon filled with armored hostile mobs](/screenshots/docs/dangerous-structures/multi-tier-dungeon-encounter.webp "Larger dungeon layouts add vertical ambush danger across stacked chambers.")

### Spawn cap formula

`SpawnMath.effectiveCap` computes the per-structure monster cap in two steps:

```text
baseScaledCap = max(1, (int) (baseCap * difficultyCapMultiplier))
```

If `scaleCapByStructureSize = true`:

```text
chunkArea = (xSpan / 16 + 1) * (zSpan / 16 + 1)
sizeCap   = chunkArea * mobsPerChunkArea
finalCap  = min(maxScaledCap, max(baseScaledCap, sizeCap))
```

Note that structure-size scaling never reduces a structure's cap below `baseScaledCap`, and clamps upward at `maxScaledCap` (default `32`, `mobsPerChunkArea` default `3`).

With default settings (`spawnCapPerStructure = 8`, `difficultyScaling.enabled = true`, `scaleCapByStructureSize = false`):

| Difficulty | Cap multiplier | Effective cap (from base `8`) | Interval multiplier | Effective base interval (from `200` ticks) |
|---|---|---|---|---|
| **Easy** | `0.5` | `4` mobs | `1.5` | `300` ticks (`15s`) |
| **Normal** | `1.0` | `8` mobs | `1.0` | `200` ticks (`10s`) |
| **Hard** | `1.5` | `12` mobs | `0.75` | `150` ticks (`7.5s`) |

### Spawn interval formula

`SpawnMath.effectiveInterval` scales the base interval (default `200` ticks, or the resolved profile's `spawn_interval`) by difficulty, then divides by `nightSpawnMultiplier` (`1.0–4.0`, default `1.0`) when `level.isNight()` is true in that dimension (dimensions with fixed time never trigger night boost), clamping at a floor of `20` ticks:

```text
interval = max(20, (int) (baseInterval * difficultyIntervalMultiplier))
if (level.isNight() && nightSpawnMultiplier > 1.0) {
    interval = max(20, (int) (interval / nightSpawnMultiplier))
}
```

If `randomizeInterval = true` (default), `SpawnMath.applyJitter` applies a symmetric `±25%` random offset (`span = max(1, interval / 4)`, clamped at `>= 20` ticks) so nearby structures do not spawn in synchronized waves.

## Environmental effects (opt-in)

When enabled in `[environmentalEffects]`, `PlayerEffectHandler` checks each `ServerPlayer` once per second (`tickCount % 20 == 0`) while standing inside a dangerous structure:

- **`applyDarknessEffect = true`:** Grants `MobEffects.DARKNESS` for `40` ticks (`2s`, ambient, no particles, icon shown) at amplifier `darknessAmplifier` (`0–4`, where `0` is Darkness I).
- **`playAmbientSounds = true`:** Plays `SoundEvents.AMBIENT_CAVE` (`AMBIENT` source, volume `0.7`, pitch `0.8–1.2`) whenever `player.tickCount % ambientSoundInterval == 0` (default `400` ticks = 20 seconds).
