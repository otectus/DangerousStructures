package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.api.DangerousStructuresAPI;
import com.otectus.dangerousstructures.config.DSConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The single source of truth for "is this structure dangerous".
 *
 * <p>v1.1.1 kept two independent caches of this answer -- one in {@code StructureDetection}
 * and one in {@code TickSpawnHandler} -- which is why registering a structure through the
 * public API updated only half the mod.
 */
public final class DangerousStructureRegistry {

    private DangerousStructureRegistry() {
    }

    private static final TagKey<Structure> VILLAGE_TAG =
            TagKey.create(Registries.STRUCTURE, new ResourceLocation("minecraft", "village"));

    private static volatile Set<Structure> cachedSet = null;
    private static volatile List<Structure> cachedList = null;

    public static void invalidate() {
        cachedSet = null;
        cachedList = null;
    }

    /** Identity-set membership test. O(1), unlike the O(structures) loop it replaces. */
    public static boolean isDangerous(Registry<Structure> registry, Structure structure) {
        return resolveSet(registry).contains(structure);
    }

    public static List<Structure> resolveList(Registry<Structure> registry) {
        resolveSet(registry);
        return cachedList;
    }

    public static Set<Structure> resolveSet(Registry<Structure> registry) {
        Set<Structure> cached = cachedSet;
        if (cached != null) return cached;

        Set<Structure> building = Collections.newSetFromMap(new IdentityHashMap<>());

        if (DSConfig.autoDetectStructures.get()) {
            for (var entry : registry.entrySet()) {
                if (!isExcluded(registry, entry.getValue())) {
                    building.add(entry.getValue());
                }
            }
        } else {
            for (ResourceLocation rl : DSConfig.getStructureWhitelist()) {
                Structure s = registry.get(rl);
                if (s != null && !isExcluded(registry, s)) building.add(s);
            }
            for (ResourceLocation tagRL : DSConfig.getStructureTagWhitelist()) {
                TagKey<Structure> tagKey = TagKey.create(Registries.STRUCTURE, tagRL);
                for (Holder<Structure> holder : registry.getTagOrEmpty(tagKey)) {
                    if (!isExcluded(registry, holder.value())) building.add(holder.value());
                }
            }
            for (ResourceLocation rl : DangerousStructuresAPI.getApiRegisteredStructures()) {
                Structure s = registry.get(rl);
                if (s != null && !isExcluded(registry, s)) building.add(s);
            }
        }

        cachedSet = building;
        cachedList = List.copyOf(building);
        return building;
    }

    /**
     * Blacklist and village-exclusion rules. Applied in every mode, so a blacklist entry
     * always wins over auto-detection and over an API registration.
     */
    public static boolean isExcluded(Registry<Structure> registry, Structure structure) {
        var keyOpt = registry.getResourceKey(structure);
        if (keyOpt.isEmpty()) return false;

        ResourceLocation structureId = keyOpt.get().location();
        if (DSConfig.getStructureBlacklist().contains(structureId)) {
            return true;
        }

        Holder<Structure> holder = registry.getHolderOrThrow(keyOpt.get());

        for (ResourceLocation tagRL : DSConfig.getStructureTagBlacklist()) {
            if (holder.is(TagKey.create(Registries.STRUCTURE, tagRL))) {
                return true;
            }
        }

        if (DSConfig.autoDetectStructures.get() && !DSConfig.includeVillages.get()) {
            return holder.is(VILLAGE_TAG);
        }

        return false;
    }
}
