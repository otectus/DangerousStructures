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

    /** What a position is standing in, as far as this mod is concerned. */
    public enum PositionVerdict {
        DANGEROUS,
        /** A village or town. Players are meant to be safe here. */
        PROTECTED,
        NEITHER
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
     * The dangerous structure containing {@code pos}, or null.
     *
     * <p>Returns null inside a protected village even when a dangerous structure also overlaps,
     * so nothing this mod does can leak into a town.
     */
    public static StructureStart findDangerousStructureAt(ServerLevelAccessor accessor, BlockPos pos) {
        Match match = match(accessor, pos);
        return match.verdict == PositionVerdict.DANGEROUS ? match.start : null;
    }

    public static PositionVerdict classifyPosition(ServerLevelAccessor accessor, BlockPos pos) {
        return match(accessor, pos).verdict;
    }

    /** The protected structure containing {@code pos}, or null. */
    public static StructureStart findProtectedStructureAt(ServerLevelAccessor accessor, BlockPos pos) {
        Match match = match(accessor, pos);
        return match.verdict == PositionVerdict.PROTECTED ? match.start : null;
    }

    private record Match(PositionVerdict verdict, StructureStart start) {
        static final Match NONE = new Match(PositionVerdict.NEITHER, null);
    }

    /**
     * Single pass over the structures touching this position.
     *
     * <p>Both sets are tested in one sweep rather than two, because this is the hottest path in
     * the mod. Protection deliberately wins over danger: a village embedded in or overlapping a
     * larger dangerous structure stays safe.
     */
    private static Match match(ServerLevelAccessor accessor, BlockPos pos) {
        ServerLevel level = accessor.getLevel();
        if (!DSConfig.isDimensionAllowed(level.dimension())) return Match.NONE;

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<Structure> dangerous = DangerousStructureRegistry.resolveSet(registry);
        Set<Structure> guarded = DangerousStructureRegistry.resolveProtectedSet(registry);
        if (dangerous.isEmpty() && guarded.isEmpty()) return Match.NONE;

        StructureManager manager = level.structureManager();
        int buffer = DSConfig.bufferRadius.get();

        if (buffer <= 0) {
            // Cheap rejection for the overwhelmingly common case of "not in any structure".
            if (!isChunkLoaded(level, pos) || !manager.hasAnyStructureAt(pos)) return Match.NONE;
            return matchIn(manager, dangerous, guarded, new ChunkPos(pos), pos, 0);
        }

        // With a buffer the position may sit outside the chunk that references the structure,
        // so every chunk the buffered box touches has to be consulted.
        Match best = Match.NONE;
        for (ChunkPos chunkPos : bufferedChunks(pos, buffer)) {
            if (!isChunkLoaded(level, chunkPos.getWorldPosition())) continue;

            Match found = matchIn(manager, dangerous, guarded, chunkPos, pos, buffer);
            if (found.verdict == PositionVerdict.PROTECTED) return found;
            if (found.verdict == PositionVerdict.DANGEROUS) best = found;
        }
        return best;
    }

    private static Match matchIn(StructureManager manager, Set<Structure> dangerous,
                                 Set<Structure> guarded, ChunkPos chunkPos,
                                 BlockPos pos, int buffer) {
        Match dangerousMatch = Match.NONE;

        for (StructureStart start : manager.startsForStructure(
                chunkPos, s -> dangerous.contains(s) || guarded.contains(s))) {
            if (!contains(start.getBoundingBox(), pos, buffer)) continue;

            if (guarded.contains(start.getStructure())) {
                return new Match(PositionVerdict.PROTECTED, start);
            }
            if (dangerousMatch.start == null) {
                dangerousMatch = new Match(PositionVerdict.DANGEROUS, start);
            }
        }
        return dangerousMatch;
    }

    private static boolean contains(BoundingBox bb, BlockPos pos, int buffer) {
        if (buffer <= 0) return bb.isInside(pos);
        return pos.getX() >= bb.minX() - buffer && pos.getX() <= bb.maxX() + buffer
                && pos.getY() >= bb.minY() - buffer && pos.getY() <= bb.maxY() + buffer
                && pos.getZ() >= bb.minZ() - buffer && pos.getZ() <= bb.maxZ() + buffer;
    }

    /** Whether the full chunk containing this position is loaded, without forcing a load. */
    private static boolean isChunkLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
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
