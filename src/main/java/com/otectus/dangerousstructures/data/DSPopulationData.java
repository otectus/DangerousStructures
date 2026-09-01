package com.otectus.dangerousstructures.data;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Records which structure instances have already received their initial population.
 *
 * <p>Identity is {@code (structure id, StructureStart chunk position)}. The start chunk is
 * used rather than the bounding-box corner because the corner moves whenever a structure
 * modifier or an overriding datapack changes the piece layout, and the target modpack
 * contains several datapacks that replace vanilla structures wholesale.
 *
 * <p>{@code ServerLevel#getDataStorage} is already per-dimension, so two structures sharing
 * a chunk position in different dimensions cannot collide.
 */
public class DSPopulationData extends SavedData {

    public static final String NAME = "dangerousstructures_populated";

    private final Map<ResourceLocation, LongOpenHashSet> byStructure = new HashMap<>();

    public static DSPopulationData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(DSPopulationData::load, DSPopulationData::new, NAME);
    }

    /** Returns true when this instance had not been populated before. */
    public boolean markPopulated(ResourceLocation structureId, long startChunkPos) {
        boolean added = byStructure
                .computeIfAbsent(structureId, k -> new LongOpenHashSet())
                .add(startChunkPos);
        if (added) setDirty();
        return added;
    }

    public boolean isPopulated(ResourceLocation structureId, long startChunkPos) {
        LongOpenHashSet set = byStructure.get(structureId);
        return set != null && set.contains(startChunkPos);
    }

    /** Returns true when an entry was actually removed. */
    public boolean forget(ResourceLocation structureId, long startChunkPos) {
        LongOpenHashSet set = byStructure.get(structureId);
        if (set == null || !set.remove(startChunkPos)) return false;
        if (set.isEmpty()) byStructure.remove(structureId);
        setDirty();
        return true;
    }

    public int totalTracked() {
        int total = 0;
        for (LongOpenHashSet set : byStructure.values()) {
            total += set.size();
        }
        return total;
    }

    public Map<ResourceLocation, LongOpenHashSet> entries() {
        return byStructure;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        for (Map.Entry<ResourceLocation, LongOpenHashSet> e : byStructure.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            tag.putLongArray(e.getKey().toString(), e.getValue().toLongArray());
        }
        return tag;
    }

    public static DSPopulationData load(CompoundTag tag) {
        DSPopulationData data = new DSPopulationData();
        for (String key : tag.getAllKeys()) {
            ResourceLocation rl = ResourceLocation.tryParse(key);
            if (rl == null) continue;
            data.byStructure.put(rl, new LongOpenHashSet(tag.getLongArray(key)));
        }
        return data;
    }
}
