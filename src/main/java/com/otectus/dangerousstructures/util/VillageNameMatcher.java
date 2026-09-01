package com.otectus.dangerousstructures.util;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * Name-based identification of village and town structures.
 *
 * <p>Most town and village mods tag nothing, so the {@code minecraft:village} tag alone misses
 * them. This is the fallback that catches the rest.
 *
 * <p>Deliberately kept free of any registry or tag reference. Touching
 * {@code net.minecraft.core.registries.Registries} pulls in {@code BuiltInRegistries}, which
 * throws "Not bootstrapped" outside a running game -- and this is exactly the logic that most
 * needs to be unit-tested.
 */
public final class VillageNameMatcher {

    private VillageNameMatcher() {
    }

    /**
     * Whether a structure id looks like a village or town.
     *
     * <p>Matches the structure <em>path</em> only, never the namespace. Matching the namespace
     * would protect every structure from a mod called something like "towns_and_towers",
     * including its pillager outposts -- which are exactly the content that should stay
     * dangerous.
     *
     * <p>Separators are stripped before comparison, so {@code homesteads:forest_home_steads}
     * still matches the keyword {@code homestead}.
     */
    public static boolean matches(ResourceLocation structureId, Set<String> keywords) {
        if (keywords.isEmpty()) return false;

        String path = normalise(structureId.getPath());
        if (path.isEmpty()) return false;

        for (String keyword : keywords) {
            String needle = normalise(keyword);
            if (!needle.isEmpty() && path.contains(needle)) return true;
        }
        return false;
    }

    private static String normalise(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '_' || c == '-' || c == '/' || c == ' ') continue;
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
