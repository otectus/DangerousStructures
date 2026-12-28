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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;

import javax.annotation.Nullable;

/**
 * The single create-place-enhance-spawn path.
 *
 * <p>Before 1.2.0 this whole sequence was copy-pasted between the periodic spawner and the
 * initial-population spawner. The two copies had already drifted apart, which is how pack
 * members ended up able to spawn on rooftops that the pack leader was rejected from.
 */
public final class MobFactory {

    private static final String SPECIAL_MOBS_INIT_KEY = "SpecialMobsInit";
    private static final ThreadLocal<FinalizeTracker> IN_FINALIZE = new ThreadLocal<>();

    private MobFactory() {
    }

    private static final class FinalizeTracker {
        final ServerLevel level;
        final Mob original;
        @Nullable
        Mob replacement;

        FinalizeTracker(ServerLevel level, Mob original) {
            this.level = level;
            this.original = original;
        }
    }

    private record FinalizeResult(Mob mob, boolean alreadyAdded) {
    }

    /**
     * Records synchronous mob replacements inserted while {@link MobSpawnEvent.FinalizeSpawn} is
     * being posted by {@link #spawn}.
     */
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        FinalizeTracker tracker = IN_FINALIZE.get();
        if (tracker == null || event.getLevel() != tracker.level) return;
        if (event.getEntity() instanceof Mob joined && joined != tracker.original && tracker.replacement == null) {
            tracker.replacement = joined;
        }
    }

    /**
     * Create, validate, enhance and add a mob using the configured {@link DSConfig#periodicSpawnType}.
     *
     * @return the spawned mob, or null if anything rejected it
     */
    @Nullable
    public static Mob spawn(ServerLevel level, EntityType<?> type, BlockPos pos,
                            RandomSource random, double eliteChance) {
        return spawn(level, type, pos, random, eliteChance, DSConfig.periodicSpawnType.get().toMc());
    }

    /**
     * Create, validate, enhance and add a mob with an explicit {@link MobSpawnType}.
     *
     * @return the spawned mob, or null if anything rejected it
     */
    @Nullable
    public static Mob spawn(ServerLevel level, EntityType<?> type, BlockPos pos,
                            RandomSource random, double eliteChance, MobSpawnType spawnType) {
        // Placement type first: it is the cheapest check and rejects water mobs on dry land
        // before an entity is ever constructed.
        if (!SpawnValidator.isPositionOk(level, type, pos, random, spawnType)) {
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

        // Marks this as ours so the vanilla-spawn event handler does not enhance it twice
        // and our own PositionCheck listener ignores DS-driven spawns.
        mob.addTag(DSTags.TAG_SPAWNED);

        MobSpawnEvent.PositionCheck posCheck = new MobSpawnEvent.PositionCheck(mob, level, spawnType, null);
        MinecraftForge.EVENT_BUS.post(posCheck);
        if (posCheck.getResult() == Event.Result.DENY) {
            SpawnStats.externalBlock();
            mob.discard();
            return null;
        }

        FinalizeResult finalized = runFinalizeSpawn(level, mob, pos, spawnType);
        if (finalized == null) {
            // Another mod vetoed this spawn -- commonly a spawn limiter or village guard. Count it
            // so the interaction is visible in /ds spawns instead of looking like a broken mod.
            SpawnStats.externalBlock();
            mob.discard();
            return null;
        }

        Mob activeMob = finalized.mob();
        if (DSConfig.persistentMobs.get()) {
            activeMob.setPersistenceRequired();
        }

        applyEnhancements(activeMob, random, eliteChance);

        if (!finalized.alreadyAdded() && !level.addFreshEntity(activeMob)) {
            SpawnStats.externalBlock();
            activeMob.discard();
            return null;
        }

        SpawnStats.success();
        if (DSConfig.isDebugEnabled()) {
            DangerousStructures.LOGGER.info("[DangerousStructures] Spawned {} at {} (type={})",
                    activeMob.getType().getDescriptionId(), pos, spawnType);
        }
        return activeMob;
    }

    @Nullable
    @SuppressWarnings("deprecation")
    private static FinalizeResult runFinalizeSpawn(ServerLevel level, Mob mob, BlockPos pos, MobSpawnType spawnType) {
        MobSpawnEvent.FinalizeSpawn event = new MobSpawnEvent.FinalizeSpawn(
                mob, level, mob.getX(), mob.getY(), mob.getZ(),
                level.getCurrentDifficultyAt(pos), spawnType, null, null, null);
        FinalizeTracker tracker = new FinalizeTracker(level, mob);
        IN_FINALIZE.set(tracker);
        boolean busCanceled;
        try {
            busCanceled = MinecraftForge.EVENT_BUS.post(event);
        } finally {
            IN_FINALIZE.remove();
        }

        if (tracker.replacement != null && tracker.replacement.isAlive()) {
            Mob replacement = tracker.replacement;
            mob.discard();
            replacement.addTag(DSTags.TAG_SPAWNED);
            return new FinalizeResult(replacement, true);
        }

        boolean spawnCancelled = busCanceled || event.isSpawnCancelled();
        if (spawnCancelled) {
            // SpecialMobs marks SpecialMobsInit=true and cancels finalizeSpawn to defer
            // replacement until ServerTickEvent.Phase.END after the vanilla mob enters the level.
            if (!busCanceled && mob.getPersistentData().getBoolean(SPECIAL_MOBS_INIT_KEY)) {
                return new FinalizeResult(mob, false);
            }
            return null;
        }

        // Ignore null SpawnGroupData returns from finalizeSpawn -- mobs like Zombie/Creeper/Slime
        // legitimately return null without indicating a cancellation.
        mob.finalizeSpawn(level, event.getDifficulty(), event.getSpawnType(),
                event.getSpawnData(), event.getSpawnTag());
        return new FinalizeResult(mob, false);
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
