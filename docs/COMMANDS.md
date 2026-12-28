# Commands

All commands live under `/dangerousstructures` or the shorthand alias `/ds`, and require operator permission level `2` (or singleplayer cheats). Every command outputs plain-text messages (`Component.literal`) rather than translation keys so vanilla clients without the mod read them cleanly.

## Diagnostic and info commands

| Command | Context | What it does |
|---|---|---|
| `/ds status` | Server / Player | Shows master enable flag, detection mode (`Auto-detect` vs `Manual whitelist`), village protection settings, dimension mode, periodic spawning rate/cap, initial population config, open-air and fire modes, structure spawn list toggle, elite compat status, armor settings, difficulty scaling, debug flag, and `StructureIndex` active/pending counts. |
| `/ds why` | Player only | Explains step-by-step why spawning is or is not happening where you stand: fails early on Peaceful difficulty, then checks master switch, dimension allow/deny, `doMobSpawning = false` gamerule, protected village or `villagePoiBufferSections` POI safety buffer (`match.protectedByPoi()`), dangerous structure membership, resolved profile sky exposure (`openAirSpawns`), resolved spawn interval, current monsters vs. resolved effective cap, and external mod vetoes. |
| `/ds info` | Player only | Reports whether you are inside a dangerous structure, lists all registered structures whose bounding boxes contain your position, and counts `MONSTER` mobs within `64` horizontal / `32` vertical blocks. *(Fails on Peaceful difficulty.)* |
| `/ds list` | Player only | Scans loaded chunks within `periodicSpawning.chunkSearchRadius` chunks around you and lists nearby structures with their center coordinates and classification (`[dangerous]`, `[protected village]`, `[excluded by config]`, `[not whitelisted]`, or `[disabled by profile]`). |
| `/ds profile` | Player only | Lists loaded datapack structure profile count, each profile matching the dangerous structure you are standing in along with its priority, and the merged effective values (highest priority wins per field) alongside whether each came from a profile or server config. *(Fails on Peaceful difficulty; if a profile disables the structure with `enabled: false`, reports that you are not inside a dangerous structure — check `/ds list` for `[disabled by profile]`.)* |
| `/ds compat` | Server / Player | Displays the startup compatibility report (`CompatReport`) for detected overlapping mods (Apotheosis, Adaptive Performance Tweaks Spawn, Anti Mob Farm, Respawning Structures, Mob Sunscreen, Structure Essentials) and any action taken. |
| `/ds spawns` | Server / Player | Shows session spawn statistics: cycle attempts, mobs spawned, initial populations, cap rejections, position failures, spawns blocked by another mod, boss-guard rejections, active indexed structures, and (when run as a player) structures populated in the current dimension. |
| `/ds affixes` | Server / Player | Lists all 11 elite affixes with their resource ID, display name, selection weight, and `[blacklisted]` status from `eliteSpawns.affixBlacklist`. |

## Testing, cleanup, and management commands

| Command | Context | Arguments & defaults | What it does |
|---|---|---|---|
| `/ds spawn` | Player only | None | Forces one `StructureSpawner.runPeriodic` spawn cycle in the indexed `ActiveStructure` containing your position (respecting cap, `minPlayerDistance`, `openAirSpawns`, `128`-block range, and village/POI exclusions) and reports how many mobs spawned. *(Fails on Peaceful difficulty.)* |
| `/ds purge [radius]` | Player only | `radius`: integer `1–256`, default `64` | Discards all `Mob` entities tagged `ds_periodic` (`DSTags.isModSpawned`, i.e., periodic and initial-population mobs, not vanilla natural spawns that were only enhanced) within an inflated cubic bounding box of `radius` blocks around you. *(Fails on Peaceful difficulty.)* |
| `/ds forget [radius]` | Player only | `radius`: integer `16–1024`, default `128` | Clears `PopulationTracker` entries within `radius` blocks (chunk radius `max(1, radius >> 4)`) and resets `initialPopulationChecked` on matching `ActiveStructure` instances so structures repopulate. *(Fails on Peaceful difficulty.)* |
| `/ds validate` | Server / Player | None | Re-runs `DangerousStructures.runConfigValidation` against live registries and config settings, printing warnings for unknown structure/mob IDs, manual mode with no whitelists or API structures, empty `ALLOWLIST` dimensions, `affixesEnabled` with `eliteSpawns.enabled = false`, `persistentMobs` with `initialPopulationEnabled`, or `armorPiecesMin > armorPiecesMax`. |
| `/ds reload` | Server / Player | None | Calls `TickSpawnHandler.invalidateEverything()`, clearing structure/mob/boss-guard caches, wiping `StructureIndex`, and re-seeding discovery chunks around online players. *(Note: datapack JSON profiles and tags require `/reload`.)* |
| `/ds debug [enabled]` | Server / Player | `enabled`: optional boolean (`true` / `false`) | Without an argument, prints current debug state. With `true`/`false`, toggles runtime debug logging (`DSConfig.setRuntimeDebug`) — survives config reloads until server stop. *(Effective debug state is `runtimeDebug \|\| other.debugLogging`, so `/ds debug false` does not silence logging if `other.debugLogging = true` in TOML.)* |
