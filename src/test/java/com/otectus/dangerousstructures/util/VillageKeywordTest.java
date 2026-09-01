package com.otectus.dangerousstructures.util;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The village-name heuristic decides whether a structure is a town players should be safe in.
 * Every case here was taken from the structures actually registered by a real 300-mod pack.
 */
class VillageKeywordTest {

    private static final Set<String> DEFAULTS =
            Set.of("village", "town", "hamlet", "homestead", "settlement");

    private static boolean matches(String id) {
        return VillageNameMatcher.matches(new ResourceLocation(id), DEFAULTS);
    }

    /**
     * The single most important case. Matching the namespace instead of the path would protect
     * every structure from a mod called "towns_and_towers" -- including its pillager outposts,
     * which are exactly the content that must stay dangerous.
     */
    @Test
    void namespaceIsNeverMatched() {
        assertFalse(matches("towns_and_towers:pillager_outpost_badlands"));
        assertFalse(matches("towns_and_towers:mimic_desert"));
        assertFalse(matches("themissingvillages:desert_pyramid"));
        assertTrue(matches("towns_and_towers:village_forest"),
                "an actual village from the same mod must still match");
    }

    @Test
    void matchesOrdinaryVillageNames() {
        assertTrue(matches("minecraft:village_plains"));
        assertTrue(matches("mmv:village_dark_forest"));
        assertTrue(matches("nova_structures:village_swamp"));
        assertTrue(matches("underground_villages:underground_village"));
        assertTrue(matches("seavil:undersea_village"));
    }

    @Test
    void separatorsAreIgnoredSoSplitWordsStillMatch() {
        // The Homesteads mod spells it "home_steads".
        assertTrue(matches("homesteads:forest_home_steads"));
        assertTrue(matches("homesteads:swamp_home_steads"));
    }

    @Test
    void nestedPathsMatch() {
        assertTrue(matches("themissingvillages:large/jungle_village"));
        assertTrue(matches("towns_and_towers:exclusives/village_piglin"));
    }

    @Test
    void villagerDerivedNamesMatch() {
        assertTrue(matches("end_villager_outpost:end_villager_outpost"),
                "villager contains village");
    }

    @Test
    void townAndHamletMatch() {
        assertTrue(matches("nova_structures:hamlet"));
        assertTrue(matches("somemod:coastal_town"));
    }

    /**
     * "city" is deliberately absent from the default keywords. Ancient cities and end cities are
     * prime dungeon content and must never be mistaken for settlements.
     */
    @Test
    void citiesAreNotTreatedAsTowns() {
        assertFalse(matches("minecraft:ancient_city"));
        assertFalse(matches("minecraft:end_city"));
        assertFalse(matches("cataclysm:sunken_city"));
    }

    @Test
    void ordinaryDungeonsDoNotMatch() {
        assertFalse(matches("minecraft:fortress"));
        assertFalse(matches("minecraft:stronghold"));
        assertFalse(matches("minecraft:pillager_outpost"));
        assertFalse(matches("dungeons_arise:keep_kayra"));
        assertFalse(matches("underwater_village:dungeon"),
                "the path is what matters, and this one says dungeon");
    }

    @Test
    void emptyKeywordSetMatchesNothing() {
        assertFalse(VillageNameMatcher.matches(
                new ResourceLocation("minecraft:village_plains"), Set.of()));
    }

    @Test
    void blankKeywordsAreIgnoredRatherThanMatchingEverything() {
        assertFalse(VillageNameMatcher.matches(
                new ResourceLocation("minecraft:fortress"), Set.of("", "   ")));
    }

    @Test
    void matchingIsCaseInsensitive() {
        assertTrue(VillageNameMatcher.matches(
                new ResourceLocation("minecraft:village_plains"), Set.of("VILLAGE")));
    }
}
