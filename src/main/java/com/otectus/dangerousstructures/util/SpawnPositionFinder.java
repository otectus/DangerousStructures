package com.otectus.dangerousstructures.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Position-finding utilities for spawn placement within structures.
 *
 * <p>{@link #isValidFloor} is the single definition of "a mob may stand here". Before 1.2.0
 * the same six predicates were copy-pasted into three places and had already drifted apart --
 * the pack-member search silently omitted the sky check, so pack members could land on roofs
 * that the leader was rejected from.
 */
public final class SpawnPositionFinder {

    private SpawnPositionFinder() {
    }

    /**
     * Whether a mob may stand at {@code pos}.
     *
     * <p>The chunk guard is load-bearing: a structure bounding box routinely spans chunks that
     * are not currently loaded, and {@code ServerLevel#getBlockState} on an unloaded chunk
     * force-loads it synchronously on the server thread. {@code hasChunkAt} does not.
     */
    public static boolean isValidFloor(ServerLevel level, BlockPos pos, boolean allowSkyExposed) {
        if (!isChunkEntityTicking(level, pos.getX(), pos.getZ())) return false;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        return isValidFloorUnchecked(level, chunk, pos, allowSkyExposed);
    }

    /** Whether the chunk containing these coordinates is loaded and actively entity-ticking. */
    public static boolean isChunkEntityTicking(ServerLevel level, int x, int z) {
        return level.getChunkSource().isPositionTicking(ChunkPos.asLong(x >> 4, z >> 4));
    }

    /** Caller has already confirmed the chunk is loaded and entity-ticking. */
    private static boolean isValidFloorUnchecked(ServerLevel level, LevelChunk chunk,
                                                 BlockPos pos, boolean allowSkyExposed) {
        BlockPos below = pos.below();
        BlockState belowState = chunk.getBlockState(below);
        if (!belowState.isFaceSturdy(level, below, Direction.UP)) return false;
        if (!chunk.getBlockState(pos).isAir()) return false;
        if (!chunk.getBlockState(pos.above()).isAir()) return false;

        // Hazard avoidance.
        if (chunk.getFluidState(below).is(FluidTags.LAVA)) return false;
        if (chunk.getFluidState(pos).is(FluidTags.WATER)) return false;

        if (!allowSkyExposed && level.canSeeSky(pos)) return false;
        return true;
    }

    /**
     * Scan one column top-down and append every valid floor to {@code out}.
     *
     * <p>Bounded in two directions: {@code maxScanHeight} caps how far down we look and
     * {@code maxFloors} caps how many hits we keep. Reads blockstates straight off the loaded
     * chunk using a sliding state window so large bounding boxes avoid repeated chunk lookups.
     */
    public static void collectColumnFloors(ServerLevel level, BoundingBox bb, int x, int z,
                                           boolean allowSkyExposed, int maxScanHeight, int maxFloors,
                                           List<BlockPos> out) {
        if (!isChunkEntityTicking(level, x, z)) return;
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return;

        int top = Math.min(bb.maxY(), level.getMaxBuildHeight() - 1);
        int bottom = Math.max(bb.minY(), level.getMinBuildHeight() + 1);
        if (top < bottom) return;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, top + 1, z);
        BlockState aboveState = chunk.getBlockState(cursor);
        cursor.setY(top);
        BlockState posState = chunk.getBlockState(cursor);
        BlockPos.MutableBlockPos belowPos = new BlockPos.MutableBlockPos(x, top - 1, z);

        int scanned = 0;
        int found = 0;
        for (int y = top; y >= bottom && scanned < maxScanHeight && found < maxFloors; y--, scanned++) {
            belowPos.setY(y - 1);
            BlockState belowState = chunk.getBlockState(belowPos);
            cursor.setY(y);

            if (posState.isAir()
                    && aboveState.isAir()
                    && belowState.isFaceSturdy(level, belowPos, Direction.UP)
                    && !chunk.getFluidState(x & 15, y - 1, z & 15).is(FluidTags.LAVA)
                    && !chunk.getFluidState(x & 15, y, z & 15).is(FluidTags.WATER)
                    && (allowSkyExposed || !level.canSeeSky(cursor))) {
                out.add(cursor.immutable());
                found++;
            }

            aboveState = posState;
            posState = belowState;
        }
    }

    /**
     * Find a valid floor near {@code origin}, used to place the second and later members of a pack.
     */
    public static BlockPos findNearbyFloor(ServerLevel level, BlockPos origin, RandomSource random,
                                           int radius, boolean allowSkyExposed, int retries) {
        for (int i = 0; i < retries; i++) {
            int dx = random.nextIntBetweenInclusive(-radius, radius);
            int dz = random.nextIntBetweenInclusive(-radius, radius);
            BlockPos candidate = new BlockPos(origin.getX() + dx, origin.getY(), origin.getZ() + dz);

            for (int dy = -1; dy <= 1; dy++) {
                BlockPos pos = candidate.offset(0, dy, 0);
                if (isValidFloor(level, pos, allowSkyExposed)) {
                    return pos;
                }
            }
        }
        return null;
    }

    /**
     * Select well-distributed positions from the candidate pool.
     *
     * <p>Round-robins across structure pieces, and within each piece picks the candidate
     * furthest from everything already selected, so an initial population spreads through a
     * structure instead of clustering in one room.
     */
    public static List<BlockPos> selectDistributedPositions(
            List<BlockPos> candidates, List<Integer> pieceIndices,
            int targetCount, RandomSource random) {

        if (candidates.size() <= targetCount) {
            return new ArrayList<>(candidates);
        }

        Map<Integer, List<Integer>> byPiece = new HashMap<>();
        for (int i = 0; i < candidates.size(); i++) {
            byPiece.computeIfAbsent(pieceIndices.get(i), k -> new ArrayList<>()).add(i);
        }

        List<BlockPos> selected = new ArrayList<>();
        List<Integer> pieceKeys = new ArrayList<>(byPiece.keySet());
        shuffle(pieceKeys, random);

        int piecePtr = 0;
        while (selected.size() < targetCount && !pieceKeys.isEmpty()) {
            int slot = piecePtr % pieceKeys.size();
            int pieceKey = pieceKeys.get(slot);
            List<Integer> pieceCandidates = byPiece.get(pieceKey);

            if (pieceCandidates.isEmpty()) {
                pieceKeys.remove(slot);
                continue;
            }

            int bestIdx;
            if (selected.isEmpty()) {
                bestIdx = pieceCandidates.remove(random.nextInt(pieceCandidates.size()));
            } else {
                int bestListIdx = 0;
                double bestMinDist = -1;
                for (int li = 0; li < pieceCandidates.size(); li++) {
                    BlockPos cand = candidates.get(pieceCandidates.get(li));
                    double minDist = Double.MAX_VALUE;
                    for (BlockPos sel : selected) {
                        double d = cand.distSqr(sel);
                        if (d < minDist) minDist = d;
                    }
                    if (minDist > bestMinDist) {
                        bestMinDist = minDist;
                        bestListIdx = li;
                    }
                }
                bestIdx = pieceCandidates.remove(bestListIdx);
            }

            selected.add(candidates.get(bestIdx));
            piecePtr++;
        }

        return selected;
    }

    /** Fisher-Yates over {@link RandomSource}, avoiding a {@code java.util.Random} allocation per call. */
    private static void shuffle(List<Integer> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Integer tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }
}
