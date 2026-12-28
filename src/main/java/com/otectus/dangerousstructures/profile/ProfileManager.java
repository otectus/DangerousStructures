package com.otectus.dangerousstructures.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.profile.StructureProfile.MobEntry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads and resolves datapack structure profiles.
 *
 * <p>Profiles live at {@code data/<namespace>/dangerousstructures/profiles/*.json}, which is
 * the shape both Paxi and Moonlight global datapacks already serve, so a pack author can tune
 * per-structure behaviour without touching the config or writing any Java.
 */
public class ProfileManager extends SimpleJsonResourceReloadListener {

    public static final String DIRECTORY = "dangerousstructures/profiles";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private static volatile Map<ResourceLocation, StructureProfile> profiles = Map.of();

    /** Cache of merge results, keyed by structure id. Cleared whenever profiles change. */
    private static final Map<ResourceLocation, ResolvedProfile> RESOLVED = new ConcurrentHashMap<>();

    public ProfileManager() {
        super(GSON, DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> loaded, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, StructureProfile> parsed = new HashMap<>();

        for (Map.Entry<ResourceLocation, JsonElement> entry : loaded.entrySet()) {
            // Log and skip malformed entries rather than failing the whole datapack reload.
            StructureProfile.CODEC.parse(JsonOps.INSTANCE, entry.getValue())
                    .resultOrPartial(error -> DangerousStructures.LOGGER.error(
                            "[DangerousStructures] Skipping structure profile {}: {}",
                            entry.getKey(), error))
                    .ifPresent(profile -> {
                        if (!profile.hasAnyMatcher()) {
                            DangerousStructures.LOGGER.warn(
                                    "[DangerousStructures] Structure profile {} matches nothing "
                                            + "(no 'structures' or 'structure_tags'), ignoring",
                                    entry.getKey());
                            return;
                        }
                        for (String problem : profile.validate()) {
                            DangerousStructures.LOGGER.warn(
                                    "[DangerousStructures] Structure profile {}: {}",
                                    entry.getKey(), problem);
                        }
                        parsed.put(entry.getKey(), profile);
                    });
        }

        profiles = Map.copyOf(parsed);
        RESOLVED.clear();
        com.otectus.dangerousstructures.spawn.DangerousStructureRegistry.invalidate();

        if (!parsed.isEmpty()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Loaded {} structure profile(s)",
                    parsed.size());
        }
    }

    public static void invalidate() {
        RESOLVED.clear();
    }

    public static int profileCount() {
        return profiles.size();
    }

    public static Map<ResourceLocation, StructureProfile> allProfiles() {
        return profiles;
    }

    /**
     * Merge every profile matching this structure, highest priority first.
     *
     * <p>First value wins per field, so a high-priority profile can override a broad
     * tag-scoped one without having to restate everything.
     */
    public static ResolvedProfile resolve(Registry<Structure> registry, Structure structure,
                                          ResourceLocation structureId) {
        if (profiles.isEmpty()) return ResolvedProfile.EMPTY;

        ResolvedProfile cached = RESOLVED.get(structureId);
        if (cached != null) return cached;

        List<Map.Entry<ResourceLocation, StructureProfile>> matches = new ArrayList<>();
        for (Map.Entry<ResourceLocation, StructureProfile> entry : profiles.entrySet()) {
            if (matches(registry, structure, structureId, entry.getValue())) {
                matches.add(entry);
            }
        }

        ResolvedProfile result;
        if (matches.isEmpty()) {
            result = ResolvedProfile.EMPTY;
        } else {
            // Highest priority first; ties broken by profile id so the result is deterministic
            // regardless of datapack iteration order.
            matches.sort(Comparator
                    .comparingInt((Map.Entry<ResourceLocation, StructureProfile> e) -> e.getValue().priority())
                    .reversed()
                    .thenComparing(Map.Entry::getKey));
            result = merge(matches);
        }

        RESOLVED.put(structureId, result);
        return result;
    }

    private static boolean matches(Registry<Structure> registry, Structure structure,
                                   ResourceLocation structureId, StructureProfile profile) {
        if (profile.matchesStructure(structureId)) return true;
        if (profile.structureTags().isEmpty()) return false;

        Optional<Holder<Structure>> holder = registry.getResourceKey(structure)
                .map(registry::getHolderOrThrow);
        if (holder.isEmpty()) return false;

        for (ResourceLocation tagId : profile.structureTags()) {
            if (holder.get().is(TagKey.create(Registries.STRUCTURE, tagId))) return true;
        }
        return false;
    }

    private static ResolvedProfile merge(List<Map.Entry<ResourceLocation, StructureProfile>> ordered) {
        Optional<Boolean> enabled = Optional.empty();
        Optional<Integer> spawnCap = Optional.empty();
        Optional<Integer> spawnInterval = Optional.empty();
        Optional<Integer> maxPackSize = Optional.empty();
        Optional<Double> eliteChance = Optional.empty();
        Optional<com.otectus.dangerousstructures.config.DSEnums.OpenAirMode> openAir = Optional.empty();
        Optional<Integer> initialMin = Optional.empty();
        Optional<Integer> initialMax = Optional.empty();
        List<MobEntry> mobs = List.of();
        List<ResourceLocation> sources = new ArrayList<>();

        for (Map.Entry<ResourceLocation, StructureProfile> entry : ordered) {
            StructureProfile p = entry.getValue();
            sources.add(entry.getKey());

            if (enabled.isEmpty()) enabled = p.enabled();
            if (spawnCap.isEmpty()) spawnCap = p.spawnCap();
            if (spawnInterval.isEmpty()) spawnInterval = p.spawnInterval();
            if (maxPackSize.isEmpty()) maxPackSize = p.maxPackSize();
            if (eliteChance.isEmpty()) eliteChance = p.eliteChance();
            if (openAir.isEmpty()) openAir = p.openAirMode();
            if (initialMin.isEmpty()) initialMin = p.initialPopulationMin();
            if (initialMax.isEmpty()) initialMax = p.initialPopulationMax();
            if (mobs.isEmpty() && !p.mobs().isEmpty()) mobs = p.mobs();
        }

        return new ResolvedProfile(enabled, spawnCap, spawnInterval, maxPackSize, eliteChance,
                openAir, initialMin, initialMax, mobs, List.copyOf(sources));
    }

    /** Ordered view of which profiles matched, for {@code /ds profile}. */
    public static Map<ResourceLocation, StructureProfile> matchingProfiles(
            Registry<Structure> registry, Structure structure, ResourceLocation structureId) {
        Map<ResourceLocation, StructureProfile> found = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, StructureProfile> entry : profiles.entrySet()) {
            if (matches(registry, structure, structureId, entry.getValue())) {
                found.put(entry.getKey(), entry.getValue());
            }
        }
        return found;
    }
}
