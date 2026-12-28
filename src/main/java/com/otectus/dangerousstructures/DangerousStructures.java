package com.otectus.dangerousstructures;

import com.mojang.logging.LogUtils;
import com.otectus.dangerousstructures.command.DSCommand;
import com.otectus.dangerousstructures.compat.CompatReport;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.DimensionMode;
import com.otectus.dangerousstructures.event.TickSpawnHandler;
import com.otectus.dangerousstructures.profile.ProfileManager;
import com.otectus.dangerousstructures.util.StructureDetection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

@Mod(DangerousStructures.MOD_ID)
public class DangerousStructures {

    public static final String MOD_ID = "dangerousstructures";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DangerousStructures() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, DSConfig.SPEC);
    }

    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class ForgeEvents {

        @SubscribeEvent
        public static void onServerStopped(ServerStoppedEvent event) {
            TickSpawnHandler.onServerStopped();
            StructureDetection.onServerStopped();
            CompatReport.reset();
            LOGGER.info("[DangerousStructures] Server stopped, caches cleared");
        }

        @SubscribeEvent
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            if (event.getPlayer() != null) return;
            // Structure objects are rebuilt by a datapack reload, so cached identities are
            // stale. Everything indexed against them has to go, not just the filters.
            ProfileManager.invalidate();
            TickSpawnHandler.invalidateEverything();
            LOGGER.info("[DangerousStructures] Datapack reload detected, caches invalidated");
        }

        @SubscribeEvent
        public static void onAddReloadListeners(AddReloadListenerEvent event) {
            // Structure profiles are datapack content, so they reload with /reload.
            event.addListener(new ProfileManager());
        }

        @SubscribeEvent
        public static void onRegisterCommands(RegisterCommandsEvent event) {
            DSCommand.register(event.getDispatcher());
        }

        @SubscribeEvent
        public static void onServerStarted(ServerStartedEvent event) {
            CompatReport.detect();
            for (String note : CompatReport.notes()) {
                LOGGER.info("[DangerousStructures] {}", note);
            }
            for (String warning : runConfigValidation(event.getServer())) {
                LOGGER.warn("[DangerousStructures] {}", warning);
            }
        }
    }

    /**
     * Validate config against the live registries.
     *
     * <p>Shared by startup validation and {@code /ds validate}.
     */
    public static List<String> runConfigValidation(MinecraftServer server) {
        List<String> warnings = new ArrayList<>();
        var registryAccess = server.registryAccess();
        var structureRegistry = registryAccess.registryOrThrow(Registries.STRUCTURE);

        for (ResourceLocation rl : DSConfig.getStructureWhitelist()) {
            if (!structureRegistry.containsKey(rl)) {
                warnings.add("Unknown structure '" + rl + "' in structureWhitelist");
            }
        }
        for (ResourceLocation rl : DSConfig.getStructureBlacklist()) {
            if (!structureRegistry.containsKey(rl)) {
                warnings.add("Unknown structure '" + rl + "' in structureBlacklist");
            }
        }
        for (ResourceLocation rl : DSConfig.getMobWhitelist()) {
            if (!ForgeRegistries.ENTITY_TYPES.containsKey(rl)) {
                warnings.add("Unknown entity '" + rl + "' in mobWhitelist");
            }
        }
        for (ResourceLocation rl : DSConfig.getMobBlacklist()) {
            if (!ForgeRegistries.ENTITY_TYPES.containsKey(rl)) {
                warnings.add("Unknown entity '" + rl + "' in mobBlacklist");
            }
        }

        if (!DSConfig.autoDetectStructures.get()
                && DSConfig.getStructureWhitelist().isEmpty()
                && DSConfig.getStructureTagWhitelist().isEmpty()
                && com.otectus.dangerousstructures.api.DangerousStructuresAPI.getApiRegisteredStructures().isEmpty()) {
            warnings.add("autoDetectStructures is disabled and no structures are registered via config "
                    + "whitelists or API -- the mod will have no effect");
        }

        if (DSConfig.dimensionMode.get() == DimensionMode.ALLOWLIST
                && DSConfig.getAllowedDimensions().isEmpty()) {
            warnings.add("dimensionMode is ALLOWLIST but allowedDimensions is empty "
                    + "-- the mod will have no effect in any dimension");
        }

        if (DSConfig.eliteAffixesEnabled.get() && !DSConfig.eliteSpawnsEnabled.get()) {
            warnings.add("eliteSpawns.affixesEnabled has no effect while eliteSpawns.enabled is false");
        }

        if (DSConfig.persistentMobs.get()
                && DSConfig.initialPopulationEnabled.get()) {
            warnings.add("persistentMobs is enabled together with initial population: "
                    + "mobs will accumulate in every structure a player visits and never despawn. "
                    + "This is a common cause of entity bloat on long-running worlds.");
        }

        if (DSConfig.armorPiecesMin.get() > DSConfig.armorPiecesMax.get()) {
            warnings.add("armor.armorPiecesMin is greater than armorPiecesMax; the values will be swapped");
        }

        return warnings;
    }

    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ConfigEvents {

        @SubscribeEvent
        public static void onConfigLoad(ModConfigEvent.Loading event) {
            if (event.getConfig().getModId().equals(MOD_ID)) {
                DSConfig.refresh();
                TickSpawnHandler.invalidateCaches();
                LOGGER.info("[DangerousStructures] Config loaded");
            }
        }

        @SubscribeEvent
        public static void onConfigReload(ModConfigEvent.Reloading event) {
            if (event.getConfig().getModId().equals(MOD_ID)) {
                DSConfig.refresh();
                TickSpawnHandler.invalidateCaches();
                LOGGER.info("[DangerousStructures] Config reloaded");
            }
        }
    }
}
