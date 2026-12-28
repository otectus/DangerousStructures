package com.otectus.dangerousstructures.config;

import com.otectus.dangerousstructures.config.DSEnums.SpawnTypeMode;
import net.minecraft.world.entity.MobSpawnType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpawnTypeModeTest {

    @Test
    void mapsToExpectedVanillaSpawnTypes() {
        assertEquals(MobSpawnType.NATURAL, SpawnTypeMode.NATURAL.toMc());
        assertEquals(MobSpawnType.REINFORCEMENT, SpawnTypeMode.REINFORCEMENT.toMc());
    }
}
