package com.otectus.dangerousstructures.util;

import com.otectus.dangerousstructures.compat.BossGuard;
import com.otectus.dangerousstructures.compat.CompatReport;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.EliteNameMode;
import com.otectus.dangerousstructures.config.DSEnums.FireMode;
import com.otectus.dangerousstructures.elite.EliteAffix;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mob enhancement: armor, elite status, and fire behaviour.
 */
public final class MobEnhancer {

    private MobEnhancer() {
    }

    private static final UUID ELITE_HEALTH_UUID = UUID.fromString("2f5b8c74-9a10-4f3e-b6d1-7c0e5a9b1f01");

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    /** One armor material, in slot order: helmet, chestplate, leggings, boots. */
    private record ArmorTier(String name, Item[] pieces, int weight) {
    }

    // ------------------------------------------------------------------ elite

    /**
     * Apply elite status.
     *
     * <p>Health is an attribute modifier rather than a base-value rewrite, so it composes with
     * Apotheosis, ApothicAttributes, Scaling Health and anything else touching the same
     * attribute instead of destroying their work.
     *
     * <p>Damage is deliberately <em>not</em> an attribute change: skeletons and creepers have
     * no {@code ATTACK_DAMAGE}, so v1.1.1 silently did nothing for every ranged and explosive
     * mob. It is applied to outgoing damage instead.
     */
    public static void applyElite(Mob mob, RandomSource random) {
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(ELITE_HEALTH_UUID) == null) {
            double multiplier = DSConfig.eliteHealthMultiplier.get();
            health.addPermanentModifier(new AttributeModifier(
                    ELITE_HEALTH_UUID, "DS Elite Health",
                    multiplier - 1.0D, AttributeModifier.Operation.MULTIPLY_BASE));
            mob.setHealth(mob.getMaxHealth());
        }

        if (DSConfig.eliteGlowingEffect.get()) {
            mob.setGlowingTag(true);
        }

        List<EliteAffix> affixes = List.of();
        if (DSConfig.eliteAffixesEnabled.get()) {
            affixes = EliteAffix.select(
                    EliteAffix.rollCount(random), DSConfig.getEliteAffixBlacklist(), random);
            for (EliteAffix affix : affixes) {
                affix.apply(mob);
            }
        }

