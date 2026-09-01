package com.otectus.dangerousstructures.elite;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.util.DSTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Named modifiers applied to elite mobs.
 *
 * <p>Affix membership is stored as scoreboard tags ({@code ds_affix_<path>}), which vanilla
 * serialises into entity NBT for free. That is what lets the damage-time and death-time hooks
 * keep working after a world reload without any capability or custom-NBT plumbing, and it
 * matches the way the rest of this mod already marks mobs.
 *
 * <p>Attribute changes are applied as permanent {@link AttributeModifier}s with stable UUIDs
 * rather than by rewriting base values. Rewriting the base is what v1.1.1 did, and it
 * silently fights any other mod that reads or scales the same attribute.
 */
public enum EliteAffix {

    VIGOROUS("vigorous", "Vigorous", 10),
    BRUTAL("brutal", "Brutal", 10),
    SWIFT("swift", "Swift", 10),
    ARMORED("armored", "Armored", 10),
    UNYIELDING("unyielding", "Unyielding", 8),
    REGENERATING("regenerating", "Regenerating", 6),
    RESILIENT("resilient", "Resilient", 6),
    BLAZING("blazing", "Blazing", 5),
    VENOMOUS("venomous", "Venomous", 5),
    WITHERING("withering", "Withering", 4),
    VOLATILE("volatile", "Volatile", 3);

    private static final UUID UUID_VIGOROUS = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e01");
    private static final UUID UUID_BRUTAL = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e02");
    private static final UUID UUID_SWIFT = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e03");
    private static final UUID UUID_ARMOR = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e04");
    private static final UUID UUID_TOUGHNESS = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e05");
    private static final UUID UUID_KNOCKBACK = UUID.fromString("6a1f0c1e-1d2b-4a3c-8e4f-0a1b2c3d4e06");

    private final String path;
    private final String displayName;
    private final int weight;
    private final ResourceLocation id;
    private final String scoreboardTag;

    EliteAffix(String path, String displayName, int weight) {
        this.path = path;
        this.displayName = displayName;
        this.weight = weight;
        this.id = new ResourceLocation(DangerousStructures.MOD_ID, path);
        this.scoreboardTag = DSTags.AFFIX_PREFIX + path;
    }

    public ResourceLocation id() {
        return id;
    }

    /**
     * Plain-text name. Deliberately not a translation key: this mod is designed to run
     * server-side only, so a client without the jar has no lang file and would render the
     * raw key floating above the mob.
     */
    public String displayName() {
        return displayName;
    }

    public int weight() {
        return weight;
    }

    public String scoreboardTag() {
        return scoreboardTag;
    }

    /** Apply the spawn-time part of this affix and mark the mob. */
    public void apply(Mob mob) {
        switch (this) {
            case VIGOROUS -> {
                addModifier(mob, Attributes.MAX_HEALTH, UUID_VIGOROUS, "DS Vigorous",
                        0.5D, AttributeModifier.Operation.MULTIPLY_BASE);
                mob.setHealth(mob.getMaxHealth());
            }
            case BRUTAL -> addModifier(mob, Attributes.ATTACK_DAMAGE, UUID_BRUTAL, "DS Brutal",
                    0.5D, AttributeModifier.Operation.MULTIPLY_BASE);
            case SWIFT -> addModifier(mob, Attributes.MOVEMENT_SPEED, UUID_SWIFT, "DS Swift",
                    0.25D, AttributeModifier.Operation.MULTIPLY_BASE);
            case ARMORED -> {
                addModifier(mob, Attributes.ARMOR, UUID_ARMOR, "DS Armored",
                        8.0D, AttributeModifier.Operation.ADDITION);
                addModifier(mob, Attributes.ARMOR_TOUGHNESS, UUID_TOUGHNESS, "DS Armored",
                        4.0D, AttributeModifier.Operation.ADDITION);
            }
            case UNYIELDING -> addModifier(mob, Attributes.KNOCKBACK_RESISTANCE, UUID_KNOCKBACK,
                    "DS Unyielding", 0.6D, AttributeModifier.Operation.ADDITION);
            case REGENERATING -> mob.addEffect(permanent(MobEffects.REGENERATION, 0));
            case RESILIENT -> mob.addEffect(permanent(MobEffects.DAMAGE_RESISTANCE, 0));
            case BLAZING -> mob.addEffect(permanent(MobEffects.FIRE_RESISTANCE, 0));
            // Damage-time and death-time affixes need no spawn-time state beyond the tag.
            case VENOMOUS, WITHERING, VOLATILE -> {
            }
        }
        mob.addTag(scoreboardTag);
    }

    private static MobEffectInstance permanent(net.minecraft.world.effect.MobEffect effect, int amplifier) {
        return new MobEffectInstance(effect, Integer.MAX_VALUE, amplifier, true, false, false);
    }

    private static void addModifier(Mob mob, Attribute attribute, UUID uuid, String name,
                                    double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = mob.getAttribute(attribute);
        // Skeletons have no ATTACK_DAMAGE, creepers have no ARMOR_TOUGHNESS, and so on.
        if (instance == null) return;
        if (instance.getModifier(uuid) != null) return;
        instance.addPermanentModifier(new AttributeModifier(uuid, name, amount, operation));
    }

    // ------------------------------------------------------------------ selection

    /**
     * Weighted selection without replacement.
     *
     * <p>Pure apart from {@code random}, so it is unit-testable with a seeded source.
     */
    public static List<EliteAffix> select(int count, Set<ResourceLocation> blacklist, RandomSource random) {
        List<EliteAffix> pool = new ArrayList<>();
        for (EliteAffix affix : values()) {
            if (!blacklist.contains(affix.id())) pool.add(affix);
        }

        List<EliteAffix> chosen = new ArrayList<>();
        int wanted = Math.min(count, pool.size());

        while (chosen.size() < wanted && !pool.isEmpty()) {
            int total = 0;
            for (EliteAffix affix : pool) total += affix.weight();
            if (total <= 0) break;

            int roll = random.nextInt(total);
            int picked = pool.size() - 1;
            for (int i = 0; i < pool.size(); i++) {
                roll -= pool.get(i).weight();
                if (roll < 0) {
                    picked = i;
                    break;
                }
            }
            chosen.add(pool.remove(picked));
        }

        return chosen;
    }

    /** How many affixes to roll for one elite, honouring the configured bounds. */
    public static int rollCount(RandomSource random) {
        int min = DSConfig.eliteAffixCountMin.get();
        int max = DSConfig.eliteAffixCountMax.get();
        if (min > max) {
            int tmp = min;
            min = max;
            max = tmp;
        }
        return min >= max ? min : random.nextIntBetweenInclusive(min, max);
    }

    /** Resolve the affixes currently marked on a mob, for the damage and death hooks. */
    public static List<EliteAffix> of(Mob mob) {
        List<EliteAffix> result = new ArrayList<>();
        Set<String> tags = mob.getTags();
        if (tags.isEmpty()) return result;
        for (EliteAffix affix : values()) {
            if (tags.contains(affix.scoreboardTag)) result.add(affix);
        }
        return result;
    }

    public static EliteAffix byPath(String path) {
        for (EliteAffix affix : values()) {
            if (affix.path.equals(path)) return affix;
        }
        return null;
    }
}
