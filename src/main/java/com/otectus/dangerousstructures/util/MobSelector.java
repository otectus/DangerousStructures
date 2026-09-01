package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.compat.BossGuard;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import com.otectus.dangerousstructures.profile.StructureProfile.MobEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chooses what to spawn.
 *
 * <p>The selection order deliberately prefers a structure's own declared mob list. That list
 * is how vanilla makes nether fortresses spawn blazes and wither skeletons, and nearly every
 * structure mod declares one too. v1.1.1 ignored it entirely and picked from the biome, so a
 * fortress spawned whatever the surrounding nether biome offered and every modded dungeon
 * lost the mobs its author intended.
 */
public final class MobSelector {

    private MobSelector() {
    }

    private static volatile List<EntityType<?>> cachedSpawnableMobs = null;

    public static void invalidateCache() {
        cachedSpawnableMobs = null;
        BossGuard.clearCache();
    }

    /**
     * Pick a mob for a position inside a structure.
     *
     * <p>Order of preference: a datapack profile pool, then the structure's own declared list,
     * then the biome, then the global hostile pool.
     *
     * @return null when nothing eligible could be found
     */
    public static MobSpawnSettings.SpawnerData pickForStructure(
            ServerLevel level, Structure structure, StructureStart start,
            BlockPos pos, RandomSource random, ResolvedProfile profile) {

        if (profile != null && profile.hasMobPool()) {
            MobSpawnSettings.SpawnerData fromProfile = pickFromProfile(profile, random);
            if (fromProfile != null) return fromProfile;
        }

        if (DSConfig.useStructureSpawnOverrides.get() && structure != null) {
            MobSpawnSettings.SpawnerData fromStructure =
                    pickFromStructureOverrides(level, structure, start, pos, random);
            if (fromStructure != null) return fromStructure;
        }

        if (DSConfig.dimensionSpecificMobs.get()) {
            MobSpawnSettings.SpawnerData fromBiome = pickBiomeSpecific(level, pos, random);
            if (fromBiome != null) return fromBiome;
        }

        EntityType<?> type = pickRandomHostileMob(random);
        if (type == null) return null;
        // Mirrors the 1..2 pack fallback used when no weighted data is available.
        return new MobSpawnSettings.SpawnerData(type, 1, 1, 2);
    }

    /**
     * A profile-declared pool. Entries naming an entity that is not installed are skipped,
     * so a shared datapack can cover several modpacks.
     */
    private static MobSpawnSettings.SpawnerData pickFromProfile(
            ResolvedProfile profile, RandomSource random) {
        List<MobSpawnSettings.SpawnerData> eligible = new ArrayList<>();
        for (MobEntry entry : profile.mobs()) {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(entry.entity());
            if (type == null || !BossGuard.isSelectable(type)) continue;
            eligible.add(new MobSpawnSettings.SpawnerData(
                    type,
                    Math.max(1, entry.weight()),
                    Math.max(1, entry.minCount()),
                    Math.max(Math.max(1, entry.minCount()), entry.maxCount())));
        }
        return weightedPick(eligible, random);
    }

    /**
     * Read the structure's own spawn list.
     *
     * <p>Uses {@code getModifiedStructureSettings()} so Forge structure modifiers and
     * datapacks that adjust a structure are respected; the raw {@code spawnOverrides()} field
     * read bypasses them. The fallback matters because the modified view throws if it is read
     * before modifiers have been applied.
     */
    private static MobSpawnSettings.SpawnerData pickFromStructureOverrides(
            ServerLevel level, Structure structure, StructureStart start,
            BlockPos pos, RandomSource random) {

        Map<MobCategory, StructureSpawnOverride> overrides;
        try {
            overrides = structure.getModifiedStructureSettings().spawnOverrides();
        } catch (Exception e) {
            overrides = structure.spawnOverrides();
        }

        StructureSpawnOverride override = overrides.get(MobCategory.MONSTER);
        if (override == null) return null;

        // A PIECE-scoped override only applies inside an actual structure piece, not
        // anywhere in the bounding box.
        if (override.boundingBox() == StructureSpawnOverride.BoundingBoxType.PIECE
                && start != null
                && !level.structureManager().structureHasPieceAt(pos, start)) {
            return null;
        }

        return weightedPick(filterEligible(override.spawns().unwrap()), random);
    }

    /** Pick from the biome's monster spawn list. */
    public static MobSpawnSettings.SpawnerData pickBiomeSpecific(
            ServerLevel level, BlockPos pos, RandomSource random) {
        List<MobSpawnSettings.SpawnerData> spawners = level.getBiome(pos).value()
                .getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        if (spawners.isEmpty()) return null;
        return weightedPick(filterEligible(spawners), random);
    }

    private static List<MobSpawnSettings.SpawnerData> filterEligible(
            List<MobSpawnSettings.SpawnerData> source) {
        List<MobSpawnSettings.SpawnerData> eligible = new ArrayList<>(source.size());
        for (MobSpawnSettings.SpawnerData data : source) {
            // Filtering here rather than at spawn time matters: a structure whose list is
            // mostly blacklisted would otherwise burn every position attempt.
            if (BossGuard.isSelectable(data.type)) {
                eligible.add(data);
            }
        }
        return eligible;
    }

    private static MobSpawnSettings.SpawnerData weightedPick(
            List<MobSpawnSettings.SpawnerData> eligible, RandomSource random) {
        if (eligible.isEmpty()) return null;

        if (!DSConfig.useVanillaSpawnWeights.get()) {
            return eligible.get(random.nextInt(eligible.size()));
        }

        int totalWeight = 0;
        for (MobSpawnSettings.SpawnerData data : eligible) {
            totalWeight += data.getWeight().asInt();
        }
        if (totalWeight <= 0) {
            return eligible.get(random.nextInt(eligible.size()));
        }

        int roll = random.nextInt(totalWeight);
        for (MobSpawnSettings.SpawnerData data : eligible) {
            roll -= data.getWeight().asInt();
            if (roll < 0) return data;
        }
        return eligible.get(eligible.size() - 1);
    }

    public static EntityType<?> pickRandomHostileMob(RandomSource random) {
        List<EntityType<?>> mobs = getSpawnableMobs();
        if (mobs.isEmpty()) return null;
        return mobs.get(random.nextInt(mobs.size()));
    }

    /**
     * The global hostile pool, used only when no structure or biome list applies.
     *
     * <p>Filtered through {@link BossGuard}, which is what keeps modded bosses registered as
     * ordinary monsters out of it.
     */
    private static List<EntityType<?>> getSpawnableMobs() {
        List<EntityType<?>> cached = cachedSpawnableMobs;
        if (cached != null) return cached;

        Set<ResourceLocation> whitelist = DSConfig.getMobWhitelist();
        List<EntityType<?>> list = new ArrayList<>();

        if (!whitelist.isEmpty()) {
            for (ResourceLocation rl : whitelist) {
                EntityType<?> et = ForgeRegistries.ENTITY_TYPES.getValue(rl);
                if (et != null && BossGuard.isSelectable(et)) list.add(et);
            }
        } else {
            for (EntityType<?> et : ForgeRegistries.ENTITY_TYPES.getValues()) {
                if (BossGuard.isSelectable(et)) list.add(et);
            }
        }

        List<EntityType<?>> result = List.copyOf(list);
        cachedSpawnableMobs = result;
        return result;
    }
}
