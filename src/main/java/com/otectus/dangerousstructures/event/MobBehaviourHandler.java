package com.otectus.dangerousstructures.event;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.FireMode;
import com.otectus.dangerousstructures.elite.EliteAffix;
import com.otectus.dangerousstructures.util.DSTags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Runtime behaviour for mobs this mod spawned: fire handling, elite damage, affix effects,
 * and elite rewards.
 *
 * <p>Every handler here sits on a hot event, so each one leads with the cheapest possible
 * rejection -- usually a config read that is false, or a scoreboard-tag miss.
 */
@Mod.EventBusSubscriber(modid = DangerousStructures.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MobBehaviourHandler {

    private MobBehaviourHandler() {
    }

    // ------------------------------------------------------------------ fire

    /**
     * Suppress sunlight burning without granting blanket fire immunity.
     *
     * <p>{@code Mob#isSunBurnTick} is protected, so the daylight condition is reconstructed
     * here. Lava and fire blocks are checked explicitly and left alone, which is the point of
     * this mode: v1.1.1 handed out permanent Fire Resistance, so lava traps and Fire Aspect
     * did nothing to structure mobs.
     *
     * <p>Known limit: a mob standing in open daylight also shrugs off Fire Aspect burn, since
     * the two are indistinguishable after the fact. Indoors, at night, and in the Nether --
     * where structure fighting actually happens -- burning works normally.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (DSConfig.fireMode.get() != FireMode.SUNLIGHT_ONLY) return;

        LivingEntity entity = event.getEntity();
        if (entity.getRemainingFireTicks() <= 0) return;
        if (entity.level().isClientSide()) return;
        if (!(entity instanceof Mob mob)) return;
        if (!DSTags.isModSpawned(mob)) return;

        Level level = mob.level();
        if (!level.isDay()) return;

        BlockPos pos = BlockPos.containing(mob.getX(), mob.getEyeY(), mob.getZ());
        if (!level.canSeeSky(pos)) return;

        // Leave real fire sources alone.
        if (mob.isInLava()) return;
        BlockPos feet = mob.blockPosition();
        if (level.getBlockState(feet).is(Blocks.FIRE)
                || level.getBlockState(feet).is(Blocks.SOUL_FIRE)
                || level.getBlockState(feet).is(Blocks.LAVA)
                || level.getBlockState(feet).is(Blocks.MAGMA_BLOCK)
                || level.getBlockState(feet).is(Blocks.CAMPFIRE)
                || level.getBlockState(feet).is(Blocks.SOUL_CAMPFIRE)) {
            return;
        }

        mob.clearFire();
    }

    // ------------------------------------------------------------------ damage

    /**
     * Elite damage scaling and the damage-time affixes.
     *
     * <p>Applied to outgoing damage rather than the {@code ATTACK_DAMAGE} attribute, because
     * skeletons and creepers do not have that attribute -- so v1.1.1's elite damage multiplier
     * silently did nothing for every ranged and explosive mob.
     */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        Entity source = event.getSource().getEntity();
        if (!(source instanceof Mob attacker)) return;
        if (attacker.getTags().isEmpty()) return;
        if (!DSTags.isElite(attacker)) return;

        double multiplier = DSConfig.eliteDamageMultiplier.get();
        if (multiplier != 1.0D) {
            event.setAmount((float) (event.getAmount() * multiplier));
        }

        if (!DSConfig.eliteAffixesEnabled.get()) return;

        LivingEntity victim = event.getEntity();
        for (EliteAffix affix : EliteAffix.of(attacker)) {
            switch (affix) {
                case VENOMOUS -> victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
                case WITHERING -> victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0));
                case BLAZING -> victim.setSecondsOnFire(5);
                default -> {
                }
            }
        }
    }

    // ------------------------------------------------------------------ death

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (mob.getTags().isEmpty()) return;
        if (!(mob.level() instanceof ServerLevel level)) return;

        if (DSConfig.eliteAffixesEnabled.get() && DSTags.isElite(mob)) {
            for (EliteAffix affix : EliteAffix.of(mob)) {
                if (affix == EliteAffix.VOLATILE) {
                    // Entity-only explosion: never damages the structure the player came to loot.
                    level.explode(mob, mob.getX(), mob.getY(), mob.getZ(), 2.5F,
                            Level.ExplosionInteraction.NONE);
                }
            }
        }

        if (DSTags.isElite(mob) && event.getSource().getEntity() instanceof ServerPlayer player) {
            dropEliteLoot(level, mob, player);
        }
    }

    private static void dropEliteLoot(ServerLevel level, Mob mob, ServerPlayer killer) {
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)) return;

        String tableId = DSConfig.eliteLootTable.get();
        if (tableId == null || tableId.isBlank()) return;

        // 1.2.1 moved the shipped table off loot_tables/entities/, but a config written by 1.2.0
        // still names the old id and Forge never rewrites a value the user's file already has. Rather
        // than let those installs silently stop dropping elite loot, the old default is redirected to
        // the new one — and only the old default, so a pack that points the config at its own
        // entities/-path table keeps getting exactly what it asked for.
        if (DSConfig.LEGACY_ELITE_LOOT_TABLE.equals(tableId)) {
            tableId = DSConfig.ELITE_LOOT_TABLE;
        }

        ResourceLocation id = ResourceLocation.tryParse(tableId);
        if (id == null) {
            DangerousStructures.LOGGER.warn(
                    "[DangerousStructures] Invalid eliteSpawns.lootTable value '{}'", tableId);
            return;
        }

        MinecraftServer server = level.getServer();
        LootTable table = server.getLootData().getLootTable(id);
        if (table == LootTable.EMPTY) return;

        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, mob)
                .withOptionalParameter(LootContextParams.KILLER_ENTITY, killer)
                .withLuck(killer.getLuck())
                .create(LootContextParamSets.CHEST);

        List<ItemStack> loot = table.getRandomItems(params);
        for (ItemStack stack : loot) {
            if (!stack.isEmpty()) mob.spawnAtLocation(stack);
        }
    }

    /**
     * Elite bonus XP.
     *
     * <p>Dropped as orbs rather than handed straight to the player, so it obeys the normal XP
     * rules and works with mods such as Clumps. v1.1.1 called
     * {@code Player#giveExperiencePoints} directly, which bypasses both.
     */
    @SubscribeEvent
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (mob.getTags().isEmpty()) return;
        if (!DSTags.isElite(mob)) return;

        int bonus = DSConfig.eliteBonusXP.get();
        if (bonus <= 0) return;
        event.setDroppedExperience(event.getDroppedExperience() + bonus);
    }
}
