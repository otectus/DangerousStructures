# Village protection

Dungeons are meant to be dangerous; towns are meant to stay safe. By default, Dangerous Structures **never** spawns or buffs mobs inside villages or town structures — and goes a step further by actively blocking vanilla's own night monster spawns inside them.

## Two levels of protection

| Setting | Default | Effect |
|---|---|---|
| `general.includeVillages` | `false` | When `false`, Dangerous Structures never treats villages/towns as dangerous structures — no initial population, no periodic spawns, no armor, and no elites. |
| `structures.preventNaturalSpawnsInVillages` | `true` | When `true`, blocks vanilla's own natural (`MobSpawnType.NATURAL`) `MONSTER` spawns inside protected villages and towns via `SpawnPlacementCheck` and `PositionCheck`. |
| `structures.villagePoiBufferSections` | `4` (`0–8`) | Extra chunk-section radius (`1` section = `16×16×16` blocks) around active village points of interest (beds, job sites, bells) within which overlapping dangerous structures are reclassified as `PROTECTED` (`0` disables). |

### What stays intact inside protected villages

`preventNaturalSpawnsInVillages` only cancels `MobSpawnType.NATURAL` spawns of `MobCategory.MONSTER`. The following village mechanics continue to work normally:

- Pillager **raids** and **patrols**
- **Zombie sieges**
- Dungeon **spawners** (if one exists nearby)
- **Spawn eggs** and `/summon` commands
- Passive mobs, villagers, and iron golems

Set `preventNaturalSpawnsInVillages = false` if you want vanilla night-time monster spawns back inside villages while still keeping Dangerous Structures' own spawners and armor/elite buffs out of towns.

## How villages and towns are recognized

Many village and town mods do not add their structures to `#minecraft:village`. Because of that, Dangerous Structures checks **three layers** (`DangerousStructureRegistry.isVillageLike`):

1. **`#dangerousstructures:never_dangerous`:** A shipped structure tag containing village tags and structure IDs that sit outside vanilla's tag:
   - `#minecraft:village` (optional reference)
   - `#towns_and_towers:town`
   - `#themissingvillages:small_village`, `medium_village`, `large_village`, `bamboo_village`, `jungle_village`, `mangrove_village`, `sparse_village`, `swamp_village`
   - `#underground_villages:underground_village`
   - `dwarfs_tyranny:village`
   - `nova_structures:village_jungle`, `nova_structures:village_swamp`, `nova_structures:hamlet`
   - `mmv:village_dark_forest`, `mmv:village_jungle`, `mmv:village_swamp`
   - `skyvillages:skyvillage`
   - `lios_outlandish_villages:hobbit_village`
   - `warped_villager_outpost:warped_villager_outpost`
   - `basalt_watchtower:basalt_watchtower`
   - `end_villager_outpost:end_villager_outpost`
   - `seavil:undersea_village`, `seavil:undersea_village_skylands`
   - All 17 structures from **Underwater Village** (`underwater_village:cold_big_gate`, `cold_broken_house`, `cold_fountain`, `cold_gate`, `dungeon`, `library`, `ruins`, `shrine`, `small_gate`, `temple`, `temple_broken`, `temple_ruins`, `tower`, `warm_big_gate`, `warm_broken_house`, `warm_fountain`, `warm_gate`) — because Underwater Village names its buildings after building types rather than "village", and ships no tag.
2. **`#minecraft:village`:** Checked directly by `DangerousStructureRegistry` as well, so even if a third-party broken tag drops `#minecraft:village` elsewhere, vanilla and mod-tagged villages remain protected.
3. **Village-name heuristic (`excludeVillageLikeStructures = true`):** Matches `structures.villageKeywords` (default: `["village", "town", "hamlet", "homestead", "settlement"]`) against the structure **path** only:
   - **Never matches the mod namespace:** A mod named `towns_and_towers` also adds pillager outposts (`towns_and_towers:pillager_outpost_badlands`). Matching only the path keeps outposts dangerous while protecting `towns_and_towers:village_forest`.
   - **Separator-insensitive and case-insensitive:** Characters `_`, `-`, `/`, and spaces are stripped before comparison, so `homesteads:forest_home_steads` still matches `homestead`.
   - **`city` is intentionally excluded:** Vanilla `minecraft:ancient_city`, `minecraft:end_city`, and modded sunken cities stay dangerous dungeons rather than being misclassified as towns.

