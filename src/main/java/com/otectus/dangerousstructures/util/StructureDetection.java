package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.spawn.DangerousStructureRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Point-in-structure testing.
 *
 * <p>This runs on every vanilla spawn attempt near a player, so its cost matters. v1.1.1
 * looped over every registered structure and asked the structure manager about each one; with
 * forty-odd structure mods installed that is several hundred lookups per spawn attempt.
 *
 * <p>{@code startsForStructure(ChunkPos, Predicate)} inverts it: one chunk read, then only the
 * structures that actually touch that chunk are considered. Bounding-box semantics are
 * unchanged.
 */
public final class StructureDetection {

    private StructureDetection() {
    }

    public static void invalidateCache() {
        DangerousStructureRegistry.invalidate();
    }

    public static void onServerStopped() {
        DangerousStructureRegistry.invalidate();
    }

    /** Kept for the commands, which report why a structure is or is not dangerous. */
    public static boolean isStructureExcluded(Registry<Structure> registry, Structure structure) {
        return DangerousStructureRegistry.isExcluded(registry, structure);
    }

    public static List<Structure> getDangerousStructures(Registry<Structure> registry) {
        return DangerousStructureRegistry.resolveList(registry);
    }

    public static boolean isInDangerousStructure(ServerLevelAccessor accessor, BlockPos pos) {
        return findDangerousStructureAt(accessor, pos) != null;
    }

    /**
     * The structure instance containing {@code pos}, or null.
     *
     * <p>Returning the start rather than a boolean is what lets {@code /ds why} explain itself.
     */
    public static StructureStart findDangerousStructureAt(ServerLevelAccessor accessor, BlockPos pos) {
        ServerLevel level = accessor.getLevel();
        if (!DSConfig.isDimensionAllowed(level.dimension())) return null;

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<Structure> dangerous = DangerousStructureRegistry.resolveSet(registry);
        if (dangerous.isEmpty()) return null;

        StructureManager manager = level.structureManager();
        int buffer = DSConfig.bufferRadius.get();

        if (buffer <= 0) {
            // Cheap rejection for the overwhelmingly common case of "not in any structure".
            if (!isChunkLoaded(level, pos) || !manager.hasAnyStructureAt(pos)) return null;
            return firstContaining(manager, dangerous, new ChunkPos(pos), pos, 0);
        }

        // With a buffer the position may sit outside the chunk that references the structure,
        // so every chunk the buffered box touches has to be consulted.
        for (ChunkPos chunkPos : bufferedChunks(pos, buffer)) {
            BlockPos probe = chunkPos.getWorldPosition();
            if (!isChunkLoaded(level, probe)) continue;

            StructureStart found = firstContaining(manager, dangerous, chunkPos, pos, buffer);
            if (found != null) return found;
        }
        return null;
    }

    private static StructureStart firstContaining(StructureManager manager, Set<Structure> dangerous,
                                                  ChunkPos chunkPos, BlockPos pos, int buffer) {
        for (StructureStart start : manager.startsForStructure(chunkPos, dangerous::contains)) {
            if (contains(start.getBoundingBox(), pos, buffer)) {
                return start;
            }
        }
        return null;
    }

    /** Whether the full chunk containing this position is loaded, without forcing a load. */
    private static boolean isChunkLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static boolean contains(BoundingBox bb, BlockPos pos, int buffer) {
        if (buffer <= 0) return bb.isInside(pos);
        return pos.getX() >= bb.minX() - buffer && pos.getX() <= bb.maxX() + buffer
                && pos.getY() >= bb.minY() - buffer && pos.getY() <= bb.maxY() + buffer
                && pos.getZ() >= bb.minZ() - buffer && pos.getZ() <= bb.maxZ() + buffer;
    }

    /** Distinct chunks touched by the buffered box around {@code pos}. */
    private static Set<ChunkPos> bufferedChunks(BlockPos pos, int buffer) {
        Set<ChunkPos> chunks = new LinkedHashSet<>(4);
        chunks.add(new ChunkPos(pos));
        chunks.add(new ChunkPos((pos.getX() - buffer) >> 4, (pos.getZ() - buffer) >> 4));
        chunks.add(new ChunkPos((pos.getX() + buffer) >> 4, (pos.getZ() - buffer) >> 4));
        chunks.add(new ChunkPos((pos.getX() - buffer) >> 4, (pos.getZ() + buffer) >> 4));
        chunks.add(new ChunkPos((pos.getX() + buffer) >> 4, (pos.getZ() + buffer) >> 4));
        return chunks;
    }
}
