package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.profile.ProfileManager;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-dimension index of nearby structure instances, populated by budgeted background
 * discovery rather than a per-tick sweep.
 *
 * <p>The cost inversion that makes this work is {@code ChunkAccess#getAllReferences()}: it
 * answers "which structures touch this chunk" from data the chunk already holds, typically
 * zero to three entries. v1.1.1 asked the opposite question -- "does this structure touch
 * this chunk" -- once per registered structure per chunk per tick, which in a pack with
 * forty-odd structure mods is tens of thousands of lookups per player per tick.
 *
 * <p>All access happens on the server thread.
 */
public final class StructureIndex {

    private StructureIndex() {
    }

    private static final Map<ResourceKey<Level>, LevelIndex> LEVELS = new ConcurrentHashMap<>();

    /** Identity of one structure instance: its id plus the chunk its StructureStart lives in. */
    public record InstanceKey(ResourceLocation id, long startChunkPos) {
    }

    public static LevelIndex get(ServerLevel level) {
        return LEVELS.computeIfAbsent(level.dimension(), k -> new LevelIndex());
    }

    public static void clearAll() {
        LEVELS.clear();
    }

    public static void clearLevel(ResourceKey<Level> dimension) {
        LEVELS.remove(dimension);
    }

    public static int totalActive() {
        int total = 0;
        for (LevelIndex index : LEVELS.values()) {
            total += index.active.size();
        }
        return total;
    }

    public static int totalPending() {
        int total = 0;
        for (LevelIndex index : LEVELS.values()) {
            total += index.pending.size();
        }
        return total;
    }

    /** Mutable per-dimension state. */
    public static final class LevelIndex {

        private final LongLinkedOpenHashSet pending = new LongLinkedOpenHashSet();
        private final Long2IntOpenHashMap pendingRetries = new Long2IntOpenHashMap();
        private final LongOpenHashSet scanned = new LongOpenHashSet();
        private final Long2ObjectMap<List<ActiveStructure>> byChunk = new Long2ObjectOpenHashMap<>();
        private final Map<InstanceKey, ActiveStructure> active = new HashMap<>();
        private final Set<InstanceKey> unresolvable = new HashSet<>();

        public Collection<ActiveStructure> active() {
            return active.values();
        }

        @Nullable
        public ActiveStructure getActive(InstanceKey key) {
            return active.get(key);
        }

        public List<ActiveStructure> getAtChunk(long chunkPos) {
            List<ActiveStructure> list = byChunk.get(chunkPos);
            return list == null ? List.of() : list;
        }

        public int pendingCount() {
            return pending.size();
        }

        public int activeCount() {
            return active.size();
        }

        /** Queue a chunk for structure discovery. Cheap; safe to call from chunk events. */
        public void enqueue(long chunkPos) {
            if (scanned.contains(chunkPos)) return;
            pending.add(chunkPos);
        }

        public void enqueue(ChunkPos pos) {
            enqueue(pos.toLong());
        }

        /**
         * Drop everything learned from a chunk that has unloaded, releasing any structure
         * instance no longer referenced by a loaded chunk.
         */
        public void forgetChunk(long chunkPos) {
            scanned.remove(chunkPos);
            pending.remove(chunkPos);
            pendingRetries.remove(chunkPos);

            List<ActiveStructure> structures = byChunk.remove(chunkPos);
            if (structures == null) return;
            for (ActiveStructure structure : structures) {
                if (structure.removeReference(chunkPos)) {
                    active.remove(new InstanceKey(structure.id, structure.startChunkPos));
                }
            }
        }

        /**
         * Drop resolved instances but keep the queue, so the next drain rebuilds them.
         * Used when the set of dangerous structures changes but the world has not.
         */
        public void resetResolved() {
            byChunk.clear();
            active.clear();
            unresolvable.clear();
            pendingRetries.clear();
            LongOpenHashSet requeue = new LongOpenHashSet(scanned);
            scanned.clear();
            for (long chunkPos : requeue) {
                pending.add(chunkPos);
            }
        }

        private void link(long chunkPos, ActiveStructure structure) {
            List<ActiveStructure> list = byChunk.computeIfAbsent(chunkPos, k -> new ArrayList<>());
            if (!list.contains(structure)) {
                list.add(structure);
            }
            structure.addReference(chunkPos);
        }
    }

    // ------------------------------------------------------------------ discovery

    /**
     * Scan up to {@code discoveryChunkBudget} queued chunks for this dimension.
     *
     * @return how many chunks were actually inspected
     */
    public static int drain(ServerLevel level) {
        LevelIndex index = get(level);
        if (index.pending.isEmpty()) return 0;

        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int budget = DSConfig.discoveryChunkBudget.get();
        boolean allowUnloadedResolves = DSConfig.resolveUnloadedStructureStarts.get();
        int resolveBudget = allowUnloadedResolves ? DSConfig.unloadedStartResolvesPerTick.get() : 0;
        int maxPlayerRangeChunks = Math.max(
                DSConfig.chunkSearchRadius.get(),
                level.getServer().getPlayerList().getViewDistance()) + 2;

        int scanned = 0;
        int maxVisits = index.pending.size();
        while (budget-- > 0 && maxVisits-- > 0 && !index.pending.isEmpty()) {
            long chunkPos = index.pending.removeFirstLong();
            int cx = ChunkPos.getX(chunkPos);
            int cz = ChunkPos.getZ(chunkPos);

            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                // Drop out-of-range chunks immediately and bound retries on borderline chunks so a
                // chunk that never reaches FULL status cannot spin the discovery budget forever.
                if (isNearAnyPlayer(level, cx, cz, maxPlayerRangeChunks)) {
                    int tries = index.pendingRetries.getOrDefault(chunkPos, 0) + 1;
                    if (tries <= 40) {
                        index.pendingRetries.put(chunkPos, tries);
                        index.pending.add(chunkPos);
                        continue;
                    }
                }
                index.pendingRetries.remove(chunkPos);
                continue;
            }
            index.pendingRetries.remove(chunkPos);
            if (!index.scanned.add(chunkPos)) continue;

            scanned++;
            resolveBudget = indexChunk(level, index, registry, chunk, chunkPos,
                    resolveBudget, allowUnloadedResolves);
        }
        return scanned;
    }

    private static boolean isNearAnyPlayer(ServerLevel level, int cx, int cz, int maxRangeChunks) {
        for (ServerPlayer player : level.players()) {
            ChunkPos playerChunk = player.chunkPosition();
            if (Math.abs(playerChunk.x - cx) <= maxRangeChunks
                    && Math.abs(playerChunk.z - cz) <= maxRangeChunks) {
                return true;
            }
        }
        return false;
    }

    private static int indexChunk(ServerLevel level, LevelIndex index, Registry<Structure> registry,
                                  LevelChunk chunk, long chunkPos, int resolveBudget,
                                  boolean allowUnloadedResolves) {
        // Cheapest possible rejection: most chunks touch no structure at all.
        if (!chunk.hasAnyStructureReferences()) return resolveBudget;

        Map<Structure, LongSet> references = chunk.getAllReferences();
        if (references.isEmpty()) return resolveBudget;

        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            Structure structure = entry.getKey();
            if (!DangerousStructureRegistry.isDangerous(registry, structure)) continue;

            var keyOpt = registry.getResourceKey(structure);
            if (keyOpt.isEmpty()) continue;
            ResourceLocation structureId = keyOpt.get().location();

            for (long startChunkPos : entry.getValue()) {
                InstanceKey key = new InstanceKey(structureId, startChunkPos);

                ActiveStructure existing = index.active.get(key);
                if (existing != null) {
                    index.link(chunkPos, existing);
                    continue;
                }
                if (index.unresolvable.contains(key)) {
                    continue;
                }

                int sx = ChunkPos.getX(startChunkPos);
                int sz = ChunkPos.getZ(startChunkPos);
                LevelChunk startChunk = level.getChunkSource().getChunkNow(sx, sz);

                StructureStart start;
                if (startChunk != null) {
                    // Already loaded: read the start straight off the chunk, no chunk load.
                    start = startChunk.getStartForStructure(structure);
                } else if (resolveBudget > 0) {
                    // Read the STRUCTURE_STARTS chunk directly instead of getStructureAt(Y=0), which
                    // misses starts whose vertical bounding box does not cross Y=0.
                    resolveBudget--;
                    ChunkAccess startAccess = level.getChunk(sx, sz, ChunkStatus.STRUCTURE_STARTS);
                    start = startAccess.getStartForStructure(structure);
                } else if (allowUnloadedResolves) {
                    // Out of budget this tick. Re-queue the whole chunk and finish it later.
                    index.scanned.remove(chunkPos);
                    index.pending.add(chunkPos);
                    return resolveBudget;
                } else {
                    // Resolving unloaded origin chunks is switched off, so this structure is
                    // simply not discoverable from here. Skipping is correct; re-queueing would
                    // spin the discovery budget on the same chunk forever.
                    continue;
                }

                if (start == null || start == StructureStart.INVALID_START || !start.isValid()) {
                    if (index.unresolvable.size() >= 4096) {
                        index.unresolvable.clear();
                    }
                    index.unresolvable.add(key);
                    continue;
                }

                ResolvedProfile profile = ProfileManager.resolve(registry, structure, structureId);
                if (!profile.isEnabled()) continue;

                ActiveStructure created =
                        new ActiveStructure(structureId, structure, start, startChunkPos, profile);
                index.active.put(key, created);
                index.link(chunkPos, created);

                if (DSConfig.isDebugEnabled()) {
                    DangerousStructures.LOGGER.info(
                            "[DangerousStructures] Indexed {} at chunk [{}, {}]", structureId, sx, sz);
                }
            }
        }
        return resolveBudget;
    }
}
