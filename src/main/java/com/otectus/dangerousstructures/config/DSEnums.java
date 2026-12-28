package com.otectus.dangerousstructures.config;

/**
 * Enum config option types. Kept in one file because each is a handful of constants and
 * they are only ever referenced through {@link DSConfig}.
 */
public final class DSEnums {

    private DSEnums() {
    }

    /** How mod-spawned mobs resist burning. */
    public enum FireMode {
        /** No fire handling at all; undead burn in daylight like any other mob. */
        NONE,
        /** Suppress only sunlight ignition. Lava, fire and Fire Aspect still work. */
        SUNLIGHT_ONLY,
        /** Permanent Fire Resistance, reproducing v1.1.1 behaviour. */
        FULL_FIRE_RESISTANCE
    }

    /** Whether spawns are allowed at sky-exposed positions (courtyards, rooftops, open towns). */
    public enum OpenAirMode {
        /** Never spawn where the sky is visible. v1.1.1 behaviour. */
        NEVER,
        /** Allow sky-exposed spawns only at night. */
        NIGHT_ONLY,
        /** Always allow sky-exposed spawns. */
        ALWAYS
    }

    /** How the dimension filter is interpreted. */
    public enum DimensionMode {
        /** Only dimensions listed in allowedDimensions are active. */
        ALLOWLIST,
        /** Every dimension is active except those in deniedDimensions. */
        DENYLIST,
        /** Every dimension is active. */
        ALL
    }

    /** How long the "this structure has already been populated" flag survives. */
    public enum PopulationMemory {
        /** Forgotten on server stop, so structures repopulate after every restart. */
        SESSION,
        /** Saved per dimension in the world folder. */
        WORLD
    }

    /** Elite behaviour when another mod already provides elite/affix mobs. */
    public enum EliteCompatMode {
        /** Stand down when a known conflicting mod (Apotheosis) is present. */
        AUTO,
        /** Always run this mod's elite system. */
        FORCE_ON,
        /** Never run this mod's elite system. */
        FORCE_OFF
    }

    /** How elite mob names are composed. */
    public enum EliteNameMode {
        /** No custom name. */
        NONE,
        /** Config prefix only, e.g. "Elite Zombie". v1.1.1 behaviour. */
        PREFIX,
        /** Affix names only, e.g. "Blazing Zombie". */
        AFFIX,
        /** Both, e.g. "Elite Blazing Zombie". */
        AFFIX_AND_PREFIX
    }

    /** MobSpawnType used when Dangerous Structures spawns mobs into structures. */
    public enum SpawnTypeMode {
        /** Standard natural spawning; triggers mods that hook MobSpawnType.NATURAL. */
        NATURAL,
        /** Reinforcement spawning; keeps Forge spawn events active while bypassing natural-only boss hooks. */
        REINFORCEMENT;

        public net.minecraft.world.entity.MobSpawnType toMc() {
            return switch (this) {
                case NATURAL -> net.minecraft.world.entity.MobSpawnType.NATURAL;
                case REINFORCEMENT -> net.minecraft.world.entity.MobSpawnType.REINFORCEMENT;
            };
        }
    }
}
