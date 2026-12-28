# Getting started

Dangerous Structures turns generated structures across your world into permanent hostile hotbeds. Instead of looting a desert temple in broad daylight without seeing a single monster, or lighting up a stronghold until nothing spawns, structures stay dangerous around the clock regardless of light level or time of day — while villages and towns remain protected sanctuaries by default.

## Requirements

Dangerous Structures is **100% server-side** (`displayTest = "IGNORE_SERVER_VERSION"`). It registers no blocks, items, entities, or packets, so players can join a modded server using a completely vanilla client or a client without this mod installed.

| Requirement | Version / Side | Notes |
|---|---|---|
| Minecraft | `1.20.1` (`[1.20.1,1.21)`) | Java Edition |
| Mod loader | Forge `47.2.0+` (`[47,)`) | No Fabric or NeoForge build in this repository |
| Java | `17+` | Standard for Minecraft 1.20.1 |
| Dangerous Structures | `1.3.0` | Required on the **server** (or singleplayer instance); **optional / not needed on clients** |

### Installing

1. Install Minecraft Forge `47.2.0` or newer for Minecraft `1.20.1`.
2. Download `dangerousstructures-1.3.0.jar` and place it in the server's (or singleplayer instance's) `mods/` folder.
3. Launch the game or server and load a world. The server configuration generates automatically at `<world>/serverconfig/dangerousstructures-server.toml` on first world load.

## Controls and keybinds

Dangerous Structures adds **no keybinds, GUIs, items, blocks, or recipes**. Everything works automatically in the world and is managed through `<world>/serverconfig/dangerousstructures-server.toml`, datapacks, and operator commands (`/ds` or `/dangerousstructures`).

## Your first 10 minutes

![Mossy cobblestone dungeon packed with scaled armored skeletons, zombies, and cave spiders](/screenshots/docs/dangerous-structures/enhanced-dungeon-spawners.webp "Upgraded world dungeons reinforce spawners with tougher gear and multi-mob ambush waves.")

1. **Approach a vanilla or modded dungeon (temple, outpost, fortress, stronghold, mansion, modded keep):**
   - As chunks around you enter range, Dangerous Structures indexes nearby dangerous structures automatically using a per-tick chunk budget.
   - The first time a non-spectator player comes within `112` blocks of a discovered structure, **Initial Population** immediately spawns a spread-out group of `3–6` hostile mobs throughout its rooms and corridors (respecting `minPlayerDistance`, the structure's effective mob cap, and protected village/POI areas).
2. **Expect reinforcements and gear:**
   - While you explore inside a dangerous structure, **Periodic Spawning** schedules a reinforcement timer (every `200` ticks / 10 seconds by default, with `±25%` jitter and difficulty scaling) and **Spawn Interception** lets vanilla monster spawns ignore darkness and daylight inside the bounds.
   - Mod-spawned mobs roll for randomized **armor** (leather through diamond by default, filling empty slots only) and undead resist **sunlight ignition** (`fireMode = SUNLIGHT_ONLY`) while still burning normally from lava, campfires, flint and steel, and Fire Aspect.
3. **Visit a village or town safely:**
   - Villages and towns are excluded by default (`includeVillages = false`) and vanilla night monster spawns are also blocked inside them (`preventNaturalSpawnsInVillages = true`). Raids, zombie sieges, patrols, spawners, and spawn eggs still work normally.
4. **Opt in to harder features if you want more challenge:**
   - By default, **Elite Mobs** (`eliteSpawns.enabled`), **Elite Affixes** (`eliteSpawns.affixesEnabled`), and **Atmospheric Effects** (`applyDarknessEffect`, `playAmbientSounds`) are off. Flip them on in `dangerousstructures-server.toml` whenever you want glowing named elites or Warden-style Darkness inside dungeons.
5. **Check any structure live with `/ds why` (if you have cheats/OP level 2):**
   - Stand inside any building and run `/ds why` to see immediately whether the spot is dangerous, a protected village, sky-exposed and skipped (`openAirSpawns = NEVER`), at the monster cap, or filtered by dimension or difficulty.
   - Note that by default `openAirSpawns = NEVER`, so **open-air structures without roofs** (such as pillager outposts or open courtyards) will not receive periodic spawns unless you change `openAirSpawns` to `NIGHT_ONLY` or `ALWAYS` (either globally or via a [structure profile](PACK_AUTHORS.md#structure-profiles)).

## Next steps

- Learn how spawning, mob selection, and difficulty scaling interact in [Spawning and difficulty](SPAWNING_AND_DIFFICULTY.md).
- See how villages are detected and protected in [Village protection](VILLAGE_PROTECTION.md).
- Read about armor rolls, fire modes, elite stats, and all 11 elite affixes in [Elites and equipment](ELITES_AND_EQUIPMENT.md).
- If you run a server or build a modpack, check [Commands](COMMANDS.md), [Configuration](CONFIGURATION.md), [Compatibility](COMPATIBILITY.md), and [Pack authors](PACK_AUTHORS.md).
