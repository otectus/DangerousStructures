package com.otectus.dangerousstructures.compat;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.util.DSTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Keeps bosses and mini-bosses out of the spawn pool.
 *
 * <p>Selecting from every {@code MobCategory.MONSTER} entity type is safe in vanilla, where
 * the only offenders are the ender dragon and the wither. In a pack with a dozen boss mods it
 * is not: Cataclysm, Bosses of Mass Destruction and others all register boss entities as
 * ordinary monsters.
 *
 * <p>Three independent layers, because no single one suffices: a datapack-editable tag for
 * known offenders, a health threshold for unknown ones, and {@code canSummon} for entities
 * that cannot be spawned by command at all.
 */
public final class BossGuard {

    private BossGuard() {
    }

    /**
     * Types rejected by the health threshold, memoized so the cost is one wasted entity
     * construction per type per session rather than one per spawn attempt.
     */
    private static final Set<EntityType<?>> REJECTED =
            Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

    public static void clearCache() {
        REJECTED.clear();
    }

    /**
     * Cheap checks, safe to run during selection before any entity is constructed.
     *
     * <p>Applying these at selection time rather than at spawn time matters: a structure whose
     * biome list is mostly blacklisted would otherwise burn every position attempt.
     */
    public static boolean isSelectable(EntityType<?> type) {
        if (type.getCategory() != MobCategory.MONSTER) return false;
        if (!type.canSummon()) return false;
        if (REJECTED.contains(type)) return false;
        if (type.is(DSTags.NEVER_SPAWN)) return false;
        return DSConfig.isEntityAllowed(type);
    }

    /**
     * Health check. Only possible once the entity exists, because attribute suppliers are not
     * exposed on {@link EntityType}. A rejection here is remembered for the session.
     */
    public static boolean isHealthAcceptable(Mob mob) {
        double limit = DSConfig.maxSpawnableMaxHealth.get();
        if (limit <= 0) return true;

        if (mob.getAttributeBaseValue(Attributes.MAX_HEALTH) > limit) {
            REJECTED.add(mob.getType());
            return false;
        }
        return true;
    }

    /** Whether this mob may be given armor, elite status or affixes. */
    public static boolean mayEnhance(Mob mob) {
        return !mob.getType().is(DSTags.NEVER_ENHANCE);
    }
}
