package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import com.otectus.dangerousstructures.data.PopulationTracker;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import com.otectus.dangerousstructures.util.SpawnPositionFinder;
import com.otectus.dangerousstructures.util.MobSelector;
import com.otectus.dangerousstructures.util.StructureDetection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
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

    private static final double MAX_SPAWN_PLAYER_DISTANCE_SQ = 128.0D * 128.0D;

    private StructureSpawner() {
    }

    // ------------------------------------------------------------------ periodic

    public static void runPeriodic(ServerLevel level, ActiveStructure active) {
        ResolvedProfile profile = active.profile;
        int cap = effectiveCap(level, active);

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
        int packRadius = DSConfig.packSearchRadius.get();
        int packRetries = DSConfig.nearbyFloorRetries.get();

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            BlockPos spawnPos = findPosition(level, active, random, allowSky);
            if (spawnPos == null) continue;
            if (!isPositionSafeAndInRange(level, spawnPos)) continue;
            if (minPlayerDistSq > 0 && isPlayerTooClose(level, spawnPos, minPlayerDistSq)) continue;

            MobSpawnSettings.SpawnerData data = MobSelector.pickForStructure(
                    level, active.structure, active.start, spawnPos, random, profile);
            if (data == null) continue;

            int packSize = rollPackSize(data, random, profile.maxPackSizeOrDefault());
            int spawned = 0;

            for (int i = 0; i < packSize && (existing + spawned) < cap; i++) {
                BlockPos packPos = i == 0
                        ? spawnPos
                        : SpawnPositionFinder.findNearbyFloor(
                        level, spawnPos, random, packRadius, allowSky, packRetries);
                if (packPos == null) continue;
                if (i > 0 && !isPositionSafeAndInRange(level, packPos)) continue;
                if (i > 0 && minPlayerDistSq > 0 && isPlayerTooClose(level, packPos, minPlayerDistSq)) continue;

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
        if (PopulationTracker.isPopulated(level, active.id, active.startChunkPos)) {
            return;
        }

        ResolvedProfile profile = active.profile;
        int cap = effectiveCap(level, active);
        int existing = countMonsters(level, active.bounds, cap);
        int roomLeft = Math.max(0, cap - existing);
        if (roomLeft <= 0) {
            PopulationTracker.markPopulated(level, active.id, active.startChunkPos);
            return;
        }

        RandomSource random = level.getRandom();
        boolean allowSky = allowSkyExposed(level, profile);

        int min = profile.initialPopulationMinOrDefault();
        int max = profile.initialPopulationMaxOrDefault();
        if (min > max) {
            int tmp = min;
            min = max;
            max = tmp;
        }
        int targetCount = Math.min(roomLeft, min >= max ? min : random.nextIntBetweenInclusive(min, max));
        if (targetCount <= 0) return;

        WeightedBoxPicker boxes = active.spawnBoxes();
        boolean usePieces = DSConfig.useStructurePieces.get() && active.hasPieces();

        List<BlockPos> candidates = new ArrayList<>();
        List<Integer> pieceIndices = new ArrayList<>();

        int scanAttempts = DSConfig.initialPopulationScanAttempts.get();
        int maxScanHeight = DSConfig.maxColumnScanHeight.get();
        int maxFloors = DSConfig.maxFloorsPerColumn.get();
        int minPlayerDistSq = DSConfig.minPlayerDistance.get() * DSConfig.minPlayerDistance.get();

        for (int attempt = 0; attempt < scanAttempts; attempt++) {
            BoundingBox bb = usePieces ? boxes.pick(random) : active.bounds;
            if (bb == null) bb = active.bounds;

            int x = random.nextIntBetweenInclusive(bb.minX(), bb.maxX());
            int z = random.nextIntBetweenInclusive(bb.minZ(), bb.maxZ());

            List<BlockPos> columnFloors = new ArrayList<>();
            SpawnPositionFinder.collectColumnFloors(
                    level, bb, x, z, allowSky, maxScanHeight, maxFloors, columnFloors);

            for (BlockPos floor : columnFloors) {
                if (!isPositionSafeAndInRange(level, floor)) continue;
                if (minPlayerDistSq > 0 && isPlayerTooClose(level, floor, minPlayerDistSq)) continue;
                candidates.add(floor);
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
            if ((existing + spawned) >= cap) break;
            MobSpawnSettings.SpawnerData data = MobSelector.pickForStructure(
                    level, active.structure, active.start, pos, random, profile);
            if (data == null) continue;
            if (MobFactory.spawn(level, data.type, pos, random,
                    profile.eliteChanceOrDefault()) != null) {
                spawned++;
            }
        }

        if (spawned > 0) {
            PopulationTracker.markPopulated(level, active.id, active.startChunkPos);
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
            if (player.isSpectator()) continue;
            if (player.blockPosition().distSqr(pos) < minDistSq) return true;
        }
        return false;
    }

    /**
     * Whether any non-spectator player is close enough to {@code bb} for initial population to make
     * sense without vanilla's 128-block despawn sphere stripping non-persistent mobs.
     */
    public static boolean hasNonSpectatorPlayerNear(ServerLevel level, BoundingBox bb, int maxDistance) {
        double maxDistSq = (double) maxDistance * maxDistance;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            double cx = Mth.clamp(player.getX(), bb.minX(), bb.maxX() + 1.0D);
            double cy = Mth.clamp(player.getY(), bb.minY(), bb.maxY() + 1.0D);
            double cz = Mth.clamp(player.getZ(), bb.minZ(), bb.maxZ() + 1.0D);
            double dx = player.getX() - cx;
            double dy = player.getY() - cy;
            double dz = player.getZ() - cz;
            if (dx * dx + dy * dy + dz * dz <= maxDistSq) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPositionSafeAndInRange(ServerLevel level, BlockPos pos) {
        if (!hasNonSpectatorPlayerWithinPoint(level, pos)) {
            return false;
        }
        return StructureDetection.matchResult(level, pos).verdict()
                != StructureDetection.PositionVerdict.PROTECTED;
    }

    private static boolean hasNonSpectatorPlayerWithinPoint(ServerLevel level, BlockPos pos) {
        double px = pos.getX() + 0.5D;
        double py = pos.getY();
        double pz = pos.getZ() + 0.5D;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            if (player.distanceToSqr(px, py, pz) <= MAX_SPAWN_PLAYER_DISTANCE_SQ) {
                return true;
            }
        }
        return false;
    }

    public static int effectiveCap(ServerLevel level, ActiveStructure active) {
        return SpawnMath.effectiveCap(
                active.profile.spawnCapOrDefault(),
                capMultiplier(level.getDifficulty()),
                DSConfig.scaleCapByStructureSize.get(),
                active.bounds.getXSpan(), active.bounds.getZSpan(),
                DSConfig.mobsPerChunkArea.get(),
                DSConfig.maxScaledCap.get());
    }

    /** Whether sky-exposed positions are usable right now. */
    private static boolean allowSkyExposed(ServerLevel level, ResolvedProfile profile) {
        return allowSkyExposed(level, profile.openAirOrDefault());
    }

    public static boolean allowSkyExposed(ServerLevel level, OpenAirMode mode) {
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
