package com.otectus.dangerousstructures.data;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.PopulationMemory;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Facade over {@link DSPopulationData} that switches between session-scoped and
 * world-scoped memory according to config.
 */
public final class PopulationTracker {

    private PopulationTracker() {
    }

    private static final Map<ResourceKey<Level>, DSPopulationData> SESSION = new ConcurrentHashMap<>();

    private static DSPopulationData store(ServerLevel level) {
        if (DSConfig.initialPopulationMemory.get() == PopulationMemory.WORLD) {
            return DSPopulationData.get(level);
        }
        return SESSION.computeIfAbsent(level.dimension(), k -> new DSPopulationData());
    }

    /** Returns true when this structure instance had not been populated before. */
    public static boolean markPopulated(ServerLevel level, ResourceLocation structureId, long startChunkPos) {
        return store(level).markPopulated(structureId, startChunkPos);
    }

    public static boolean isPopulated(ServerLevel level, ResourceLocation structureId, long startChunkPos) {
        return store(level).isPopulated(structureId, startChunkPos);
    }

    public static int totalTracked(ServerLevel level) {
        return store(level).totalTracked();
    }

    /**
     * Clear population flags within {@code radius} blocks of {@code center}.
     *
     * <p>Backs {@code /ds forget}, which is the escape hatch when another mod regenerates a
     * structure underneath an already-set flag.
     */
    public static int forgetNear(ServerLevel level, BlockPos center, int radius) {
        DSPopulationData data = store(level);
        int chunkRadius = Math.max(1, radius >> 4);
        int cx = center.getX() >> 4;
        int cz = center.getZ() >> 4;

        record Doomed(ResourceLocation id, long pos) {
        }
        List<Doomed> doomed = new ArrayList<>();

        for (Map.Entry<ResourceLocation, LongOpenHashSet> e : data.entries().entrySet()) {
            for (long packed : e.getValue()) {
                int px = ChunkPos.getX(packed);
                int pz = ChunkPos.getZ(packed);
                if (Math.abs(px - cx) <= chunkRadius && Math.abs(pz - cz) <= chunkRadius) {
                    doomed.add(new Doomed(e.getKey(), packed));
                }
            }
        }

        int removed = 0;
        for (Doomed d : doomed) {
            if (data.forget(d.id(), d.pos())) removed++;
        }
        return removed;
    }

    public static void onServerStopped() {
        SESSION.clear();
    }
}
