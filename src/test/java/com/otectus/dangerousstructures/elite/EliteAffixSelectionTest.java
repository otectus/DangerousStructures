package com.otectus.dangerousstructures.elite;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EliteAffixSelectionTest {

    @Test
    void selectReturnsRequestedCount() {
        RandomSource random = RandomSource.create(42L);
        List<EliteAffix> chosen = EliteAffix.select(3, Set.of(), random);
        assertEquals(3, chosen.size());
    }

    @Test
    void selectNeverRepeatsAnAffix() {
        RandomSource random = RandomSource.create(7L);
        for (int trial = 0; trial < 500; trial++) {
            List<EliteAffix> chosen = EliteAffix.select(4, Set.of(), random);
            assertEquals(new HashSet<>(chosen).size(), chosen.size(),
                    "affixes must be selected without replacement");
        }
    }

    @Test
    void selectIsClampedToThePoolSize() {
        RandomSource random = RandomSource.create(11L);
        List<EliteAffix> chosen = EliteAffix.select(999, Set.of(), random);
        assertEquals(EliteAffix.values().length, chosen.size());
    }

    @Test
    void blacklistedAffixesAreNeverSelected() {
        Set<ResourceLocation> blacklist = Set.of(
                EliteAffix.VOLATILE.id(), EliteAffix.WITHERING.id());
        RandomSource random = RandomSource.create(3L);

        for (int trial = 0; trial < 500; trial++) {
            List<EliteAffix> chosen = EliteAffix.select(5, blacklist, random);
            assertFalse(chosen.contains(EliteAffix.VOLATILE));
            assertFalse(chosen.contains(EliteAffix.WITHERING));
        }
    }

    @Test
    void selectingZeroReturnsNothing() {
        assertTrue(EliteAffix.select(0, Set.of(), RandomSource.create(1L)).isEmpty());
    }

    @Test
    void higherWeightedAffixesAppearMoreOften() {
        // VIGOROUS has weight 10, VOLATILE has weight 3.
        RandomSource random = RandomSource.create(99L);
        int vigorous = 0;
        int volatileCount = 0;
        int trials = 20000;

        for (int i = 0; i < trials; i++) {
            List<EliteAffix> chosen = EliteAffix.select(1, Set.of(), random);
            if (chosen.get(0) == EliteAffix.VIGOROUS) vigorous++;
            if (chosen.get(0) == EliteAffix.VOLATILE) volatileCount++;
        }

        assertTrue(vigorous > volatileCount * 2,
                "weight 10 should clearly beat weight 3, got " + vigorous + " vs " + volatileCount);
    }

    @Test
    void everyAffixHasADistinctIdAndTag() {
        Set<ResourceLocation> ids = new HashSet<>();
        Set<String> tags = new HashSet<>();
        for (EliteAffix affix : EliteAffix.values()) {
            assertTrue(ids.add(affix.id()), "duplicate affix id " + affix.id());
            assertTrue(tags.add(affix.scoreboardTag()), "duplicate tag " + affix.scoreboardTag());
            assertTrue(affix.weight() > 0, affix + " needs a positive weight");
            assertFalse(affix.displayName().isBlank(), affix + " needs a display name");
        }
    }

    @Test
    void byPathRoundTripsEveryAffix() {
        for (EliteAffix affix : EliteAffix.values()) {
            assertEquals(affix, EliteAffix.byPath(affix.id().getPath()));
        }
    }
}
