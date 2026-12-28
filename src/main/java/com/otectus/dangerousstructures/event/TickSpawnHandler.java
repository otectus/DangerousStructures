package com.otectus.dangerousstructures.event;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.data.PopulationTracker;
import com.otectus.dangerousstructures.spawn.ActiveStructure;
import com.otectus.dangerousstructures.spawn.DangerousStructureRegistry;
import com.otectus.dangerousstructures.spawn.SpawnMath;
import com.otectus.dangerousstructures.spawn.SpawnStats;
import com.otectus.dangerousstructures.spawn.StructureIndex;
import com.otectus.dangerousstructures.spawn.StructureSpawner;
import com.otectus.dangerousstructures.util.MobSelector;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;

/**
 * Server tick dispatcher: drain discovery, then service structures that are due.
 *
 * <p>This was a 594-line class that rebuilt its entire view of the world every tick, because
 * its early-return could not trigger while initial population was enabled. It now does two
 * bounded things per dimension: scan a handful of queued chunks, and walk the already-resolved
 * structure list comparing an int.
 */
@Mod.EventBusSubscriber(modid = DangerousStructures.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TickSpawnHandler {

    /** Monotonic server tick counter; spawn schedules are absolute ticks against this. */
    private static int serverTick = 0;

    // Config reloads arrive on the config thread, so index mutation is deferred to the
    // server thread rather than racing the spawn pass.
    private static volatile boolean pendingIndexReset = false;
    private static volatile boolean pendingFullReset = false;

    public static int currentTick() {
        return serverTick;
    }

    /**
     * The set of dangerous structures may have changed, but {@link
     * net.minecraft.world.level.levelgen.structure.Structure} identities have not.
     */
    public static void invalidateCaches() {
        DangerousStructureRegistry.invalidate();
        MobSelector.invalidateCache();
        pendingIndexReset = true;
    }

    /** Structure identities themselves may have changed, e.g. after a datapack reload. */
    public static void invalidateEverything() {
        DangerousStructureRegistry.invalidate();
        MobSelector.invalidateCache();
        pendingFullReset = true;
    }

    public static void onServerStopped() {
        serverTick = 0;
        pendingIndexReset = false;
        pendingFullReset = false;
        SpawnStats.reset();
        StructureIndex.clearAll();
        PopulationTracker.onServerStopped();
        DangerousStructureRegistry.invalidate();
        MobSelector.invalidateCache();
        DSConfig.setRuntimeDebug(false);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        applyPendingResets(server);

        if (!DSConfig.enabled.get()) return;

        serverTick++;

        boolean peaceful = server.getWorldData().getDifficulty() == Difficulty.PEACEFUL;
        boolean periodicEnabled = DSConfig.periodicSpawningEnabled.get();
        boolean initialPopEnabled = DSConfig.initialPopulationEnabled.get();

        for (ServerLevel level : server.getAllLevels()) {
            if (!DSConfig.isDimensionAllowed(level.dimension())) continue;

            StructureIndex.LevelIndex index = StructureIndex.get(level);
            boolean hasPlayers = !level.players().isEmpty();
            if (!hasPlayers && index.pendingCount() == 0 && index.activeCount() == 0) {
                continue;
            }

            // Always drain when queued: bounded per tick, keeping the index warm while idle
            // dimensions with empty queues skip straight past.
            if (index.pendingCount() > 0) {
                StructureIndex.drain(level);
            }

            if (!hasPlayers) continue;
            if (peaceful) continue;
            if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) continue;
            if (!periodicEnabled && !initialPopEnabled) continue;
            if (index.activeCount() == 0) continue;

            // Snapshot: spawning fires events other mods handle, and those can in principle
            // load or unload chunks, which would mutate the index underneath the iteration.
            List<ActiveStructure> due = new ArrayList<>(index.active());

            for (ActiveStructure active : due) {
                if (initialPopEnabled && !active.initialPopulationChecked()) {
                    if (StructureSpawner.hasNonSpectatorPlayerNear(level, active.bounds, 112)) {
                        active.markInitialPopulationChecked();
                        StructureSpawner.runInitialPopulation(level, active);
                    }
                }

                if (!periodicEnabled) continue;

                int baseInterval = Math.max(1, active.profile.spawnIntervalOrDefault());
                if (active.nextSpawnTick() == 0) {
                    // First sight: stagger the first cycle so structures discovered together
                    // do not all fire on the same tick.
                    active.scheduleNextSpawn(serverTick + 1 + level.getRandom().nextInt(baseInterval));
                    continue;
                }

                if (serverTick >= active.nextSpawnTick()) {
                    StructureSpawner.runPeriodic(level, active);
                    active.scheduleNextSpawn(serverTick + nextInterval(level, baseInterval));
                }
            }
        }
    }

    private static void applyPendingResets(MinecraftServer server) {
        if (pendingFullReset) {
            pendingFullReset = false;
            pendingIndexReset = false;
            StructureIndex.clearAll();
            reseed(server);
            return;
        }
        if (pendingIndexReset) {
            pendingIndexReset = false;
            for (ServerLevel level : server.getAllLevels()) {
                StructureIndex.get(level).resetResolved();
            }
            reseed(server);
        }
    }

    /** After a full clear there is nothing queued, so re-seed from where players are. */
    private static void reseed(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            level.players().forEach(
                    com.otectus.dangerousstructures.spawn.StructureDiscovery::seedAround);
        }
    }

    private static int nextInterval(ServerLevel level, int configuredBaseInterval) {
        Difficulty difficulty = level.getDifficulty();
        int interval = SpawnMath.effectiveInterval(
                configuredBaseInterval,
                StructureSpawner.intervalMultiplier(difficulty),
                level.isNight(),
                DSConfig.nightSpawnMultiplier.get());

        if (DSConfig.randomizeInterval.get()) {
            interval = SpawnMath.applyJitter(interval, level.getRandom());
        }
        return interval;
    }
}
