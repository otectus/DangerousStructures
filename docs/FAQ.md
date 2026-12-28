# FAQ and troubleshooting

## Spawning & structures

**Nothing is spawning inside a structure. Why?**  
Stand inside the structure and run `/ds why`. It checks and reports every gate in order:
1. Difficulty (fails early on Peaceful)
2. Master switch (`general.enabled`)
3. Dimension filter (`other.dimensionMode`)
4. `doMobSpawning` gamerule (`false` disables hostile spawning)
5. Village protection or `villagePoiBufferSections` POI safety buffer (`PROTECTED`)
6. Structure membership / bounding box
7. Sky exposure (`periodicSpawning.openAirSpawns` / resolved profile `open_air`)
8. Monster count vs. effective cap (`SpawnMath.effectiveCap`)
9. External mod spawn vetoes (`/ds compat` and `/ds spawns`)

**Why don't mobs spawn in open-air ruins, outposts, or surface towns?**  
`periodicSpawning.openAirSpawns` defaults to `NEVER`, which skips any spawn position that can see the sky. Pillager outposts, open ruins, and surface towns with open sky above their floors will not get periodic or initial spawns unless you set `openAirSpawns = "NIGHT_ONLY"` (recommended for surface-heavy modpacks) or `"ALWAYS"`, or override `"open_air"` for those structures in a [structure profile](PACK_AUTHORS.md#structure-profiles).

**Why did a cleared dungeon spawn mobs again, or not repopulate after regeneration?**  
- **New mobs during exploration:** That is **Periodic Spawning** reinforcing the structure while a player is nearby (`periodicSpawning.enabled`). Lower `spawnCapPerStructure` or set `periodicSpawning.enabled = false` to keep only initial population and vanilla spawn interception.
- **Initial population repeating on restart:** Check `periodicSpawning.initialPopulationMemory`. Set it to `WORLD` (the 1.2.0+ default) instead of `SESSION`.
- **Modded structure regeneration (e.g., Respawning Structures):** If another mod regenerates a structure in place, Dangerous Structures still remembers that chunk as already populated. Run `/ds forget [radius]` to let it receive initial population again.

**Why are monsters accumulating forever in old structures?**  
Check `periodicSpawning.persistentMobs`. When `true`, mod-spawned mobs get `setPersistenceRequired()` and never despawn when players leave. Combine that with `initialPopulationEnabled = true` and `/ds validate` specifically warns about entity bloat. Keep `persistentMobs = false` unless you specifically need persistent guards.

## Villages & towns

**Why aren't mobs spawning in a village — even vanilla night zombies?**  
Two settings protect villages by default: `general.includeVillages = false` keeps Dangerous Structures out of towns, and `structures.preventNaturalSpawnsInVillages = true` actively blocks vanilla natural monster spawns there too. Set `preventNaturalSpawnsInVillages = false` if you want vanilla night spawns back while keeping Dangerous Structures disabled in villages, or set `includeVillages = true` to treat villages like dungeons.

**A mod's hostile "bandit village" or "ruined town" is being protected as a village.**  
The village-name heuristic (`villageKeywords`) matches fragments like `village` and `town` in the structure path. Add intentionally hostile settlement IDs to `#dangerousstructures:always_dangerous` in a datapack (or check [Village protection](VILLAGE_PROTECTION.md#making-hostile-villages-dangerous-again) for which mods are already included by default).

**An entire village mod's structures aren't named "village" (like Underwater Village).**  
Add those structure IDs or tags to `#dangerousstructures:never_dangerous` via datapack. Dangerous Structures ships `#dangerousstructures:never_dangerous` pre-populated for Towns & Towers, The Missing Villages, Underground Villages, Undersea Village, and Underwater Village.

## Compatibility & elites

**I enabled `eliteSpawns.enabled = true`, why aren't any elites spawning?**  
Run `/ds status` and `/ds compat`. If **Apotheosis** is installed and `eliteSpawns.compatMode = AUTO` (default), Dangerous Structures stands down its own elite system automatically because Apotheosis already spawns named, glowing, geared elites. Set `eliteSpawns.compatMode = "FORCE_ON"` if you intentionally want both systems active. Also note that mobs in `#dangerousstructures:never_enhance`, `#forge:bosses`, or `#c:bosses`, as well as mobs that already have a custom name (`hasCustomName()`), never roll as elites.

**Another mod (like Adaptive Performance Tweaks) is stopping spawns.**  
Check `Blocked by another mod` in `/ds spawns` or run `/ds compat`. When a spawn limiter vetoes `PositionCheck`, `FinalizeSpawn`, or entity join (`addFreshEntity`), Dangerous Structures respects the veto and records it. Whitelist the affected mobs in that mod's allowlist if you want those structures populated—or if another mod hooks natural spawns specifically, set `periodicSpawning.periodicSpawnType = "REINFORCEMENT"` (`1.3.0`+ also fixes `FinalizeSpawn` null `SpawnGroupData` returns so vanilla mobs like Zombies, Creepers, and Slimes are never misread as cancelled).

**Why aren't modded bosses spawning inside structures?**  
That is intentional: [Boss Guard](COMPATIBILITY.md#boss-guard) filters out entities in `#dangerousstructures:never_spawn`, entities above `maxSpawnableMaxHealth` (`100.0`), and unsummonable entities so bosses like the Warden, Ignis, or Ice and Fire dragons don't randomly flood rooms. If you want a specific high-HP mini-boss allowed, raise or disable `maxSpawnableMaxHealth` (`0`) or use a custom [structure profile](PACK_AUTHORS.md#structure-profiles) (still subject to `BossGuard`).

**Do clients need to install Dangerous Structures?**  
No. It is completely server-side (`displayTest = "IGNORE_SERVER_VERSION"`), sends no packets, and uses plain-text chat and elite names so vanilla clients can join without errors or missing-translation keys.

## Upgrading & uninstalling

**I upgraded from 1.1.x / 1.2.x to 1.3.0 and my settings look different (or unchanged).**  
Forge never overwrites values already present in an existing `<world>/serverconfig/dangerousstructures-server.toml`, while removed keys from 1.1.0/1.1.1 (such as `sunlightImmunity` and `fireImmunity`) are silently dropped by Forge and new keys (`1.3.0` adds `villagePoiBufferSections`, `honorEmptySpawnOverrides`, and `periodicSpawnType`) are appended with defaults only when missing. In `1.3.0`, initial population also waits for a non-spectator player within `112` blocks and respects `minPlayerDistance` and the structure mob cap. See [Upgrading from 1.1.x and 1.2.0](CONFIGURATION.md#upgrading-from-11x-and-120) for exact key changes.

**Can I remove Dangerous Structures from an existing world?**  
Yes. Because it adds no blocks, items, or entities, removing the JAR is safe: existing chunks and inventories are untouched. Mobs already spawned in the world stay as normal vanilla mobs (though permanent attribute modifiers, Glowing, or scoreboard tags already written to surviving mobs remain on those specific mobs until killed or despawned), and `data/dangerousstructures_populated.dat` inside dimension folders is simply ignored.

## Reporting a problem

Include all of the following when opening an issue on the [GitHub issue tracker](https://github.com/otectus/DangerousStructures/issues):

1. Minecraft, Forge, and Dangerous Structures versions (`1.3.0` / `1.20.1`).
2. Output of `/ds why` (standing in the affected structure), `/ds status`, `/ds compat`, `/ds spawns`, and `/ds profile` (if using datapack profiles).
3. Your `<world>/serverconfig/dangerousstructures-server.toml` (and any custom datapack profile/tag JSON).
4. Relevant mod list (especially structure, spawn-limiter, or RPG/difficulty mods) and `logs/latest.log`.
