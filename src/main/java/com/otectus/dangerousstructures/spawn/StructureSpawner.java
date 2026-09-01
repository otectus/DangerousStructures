package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import com.otectus.dangerousstructures.data.PopulationTracker;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import com.otectus.dangerousstructures.util.SpawnPositionFinder;
import com.otectus.dangerousstructures.util.MobSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Places mobs inside a discovered structure.
 *
 * <p>Both entry points share one position search, one mob selector and one spawn path. Before
 * 1.2.0 they were two near-identical hundred-line methods, and they had already drifted apart.
 */
public final class StructureSpawner {

    private StructureSpawner() {
    }

    // ------------------------------------------------------------------ periodic

    public static void runPeriodic(ServerLevel level, ActiveStructure active) {
        ResolvedProfile profile = active.profile;
        Difficulty difficulty = level.getDifficulty();
        int cap = SpawnMath.effectiveCap(
                profile.spawnCapOrDefault(),
                capMultiplier(difficulty),
                DSConfig.scaleCapByStructureSize.get(),
                active.bounds.getXSpan(), active.bounds.getZSpan(),
                DSConfig.mobsPerChunkArea.get(),
                DSConfig.maxScaledCap.get());

        int existing = countMonsters(level, active.bounds, cap);
        if (existing >= cap) {
            SpawnStats.capReject();
            return;
        }

        SpawnStats.attempt();
        RandomSource random = level.getRandom();
        boolean allowSky = allowSkyExposed(level, profile);
        int maxAttempts = DSConfig.maxPositionAttempts.get();
        int minPlayerDistSq = DSConfig.minPlayerDistance.get() * DSConfig.minPlayerDistance.get();

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            BlockPos spawnPos = findPosition(level, active, random, allowSky);
            if (spawnPos == null) continue;

            if (minPlayerDistSq > 0 && isPlayerTooClose(level, spawnPos, minPlayerDistSq)) {
                continue;
            }

            MobSpawnSettings.SpawnerData data = MobSelector.pickForStructure(
                    level, active.structure, active.start, spawnPos, random, profile);
            if (data == null) continue;

            int packSize = rollPackSize(data, random, profile.maxPackSizeOrDefault());
            int spawned = 0;

            for (int i = 0; i < packSize && (existing + spawned) < cap; i++) {
                BlockPos packPos = i == 0
                        ? spawnPos
                        : SpawnPositionFinder.findNearbyFloor(level, spawnPos, random,
                        DSConfig.packSearchRadius.get(), allowSky, DSConfig.nearbyFloorRetries.get());
                if (packPos == null) continue;

                Mob mob = MobFactory.spawn(level, data.type, packPos, random,
                        profile.eliteChanceOrDefault());
                if (mob != null) spawned++;
            }

            if (spawned > 0) return;
        }

