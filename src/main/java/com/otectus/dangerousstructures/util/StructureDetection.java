package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.spawn.ActiveStructure;
import com.otectus.dangerousstructures.spawn.DangerousStructureRegistry;
import com.otectus.dangerousstructures.spawn.StructureIndex;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
        return match.verdict() == PositionVerdict.DANGEROUS ? match.start() : null;
    }

    public static PositionVerdict classifyPosition(ServerLevelAccessor accessor, BlockPos pos) {
        return match(accessor, pos).verdict();
    }

    /** Detailed match including structure identity and POI protection status. */
    public static Match matchResult(ServerLevelAccessor accessor, BlockPos pos) {
        return match(accessor, pos);
    }

    /** The protected structure containing {@code pos}, or null. */
    public static StructureStart findProtectedStructureAt(ServerLevelAccessor accessor, BlockPos pos) {
        Match match = match(accessor, pos);
        return match.verdict() == PositionVerdict.PROTECTED ? match.start() : null;
    }

    public record Match(PositionVerdict verdict, @Nullable StructureStart start,
                        @Nullable ResourceLocation structureId, boolean protectedByPoi) {
        public static final Match NONE = new Match(PositionVerdict.NEITHER, null, null, false);
    }

    /**
     * Single pass over the structures touching this position.
     *
     * <p>Both sets are tested in one sweep rather than two, and unloaded origin chunks are never
     * force-loaded on the spawn-event hot path; resolved large starts come from {@link StructureIndex}.
     */
    private static Match match(ServerLevelAccessor accessor, BlockPos pos) {
        ServerLevel level = accessor.getLevel();
        if (!DSConfig.isDimensionAllowed(level.dimension())) return Match.NONE;

        Registry<Structure> registry = accessor.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Set<Structure> dangerous = DangerousStructureRegistry.resolveSet(registry);
        Set<Structure> guarded = DangerousStructureRegistry.resolveProtectedSet(registry);
        if (dangerous.isEmpty() && guarded.isEmpty()) return Match.NONE;

        int buffer = DSConfig.bufferRadius.get();
        Match result;
        if (buffer <= 0) {
            result = matchIn(accessor, level, registry, dangerous, guarded, new ChunkPos(pos), pos, 0);
        } else {
            Match best = Match.NONE;
            for (ChunkPos chunkPos : bufferedChunks(pos, buffer)) {
                Match found = matchIn(accessor, level, registry, dangerous, guarded, chunkPos, pos, buffer);
                if (found.verdict() == PositionVerdict.PROTECTED) {
                    return found;
                }
                if (found.verdict() == PositionVerdict.DANGEROUS) {
                    best = found;
                }
            }
            result = best;
        }

        if (result.verdict() == PositionVerdict.DANGEROUS && !DSConfig.includeVillages.get()) {
            int poiBuf = DSConfig.villagePoiBufferSections.get();
            if (poiBuf > 0 && accessor == level
                    && level.sectionsToVillage(SectionPos.of(pos)) <= poiBuf) {
                return new Match(PositionVerdict.PROTECTED, null, result.structureId(), true);
            }
        }
        return result;
    }

    private static Match matchIn(ServerLevelAccessor accessor, ServerLevel level, Registry<Structure> registry,
                                 Set<Structure> dangerous, Set<Structure> guarded, ChunkPos chunkPos,
                                 BlockPos pos, int buffer) {
        ChunkAccess chunk = nonBlockingChunk(accessor, chunkPos.x, chunkPos.z);
        if (chunk == null) return Match.NONE;

        Map<Structure, LongSet> refs = chunk.getAllReferences();
        if (refs.isEmpty()) return Match.NONE;

        Match dangerousMatch = Match.NONE;
        for (Map.Entry<Structure, LongSet> entry : refs.entrySet()) {
            Structure structure = entry.getKey();
            boolean isGuarded = guarded.contains(structure);
            boolean isDangerous = !isGuarded && dangerous.contains(structure);
            if (!isGuarded && !isDangerous) continue;

            ResourceLocation structureId = registry.getKey(structure);
            for (long startChunkPos : entry.getValue()) {
                int sx = ChunkPos.getX(startChunkPos);
                int sz = ChunkPos.getZ(startChunkPos);
                ChunkAccess origin = nonBlockingChunk(accessor, sx, sz);
                StructureStart start = origin != null ? origin.getStartForStructure(structure) : null;

                if (start == null && isDangerous && accessor == level && structureId != null) {
                    ActiveStructure cached = StructureIndex.get(level)
                            .getActive(new StructureIndex.InstanceKey(structureId, startChunkPos));
                    if (cached != null) {
                        start = cached.start;
                    }
                }

                if (start == null || !start.isValid()) continue;
                if (!contains(start.getBoundingBox(), pos, buffer)) continue;

                if (isGuarded) {
                    return new Match(PositionVerdict.PROTECTED, start, structureId, false);
                }
                if (dangerousMatch.start() == null) {
                    dangerousMatch = new Match(PositionVerdict.DANGEROUS, start, structureId, false);
                }
            }
        }
        return dangerousMatch;
    }

    @Nullable
    private static ChunkAccess nonBlockingChunk(ServerLevelAccessor accessor, int cx, int cz) {
        if (accessor instanceof ServerLevel sl) {
            return sl.getChunkSource().getChunkNow(cx, cz);
        }
        if (!accessor.hasChunk(cx, cz)) return null;
        return accessor.getChunk(cx, cz, ChunkStatus.STRUCTURE_STARTS, false);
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
