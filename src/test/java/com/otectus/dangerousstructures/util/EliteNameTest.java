package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.config.DSEnums.EliteNameMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EliteNameTest {

    @Test
    void noneModeProducesNoName() {
        assertNull(MobEnhancer.composeEliteName(
                EliteNameMode.NONE, "Elite", List.of("Blazing"), "Zombie"));
    }

    @Test
    void prefixModeIgnoresAffixes() {
        assertEquals("Elite Zombie", MobEnhancer.composeEliteName(
                EliteNameMode.PREFIX, "Elite", List.of("Blazing", "Swift"), "Zombie"));
    }

    @Test
    void affixModeIgnoresPrefix() {
        assertEquals("Blazing Swift Zombie", MobEnhancer.composeEliteName(
                EliteNameMode.AFFIX, "Elite", List.of("Blazing", "Swift"), "Zombie"));
    }

    @Test
    void combinedModeUsesBoth() {
        assertEquals("Elite Blazing Zombie", MobEnhancer.composeEliteName(
                EliteNameMode.AFFIX_AND_PREFIX, "Elite", List.of("Blazing"), "Zombie"));
    }

    @Test
    void emptyPrefixFallsBackToJustAffixes() {
        assertEquals("Blazing Zombie", MobEnhancer.composeEliteName(
                EliteNameMode.AFFIX_AND_PREFIX, "", List.of("Blazing"), "Zombie"));
    }

    @Test
    void prefixModeWithEmptyPrefixProducesNoName() {
        // Nothing to say, so leave the mob unnamed rather than naming it after itself.
        assertNull(MobEnhancer.composeEliteName(
                EliteNameMode.PREFIX, "", List.of("Blazing"), "Zombie"));
    }

    @Test
    void affixModeWithNoAffixesProducesNoName() {
        assertNull(MobEnhancer.composeEliteName(
                EliteNameMode.AFFIX, "Elite", List.of(), "Zombie"));
    }

    @Test
    void nullAffixListIsTolerated() {
        assertEquals("Elite Zombie", MobEnhancer.composeEliteName(
                EliteNameMode.AFFIX_AND_PREFIX, "Elite", null, "Zombie"));
    }
}
