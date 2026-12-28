package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.util.MobSelector.OverrideStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MobSelectorPolicyTest {

    @Test
    void profilePoolTakesHighestPriority() {
        String picked = MobSelector.selectByPolicy(
                true, () -> "profile_mob",
                true, OverrideStatus.HIT, "override_mob",
                true, () -> "biome_mob",
                () -> "global_mob");
        assertEquals("profile_mob", picked);
    }

    @Test
    void explicitEmptyStructureOverrideStopsFallback() {
        String picked = MobSelector.selectByPolicy(
                false, () -> null,
                true, OverrideStatus.EXPLICIT_EMPTY, null,
                false, () -> "biome_mob",
                () -> "global_mob");
        assertNull(picked, "explicit empty spawn_overrides must not fall through to biome or global pools");
    }

    @Test
    void absentOverrideFallsBackToBiome() {
        String picked = MobSelector.selectByPolicy(
                false, () -> null,
                true, OverrideStatus.NO_OVERRIDE, null,
                true, () -> "biome_mob",
                () -> "global_mob");
        assertEquals("biome_mob", picked);
    }

    @Test
    void dimensionSpecificEmptyBiomeDoesNotLeakGlobalPool() {
        String picked = MobSelector.selectByPolicy(
                false, () -> null,
                true, OverrideStatus.NO_OVERRIDE, null,
                true, () -> null,
                () -> "global_mob");
        assertNull(picked, "dimensionSpecificMobs=true must return null instead of spilling global mobs into an empty biome");
    }

    @Test
    void nonDimensionSpecificEmptyBiomeUsesGlobalPool() {
        String picked = MobSelector.selectByPolicy(
                false, () -> null,
                false, OverrideStatus.NO_OVERRIDE, null,
                false, () -> null,
                () -> "global_mob");
        assertEquals("global_mob", picked);
    }
}
