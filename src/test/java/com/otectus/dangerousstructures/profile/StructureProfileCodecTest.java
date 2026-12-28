package com.otectus.dangerousstructures.profile;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructureProfileCodecTest {

    private static DataResult<StructureProfile> parse(String json) {
        return StructureProfile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void parsesAFullProfile() {
        StructureProfile profile = parse("""
                {
                  "structures": ["minecraft:fortress"],
                  "priority": 10,
                  "enabled": true,
                  "spawn_cap": 12,
                  "spawn_interval": 160,
                  "max_pack_size": 5,
                  "elite_chance": 0.08,
                  "open_air": "NIGHT_ONLY",
                  "initial_population_min": 4,
                  "initial_population_max": 8,
                  "mobs": [
                    { "entity": "minecraft:blaze", "weight": 5, "min_count": 1, "max_count": 3 }
                  ]
                }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        assertEquals(1, profile.structures().size());
        assertEquals(new ResourceLocation("minecraft", "fortress"), profile.structures().get(0));
        assertEquals(10, profile.priority());
        assertEquals(Optional.of(12), profile.spawnCap());
        assertEquals(Optional.of(160), profile.spawnInterval());
        assertEquals(Optional.of(OpenAirMode.NIGHT_ONLY), profile.openAirMode());
        assertEquals(1, profile.mobs().size());
        assertEquals(5, profile.mobs().get(0).weight());
        assertEquals(3, profile.mobs().get(0).maxCount());
    }

    @Test
    void absentFieldsStayEmptySoTheyFallThroughToConfig() {
        StructureProfile profile = parse("""
                { "structures": ["minecraft:stronghold"] }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        assertTrue(profile.spawnCap().isEmpty());
        assertTrue(profile.spawnInterval().isEmpty());
        assertTrue(profile.eliteChance().isEmpty());
        assertTrue(profile.openAirMode().isEmpty());
        assertTrue(profile.mobs().isEmpty());
        assertEquals(0, profile.priority(), "priority defaults to 0");
    }

    @Test
    void tagMatchingParses() {
        StructureProfile profile = parse("""
                { "structure_tags": ["minecraft:village"], "open_air": "ALWAYS" }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        assertEquals(1, profile.structureTags().size());
        assertTrue(profile.structures().isEmpty());
        assertTrue(profile.hasAnyMatcher());
        assertEquals(Optional.of(OpenAirMode.ALWAYS), profile.openAirMode());
    }

    @Test
    void openAirValueIsCaseInsensitive() {
        StructureProfile profile = parse("""
                { "structures": ["minecraft:fortress"], "open_air": "night_only" }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });
        assertEquals(Optional.of(OpenAirMode.NIGHT_ONLY), profile.openAirMode());
    }

    /**
     * DFU's optionalFieldOf swallows decode failures, so decoding open_air straight to an enum
     * would make a typo vanish silently. The value is kept as a string and reported instead.
     */
    @Test
    void anUnknownOpenAirValueIsReportedRatherThanSilentlyIgnored() {
        StructureProfile profile = parse("""
                { "structures": ["minecraft:fortress"], "open_air": "SOMETIMES" }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        assertTrue(profile.openAirMode().isEmpty(), "an unusable value must not be applied");
        assertTrue(profile.validate().stream().anyMatch(p -> p.contains("SOMETIMES")),
                "the typo should be reported to the pack author, got " + profile.validate());
    }

    @Test
    void validateFlagsOutOfRangeValues() {
        StructureProfile profile = parse("""
                {
                  "structures": ["minecraft:fortress"],
                  "spawn_cap": 0,
                  "spawn_interval": 5,
                  "elite_chance": 1.5,
                  "initial_population_min": 9,
                  "initial_population_max": 2
                }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        List<String> problems = profile.validate();
        assertTrue(problems.stream().anyMatch(p -> p.contains("spawn_cap")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("spawn_interval")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("elite_chance")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("initial_population_min")),
                problems.toString());
        assertEquals(4, problems.size(), "one problem per bad field, got " + problems);
    }

    @Test
    void aValidProfileReportsNoProblems() {
        StructureProfile profile = parse("""
                { "structures": ["minecraft:fortress"], "spawn_cap": 12, "open_air": "ALWAYS" }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });
        assertTrue(profile.validate().isEmpty(), "got " + profile.validate());
    }

    @Test
    void aProfileWithNoMatcherIsDetectable() {
        StructureProfile profile = parse("{ \"spawn_cap\": 5 }").getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });
        assertFalse(profile.hasAnyMatcher(),
                "profiles that match nothing are rejected at load time");
    }

    @Test
    void mobEntryDefaultsAreSane() {
        StructureProfile profile = parse("""
                {
                  "structures": ["minecraft:fortress"],
                  "mobs": [ { "entity": "minecraft:blaze" } ]
                }
                """).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        StructureProfile.MobEntry entry = profile.mobs().get(0);
        assertEquals(1, entry.weight());
        assertEquals(1, entry.minCount());
        assertEquals(1, entry.maxCount());
    }

    @Test
    void roundTripsThroughEncodeAndDecode() {
        String json = """
                {
                  "structures": ["minecraft:fortress"],
                  "structure_tags": ["minecraft:village"],
                  "priority": 3,
                  "spawn_cap": 9,
                  "mobs": [ { "entity": "minecraft:blaze", "weight": 2, "min_count": 1, "max_count": 2 } ]
                }
                """;
        StructureProfile original = parse(json).getOrThrow(false, msg -> {
            throw new AssertionError(msg);
        });

        var encoded = StructureProfile.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .getOrThrow(false, msg -> {
                    throw new AssertionError(msg);
                });
        StructureProfile decoded = StructureProfile.CODEC.parse(JsonOps.INSTANCE, encoded)
                .getOrThrow(false, msg -> {
                    throw new AssertionError(msg);
                });

        assertEquals(original, decoded);
    }

    @Test
    void resolvedProfileHonorsEnabledAndIntervalOverrides() {
        ResolvedProfile profile = new ResolvedProfile(
                Optional.of(false),
                Optional.of(8),
                Optional.of(240),
                Optional.empty(),
                Optional.empty(),
                Optional.of(OpenAirMode.ALWAYS),
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(new ResourceLocation("pack", "custom")));

        assertFalse(profile.isEnabled());
        assertEquals(8, profile.spawnCapOrDefault());
        assertEquals(240, profile.spawnIntervalOrDefault());
        assertEquals(OpenAirMode.ALWAYS, profile.openAirOrDefault());
        assertTrue(ResolvedProfile.EMPTY.isEnabled());
    }
}
