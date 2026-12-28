package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.DangerousStructures;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Shared entity-tag constants.
 *
 * <p>The scoreboard tag string values are deliberately frozen: mobs spawned by earlier
 * versions carry them in their saved NBT, and changing the literals would orphan every
 * mob already in an existing world.
 */
public final class DSTags {

    private DSTags() {
    }

    /** Marks a mob created by this mod's own spawner (not the vanilla spawn path). */
    public static final String TAG_SPAWNED = "ds_periodic";

    /** Marks an elite mob. */
    public static final String TAG_ELITE = "ds_elite";

    /** Prefix for per-affix scoreboard tags, e.g. {@code ds_affix_blazing}. */
    public static final String AFFIX_PREFIX = "ds_affix_";

    /** Entity types this mod must never select for spawning. Datapack-overridable. */
    public static final TagKey<EntityType<?>> NEVER_SPAWN = TagKey.create(
            Registries.ENTITY_TYPE,
            new ResourceLocation(DangerousStructures.MOD_ID, "never_spawn"));

    /** Entity types that may spawn but must never be re-geared or buffed by this mod. */
    public static final TagKey<EntityType<?>> NEVER_ENHANCE = TagKey.create(
            Registries.ENTITY_TYPE,
            new ResourceLocation(DangerousStructures.MOD_ID, "never_enhance"));

    /**
     * Friendly or guardian entity types that happen to be registered under {@code MobCategory.MONSTER}
     * and must remain allowed to spawn inside protected villages (e.g. Lycanites Aegis). Datapack-overridable.
     */
    public static final TagKey<EntityType<?>> VILLAGE_GUARDIANS = TagKey.create(
            Registries.ENTITY_TYPE,
            new ResourceLocation(DangerousStructures.MOD_ID, "village_guardians"));

    /** Pack-level entity tag for village guardians exempt from village natural-spawn blocking. */
    public static final TagKey<EntityType<?>> ULTIMA_VILLAGE_GUARDIANS = TagKey.create(
            Registries.ENTITY_TYPE,
            new ResourceLocation("ultima", "village_guardians"));

    /**
     * Structures this mod must never make dangerous -- villages, towns, and anywhere else
     * players are meant to be safe. Datapack-overridable.
     */
    public static final TagKey<Structure> NEVER_DANGEROUS = TagKey.create(
            Registries.STRUCTURE,
            new ResourceLocation(DangerousStructures.MOD_ID, "never_dangerous"));

    /**
     * Structures that stay dangerous even when the village rules would otherwise protect them.
     *
     * <p>Exists because plenty of deliberately hostile content is village-named: bandit
     * villages, occupied villages, ruined villages. This is the escape hatch for those.
     */
    public static final TagKey<Structure> ALWAYS_DANGEROUS = TagKey.create(
            Registries.STRUCTURE,
            new ResourceLocation(DangerousStructures.MOD_ID, "always_dangerous"));

    public static boolean isModSpawned(Entity entity) {
        return entity.getTags().contains(TAG_SPAWNED);
    }

    public static boolean isElite(Entity entity) {
        return entity.getTags().contains(TAG_ELITE);
    }
}