## Full structure classification precedence

When deciding whether any structure is `DANGEROUS`, `PROTECTED_VILLAGE`, `EXCLUDED_BY_CONFIG`, `NOT_WHITELISTED`, or `EXCLUDED_BY_PROFILE`, `DangerousStructureRegistry.classify` applies rules in this exact order:

1. **Config blacklists (`structureBlacklist`, `structureTagBlacklist`):** Always wins -> `EXCLUDED_BY_CONFIG`.
2. **Hostile village override (`#dangerousstructures:always_dangerous`):** If a structure is in `#dangerousstructures:always_dangerous`, it skips village protection (`isVillageLike`) even when `includeVillages = false`. *(Note: if `autoDetectStructures = false`, it still must appear in `structureWhitelist`, `structureTagWhitelist`, or an API registration to avoid `NOT_WHITELISTED`.)*
3. **Village protection (`!includeVillages && isVillageLike(...)`):** Any match across `#dangerousstructures:never_dangerous`, `#minecraft:village`, or `villageKeywords` -> `PROTECTED_VILLAGE`.
4. **Manual whitelist check (`!autoDetectStructures`):** When auto-detection is off, structures not in `structureWhitelist`, `structureTagWhitelist`, or `DangerousStructuresAPI` -> `NOT_WHITELISTED`.
5. **Structure profile enabled check (`enabled: false`):** Disabled profiles -> `EXCLUDED_BY_PROFILE`.
6. **Otherwise:** `DANGEROUS`.

### Overlap rule: protection wins over danger

If a dangerous structure's bounding box (or `bufferRadius`) overlaps a protected village at the same coordinates, `StructureDetection` returns `PROTECTED`. Additionally, on a live `ServerLevel` when `includeVillages = false` and `structures.villagePoiBufferSections > 0` (default `4` chunk sections, up to ~64 blocks), any position inside a dangerous structure where `level.sectionsToVillage(SectionPos.of(pos)) <= villagePoiBufferSections` is reclassified as `PROTECTED` (`protectedByPoi = true`). That keeps dungeon wings overlapping nearby village beds, job sites, and bells from spawning or enhancing hostiles (and blocks vanilla natural monster spawns in that overlapping wing when `preventNaturalSpawnsInVillages = true`), without affecting ordinary wilderness outside dangerous structures.

## Making hostile villages dangerous again

Plenty of mods add deliberately hostile settlements — bandit camps, abandoned villages, or occupied towns. Dangerous Structures ships `#dangerousstructures:always_dangerous` pre-populated with:

- **When Dungeons Arise:** `dungeons_arise:bandit_village`, `dungeons_arise:mushroom_village`
- **L_Ender's Cataclysm:** `cataclysm:abandoned_village`, `cataclysm:desert_occupied_village`, `cataclysm:sunken_city`
- **Dwarf's Tyranny:** `dwarfs_tyranny:abandoned_village`
- **Ancient Villages:** `ancientvillages:ruined_village`, `ancientvillages:agricultural`, `ancientvillages:commercial`, `ancientvillages:industrial`, `ancientvillages:military`, `ancientvillages:lost_forge`, `ancientvillages:silent_cemetery`
- **Nova Structures:** `nova_structures:ruin_town`
- **Better Archeology:** `betterarcheology:villager_grave`

To force any other village-named structure (for example `underwater_village:dungeon`) back to dangerous, add it to `#dangerousstructures:always_dangerous` in a datapack — see [Pack authors](PACK_AUTHORS.md#structure-exclusions-and-overrides).

To check why any specific location is protected or dangerous, stand there and run `/ds why`.
