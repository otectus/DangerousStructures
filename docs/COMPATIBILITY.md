# Compatibility

Dangerous Structures is built to coexist with large Forge 1.20.1 modpacks. When another mod overlaps with part of its behavior, the design policy (`CompatReport`) is to detect, log, and stand down rather than escalate event priorities or undo another mod's cancellation.

## Server-side-only multiplayer

- `mods.toml` sets `displayTest = "IGNORE_SERVER_VERSION"`.
- No blocks, items, entities, recipes, or network packets are registered.
- All chat messages, command feedback, and elite mob names use `Component.literal(...)` plain text instead of translation keys, so clients without the JAR never see raw translation keys.
- Installing on clients is completely optional (only needed if you play singleplayer/LAN hosts).

## Automatic mod detection (`/ds compat`)

On `ServerStartedEvent`, `CompatReport.detect()` checks `ModList` for six specific mod IDs, logs findings to the server log, and exposes them via `/ds compat` *(the cached `/ds compat` notes reflect startup state, while `elitesActive()` / `elitesSuppressed()` react immediately to config hot-reloads)*:

| Detected mod (`modId`) | Interaction & recommended action |
|---|---|
| **Apotheosis** (`apotheosis`) | Apotheosis spawns its own named, glowing, geared bosses/invaders. By default (`eliteSpawns.compatMode = AUTO`), Dangerous Structures automatically disables its own elite system so mobs don't get double-elited. Set `compatMode = FORCE_ON` if you want both. |
| **Adaptive Performance Tweaks (Spawn)** (`adaptive_performance_tweaks_spawn`) | APTweaks caps and throttles entity spawns globally and vetoes spawns when limits are reached. `MobFactory` respects vetoes on `PositionCheck`, `FinalizeSpawn`, and entity join (`addFreshEntity`), counting all of them under `Blocked by another mod` in `/ds spawns`. Add affected structure mobs to APTweaks' `allowList` if needed. |
| **Anti Mob Farm** (`anti_mob_farm`) | Anti Mob Farm reduces loot and XP after repeated kills in the same chunk — which collides with players fighting periodic reinforcements inside one dungeon. Informational warning only. |
| **Respawning Structures** (`respawningstructures`) | Respawning Structures also enhances mobs inside structures and regenerates cleared buildings. Consider lowering Dangerous Structures' armor settings to avoid excessive stacking, and run `/ds forget [radius]` after a structure regenerates so initial population runs again. |
| **Mob Sunscreen** (`mobsunscreen`) | Mob Sunscreen already manages daylight burning for mobs, making `periodicSpawning.fireMode` redundant. Logged only when `fireMode != NONE`; consider setting `fireMode = NONE`. |
| **Structure Essentials** (`structureessentials`) | Structure Essentials modifies structure placement and lookup; Dangerous Structures reads the resulting registry/world state automatically, so no action is required. |

## Attribute & XP mod composition

- **Health & affix attributes (`EliteAffix`, `MobEnhancer`):** Applied as permanent `AttributeModifier`s with stable UUIDs (`MULTIPLY_BASE` or `ADDITION`) instead of rewriting base attribute values. This stacks cleanly with **ApothicAttributes**, **Scaling Health**, **Champions**, and similar mods.
- **Outgoing damage (`MobBehaviourHandler`):** Elite damage scaling multiplies `LivingHurtEvent` damage rather than modifying `ATTACK_DAMAGE`, so ranged and explosive mobs benefit accurately.
- **Bonus XP (`LivingExperienceDropEvent`):** Adds bonus XP to the mob's dropped experience pool rather than calling `giveExperiencePoints`, so XP-merging mods such as **Clumps** and enchanting triggers handle orbs normally.
- **Elite loot path:** The shipped loot table lives at `data/dangerousstructures/loot_tables/gameplay/elite_bonus.json` (rolled with `LootContextParamSets.CHEST`) rather than under `loot_tables/entities/`, avoiding validation errors from mods such as **Botania** that inject entity-parameter pools into every `entities/` loot table.

## Spawn event dispatch and `1.3.0` compatibility

- **Direct `PositionCheck` / `FinalizeSpawn` dispatch & null-return fix:** `MobFactory` constructs the `Mob` and posts `MobSpawnEvent.PositionCheck` and `MobSpawnEvent.FinalizeSpawn` directly on `MinecraftForge.EVENT_BUS`, then calls `mob.finalizeSpawn(...)` instead of `ForgeEventFactory.onFinalizeSpawn`—ignoring `null` `SpawnGroupData` returns from mobs like Zombie, Creeper, and Slime rather than misreading `null` as a spawn cancellation.
- **Inline `EntityJoinLevelEvent` replacement & `SpecialMobs` preservation:** While `MobFactory` dispatches `FinalizeSpawn`, `SpawnEventHandler` / `MobFactory.onEntityJoin` catches synchronous replacement entities added during `EntityJoinLevelEvent`, discards the original mob, tags the replacement `ds_periodic`, and skips a duplicate `addFreshEntity`. For **Special Mobs** (which sets `SpecialMobsInit = true` in persistent data and cancels `FinalizeSpawn` to swap the mob on `ServerTickEvent.Phase.END`), `MobFactory` preserves the deferred spawn instead of discarding it.
- **`periodicSpawning.periodicSpawnType = "REINFORCEMENT"`:** Set this option in `dangerousstructures-server.toml` to emit `MobSpawnType.REINFORCEMENT` instead of `NATURAL` from `MobFactory`, avoiding natural-spawn-only surface boss/conversion hooks from other mods while keeping `FinalizeSpawn` vetoes intact.

