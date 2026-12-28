package com.otectus.dangerousstructures.event;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.compat.BossGuard;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums;
import com.otectus.dangerousstructures.profile.ProfileManager;
import com.otectus.dangerousstructures.spawn.MobFactory;
import com.otectus.dangerousstructures.util.DSTags;
import com.otectus.dangerousstructures.util.StructureDetection;
import com.otectus.dangerousstructures.util.StructureDetection.Match;
import com.otectus.dangerousstructures.util.StructureDetection.PositionVerdict;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.function.Predicate;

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

    private static final ResourceLocation LYCANITES_AEGIS =
            new ResourceLocation("lycanitesmobs", "aegis");

    /**
     * Whether {@code type} is a village guardian exempt from natural monster-spawn blocking
     * inside {@link PositionVerdict#PROTECTED} settlements (zero hard dependency on Lycanites).
     */
    public static boolean isVillageGuardian(@Nullable EntityType<?> type) {
        if (type == null) return false;
        return isExemptVillageGuardian(ForgeRegistries.ENTITY_TYPES.getKey(type), type::is);
    }

    static boolean isExemptVillageGuardian(@Nullable ResourceLocation entityId,
                                           @Nullable Predicate<TagKey<EntityType<?>>> hasTag) {
        if (LYCANITES_AEGIS.equals(entityId)) {
            return true;
        }
        return hasTag != null
                && (hasTag.test(DSTags.VILLAGE_GUARDIANS)
                || hasTag.test(DSTags.ULTIMA_VILLAGE_GUARDIANS));
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        MobFactory.onEntityJoin(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType().getCategory() != MobCategory.MONSTER) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!DSConfig.enabled.get()) return;
        if (event.getLevel().getLevel().getDifficulty() == Difficulty.PEACEFUL) return;

        Match match = StructureDetection.matchResult(event.getLevel(), event.getPos());

        if (match.verdict() == PositionVerdict.PROTECTED) {
            if (DSConfig.preventNaturalSpawnsInVillages.get()
                    && !isVillageGuardian(event.getEntityType())) {
                event.setResult(Event.Result.DENY);
            }
            return;
        }

        if (match.verdict() != PositionVerdict.DANGEROUS) return;
        if (!BossGuard.isSelectable(event.getEntityType())) return;
        if (!isOpenAirAllowed(event.getLevel(), event.getPos(), match)) return;

        event.setResult(Event.Result.ALLOW);
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Forced placement of {} at {}",
                    event.getEntityType().getDescriptionId(), event.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (DSTags.isModSpawned(event.getEntity())) return;
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!DSConfig.enabled.get()) return;
        if (event.getLevel().getLevel().getDifficulty() == Difficulty.PEACEFUL) return;

        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        Match match = StructureDetection.matchResult(event.getLevel(), pos);

        // Villages and towns win over everything, including an overlapping dangerous structure.
        if (match.verdict() == PositionVerdict.PROTECTED) {
            if (DSConfig.preventNaturalSpawnsInVillages.get()
                    && !isVillageGuardian(event.getEntity().getType())) {
                event.setResult(Event.Result.DENY);
                if (DSConfig.isDebugEnabled()) {
                    DangerousStructures.LOGGER.info(
                            "[DangerousStructures] Blocked {} spawning in a protected village at {}",
                            event.getEntity().getType().getDescriptionId(), pos);
                }
            }
            return;
        }

        if (match.verdict() != PositionVerdict.DANGEROUS) return;
        if (!BossGuard.isSelectable(event.getEntity().getType())) return;
        if (!isOpenAirAllowed(event.getLevel(), pos, match)) return;

        event.setResult(Event.Result.ALLOW);
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Forced spawn of {} at {}",
                    event.getEntity().getType().getDescriptionId(), pos);
        }
    }

    private static boolean isOpenAirAllowed(ServerLevelAccessor accessor, BlockPos pos, Match match) {
        DSEnums.OpenAirMode mode = DSConfig.openAirSpawns.get();
        if (match.start() != null && match.structureId() != null) {
            mode = ProfileManager.resolve(
                    accessor.registryAccess().registryOrThrow(Registries.STRUCTURE),
                    match.start().getStructure(),
                    match.structureId()).openAirOrDefault();
        }
        return switch (mode) {
            case ALWAYS -> true;
            case NIGHT_ONLY -> accessor.getLevel().isNight() || !accessor.canSeeSky(pos);
            case NEVER -> !accessor.canSeeSky(pos);
        };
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
        Match match = StructureDetection.matchResult(event.getLevel(), pos);
        if (match.verdict() != PositionVerdict.DANGEROUS) return;

        double eliteChance = DSConfig.eliteSpawnChance.get();
        if (match.start() != null && match.structureId() != null) {
            eliteChance = ProfileManager.resolve(
                    event.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE),
                    match.start().getStructure(),
                    match.structureId()).eliteChanceOrDefault();
        }
        MobFactory.applyEnhancements(mob, event.getLevel().getRandom(), eliteChance);
    }
}
