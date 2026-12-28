package com.otectus.dangerousstructures.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.compat.CompatReport;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.data.PopulationTracker;
import com.otectus.dangerousstructures.elite.EliteAffix;
import com.otectus.dangerousstructures.event.TickSpawnHandler;
import com.otectus.dangerousstructures.profile.ProfileManager;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import com.otectus.dangerousstructures.profile.StructureProfile;
import com.otectus.dangerousstructures.spawn.ActiveStructure;
import com.otectus.dangerousstructures.spawn.DangerousStructureRegistry;
import com.otectus.dangerousstructures.spawn.SpawnStats;
import com.otectus.dangerousstructures.spawn.StructureIndex;
import com.otectus.dangerousstructures.spawn.StructureSpawner;
import com.otectus.dangerousstructures.util.DSTags;
import com.otectus.dangerousstructures.util.StructureDetection;
import com.otectus.dangerousstructures.util.StructureDetection.Match;
import com.otectus.dangerousstructures.util.StructureDetection.PositionVerdict;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Admin and diagnostic commands.
 *
 * <p>All output is {@link Component#literal}, never a translation key: this mod is designed to
 * run server-side only, so a client without the jar has no lang file and would render raw keys.
 */
public class DSCommand {

    private static final int INFO_SEARCH_HORIZONTAL_RADIUS = 64;
    private static final int INFO_SEARCH_VERTICAL_RADIUS = 32;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("dangerousstructures")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("status").executes(ctx -> showStatus(ctx.getSource())))
                .then(Commands.literal("info").executes(ctx -> showInfo(ctx.getSource())))
                .then(Commands.literal("why").executes(ctx -> explain(ctx.getSource())))
                .then(Commands.literal("list").executes(ctx -> listStructures(ctx.getSource())))
                .then(Commands.literal("reload").executes(ctx -> reloadCaches(ctx.getSource())))
                .then(Commands.literal("debug")
                        .executes(ctx -> showDebug(ctx.getSource()))
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(ctx -> toggleDebug(ctx.getSource(),
                                        BoolArgumentType.getBool(ctx, "enabled")))))
                .then(Commands.literal("spawns").executes(ctx -> showSpawnStats(ctx.getSource())))
                .then(Commands.literal("validate").executes(ctx -> validateConfig(ctx.getSource())))
                .then(Commands.literal("compat").executes(ctx -> showCompat(ctx.getSource())))
                .then(Commands.literal("affixes").executes(ctx -> listAffixes(ctx.getSource())))
                .then(Commands.literal("profile").executes(ctx -> showProfile(ctx.getSource())))
                .then(Commands.literal("spawn").executes(ctx -> forceSpawn(ctx.getSource())))
                .then(Commands.literal("purge")
                        .executes(ctx -> purge(ctx.getSource(), 64))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 256))
                                .executes(ctx -> purge(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "radius")))))
                .then(Commands.literal("forget")
                        .executes(ctx -> forget(ctx.getSource(), 128))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(16, 1024))
                                .executes(ctx -> forget(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "radius")))))
        );

        dispatcher.register(Commands.literal("ds")
                .requires(source -> source.hasPermission(2))
                .redirect(dispatcher.getRoot().getChild("dangerousstructures"))
        );
    }

    private static void line(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    private static void line(CommandSourceStack source, String text, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal(text).withStyle(color), false);
    }

    // ------------------------------------------------------------------ status

    private static int showStatus(CommandSourceStack source) {
        line(source, "=== Dangerous Structures ===", ChatFormatting.GOLD);
        line(source, "Enabled: " + DSConfig.enabled.get());
        line(source, "Mode: " + (DSConfig.autoDetectStructures.get() ? "Auto-detect" : "Manual whitelist"));
        line(source, "Villages/towns dangerous: " + DSConfig.includeVillages.get()
                + (DSConfig.includeVillages.get() ? "" : " (protected)"));
        line(source, "  name heuristic: " + DSConfig.excludeVillageLikeStructures.get()
                + ", block natural spawns: " + DSConfig.preventNaturalSpawnsInVillages.get());
        line(source, "Dimension mode: " + DSConfig.dimensionMode.get());
        line(source, "Periodic spawning: " + DSConfig.periodicSpawningEnabled.get()
                + " (every " + DSConfig.periodicSpawnInterval.get() + " ticks, cap "
                + DSConfig.periodicSpawnCap.get() + ")");
        line(source, "Initial population: " + DSConfig.initialPopulationEnabled.get()
                + " (" + DSConfig.initialPopulationMin.get() + "-" + DSConfig.initialPopulationMax.get()
                + " mobs, memory " + DSConfig.initialPopulationMemory.get() + ")");
        line(source, "Open-air spawns: " + DSConfig.openAirSpawns.get());
        line(source, "Fire mode: " + DSConfig.fireMode.get());
        line(source, "Structure spawn lists: " + DSConfig.useStructureSpawnOverrides.get());
        line(source, "Elites: " + (CompatReport.elitesActive() ? "active" : "inactive")
                + (CompatReport.elitesSuppressed() ? " (stood down for Apotheosis)" : ""));
        line(source, "Armor: " + DSConfig.armorEnabled.get()
                + " (overwrite existing: " + DSConfig.armorOverwriteExisting.get() + ")");
        line(source, "Difficulty scaling: " + DSConfig.difficultyScalingEnabled.get());
        line(source, "Debug logging: " + DSConfig.isDebugEnabled());
        line(source, "Indexed structures: " + StructureIndex.totalActive()
                + " active, " + StructureIndex.totalPending() + " chunks queued");
        return 1;
    }

    // ------------------------------------------------------------------ why

    /**
     * Explain why spawning is or is not happening here.
     *
     * <p>Nearly every support question about this mod is "nothing is spawning", and the answer
     * is almost always one of a handful of settings. This puts all of them in one place.
     */
    private static int explain(CommandSourceStack source) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());

        line(source, "=== Why (at your position) ===", ChatFormatting.GOLD);

        if (!DSConfig.enabled.get()) {
            line(source, "Mod is disabled (general.enabled = false)", ChatFormatting.RED);
            return 1;
        }

        boolean dimensionOk = DSConfig.isDimensionAllowed(level.dimension());
        line(source, "Dimension " + level.dimension().location() + ": "
                        + (dimensionOk ? "allowed" : "NOT allowed (dimensionMode = "
                        + DSConfig.dimensionMode.get() + ")"),
                dimensionOk ? ChatFormatting.GREEN : ChatFormatting.RED);
        if (!dimensionOk) return 1;

        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            line(source, "Difficulty is PEACEFUL - hostile spawning is disabled", ChatFormatting.RED);
            return 1;
        }

        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
            line(source, "Game rule doMobSpawning is false - hostile spawning is disabled", ChatFormatting.RED);
            return 1;
        }

        Match match = StructureDetection.matchResult(level, pos);

        if (match.verdict() == PositionVerdict.PROTECTED) {
            if (match.protectedByPoi()) {
                line(source, "You are inside a PROTECTED village POI safety buffer.", ChatFormatting.AQUA);
                if (match.structureId() != null) {
                    line(source, "  Overlapping structure: " + match.structureId(), ChatFormatting.GRAY);
                }
                line(source, "  Protected by structures.villagePoiBufferSections = "
                        + DSConfig.villagePoiBufferSections.get(), ChatFormatting.GRAY);
            } else {
                line(source, "You are inside a PROTECTED village or town.", ChatFormatting.AQUA);
                if (match.structureId() != null) {
                    line(source, "  Structure: " + match.structureId(), ChatFormatting.GRAY);
                }
            }
            line(source, "  This mod will never spawn mobs here.", ChatFormatting.GRAY);
            line(source, "  Natural hostile spawns are "
                            + (DSConfig.preventNaturalSpawnsInVillages.get()
                            ? "also BLOCKED (structures.preventNaturalSpawnsInVillages)"
                            : "still allowed by vanilla (set preventNaturalSpawnsInVillages = true to block them)"),
                    ChatFormatting.GRAY);
            line(source, "  Set general.includeVillages = true, or add this structure to the tag",
                    ChatFormatting.GRAY);
            line(source, "  #dangerousstructures:always_dangerous, to make it dangerous.",
                    ChatFormatting.GRAY);
            return 1;
        }

        StructureStart start = match.verdict() == PositionVerdict.DANGEROUS ? match.start() : null;
        if (start == null) {
            line(source, "You are NOT inside a dangerous structure.", ChatFormatting.YELLOW);
            line(source, "Run /ds info to see which structures overlap this position.", ChatFormatting.GRAY);
            return 1;
        }

        line(source, "Inside a dangerous structure.", ChatFormatting.GREEN);
        if (match.structureId() != null) {
            line(source, "Structure: " + match.structureId(), ChatFormatting.GRAY);
        }

        Registry<Structure> reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ResolvedProfile profile = match.structureId() != null
                ? ProfileManager.resolve(reg, start.getStructure(), match.structureId())
                : ResolvedProfile.EMPTY;

        boolean sky = level.canSeeSky(pos);
        String openAir = switch (profile.openAirOrDefault()) {
            case NEVER -> sky
                    ? "this position sees the sky and openAirSpawns = NEVER, so it is SKIPPED"
                    : "sheltered, so allowed";
            case NIGHT_ONLY -> sky
                    ? (level.isNight() ? "sees the sky, allowed because it is night"
                    : "sees the sky and it is daytime, so it is SKIPPED")
                    : "sheltered, so allowed";
            case ALWAYS -> "allowed anywhere";
        };
        line(source, "Sky exposure: " + openAir,
                openAir.contains("SKIPPED") ? ChatFormatting.RED : ChatFormatting.GREEN);
        line(source, "Spawn interval: " + profile.spawnIntervalOrDefault() + "t base", ChatFormatting.GRAY);

        BoundingBox bb = start.getBoundingBox();
        int cap = com.otectus.dangerousstructures.spawn.SpawnMath.effectiveCap(
                profile.spawnCapOrDefault(),
                StructureSpawner.capMultiplier(level.getDifficulty()),
                DSConfig.scaleCapByStructureSize.get(),
                bb.getXSpan(), bb.getZSpan(),
                DSConfig.mobsPerChunkArea.get(), DSConfig.maxScaledCap.get());

        int present = countMonsters(level, bb);
        line(source, "Monsters in structure: " + present + " / cap " + cap,
                present >= cap ? ChatFormatting.RED : ChatFormatting.GREEN);
        if (present >= cap) {
            line(source, "At cap, so no further periodic spawns until some are killed.", ChatFormatting.GRAY);
        }

        int blocked = SpawnStats.externallyBlocked();
        if (blocked > 0) {
            line(source, blocked + " spawns have been blocked by another mod this session "
                    + "(commonly a spawn limiter). See /ds compat.", ChatFormatting.YELLOW);
        }
        return 1;
    }

    // ------------------------------------------------------------------ info / list

    private static int showInfo(CommandSourceStack source) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());

        boolean inStructure = StructureDetection.isInDangerousStructure(level, pos);
        if (inStructure) {
            line(source, "You ARE inside a dangerous structure!", ChatFormatting.RED);
        } else {
            line(source, "You are NOT inside a dangerous structure.", ChatFormatting.GREEN);
        }

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<String> found = new ArrayList<>();
        for (StructureStart start : level.structureManager()
                .startsForStructure(new ChunkPos(pos), s -> true)) {
            if (!start.getBoundingBox().isInside(pos)) continue;
            registry.getResourceKey(start.getStructure())
                    .ifPresent(key -> found.add(key.location().toString()));
        }

        if (!found.isEmpty()) {
            line(source, "Structures at position: " + String.join(", ", found), ChatFormatting.YELLOW);
        }

        int count = countMonstersNear(level, pos);
        line(source, "Nearby monsters (" + INFO_SEARCH_HORIZONTAL_RADIUS + " block radius): " + count,
                ChatFormatting.GRAY);
        return 1;
    }

    private static int listStructures(CommandSourceStack source) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        BlockPos playerPos = BlockPos.containing(source.getPosition());
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);

        int chunkX = playerPos.getX() >> 4;
        int chunkZ = playerPos.getZ() >> 4;
        int radius = DSConfig.chunkSearchRadius.get();

        Set<String> found = new LinkedHashSet<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ChunkPos chunkPos = new ChunkPos(chunkX + dx, chunkZ + dz);
                if (level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z) == null) continue;

                for (StructureStart start : level.structureManager()
                        .startsForStructure(chunkPos, s -> true)) {
                    Structure structure = start.getStructure();
                    var key = registry.getResourceKey(structure);
                    if (key.isEmpty()) continue;

                    var verdict = DangerousStructureRegistry.classify(registry, structure);
                    String label = switch (verdict) {
                        case DANGEROUS -> " [dangerous]";
                        case PROTECTED_VILLAGE -> " [protected village]";
                        case EXCLUDED_BY_CONFIG -> " [excluded by config]";
                        case NOT_WHITELISTED -> " [not whitelisted]";
                        case EXCLUDED_BY_PROFILE -> " [disabled by profile]";
                    };
                    BoundingBox bb = start.getBoundingBox();
                    found.add(key.get().location() + label
                            + " at " + bb.getCenter().getX() + "," + bb.getCenter().getY()
                            + "," + bb.getCenter().getZ());
                }
            }
        }

        line(source, "=== Nearby Structures ===", ChatFormatting.GOLD);
        if (found.isEmpty()) {
            line(source, "No structures found nearby.", ChatFormatting.GRAY);
        } else {
            for (String desc : found) {
                ChatFormatting color = desc.contains("[dangerous]") ? ChatFormatting.RED
                        : desc.contains("[protected village]") ? ChatFormatting.AQUA
                        : ChatFormatting.GRAY;
                line(source, "  " + desc, color);
            }
        }
        return 1;
    }

    // ------------------------------------------------------------------ actions

    private static int reloadCaches(CommandSourceStack source) {
        TickSpawnHandler.invalidateEverything();
        line(source, "Caches invalidated and structure index rebuilding.", ChatFormatting.GREEN);
        return 1;
    }

    private static int showDebug(CommandSourceStack source) {
        line(source, "Debug logging is currently "
                + (DSConfig.isDebugEnabled() ? "enabled" : "disabled")
                + ". Use /ds debug <true|false> to change it.", ChatFormatting.YELLOW);
        return 1;
    }

    private static int toggleDebug(CommandSourceStack source, boolean enabled) {
        DSConfig.setRuntimeDebug(enabled);
        line(source, "Debug logging " + (enabled ? "enabled" : "disabled")
                + " (runtime only, survives config reload)", ChatFormatting.YELLOW);
        return 1;
    }

    private static int validateConfig(CommandSourceStack source) {
        List<String> warnings = DangerousStructures.runConfigValidation(source.getServer());
        if (warnings.isEmpty()) {
            line(source, "Config validation passed - no issues found.", ChatFormatting.GREEN);
        } else {
            line(source, "Config validation found " + warnings.size() + " issue(s):", ChatFormatting.YELLOW);
            for (String warning : warnings) {
                line(source, "  - " + warning, ChatFormatting.YELLOW);
            }
        }
        return 1;
    }

    private static int showCompat(CommandSourceStack source) {
        line(source, "=== Compatibility ===", ChatFormatting.GOLD);
        if (!CompatReport.hasRun()) {
            line(source, "Detection has not run yet.", ChatFormatting.GRAY);
            return 1;
        }
        List<String> notes = CompatReport.notes();
        if (notes.isEmpty()) {
            line(source, "No known conflicting mods detected.", ChatFormatting.GREEN);
        } else {
            for (String note : notes) {
                line(source, "  - " + note, ChatFormatting.YELLOW);
            }
        }
        return 1;
    }

    private static int listAffixes(CommandSourceStack source) {
        line(source, "=== Elite Affixes ===", ChatFormatting.GOLD);
        Set<net.minecraft.resources.ResourceLocation> blacklist = DSConfig.getEliteAffixBlacklist();
        for (EliteAffix affix : EliteAffix.values()) {
            boolean disabled = blacklist.contains(affix.id());
            line(source, "  " + affix.id() + " (" + affix.displayName() + ", weight "
                            + affix.weight() + ")" + (disabled ? " [blacklisted]" : ""),
                    disabled ? ChatFormatting.GRAY : ChatFormatting.WHITE);
        }
        return 1;
    }

    /** Show which datapack profiles apply where the player is standing, and the merged result. */
    private static int showProfile(CommandSourceStack source) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }

        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());

        line(source, "=== Structure Profile ===", ChatFormatting.GOLD);
        line(source, ProfileManager.profileCount() + " profile(s) loaded from datapacks.",
                ChatFormatting.GRAY);

        StructureStart start = StructureDetection.findDangerousStructureAt(level, pos);
        if (start == null) {
            line(source, "You are not inside a dangerous structure.", ChatFormatting.YELLOW);
            return 1;
        }

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var keyOpt = registry.getResourceKey(start.getStructure());
        if (keyOpt.isEmpty()) {
            line(source, "Structure is not registered.", ChatFormatting.RED);
            return 0;
        }
        net.minecraft.resources.ResourceLocation structureId = keyOpt.get().location();
        line(source, "Structure: " + structureId, ChatFormatting.YELLOW);

        Map<net.minecraft.resources.ResourceLocation, StructureProfile> matching =
                ProfileManager.matchingProfiles(registry, start.getStructure(), structureId);
        if (matching.isEmpty()) {
            line(source, "No profile matches; every value comes from the config.", ChatFormatting.GRAY);
            return 1;
        }

        line(source, "Matching profiles (highest priority wins per field):");
        for (var entry : matching.entrySet()) {
            line(source, "  " + entry.getKey() + " (priority " + entry.getValue().priority() + ")",
                    ChatFormatting.WHITE);
        }

        ResolvedProfile resolved =
                ProfileManager.resolve(registry, start.getStructure(), structureId);
        line(source, "Effective values:", ChatFormatting.GOLD);
        line(source, "  enabled: " + resolved.isEnabled());
        line(source, "  spawn cap: " + resolved.spawnCapOrDefault()
                + describeSource(resolved.spawnCap().isPresent()));
        line(source, "  spawn interval: " + resolved.spawnIntervalOrDefault()
                + describeSource(resolved.spawnInterval().isPresent()));
        line(source, "  max pack size: " + resolved.maxPackSizeOrDefault()
                + describeSource(resolved.maxPackSize().isPresent()));
        line(source, "  elite chance: " + resolved.eliteChanceOrDefault()
                + describeSource(resolved.eliteChance().isPresent()));
        line(source, "  open air: " + resolved.openAirOrDefault()
                + describeSource(resolved.openAir().isPresent()));
        line(source, "  initial population: " + resolved.initialPopulationMinOrDefault()
                + "-" + resolved.initialPopulationMaxOrDefault());
        line(source, "  mob pool entries: " + resolved.mobs().size()
                + (resolved.hasMobPool() ? " (overrides structure and biome lists)" : ""));
        return 1;
    }

    private static String describeSource(boolean fromProfile) {
        return fromProfile ? " (from profile)" : " (from config)";
    }

    private static int showSpawnStats(CommandSourceStack source) {
        line(source, "=== Spawn Statistics ===", ChatFormatting.GOLD);
        line(source, "Spawn cycles attempted: " + SpawnStats.totalAttempts());
        line(source, "Mobs spawned: " + SpawnStats.successfulSpawns());
        line(source, "Initial populations: " + SpawnStats.initialPopulations());
        line(source, "Cap rejections: " + SpawnStats.capRejects());
        line(source, "Position failures: " + SpawnStats.positionFailures());
        line(source, "Blocked by another mod: " + SpawnStats.externallyBlocked(),
                SpawnStats.externallyBlocked() > 0 ? ChatFormatting.YELLOW : ChatFormatting.WHITE);
        line(source, "Rejected as too strong: " + SpawnStats.bossRejects());
        line(source, "Structures indexed: " + StructureIndex.totalActive());
        if (source.getEntity() != null) {
            line(source, "Structures populated in this dimension: "
                    + PopulationTracker.totalTracked(source.getLevel()));
        }
        return 1;
    }

    /** Force one periodic spawn cycle in the structure the player is standing in. */
    private static int forceSpawn(CommandSourceStack source) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());

        ActiveStructure target = null;
        for (ActiveStructure active : StructureIndex.get(level).active()) {
            if (active.bounds.isInside(pos)) {
                target = active;
                break;
            }
        }

        if (target == null) {
            source.sendFailure(Component.literal(
                    "No indexed dangerous structure at your position. "
                            + "Try /ds why, or wait a moment for discovery to catch up."));
            return 0;
        }

        int before = SpawnStats.successfulSpawns();
        StructureSpawner.runPeriodic(level, target);
        int spawned = SpawnStats.successfulSpawns() - before;

        line(source, "Ran a spawn cycle for " + target.id + ": " + spawned + " mob(s) spawned.",
                spawned > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
        return 1;
    }

    /** Remove mobs this mod spawned, for tuning without restarting. */
    private static int purge(CommandSourceStack source, int radius) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());
        AABB box = new AABB(pos).inflate(radius);

        int removed = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, DSTags::isModSpawned)) {
            mob.discard();
            removed++;
        }

        int finalRemoved = removed;
        source.sendSuccess(() -> Component.literal(
                "Removed " + finalRemoved + " mod-spawned mob(s) within " + radius + " blocks.")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    /** Clear the populated flag so structures can receive an initial population again. */
    private static int forget(CommandSourceStack source, int radius) {
        if (source.getEntity() == null) {
            source.sendFailure(Component.literal("This command must be run by a player"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Difficulty is PEACEFUL - hostile spawning is disabled"));
            return 0;
        }
        BlockPos pos = BlockPos.containing(source.getPosition());

        int cleared = PopulationTracker.forgetNear(level, pos, radius);

        // Allow the initial-population pass to run again for anything still indexed.
        for (ActiveStructure active : StructureIndex.get(level).active()) {
            if (active.bounds.intersects(pos.getX() - radius, pos.getZ() - radius,
                    pos.getX() + radius, pos.getZ() + radius)) {
                active.resetInitialPopulation();
            }
        }

        line(source, "Cleared " + cleared + " population record(s) within " + radius + " blocks.",
                ChatFormatting.GREEN);
        return 1;
    }

    // ------------------------------------------------------------------ helpers

    private static int countMonsters(ServerLevel level, BoundingBox bb) {
        AABB box = new AABB(bb.minX(), bb.minY(), bb.minZ(),
                bb.maxX() + 1.0D, bb.maxY() + 1.0D, bb.maxZ() + 1.0D);
        int count = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            if (mob.getType().getCategory() == MobCategory.MONSTER) count++;
        }
        return count;
    }

    private static int countMonstersNear(ServerLevel level, BlockPos pos) {
        AABB box = new AABB(
                pos.getX() - INFO_SEARCH_HORIZONTAL_RADIUS, pos.getY() - INFO_SEARCH_VERTICAL_RADIUS,
                pos.getZ() - INFO_SEARCH_HORIZONTAL_RADIUS,
                pos.getX() + INFO_SEARCH_HORIZONTAL_RADIUS, pos.getY() + INFO_SEARCH_VERTICAL_RADIUS,
                pos.getZ() + INFO_SEARCH_HORIZONTAL_RADIUS);
        int count = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            if (mob.getType().getCategory() == MobCategory.MONSTER) count++;
        }
        return count;
    }
}
