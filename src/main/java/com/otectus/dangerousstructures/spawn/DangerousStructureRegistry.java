package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.api.DangerousStructuresAPI;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.profile.ProfileManager;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import com.otectus.dangerousstructures.util.DSTags;
import com.otectus.dangerousstructures.util.VillageNameMatcher;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The single source of truth for whether a structure is dangerous, protected, or neither.
 *
 * <p>v1.1.1 kept two independent caches of this answer -- one in {@code StructureDetection}
 * and one in {@code TickSpawnHandler} -- which is why registering a structure through the
 * public API updated only half the mod.
 */
public final class DangerousStructureRegistry {

    private DangerousStructureRegistry() {
    }

    private static final TagKey<Structure> VILLAGE_TAG =
            TagKey.create(Registries.STRUCTURE, new ResourceLocation("minecraft", "village"));

    /** Why a structure is not dangerous. Surfaced by {@code /ds why} and {@code /ds list}. */
    public enum Verdict {
        DANGEROUS,
        /** A village or town: players are meant to be safe here. */
        PROTECTED_VILLAGE,
        /** Excluded by the config blacklists. Not dangerous, but not actively protected. */
        EXCLUDED_BY_CONFIG,
        /** Not in the manual whitelist. */
        NOT_WHITELISTED,
        /** Explicitly disabled by a matching datapack structure profile. */
        EXCLUDED_BY_PROFILE
    }

    private static volatile Set<Structure> cachedDangerous = null;
    private static volatile List<Structure> cachedDangerousList = null;
    private static volatile Set<Structure> cachedProtected = null;

    public static void invalidate() {
        cachedDangerous = null;
        cachedDangerousList = null;
        cachedProtected = null;
    }

    /** Identity-set membership test. O(1), unlike the O(structures) loop it replaces. */
    public static boolean isDangerous(Registry<Structure> registry, Structure structure) {
        return resolveSet(registry).contains(structure);
    }

    /** Whether this structure is a village or town that must stay safe. */
    public static boolean isProtected(Registry<Structure> registry, Structure structure) {
        return resolveProtectedSet(registry).contains(structure);
    }

    public static List<Structure> resolveList(Registry<Structure> registry) {
        resolveSet(registry);
        return cachedDangerousList;
    }

    public static Set<Structure> resolveSet(Registry<Structure> registry) {
        Set<Structure> cached = cachedDangerous;
        if (cached != null) return cached;
        rebuild(registry);
        return cachedDangerous;
    }

    /**
     * Structures the village rules protect.
     *
     * <p>Deliberately narrower than "not dangerous": a structure removed through
     * {@code structureBlacklist} is simply left alone, whereas a village is somewhere the mod
     * will actively keep monsters out of when asked to.
     */
    public static Set<Structure> resolveProtectedSet(Registry<Structure> registry) {
        Set<Structure> cached = cachedProtected;
        if (cached != null) return cached;
        rebuild(registry);
        return cachedProtected;
    }

    private static synchronized void rebuild(Registry<Structure> registry) {
        if (cachedDangerous != null && cachedProtected != null) return;

        Set<Structure> dangerous = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Structure> protectedStructures = Collections.newSetFromMap(new IdentityHashMap<>());

        for (var entry : registry.entrySet()) {
            Structure structure = entry.getValue();
            Verdict verdict = classify(registry, structure);
            if (verdict == Verdict.DANGEROUS) {
                dangerous.add(structure);
            } else if (verdict == Verdict.PROTECTED_VILLAGE) {
                protectedStructures.add(structure);
            }
        }

        cachedProtected = protectedStructures;
        cachedDangerous = dangerous;
        cachedDangerousList = List.copyOf(dangerous);
    }

    /**
     * Decide what a structure is.
     *
     * <p>Precedence, highest first:
     * <ol>
     *   <li>config {@code structureBlacklist} / {@code structureTagBlacklist}</li>
     *   <li>{@code #dangerousstructures:always_dangerous} -- the escape hatch for deliberately
     *       hostile village-named content such as bandit villages</li>
     *   <li>{@code #dangerousstructures:never_dangerous}</li>
     *   <li>{@code #minecraft:village}</li>
     *   <li>the village-name heuristic</li>
     *   <li>manual-mode whitelist membership</li>
     * </ol>
     */
    public static Verdict classify(Registry<Structure> registry, Structure structure) {
        var keyOpt = registry.getResourceKey(structure);
        if (keyOpt.isEmpty()) return Verdict.EXCLUDED_BY_CONFIG;

        ResourceLocation structureId = keyOpt.get().location();
        Holder<Structure> holder = registry.getHolderOrThrow(keyOpt.get());

        if (DSConfig.getStructureBlacklist().contains(structureId)) {
            return Verdict.EXCLUDED_BY_CONFIG;
        }
        for (ResourceLocation tagId : DSConfig.getStructureTagBlacklist()) {
            if (holder.is(TagKey.create(Registries.STRUCTURE, tagId))) {
                return Verdict.EXCLUDED_BY_CONFIG;
            }
        }

        boolean forcedDangerous = holder.is(DSTags.ALWAYS_DANGEROUS);

        if (!forcedDangerous && !DSConfig.includeVillages.get() && isVillageLike(holder, structureId)) {
            return Verdict.PROTECTED_VILLAGE;
        }

        if (!DSConfig.autoDetectStructures.get() && !isWhitelisted(registry, holder, structureId)) {
            return Verdict.NOT_WHITELISTED;
        }

        ResolvedProfile profile = ProfileManager.resolve(registry, structure, structureId);
        if (!profile.isEnabled()) {
            return Verdict.EXCLUDED_BY_PROFILE;
        }

        return Verdict.DANGEROUS;
    }

    private static boolean isVillageLike(Holder<Structure> holder, ResourceLocation structureId) {
        if (holder.is(DSTags.NEVER_DANGEROUS)) return true;
        if (holder.is(VILLAGE_TAG)) return true;
        return DSConfig.excludeVillageLikeStructures.get()
                && VillageNameMatcher.matches(structureId, DSConfig.getVillageKeywords());
    }

    private static boolean isWhitelisted(Registry<Structure> registry, Holder<Structure> holder,
                                         ResourceLocation structureId) {
        if (DSConfig.getStructureWhitelist().contains(structureId)) return true;
        if (DangerousStructuresAPI.getApiRegisteredStructures().contains(structureId)) return true;
        for (ResourceLocation tagId : DSConfig.getStructureTagWhitelist()) {
            if (holder.is(TagKey.create(Registries.STRUCTURE, tagId))) return true;
        }
        return false;
    }

    /** Kept for the commands, which report why a structure is or is not dangerous. */
    public static boolean isExcluded(Registry<Structure> registry, Structure structure) {
        return classify(registry, structure) != Verdict.DANGEROUS;
    }
}
