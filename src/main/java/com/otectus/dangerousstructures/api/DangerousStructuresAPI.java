package com.otectus.dangerousstructures.api;

import com.otectus.dangerousstructures.spawn.DangerousStructureRegistry;
import com.otectus.dangerousstructures.util.StructureDetection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public API for other mods to interact with Dangerous Structures.
 *
 * <p>Stable across 1.2.x. Registrations made here are additive and are honoured alongside the
 * config lists.
 */
public final class DangerousStructuresAPI {

    private DangerousStructuresAPI() {
    }

    private static final Set<ResourceLocation> API_REGISTERED = ConcurrentHashMap.newKeySet();

    /**
     * Register a structure as dangerous.
     *
     * <p>Has no additional effect while {@code autoDetectStructures} is enabled, since every
     * structure is already dangerous in that mode.
     *
     * @param structureId the registry ID of the structure, e.g. {@code "mymod:my_dungeon"}
     */
    public static void registerDangerousStructure(ResourceLocation structureId) {
        if (API_REGISTERED.add(structureId)) {
            invalidate();
        }
    }

    /**
     * Unregister a structure previously registered through this API.
     *
     * <p>Does not override the config blacklist, which always wins.
     */
    public static void unregisterDangerousStructure(ResourceLocation structureId) {
        if (API_REGISTERED.remove(structureId)) {
            invalidate();
        }
    }

    /** Whether a position is inside a dangerous structure. */
    public static boolean isPositionDangerous(ServerLevel level, BlockPos pos) {
        return StructureDetection.isInDangerousStructure(level, pos);
    }

    /** All structure IDs registered through this API. */
    public static Set<ResourceLocation> getApiRegisteredStructures() {
        return Collections.unmodifiableSet(API_REGISTERED);
    }

    /**
     * There is one cache of the dangerous-structure set, so one invalidation reaches every
     * consumer. Before 1.2.0 there were two independent caches and this method only cleared
     * one of them, so API registrations never reached the spawner.
     */
    private static void invalidate() {
        com.otectus.dangerousstructures.event.TickSpawnHandler.invalidateCaches();
    }
}
