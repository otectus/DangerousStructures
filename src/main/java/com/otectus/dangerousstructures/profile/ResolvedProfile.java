package com.otectus.dangerousstructures.profile;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import com.otectus.dangerousstructures.profile.StructureProfile.MobEntry;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * The result of merging every profile that matches one structure.
 *
 * <p>Values stay {@link Optional} rather than being baked against config at resolve time, so a
 * cached profile cannot go stale when the config is reloaded. The {@code ...OrDefault} accessors
 * are the single place where the config fallback happens.
 */
public record ResolvedProfile(
        Optional<Boolean> enabled,
        Optional<Integer> spawnCap,
        Optional<Integer> spawnInterval,
        Optional<Integer> maxPackSize,
        Optional<Double> eliteChance,
        Optional<OpenAirMode> openAir,
        Optional<Integer> initialPopulationMin,
        Optional<Integer> initialPopulationMax,
        List<MobEntry> mobs,
        List<ResourceLocation> sources) {

    /** No profile matched; every value falls through to config. */
    public static final ResolvedProfile EMPTY = new ResolvedProfile(
            Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
            List.of(), List.of());

    public boolean isEnabled() {
        return enabled.orElse(Boolean.TRUE);
    }

    public boolean hasMobPool() {
        return !mobs.isEmpty();
    }

    public int spawnCapOrDefault() {
        return spawnCap.orElseGet(DSConfig.periodicSpawnCap::get);
    }

    public int spawnIntervalOrDefault() {
        return spawnInterval.orElseGet(DSConfig.periodicSpawnInterval::get);
    }

    public int maxPackSizeOrDefault() {
        return maxPackSize.orElseGet(DSConfig.maxPackSize::get);
    }

    public double eliteChanceOrDefault() {
        return eliteChance.orElseGet(DSConfig.eliteSpawnChance::get);
    }

    public OpenAirMode openAirOrDefault() {
        return openAir.orElseGet(DSConfig.openAirSpawns::get);
    }

    public int initialPopulationMinOrDefault() {
        return initialPopulationMin.orElseGet(DSConfig.initialPopulationMin::get);
    }

    public int initialPopulationMaxOrDefault() {
        return initialPopulationMax.orElseGet(DSConfig.initialPopulationMax::get);
    }

    public boolean isEmpty() {
        return sources.isEmpty();
    }
}