        applyName(mob, affixes);
        mob.addTag(DSTags.TAG_ELITE);
    }

    private static void applyName(Mob mob, List<EliteAffix> affixes) {
        List<String> affixNames = new ArrayList<>(affixes.size());
        for (EliteAffix affix : affixes) {
            affixNames.add(affix.displayName());
        }

        String name = composeEliteName(
                DSConfig.eliteNameMode.get(),
                DSConfig.eliteNamePrefix.get(),
                affixNames,
                mob.getType().getDescription().getString());

        if (name == null) return;
        mob.setCustomName(Component.literal(name));
        mob.setCustomNameVisible(DSConfig.eliteNameVisible.get());
    }

    /**
     * Build an elite display name. Pure, so it can be unit-tested.
     *
     * <p>Returns null when no custom name should be set.
     *
     * <p>Plain text rather than a translation key on purpose: the mod is designed to run
     * server-side only, and a client without the jar would render a raw key over the mob.
     */
    public static String composeEliteName(EliteNameMode mode, String prefix,
                                          List<String> affixNames, String mobName) {
        if (mode == EliteNameMode.NONE) return null;

        boolean wantPrefix = mode == EliteNameMode.PREFIX || mode == EliteNameMode.AFFIX_AND_PREFIX;
        boolean wantAffixes = mode == EliteNameMode.AFFIX || mode == EliteNameMode.AFFIX_AND_PREFIX;

        StringBuilder sb = new StringBuilder();
        if (wantPrefix && prefix != null && !prefix.isEmpty()) {
            sb.append(prefix);
        }
        if (wantAffixes && affixNames != null) {
            for (String affix : affixNames) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(affix);
            }
        }
        if (sb.length() == 0) return null;

        sb.append(' ').append(mobName);
        return sb.toString();
    }

    // ------------------------------------------------------------------ armor

    /**
     * Equip randomized armor.
     *
     * <p>With the shipped defaults ({@code armorChance=1.0}, four pieces, equal tier weights)
     * this reproduces the pre-1.2.0 result exactly. The one intentional difference is
     * {@code armorOverwriteExisting}, which now defaults to false so vanilla hard-difficulty
     * enchanted gear and equipment applied by other mods survive.
     */
    public static void applyArmor(Mob mob, RandomSource random) {
        if (!BossGuard.mayEnhance(mob)) return;
        if (random.nextDouble() >= DSConfig.armorChance.get()) return;

        List<ArmorTier> tiers = enabledTiers();
        if (tiers.isEmpty()) return;

        int totalWeight = 0;
        for (ArmorTier tier : tiers) totalWeight += tier.weight();
        if (totalWeight <= 0) return;

        int min = DSConfig.armorPiecesMin.get();
        int max = DSConfig.armorPiecesMax.get();
        if (min > max) {
            int tmp = min;
            min = max;
            max = tmp;
        }
        int pieces = min >= max ? min : random.nextIntBetweenInclusive(min, max);
        if (pieces <= 0) return;

        boolean overwrite = DSConfig.armorOverwriteExisting.get();
        float dropChance = DSConfig.armorDropChance.get().floatValue();

        // Pick which slots get equipped. At four pieces this is every slot, so the default
        // path is unchanged; below four it spreads rather than always favouring the helmet.
        List<Integer> slotOrder = new ArrayList<>(ARMOR_SLOTS.length);
        for (int i = 0; i < ARMOR_SLOTS.length; i++) slotOrder.add(i);
        for (int i = slotOrder.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Integer tmp = slotOrder.get(i);
            slotOrder.set(i, slotOrder.get(j));
            slotOrder.set(j, tmp);
        }

        for (int n = 0; n < pieces && n < slotOrder.size(); n++) {
            int slotIndex = slotOrder.get(n);
            EquipmentSlot slot = ARMOR_SLOTS[slotIndex];

            if (!overwrite && !mob.getItemBySlot(slot).isEmpty()) continue;

            ArmorTier tier = pickTier(tiers, totalWeight, random);
            mob.setItemSlot(slot, new ItemStack(tier.pieces()[slotIndex]));
            mob.setDropChance(slot, dropChance);
        }
    }

    private static ArmorTier pickTier(List<ArmorTier> tiers, int totalWeight, RandomSource random) {
        int roll = random.nextInt(totalWeight);
        for (ArmorTier tier : tiers) {
            roll -= tier.weight();
            if (roll < 0) return tier;
        }
        return tiers.get(tiers.size() - 1);
    }

    private static List<ArmorTier> enabledTiers() {
        List<ArmorTier> tiers = new ArrayList<>(6);
        if (DSConfig.allowLeather.get()) {
            tiers.add(new ArmorTier("leather", new Item[]{
                    Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE,
                    Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS}, DSConfig.weightLeather.get()));
        }
        if (DSConfig.allowChainmail.get()) {
            tiers.add(new ArmorTier("chainmail", new Item[]{
                    Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                    Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS}, DSConfig.weightChainmail.get()));
        }
        if (DSConfig.allowIron.get()) {
            tiers.add(new ArmorTier("iron", new Item[]{
                    Items.IRON_HELMET, Items.IRON_CHESTPLATE,
                    Items.IRON_LEGGINGS, Items.IRON_BOOTS}, DSConfig.weightIron.get()));
        }
        if (DSConfig.allowGold.get()) {
            tiers.add(new ArmorTier("gold", new Item[]{
                    Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE,
                    Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS}, DSConfig.weightGold.get()));
        }
        if (DSConfig.allowDiamond.get()) {
            tiers.add(new ArmorTier("diamond", new Item[]{
                    Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                    Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}, DSConfig.weightDiamond.get()));
        }
        if (DSConfig.allowNetherite.get()) {
            tiers.add(new ArmorTier("netherite", new Item[]{
                    Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}, DSConfig.weightNetherite.get()));
        }
        tiers.removeIf(tier -> tier.weight() <= 0);
        return tiers;
    }

    // ------------------------------------------------------------------ fire

    /**
     * Apply the spawn-time part of the fire setting.
     *
     * <p>{@code SUNLIGHT_ONLY} needs no spawn-time state; it is enforced by extinguishing
     * sun-burn ticks, which leaves lava, fire and Fire Aspect fully effective.
     */
    public static void applyFireBehaviour(Mob mob) {
        if (DSConfig.fireMode.get() == FireMode.FULL_FIRE_RESISTANCE) {
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,
                    Integer.MAX_VALUE, 0, true, false, false));
        }
    }

    /**
     * Whether an elite roll should happen for this mob right now.
     *
     * @param chance the effective chance, which a structure profile may have overridden
     */
    public static boolean shouldBeElite(Mob mob, RandomSource random, double chance) {
        if (chance <= 0.0) return false;
        if (!CompatReport.elitesActive()) return false;
        if (!BossGuard.mayEnhance(mob)) return false;
        // Do not stack an elite on top of a mob another mod has already named.
        if (mob.hasCustomName()) return false;
        return random.nextDouble() < chance;
    }
}