        SpawnStats.positionFailure();
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info(
                    "[DangerousStructures] No valid spawn position for {} after {} attempts at [{}, {}, {}]",
                    active.id, maxAttempts,
                    active.bounds.minX(), active.bounds.minY(), active.bounds.minZ());
        }
    }

    // ------------------------------------------------------------------ initial population

    /**
     * Spawn a group throughout a structure the first time it is seen.
     *
     * <p>Uses a far more aggressive position search than the periodic path and spreads results
     * across structure pieces, so a newly discovered dungeon is inhabited throughout rather
     * than having one crowded room.
     */
    public static void runInitialPopulation(ServerLevel level, ActiveStructure active) {
        if (!PopulationTracker.markPopulated(level, active.id, active.startChunkPos)) {
            return;
        }

        ResolvedProfile profile = active.profile;
        RandomSource random = level.getRandom();
        boolean allowSky = allowSkyExposed(level, profile);

        int min = profile.initialPopulationMinOrDefault();
        int max = profile.initialPopulationMaxOrDefault();
        if (min > max) {
            int tmp = min;
            min = max;
            max = tmp;
        }
        int targetCount = min >= max ? min : random.nextIntBetweenInclusive(min, max);

        WeightedBoxPicker boxes = active.spawnBoxes();
        boolean usePieces = DSConfig.useStructurePieces.get() && active.hasPieces();

        List<BlockPos> candidates = new ArrayList<>();
        List<Integer> pieceIndices = new ArrayList<>();

        int scanAttempts = DSConfig.initialPopulationScanAttempts.get();
        int maxScanHeight = DSConfig.maxColumnScanHeight.get();
        int maxFloors = DSConfig.maxFloorsPerColumn.get();

        for (int attempt = 0; attempt < scanAttempts; attempt++) {
            BoundingBox bb = usePieces ? boxes.pick(random) : active.bounds;
            if (bb == null) bb = active.bounds;

            int x = random.nextIntBetweenInclusive(bb.minX(), bb.maxX());
            int z = random.nextIntBetweenInclusive(bb.minZ(), bb.maxZ());

            int before = candidates.size();
            SpawnPositionFinder.collectColumnFloors(
                    level, bb, x, z, allowSky, maxScanHeight, maxFloors, candidates);

            // Group candidates by the attempt that produced them, which is a good enough
            // proxy for "same room" to spread the group out.
            for (int i = before; i < candidates.size(); i++) {
                pieceIndices.add(attempt);
            }
        }

        if (candidates.isEmpty()) {
            if (DSConfig.isDebugEnabled()) {
                DangerousStructures.LOGGER.warn(
                        "[DangerousStructures] Initial population found no valid positions for {} at [{}, {}, {}]",
                        active.id, active.bounds.minX(), active.bounds.minY(), active.bounds.minZ());
            }
            return;
        }

        List<BlockPos> chosen = SpawnPositionFinder.selectDistributedPositions(
                candidates, pieceIndices, targetCount, random);

        int spawned = 0;
        for (BlockPos pos : chosen) {
            MobSpawnSettings.SpawnerData data = MobSelector.pickForStructure(
                    level, active.structure, active.start, pos, random, profile);
            if (data == null) continue;
            if (MobFactory.spawn(level, data.type, pos, random,
                    profile.eliteChanceOrDefault()) != null) spawned++;
        }

        if (spawned > 0) {
            SpawnStats.initialPopulation();
            if (DSConfig.isDebugEnabled()) {
                DangerousStructures.LOGGER.info(
                        "[DangerousStructures] Initial population: {} mobs in {} at [{}, {}, {}]",
                        spawned, active.id,
                        active.bounds.minX(), active.bounds.minY(), active.bounds.minZ());
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    /** One random position inside the structure, or null if this attempt found nothing. */
    private static BlockPos findPosition(ServerLevel level, ActiveStructure active,
                                         RandomSource random, boolean allowSky) {
        boolean usePieces = DSConfig.useStructurePieces.get() && active.hasPieces();
        BoundingBox bb = usePieces ? active.spawnBoxes().pick(random) : active.bounds;
        if (bb == null) bb = active.bounds;

        int x = random.nextIntBetweenInclusive(bb.minX(), bb.maxX());
        int z = random.nextIntBetweenInclusive(bb.minZ(), bb.maxZ());

        List<BlockPos> floors = new ArrayList<>();
        SpawnPositionFinder.collectColumnFloors(level, bb, x, z, allowSky,
                DSConfig.maxColumnScanHeight.get(), DSConfig.maxFloorsPerColumn.get(), floors);

        if (floors.isEmpty()) return null;
        // Random floor from the column spreads spawns across multi-storey structures.
        return floors.get(random.nextInt(floors.size()));
    }

    private static int rollPackSize(MobSpawnSettings.SpawnerData data, RandomSource random, int maxPack) {
        if (!DSConfig.packSpawning.get()) return 1;
        int lo = Math.max(1, data.minCount);
        int hi = Math.max(lo, Math.min(data.maxCount, maxPack));
        return lo >= hi ? lo : random.nextIntBetweenInclusive(lo, hi);
    }

    /** Early-exit monster count inside the structure bounds. */
    private static int countMonsters(ServerLevel level, BoundingBox bb, int cap) {
        AABB box = new AABB(bb.minX(), bb.minY(), bb.minZ(),
                bb.maxX() + 1.0D, bb.maxY() + 1.0D, bb.maxZ() + 1.0D);
        int count = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            if (mob.getType().getCategory() == MobCategory.MONSTER) {
                if (++count >= cap) return count;
            }
        }
        return count;
    }

    private static boolean isPlayerTooClose(ServerLevel level, BlockPos pos, int minDistSq) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().distSqr(pos) < minDistSq) return true;
        }
        return false;
    }

    /**
     * Whether sky-exposed positions are usable right now.
     *
     * <p>With the default {@code NEVER}, open-air structures -- villages, outposts, surface
     * towns -- receive no periodic spawns at all. That is the v1.1.1 behaviour, kept as the
     * default so existing worlds do not change, but it is the first setting to revisit on a
     * pack built mostly of surface structures.
     */
    private static boolean allowSkyExposed(ServerLevel level, ResolvedProfile profile) {
        OpenAirMode mode = profile.openAirOrDefault();
        return switch (mode) {
            case ALWAYS -> true;
            case NIGHT_ONLY -> level.isNight();
            case NEVER -> false;
        };
    }

    public static double capMultiplier(Difficulty difficulty) {
        if (!DSConfig.difficultyScalingEnabled.get()) return 1.0;
        return switch (difficulty) {
            case EASY -> DSConfig.easyCapMultiplier.get();
            case NORMAL -> DSConfig.normalCapMultiplier.get();
            case HARD -> DSConfig.hardCapMultiplier.get();
            default -> 1.0;
        };
    }

    public static double intervalMultiplier(Difficulty difficulty) {
        if (!DSConfig.difficultyScalingEnabled.get()) return 1.0;
        return switch (difficulty) {
            case EASY -> DSConfig.easyIntervalMultiplier.get();
            case NORMAL -> DSConfig.normalIntervalMultiplier.get();
            case HARD -> DSConfig.hardIntervalMultiplier.get();
            default -> 1.0;
        };
    }
}
