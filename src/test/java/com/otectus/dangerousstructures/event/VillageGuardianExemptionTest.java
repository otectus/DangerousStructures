package com.otectus.dangerousstructures.event;

import com.otectus.dangerousstructures.util.DSTags;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillageGuardianExemptionTest {

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void lycanitesAegisIsExemptByRegistryKeyWithoutTags() {
        assertTrue(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("lycanitesmobs", "aegis"),
                tag -> false));
    }

    @Test
    void dangerousStructuresVillageGuardiansTagExemptsEntity() {
        assertTrue(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("custommod", "sentinel"),
                tag -> tag.equals(DSTags.VILLAGE_GUARDIANS)));
    }

    @Test
    void ultimaVillageGuardiansTagExemptsEntity() {
        assertTrue(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("custommod", "ward"),
                tag -> tag.equals(DSTags.ULTIMA_VILLAGE_GUARDIANS)));
    }

    @Test
    void ordinaryHostileMobsRemainBlockedInVillages() {
        assertFalse(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("minecraft", "zombie"),
                tag -> false));
        assertFalse(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("lycanitesmobs", "cinder"),
                tag -> false));
        assertFalse(SpawnEventHandler.isExemptVillageGuardian(null, tag -> false));
        assertFalse(SpawnEventHandler.isExemptVillageGuardian(
                new ResourceLocation("minecraft", "skeleton"), null));
    }

    @Test
    void guardianTagKeysUseExpectedResourceLocations() {
        assertEquals(new ResourceLocation("dangerousstructures", "village_guardians"),
                DSTags.VILLAGE_GUARDIANS.location());
        assertEquals(new ResourceLocation("ultima", "village_guardians"),
                DSTags.ULTIMA_VILLAGE_GUARDIANS.location());
    }
}
