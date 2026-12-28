# Dangerous Structures documentation

Dangerous Structures is a server-side Forge mod for Minecraft 1.20.1 that turns generated structures — vanilla and modded — into active hostile territory around the clock, while keeping villages and towns safe by default.

## For players

Read [Getting started](GETTING_STARTED.md) first, then dive into whichever system you want to understand or tune.

| Page | What it covers |
|---|---|
| [Getting started](GETTING_STARTED.md) | Overview, server/client requirements, controls, and your first 10 minutes exploring structures and villages |
| [Spawning and difficulty](SPAWNING_AND_DIFFICULTY.md) | Initial population, vanilla spawn interception, periodic reinforcement, mob pool priority, difficulty scaling, and environmental effects |
| [Village protection](VILLAGE_PROTECTION.md) | How towns stay safe across three detection layers, the `villagePoiBufferSections` POI buffer, what natural spawns are blocked, overlap rules, and hostile village overrides |
| [Elites and equipment](ELITES_AND_EQUIPMENT.md) | Randomized armor tiers and weights, sunlight and fire modes, elite stat scaling, bonus drops, and all 11 elite affixes |
| [FAQ and troubleshooting](FAQ.md) | Answers for common spawning, surface-structure, village, modpack compatibility, and upgrade questions, plus a bug-report checklist |

## For server owners and pack makers

| Page | What it covers |
|---|---|
| [Commands](COMMANDS.md) | Every `/dangerousstructures` (`/ds`) operator command for diagnostics, live testing, purging mobs, and clearing population memory |
| [Configuration](CONFIGURATION.md) | File location, reload behavior, `defaultconfigs/`, upgrade notes, and every option across all 10 server config sections |
| [Compatibility](COMPATIBILITY.md) | Server-side-only networking, automatic conflict detection, Boss Guard layers, modded structures/dimensions, and the Java API |
| [Pack authors](PACK_AUTHORS.md) | Datapack structure profiles, merge rules, all four structure and entity tags, elite bonus loot table customization, and existing worlds |
