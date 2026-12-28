package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.config.DSConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.NaturalSpawner;

/**
 * Placement checks applied before a mob is added to the world.
 *
 * <p>The mod deliberately bypasses the light-level check -- that is its whole purpose -- but
 * v1.1.1 bypassed every other check too, which let guardians and drowned spawn in dry rooms
 * and let tall mobs such as endermen and ravagers suffocate inside ceilings.
 */
public final class SpawnValidator {

    private SpawnValidator() {
    }

    /**
     * Placement-type validity: is this the right kind of block for this kind of mob
     * (land vs water vs lava)?
     *
     * <p>{@code SpawnPlacements.Type} is an {@code IExtensibleEnum}, so modded placement
     * types are handled automatically rather than needing a hand-rolled water check.
     */
    public static boolean isPositionOk(ServerLevel level, EntityType<?> type, BlockPos pos,
                                       RandomSource random) {
        return isPositionOk(level, type, pos, random, MobSpawnType.NATURAL);
    }

    /**
     * Placement-type validity with an explicit {@link MobSpawnType}.
     */
    public static boolean isPositionOk(ServerLevel level, EntityType<?> type, BlockPos pos,
                                       RandomSource random, MobSpawnType spawnType) {
        SpawnPlacements.Type placement = SpawnPlacements.getPlacementType(type);
        if (!NaturalSpawner.isSpawnPositionOk(placement, level, pos, type)) {
            return false;
        }
        // Opt-in only: this reimposes the light check the mod exists to bypass.
        if (DSConfig.respectSpawnRules.get()
                && !SpawnPlacements.checkSpawnRules(type, level, spawnType, pos, random)) {
            return false;
        }
        return true;
    }

    /** Whether the mob physically fits where it has been positioned. */
    public static boolean fitsAt(ServerLevel level, Mob mob) {
        return level.noCollision(mob) && mob.checkSpawnObstruction(level);
    }
}