## Boss Guard

To stop random rooms from spawning modded world bosses registered under `MobCategory.MONSTER`, `BossGuard` enforces three layers plus an enhancement exclusion tag:

1. **Must be selectable:** `type.getCategory() == MobCategory.MONSTER`, `type.canSummon() == true`, and not tagged `#forge:bosses` or `#c:bosses`.
2. **Datapack exclusion (`#dangerousstructures:never_spawn`):** Ships pre-populated with `#forge:bosses`, `#c:bosses`, Vanilla bosses (`ender_dragon`, `wither`, `warden`, `elder_guardian`), **L_Ender's Cataclysm** (`ender_guardian`, `ignis`, `netherite_monstrosity`, `old_netherite_monstrosity`, `the_harbinger`, `the_leviathan`, `the_baby_leviathan`, `ancient_remnant`, `ancient_ancient_remnant`, `modern_remnant`, `maledictus`, `scylla`, `wither_howitzer`), **Bosses of Mass Destruction** (`gauntlet`, `lich`, `obsidilith`, `void_blossom`), **Mowzie's Mobs** (`ferrous_wroughtnaut`, `frostmaw`, `umvuthi`, `sculptor`, `naga`), **Ice and Fire** (`fire_dragon`, `ice_dragon`, `lightning_dragon`, `hydra`, `dread_lich`, `dread_queen`, `myrmex_queen`, `cyclops`, `sea_serpent`, `gorgon`, `death_worm`), **Block Factory's Bosses** (`infernal_dragon`, `kraken`, `pirate_captain`), **BrassAmber BattleTowers** (`ba_bt:land_golem`, `ocean_golem`, `core_golem`, `nether_golem`, `sky_golem`, `end_golem`), **Iron's Spells 'n Spellbooks** (`irons_spellbooks:dead_king`, `fire_boss`, `archevoker`, `cryomancer`, `pyromancer`, `apothecarist`, `priest`, `cursed_armor_stand`), and **Alex's Mobs** (`void_worm`, `warped_mosco`).
3. **Health threshold (`mobs.maxSpawnableMaxHealth`, default `100.0`):** After constructing an entity, if base `MAX_HEALTH > limit` (when `limit > 0`), the spawn is discarded, counted in `Rejected as too strong` (`/ds spawns`), and that `EntityType` is memoized in `BossGuard.REJECTED` for the session (cleared on `/ds reload` or datapack reload).
4. **No-enhance tag (`#dangerousstructures:never_enhance`):** Mobs in this tag or `#forge:bosses` / `#c:bosses` may still spawn if selected elsewhere, but are skipped by armor, fire behavior, and elite enhancements (`BossGuard.mayEnhance`). Ships with `slime`, `magma_cube`, `ghast`, `blaze`, `phantom`, `shulker`, `vex`, `silverfish`, `endermite`, `guardian`, `elder_guardian`, `ender_dragon`, `wither`, and `warden`.

## Modded structures & dimensions

- **Modded structures:** Included automatically when `autoDetectStructures = true` (minus protected villages). `MobSelector` calls `structure.getModifiedStructureSettings().spawnOverrides()` so Forge structure modifiers and datapack overrides work seamlessly.
- **Modded dimensions:** Active automatically under the default `dimensionMode = DENYLIST`. Add any peaceful or utility dimensions you want untouched to `other.deniedDimensions`.

## Java API for mod developers

`com.otectus.dangerousstructures.api.DangerousStructuresAPI` is stable across `1.2.x–1.3.x`. Both `registerDangerousStructure` and `unregisterDangerousStructure` call `TickSpawnHandler.invalidateCaches()` automatically so changes apply immediately:

```java
import com.otectus.dangerousstructures.api.DangerousStructuresAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

// Mark a structure dangerous when autoDetectStructures = false (overridden by blacklists/village rules)
DangerousStructuresAPI.registerDangerousStructure(new ResourceLocation("mymod", "my_dungeon"));

// Remove a previous API registration
DangerousStructuresAPI.unregisterDangerousStructure(new ResourceLocation("mymod", "my_dungeon"));

// Check whether a position is inside a dangerous structure (honors dimension filters;
// returns false in protected villages or village POI safety buffers)
boolean dangerous = DangerousStructuresAPI.isPositionDangerous(serverLevel, blockPos);

// Read-only view of API-registered structure IDs
Set<ResourceLocation> registered = DangerousStructuresAPI.getApiRegisteredStructures();
```
