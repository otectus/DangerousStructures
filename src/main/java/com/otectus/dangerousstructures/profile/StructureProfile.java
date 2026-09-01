package com.otectus.dangerousstructures.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * One datapack-defined tuning profile, loaded from
 * {@code data/<namespace>/dangerousstructures/profiles/*.json}.
 *
 * <p>Every tunable is {@link Optional} so that "absent" and "explicitly set" stay
 * distinguishable, which is what makes merging several matching profiles well-defined.
 *
 * <p>Matching is stored as {@link ResourceLocation}s rather than resolved {@code Structure}
 * objects: a profile must survive referring to a mod that is not installed, and the reload
 * listener runs at a point where registry contents are not guaranteed.
 *
 * <p>{@code open_air} is decoded as a raw string rather than directly as an enum. DFU's
 * {@code optionalFieldOf} swallows decode failures and yields an empty value, so a typo would
 * otherwise be silently ignored; keeping the string lets {@link #validate()} report it.
 */
public record StructureProfile(
        List<ResourceLocation> structures,
        List<ResourceLocation> structureTags,
        int priority,
        Optional<Boolean> enabled,
        Optional<Integer> spawnCap,
        Optional<Integer> spawnInterval,
        Optional<Integer> maxPackSize,
        Optional<Double> eliteChance,
        Optional<String> openAir,
        Optional<Integer> initialPopulationMin,
        Optional<Integer> initialPopulationMax,
        List<MobEntry> mobs) {

    /** A weighted mob entry in a profile's own spawn pool. */
    public record MobEntry(ResourceLocation entity, int weight, int minCount, int maxCount) {

        public static final Codec<MobEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(MobEntry::entity),
                Codec.INT.optionalFieldOf("weight", 1).forGetter(MobEntry::weight),
                Codec.INT.optionalFieldOf("min_count", 1).forGetter(MobEntry::minCount),
                Codec.INT.optionalFieldOf("max_count", 1).forGetter(MobEntry::maxCount)
        ).apply(instance, MobEntry::new));
    }

    public static final Codec<StructureProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("structures", List.of())
                    .forGetter(StructureProfile::structures),
            ResourceLocation.CODEC.listOf().optionalFieldOf("structure_tags", List.of())
                    .forGetter(StructureProfile::structureTags),
            Codec.INT.optionalFieldOf("priority", 0)
                    .forGetter(StructureProfile::priority),
            Codec.BOOL.optionalFieldOf("enabled")
                    .forGetter(StructureProfile::enabled),
            Codec.INT.optionalFieldOf("spawn_cap")
                    .forGetter(StructureProfile::spawnCap),
            Codec.INT.optionalFieldOf("spawn_interval")
                    .forGetter(StructureProfile::spawnInterval),
            Codec.INT.optionalFieldOf("max_pack_size")
                    .forGetter(StructureProfile::maxPackSize),
            Codec.DOUBLE.optionalFieldOf("elite_chance")
                    .forGetter(StructureProfile::eliteChance),
            Codec.STRING.optionalFieldOf("open_air")
                    .forGetter(StructureProfile::openAir),
            Codec.INT.optionalFieldOf("initial_population_min")
                    .forGetter(StructureProfile::initialPopulationMin),
            Codec.INT.optionalFieldOf("initial_population_max")
                    .forGetter(StructureProfile::initialPopulationMax),
            MobEntry.CODEC.listOf().optionalFieldOf("mobs", List.of())
                    .forGetter(StructureProfile::mobs)
    ).apply(instance, StructureProfile::new));

    /** The parsed {@code open_air} value, or empty if absent or unrecognised. */
    public Optional<OpenAirMode> openAirMode() {
        return openAir.flatMap(StructureProfile::parseOpenAir);
    }

    private static Optional<OpenAirMode> parseOpenAir(String raw) {
        try {
            return Optional.of(OpenAirMode.valueOf(raw.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Problems worth telling the pack author about.
     *
     * <p>None of these are fatal; the profile still loads with the offending value ignored.
     */
    public List<String> validate() {
        List<String> problems = new ArrayList<>();

        openAir.ifPresent(raw -> {
            if (parseOpenAir(raw).isEmpty()) {
                problems.add("unknown open_air value '" + raw
                        + "' (expected NEVER, NIGHT_ONLY or ALWAYS); falling back to config");
            }
        });

        spawnCap.ifPresent(v -> {
            if (v < 1) problems.add("spawn_cap must be at least 1, got " + v);
        });
        spawnInterval.ifPresent(v -> {
            if (v < 20) problems.add("spawn_interval must be at least 20 ticks, got " + v);
        });
        maxPackSize.ifPresent(v -> {
            if (v < 1) problems.add("max_pack_size must be at least 1, got " + v);
        });
        eliteChance.ifPresent(v -> {
            if (v < 0.0 || v > 1.0) problems.add("elite_chance must be between 0.0 and 1.0, got " + v);
        });

        if (initialPopulationMin.isPresent() && initialPopulationMax.isPresent()
                && initialPopulationMin.get() > initialPopulationMax.get()) {
            problems.add("initial_population_min is greater than initial_population_max; "
                    + "the values will be swapped");
        }

        for (MobEntry entry : mobs) {
            if (entry.weight() < 0) {
                problems.add("mob entry " + entry.entity() + " has a negative weight");
            }
            if (entry.minCount() > entry.maxCount()) {
                problems.add("mob entry " + entry.entity() + " has min_count greater than max_count");
            }
        }

        return problems;
    }

    /** Whether this profile says anything about the given structure. */
    public boolean matchesStructure(ResourceLocation structureId) {
        return structures.contains(structureId);
    }

    public boolean hasAnyMatcher() {
        return !structures.isEmpty() || !structureTags.isEmpty();
    }
}
