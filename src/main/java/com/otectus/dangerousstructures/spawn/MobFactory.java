package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.compat.BossGuard;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.util.DSTags;
import com.otectus.dangerousstructures.util.MobEnhancer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;

/**
 * The single create-place-enhance-spawn path.
 *
 * <p>Before 1.2.0 this whole sequence was copy-pasted between the periodic spawner and the
 * initial-population spawner. The two copies had already drifted apart, which is how pack
 * members ended up able to spawn on rooftops that the pack leader was rejected from.
 */
public final class MobFactory {

    private MobFactory() {
    }

    /**
     * Create, validate, enhance and add a mob.
     *
     * @return the spawned mob, or null if anything rejected it
     */
    @Nullable
    public static Mob spawn(ServerLevel level, EntityType<?> type, BlockPos pos,
                            RandomSource random, double eliteChance) {
        // Placement type first: it is the cheapest check and rejects water mobs on dry land
        // before an entity is ever constructed.
        if (!SpawnValidator.isPositionOk(level, type, pos, random)) {
            return null;
        }

        Entity entity = type.create(level);
        if (entity == null) return null;

        if (!(entity instanceof Mob mob)) {
            entity.discard();
            return null;
        }

        mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                random.nextFloat() * 360.0F, 0.0F);

        // Health-based boss rejection needs a constructed entity, since attribute suppliers
        // are not reachable from EntityType.
        if (!BossGuard.isHealthAcceptable(mob)) {
            SpawnStats.bossReject();
            mob.discard();
            return null;
        }

        if (!SpawnValidator.fitsAt(level, mob)) {
            mob.discard();
            return null;
        }

        // Marks this as ours so the vanilla-spawn event handler does not enhance it twice.
        mob.addTag(DSTags.TAG_SPAWNED);

        // Forge calls Mob#finalizeSpawn internally when the event is not cancelled, which is
        // what applies vanilla difficulty-based equipment.
        Object spawnData = ForgeEventFactory.onFinalizeSpawn(
                mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null, null);
        if (spawnData == null) {
            // Another mod vetoed this spawn -- commonly a spawn limiter. Count it so the
            // interaction is visible in /ds spawns instead of looking like a broken mod.
            SpawnStats.externalBlock();
            mob.discard();
            return null;
        }

        if (DSConfig.persistentMobs.get()) {
            mob.setPersistenceRequired();
        }

        applyEnhancements(mob, random, eliteChance);

        if (!level.addFreshEntity(mob)) {
            mob.discard();
            return null;
        }

        SpawnStats.success();
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Spawned {} at {}",
                    type.getDescriptionId(), pos);
        }
        return mob;
    }

    /**
     * Elite, armor and fire behaviour. Shared with the vanilla-spawn interception path so
     * both routes produce identical mobs -- v1.1.1 only rolled elites on its own spawner,
     * so disabling periodic spawning silently disabled elites too.
     */
    public static void applyEnhancements(Mob mob, RandomSource random, double eliteChance) {
        if (!BossGuard.mayEnhance(mob)) return;

        if (MobEnhancer.shouldBeElite(mob, random, eliteChance)) {
            MobEnhancer.applyElite(mob, random);
        }
        if (DSConfig.armorEnabled.get()) {
            MobEnhancer.applyArmor(mob, random);
        }
        MobEnhancer.applyFireBehaviour(mob);
    }
}
