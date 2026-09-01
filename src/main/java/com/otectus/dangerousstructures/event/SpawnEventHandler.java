package com.otectus.dangerousstructures.event;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.compat.BossGuard;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.spawn.MobFactory;
import com.otectus.dangerousstructures.util.DSTags;
import com.otectus.dangerousstructures.util.StructureDetection;
import com.otectus.dangerousstructures.util.StructureDetection.PositionVerdict;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Intercepts the vanilla spawn path: force-allows hostile mobs inside dangerous structures,
 * and keeps them out of villages and towns.
 *
 * <p>These events fire on every spawn attempt near every player, so the checks are ordered
 * cheapest-first: entity category and spawn type are field comparisons, config reads take a
 * lock, and structure detection touches a chunk.
 */
@Mod.EventBusSubscriber(modid = DangerousStructures.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class SpawnEventHandler {

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType().getCategory() != MobCategory.MONSTER) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!DSConfig.enabled.get()) return;
        if (event.getLevel().getLevel().getDifficulty() == Difficulty.PEACEFUL) return;

        PositionVerdict verdict =
                StructureDetection.classifyPosition(event.getLevel(), event.getPos());

        if (verdict == PositionVerdict.PROTECTED) {
            if (DSConfig.preventNaturalSpawnsInVillages.get()) {
                event.setResult(Event.Result.DENY);
            }
            return;
        }

        if (verdict != PositionVerdict.DANGEROUS) return;
        if (!BossGuard.isSelectable(event.getEntityType())) return;

        event.setResult(Event.Result.ALLOW);
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Forced placement of {} at {}",
                    event.getEntityType().getDescriptionId(), event.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!DSConfig.enabled.get()) return;
        if (event.getLevel().getLevel().getDifficulty() == Difficulty.PEACEFUL) return;

        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        PositionVerdict verdict = StructureDetection.classifyPosition(event.getLevel(), pos);

        // Villages and towns win over everything, including an overlapping dangerous structure.
        if (verdict == PositionVerdict.PROTECTED) {
            if (DSConfig.preventNaturalSpawnsInVillages.get()) {
                event.setResult(Event.Result.DENY);
                if (DSConfig.isDebugEnabled()) {
                    DangerousStructures.LOGGER.info(
                            "[DangerousStructures] Blocked {} spawning in a protected village at {}",
                            event.getEntity().getType().getDescriptionId(), pos);
                }
            }
            return;
        }

        if (verdict != PositionVerdict.DANGEROUS) return;
        if (!BossGuard.isSelectable(event.getEntity().getType())) return;

        event.setResult(Event.Result.ALLOW);
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Forced spawn of {} at {}",
                    event.getEntity().getType().getDescriptionId(), pos);
        }
    }

    /**
     * Enhance hostile mobs that spawned inside a dangerous structure through the normal
     * vanilla path.
     *
     * <p>Mobs created by this mod are tagged before this event fires and are skipped here, so
     * enhancements are applied exactly once. Elites roll on this path too; in v1.1.1 they only
     * rolled on the mod's own spawner, so turning off periodic spawning silently turned off
     * elites as well.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        if (mob.getType().getCategory() != MobCategory.MONSTER) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!DSConfig.enabled.get()) return;
        if (event.getLevel().getLevel().getDifficulty() == Difficulty.PEACEFUL) return;

        // Already handled by this mod's own spawner.
        if (DSTags.isModSpawned(mob)) return;
        if (!BossGuard.mayEnhance(mob)) return;

        BlockPos pos = mob.blockPosition();
        if (!StructureDetection.isInDangerousStructure(event.getLevel(), pos)) return;

        MobFactory.applyEnhancements(mob, event.getLevel().getRandom(),
                DSConfig.eliteSpawnChance.get());
    }
}
