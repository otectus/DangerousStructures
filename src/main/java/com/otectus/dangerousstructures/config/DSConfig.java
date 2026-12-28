package com.otectus.dangerousstructures.config;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSEnums.DimensionMode;
import com.otectus.dangerousstructures.config.DSEnums.EliteCompatMode;
import com.otectus.dangerousstructures.config.DSEnums.EliteNameMode;
import com.otectus.dangerousstructures.config.DSEnums.FireMode;
import com.otectus.dangerousstructures.config.DSEnums.OpenAirMode;
import com.otectus.dangerousstructures.config.DSEnums.PopulationMemory;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.EnumValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class DSConfig {

    public static final ForgeConfigSpec SPEC;

    // --- general -----------------------------------------------------------
    public static final BooleanValue enabled;
    public static final BooleanValue autoDetectStructures;
    public static final BooleanValue includeVillages;

    // --- structures --------------------------------------------------------
    public static final ConfigValue<List<? extends String>> structureWhitelist;
    public static final ConfigValue<List<? extends String>> structureTagWhitelist;
    public static final ConfigValue<List<? extends String>> structureBlacklist;
    public static final ConfigValue<List<? extends String>> structureTagBlacklist;
    public static final BooleanValue excludeVillageLikeStructures;
    public static final ConfigValue<List<? extends String>> villageKeywords;
    public static final BooleanValue preventNaturalSpawnsInVillages;
    public static final IntValue villagePoiBufferSections;

    // --- mobs --------------------------------------------------------------
    public static final ConfigValue<List<? extends String>> mobBlacklist;
    public static final ConfigValue<List<? extends String>> mobWhitelist;
    public static final BooleanValue dimensionSpecificMobs;
    public static final BooleanValue useStructureSpawnOverrides;
    public static final BooleanValue honorEmptySpawnOverrides;
    public static final DoubleValue maxSpawnableMaxHealth;
    public static final BooleanValue respectSpawnRules;

    // --- other -------------------------------------------------------------
    public static final EnumValue<DimensionMode> dimensionMode;
    public static final ConfigValue<List<? extends String>> allowedDimensions;
    public static final ConfigValue<List<? extends String>> deniedDimensions;
    public static final IntValue bufferRadius;
    public static final BooleanValue debugLogging;

    // --- periodic spawning -------------------------------------------------
    public static final BooleanValue periodicSpawningEnabled;
    public static final IntValue periodicSpawnInterval;
    public static final IntValue periodicSpawnCap;
    public static final IntValue maxPositionAttempts;
    public static final IntValue minPlayerDistance;
    public static final IntValue chunkSearchRadius;
    public static final BooleanValue randomizeInterval;
    public static final BooleanValue useStructurePieces;
    public static final BooleanValue weightPiecesByArea;
    public static final BooleanValue useVanillaSpawnWeights;
    public static final BooleanValue packSpawning;
    public static final IntValue maxPackSize;
    public static final BooleanValue scaleCapByStructureSize;
    public static final IntValue mobsPerChunkArea;
    public static final IntValue maxScaledCap;
    public static final EnumValue<FireMode> fireMode;
    public static final BooleanValue persistentMobs;
    public static final DoubleValue nightSpawnMultiplier;
    public static final EnumValue<OpenAirMode> openAirSpawns;
    public static final BooleanValue initialPopulationEnabled;
    public static final IntValue initialPopulationMin;
    public static final IntValue initialPopulationMax;
    public static final EnumValue<PopulationMemory> initialPopulationMemory;
    public static final EnumValue<DSEnums.SpawnTypeMode> periodicSpawnType;

    // --- performance -------------------------------------------------------
    public static final IntValue discoveryChunkBudget;
    public static final BooleanValue resolveUnloadedStructureStarts;
    public static final IntValue unloadedStartResolvesPerTick;
    public static final IntValue maxColumnScanHeight;
    public static final IntValue maxFloorsPerColumn;
    public static final IntValue initialPopulationScanAttempts;
    public static final IntValue nearbyFloorRetries;
    public static final IntValue packSearchRadius;

    // --- armor -------------------------------------------------------------
    public static final BooleanValue armorEnabled;
    public static final DoubleValue armorChance;
    public static final IntValue armorPiecesMin;
    public static final IntValue armorPiecesMax;
    public static final BooleanValue armorOverwriteExisting;
    public static final DoubleValue armorDropChance;
    public static final BooleanValue allowLeather;
    public static final BooleanValue allowChainmail;
    public static final BooleanValue allowIron;
    public static final BooleanValue allowGold;
    public static final BooleanValue allowDiamond;
    public static final BooleanValue allowNetherite;
    public static final IntValue weightLeather;
    public static final IntValue weightChainmail;
    public static final IntValue weightIron;
    public static final IntValue weightGold;
    public static final IntValue weightDiamond;
    public static final IntValue weightNetherite;

    // --- environmental effects ---------------------------------------------
    public static final BooleanValue applyDarknessEffect;
    public static final IntValue darknessAmplifier;
    public static final BooleanValue playAmbientSounds;
    public static final IntValue ambientSoundInterval;

    // --- elite spawns ------------------------------------------------------
    public static final BooleanValue eliteSpawnsEnabled;
    public static final EnumValue<EliteCompatMode> eliteCompatMode;
    public static final DoubleValue eliteSpawnChance;
    public static final DoubleValue eliteHealthMultiplier;
    public static final DoubleValue eliteDamageMultiplier;
    public static final BooleanValue eliteGlowingEffect;
    public static final ConfigValue<String> eliteNamePrefix;
    public static final EnumValue<EliteNameMode> eliteNameMode;
    public static final BooleanValue eliteNameVisible;
    public static final IntValue eliteBonusXP;
    public static final BooleanValue eliteAffixesEnabled;
    public static final IntValue eliteAffixCountMin;
    public static final IntValue eliteAffixCountMax;
    public static final ConfigValue<List<? extends String>> eliteAffixBlacklist;
    public static final ConfigValue<String> eliteLootTable;

    /**
     * Default elite bonus table. It is rolled with {@code LootContextParamSets.CHEST}, so it
     * deliberately does <em>not</em> live under {@code loot_tables/entities/}: mods that inject
     * extra mob drops — Botania's beheading pool among them — match on that path and append pools
     * whose conditions need entity-only parameters such as {@code minecraft:last_damage_player}.
     * Under the old {@code entities/elite_bonus} path every world load logged seven
     * "Parameters ... are not provided in this context" validation warnings for pools that could
     * never have rolled anyway.
     */
    public static final String ELITE_LOOT_TABLE = "dangerousstructures:gameplay/elite_bonus";

    /** The pre-1.2.1 id of {@link #ELITE_LOOT_TABLE}; see {@code MobBehaviourHandler}. */
    public static final String LEGACY_ELITE_LOOT_TABLE = "dangerousstructures:entities/elite_bonus";

    // --- difficulty scaling ------------------------------------------------
    public static final BooleanValue difficultyScalingEnabled;
    public static final DoubleValue easyCapMultiplier;
    public static final DoubleValue normalCapMultiplier;
    public static final DoubleValue hardCapMultiplier;
    public static final DoubleValue easyIntervalMultiplier;
    public static final DoubleValue normalIntervalMultiplier;
    public static final DoubleValue hardIntervalMultiplier;

    // Runtime debug toggle -- set by /ds debug, not reset by config reload.
    private static volatile boolean runtimeDebug = false;

    public static boolean isDebugEnabled() {
        return runtimeDebug || debugLogging.get();
    }

    public static void setRuntimeDebug(boolean value) {
        runtimeDebug = value;
    }

    // Parsed caches -- rebuilt on config load/reload.
    private static volatile Set<ResourceLocation> parsedStructureWhitelist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedStructureTagWhitelist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedStructureBlacklist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedStructureTagBlacklist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedMobBlacklist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedMobWhitelist = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedAllowedDimensions = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedDeniedDimensions = Collections.emptySet();
    private static volatile Set<ResourceLocation> parsedEliteAffixBlacklist = Collections.emptySet();
    private static volatile Set<String> parsedVillageKeywords = Collections.emptySet();

    /** Hot-path cache: dimension key -> allowed. Cleared on reload. */
    private static final Map<ResourceKey<Level>, Boolean> DIMENSION_CACHE = new ConcurrentHashMap<>();

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Dangerous Structures Configuration").push("general");

        enabled = builder
                .comment("Master enable/disable for the mod")
                .define("enabled", true);

        autoDetectStructures = builder
                .comment("Automatically treat ALL registered structures as dangerous",
                        "When enabled, the structureWhitelist and structureTagWhitelist lists are ignored",
                        "Modded structures are included automatically",
                        "Use structureBlacklist/structureTagBlacklist to exclude specific structures")
                .define("autoDetectStructures", true);

        includeVillages = builder
                .comment("Make villages and towns dangerous like any other structure",
                        "When false (the default) this mod will never spawn mobs in a village or",
                        "town, in any mode. A structure counts as a village when it is in",
                        "#minecraft:village, in #dangerousstructures:never_dangerous, or when its",
                        "name matches villageKeywords.",
                        "Individual structures can be forced back to dangerous with the tag",
                        "#dangerousstructures:always_dangerous -- useful for deliberately hostile",
                        "village-named content such as bandit or ruined villages.")
                .define("includeVillages", false);

        builder.pop();

        builder.comment("Structure Filtering").push("structures");

        structureWhitelist = builder
                .comment("Structure IDs to make dangerous",
                        "Only used when autoDetectStructures is disabled",
                        "Example: [\"minecraft:fortress\", \"minecraft:stronghold\", \"minecraft:monument\"]")
                .defineListAllowEmpty(List.of("structureWhitelist"),
                        () -> List.of("minecraft:fortress", "minecraft:stronghold", "minecraft:monument"),
                        DSConfig::isResourceLocation);

        structureTagWhitelist = builder
                .comment("Structure tags to make dangerous (all structures in these tags are included)",
                        "Only used when autoDetectStructures is disabled",
                        "Example: [\"minecraft:village\"]")
                .defineListAllowEmpty(List.of("structureTagWhitelist"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        structureBlacklist = builder
                .comment("Structure IDs to NEVER make dangerous",
                        "Applied in all modes (overrides auto-detection)",
                        "Example: [\"minecraft:igloo\", \"minecraft:trail_ruins\"]")
                .defineListAllowEmpty(List.of("structureBlacklist"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        structureTagBlacklist = builder
                .comment("Structure tags to NEVER make dangerous",
                        "All structures in these tags are excluded",
                        "Applied in all modes (overrides auto-detection)",
                        "Example: [\"minecraft:ocean_ruin\"]")
                .defineListAllowEmpty(List.of("structureTagBlacklist"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        excludeVillageLikeStructures = builder
                .comment("Also protect structures whose name looks like a village or town",
                        "Most town and village mods do not tag their structures, so the",
                        "minecraft:village tag alone misses them. This matches the structure",
                        "path against villageKeywords -- never the mod id, since that would",
                        "protect every structure from a mod named after towns, including its",
                        "pillager outposts.",
                        "Has no effect when includeVillages is true.",
                        "Override individual structures with the tag",
                        "#dangerousstructures:always_dangerous.")
                .define("excludeVillageLikeStructures", true);

        villageKeywords = builder
                .comment("Name fragments that mark a structure as a village or town",
                        "Matched against the structure path with separators removed, so",
                        "'homestead' also matches 'forest_home_steads'",
                        "Deliberately excludes 'city', which would catch ancient_city and end_city")
                .defineListAllowEmpty(List.of("villageKeywords"),
                        () -> List.of("village", "town", "hamlet", "homestead", "settlement"),
                        o -> o instanceof String s && !s.isBlank());

        preventNaturalSpawnsInVillages = builder
                .comment("Actively block natural hostile spawns inside protected villages and towns",
                        "Without this the mod merely declines to make villages dangerous; vanilla",
                        "still spawns monsters there at night as usual.",
                        "Only natural spawns are affected. Raids, zombie sieges, spawners, spawn",
                        "eggs and commands all still work, so village mechanics stay intact.")
                .define("preventNaturalSpawnsInVillages", true);

        villagePoiBufferSections = builder
                .comment("Extra chunk-section buffer around active village points of interest (beds,",
                        "job sites, bells) within which structure spawns are suppressed (0 = disabled)",
                        "Prevents overlapping structures or town outskirts just outside a village",
                        "bounding box from spawning hostiles next to villagers and quest NPCs.")
                .defineInRange("villagePoiBufferSections", 4, 0, 8);

        builder.pop();

        builder.comment("Mob Filtering").push("mobs");

        mobBlacklist = builder
                .comment("Mob IDs to exclude from forced spawning",
                        "The entity tag #dangerousstructures:never_spawn is also honoured and is the",
                        "recommended mechanism for modpacks, since a datapack can edit it")
                .defineListAllowEmpty(List.of("mobBlacklist"),
                        () -> List.of("minecraft:ender_dragon", "minecraft:wither"),
                        DSConfig::isResourceLocation);

        mobWhitelist = builder
                .comment("If non-empty, ONLY these mob IDs will be force-spawned",
                        "Takes priority over blacklist")
                .defineListAllowEmpty(List.of("mobWhitelist"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        dimensionSpecificMobs = builder
                .comment("When enabled, periodic spawning only picks mobs that naturally spawn",
                        "in the current dimension's biomes (e.g. blazes only in nether structures)",
                        "Only affects periodic spawning; event-based spawning already uses vanilla's biome rules")
                .define("dimensionSpecificMobs", true);

        useStructureSpawnOverrides = builder
                .comment("Prefer a structure's own mob list when it declares one",
                        "This is how vanilla makes nether fortresses spawn blazes and wither skeletons,",
                        "and most structure mods declare their own lists too",
                        "Falls back to the biome list when a structure declares nothing")
                .define("useStructureSpawnOverrides", true);

        honorEmptySpawnOverrides = builder
                .comment("When a structure explicitly defines an empty monster spawn override list,",
                        "honor it as intentionally peaceful instead of falling back to biome or",
                        "global mob lists")
                .define("honorEmptySpawnOverrides", true);

        maxSpawnableMaxHealth = builder
                .comment("Never spawn a mob whose base max health exceeds this value",
                        "Catches modded bosses that are registered as ordinary monsters",
                        "Set to 0 to disable this guard")
                .defineInRange("maxSpawnableMaxHealth", 100.0D, 0.0D, 100000.0D);

        respectSpawnRules = builder
                .comment("Also apply each mob's own spawn rules (light level, block type, biome)",
                        "WARNING: enabling this largely defeats the purpose of the mod, since the",
                        "light-level check is exactly what it exists to bypass",
                        "The placement-type check (land vs water vs lava) is always applied regardless")
                .define("respectSpawnRules", false);

        builder.pop();

        builder.comment("Other Settings").push("other");

        dimensionMode = builder
                .comment("How the dimension filter is interpreted",
                        "ALLOWLIST - only dimensions in allowedDimensions are active",
                        "DENYLIST  - every dimension is active except those in deniedDimensions",
                        "ALL       - every dimension is active",
                        "Changed default in 1.2.0: DENYLIST, so that modded dimensions work with no setup")
                .defineEnum("dimensionMode", DimensionMode.DENYLIST);

        allowedDimensions = builder
                .comment("Dimensions where the mod is active (ALLOWLIST mode only)")
                .defineListAllowEmpty(List.of("allowedDimensions"),
                        () -> List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"),
                        DSConfig::isResourceLocation);

        deniedDimensions = builder
                .comment("Dimensions where the mod is NOT active (DENYLIST mode only)")
                .defineListAllowEmpty(List.of("deniedDimensions"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        bufferRadius = builder
                .comment("Extra blocks around structure bounding box to consider 'inside'",
                        "0 = strict bounding box only")
                .defineInRange("bufferRadius", 0, 0, 16);

        debugLogging = builder
                .comment("Log each spawn override to the server console")
                .define("debugLogging", false);

        builder.pop();

        builder.comment("Periodic Spawning (for daytime and interior spawns)").push("periodicSpawning");

        periodicSpawningEnabled = builder
                .comment("Enable periodic forced spawning inside dangerous structures",
                        "This allows hostile mobs to spawn even during daytime when vanilla wouldn't attempt spawns")
                .define("enabled", true);

        periodicSpawnInterval = builder
                .comment("Ticks between periodic spawn attempts (20 ticks = 1 second)")
                .defineInRange("spawnInterval", 200, 20, 6000);

        periodicSpawnCap = builder
                .comment("Maximum hostile mobs the periodic spawner will maintain per structure")
                .defineInRange("spawnCapPerStructure", 8, 1, 64);

        maxPositionAttempts = builder
                .comment("Maximum random position attempts per structure per spawn cycle")
                .defineInRange("maxPositionAttempts", 10, 1, 20);

        minPlayerDistance = builder
                .comment("Minimum distance (blocks) from any player for periodic spawns",
                        "Prevents mobs from spawning directly on top of players",
                        "0 = no minimum distance",
                        "Note: Initial population ignores this setting to guarantee structures are populated on discovery")
                .defineInRange("minPlayerDistance", 6, 0, 48);

        chunkSearchRadius = builder
                .comment("Chunk radius around each player used to seed structure discovery",
                        "Discovery is event-driven since 1.2.0, so this only affects the initial",
                        "sweep performed when a player joins or changes dimension")
                .defineInRange("chunkSearchRadius", 4, 2, 8);

        randomizeInterval = builder
                .comment("Add +/- 25% jitter to spawn interval to prevent synchronized waves")
                .define("randomizeInterval", true);

        useStructurePieces = builder
                .comment("Spawn within individual structure pieces instead of the full bounding box",
                        "Greatly improves spawn accuracy for sprawling structures like fortresses")
                .define("useStructurePieces", true);

        weightPiecesByArea = builder
                .comment("When useStructurePieces is enabled, prefer larger pieces (rooms) over smaller ones (corridors)")
                .define("weightPiecesByArea", true);

        useVanillaSpawnWeights = builder
                .comment("Respect vanilla spawn weights when picking mob types",
                        "When false, all eligible mobs are equally likely")
                .define("useVanillaSpawnWeights", true);

        packSpawning = builder
                .comment("Spawn mobs in packs (groups) matching vanilla pack sizes")
                .define("packSpawning", true);

        maxPackSize = builder
                .comment("Maximum pack size regardless of biome data")
                .defineInRange("maxPackSize", 4, 1, 8);

        scaleCapByStructureSize = builder
                .comment("Scale the spawn cap based on structure footprint area",
                        "Larger structures get higher caps; smaller structures use the base cap")
                .define("scaleCapByStructureSize", false);

        mobsPerChunkArea = builder
                .comment("When scaleCapByStructureSize is enabled, mobs per 16x16 footprint area")
                .defineInRange("mobsPerChunkArea", 3, 1, 16);

        maxScaledCap = builder
                .comment("When scaleCapByStructureSize is enabled, absolute maximum cap")
                .defineInRange("maxScaledCap", 32, 1, 128);

        fireMode = builder
                .comment("How mod-spawned mobs resist burning",
                        "NONE                 - no protection; undead burn in daylight as usual",
                        "SUNLIGHT_ONLY        - suppress sunlight ignition only; lava, fire and Fire Aspect still work",
                        "FULL_FIRE_RESISTANCE - permanent Fire Resistance (the v1.1.1 behaviour)",
                        "Changed default in 1.2.0: was equivalent to FULL_FIRE_RESISTANCE",
                        "If the mod 'Mob Sunscreen' is installed it already handles sun-burning; consider NONE")
                .defineEnum("fireMode", FireMode.SUNLIGHT_ONLY);

        persistentMobs = builder
                .comment("Make mod-spawned mobs persistent (never despawn)",
                        "WARNING: Can cause entity accumulation if mobs are never killed")
                .define("persistentMobs", false);

        nightSpawnMultiplier = builder
                .comment("Spawn frequency multiplier at night (divides the interval)",
                        "1.0 = same rate day and night, 2.0 = twice as fast at night",
                        "Evaluated per dimension; dimensions with a fixed time of day are never 'night'")
                .defineInRange("nightSpawnMultiplier", 1.0, 1.0, 4.0);

        openAirSpawns = builder
                .comment("Whether mobs may spawn at sky-exposed positions inside a structure",
                        "NEVER      - skip any position that can see the sky (the v1.1.1 behaviour)",
                        "NIGHT_ONLY - allow sky-exposed spawns only at night",
                        "ALWAYS     - always allow sky-exposed spawns",
                        "NEVER means open-air structures such as villages, outposts and surface towns",
                        "receive no periodic spawns at all. If your pack is mostly surface structures,",
                        "NIGHT_ONLY is usually what you want.")
                .defineEnum("openAirSpawns", OpenAirMode.NEVER);

        initialPopulationEnabled = builder
                .comment("Spawn a group of mobs the first time a structure is discovered",
                        "Guarantees structures are populated even when periodic spawning is unreliable",
                        "Note: Ignores minPlayerDistance to ensure mobs are present when players arrive")
                .define("initialPopulationEnabled", true);

        initialPopulationMin = builder
                .comment("Minimum mobs to spawn during initial population")
                .defineInRange("initialPopulationMin", 3, 1, 16);

        initialPopulationMax = builder
                .comment("Maximum mobs to spawn during initial population")
                .defineInRange("initialPopulationMax", 6, 1, 32);

        initialPopulationMemory = builder
                .comment("How long the 'already populated' flag survives",
                        "SESSION - forgotten on server stop, so every restart repopulates every structure",
                        "WORLD   - saved per dimension in the world folder (recommended)",
                        "Changed default in 1.2.0: was equivalent to SESSION",
                        "Use /ds forget to clear nearby flags manually")
                .defineEnum("initialPopulationMemory", PopulationMemory.WORLD);

        periodicSpawnType = builder
                .comment("MobSpawnType used when Dangerous Structures spawns mobs",
                        "NATURAL       - standard natural spawning (hooks mods like Apotheosis bosses)",
                        "REINFORCEMENT - fires Forge spawn events while avoiding surface natural-only hooks")
                .defineEnum("periodicSpawnType", DSEnums.SpawnTypeMode.NATURAL);

        builder.pop();

        builder.comment("Performance",
                "Tuning knobs for structure discovery and position scanning.",
                "The defaults are sized for a heavily modded server; raise them only if",
                "structures are being discovered too slowly.").push("performance");

        discoveryChunkBudget = builder
                .comment("Maximum chunks scanned for structures per tick, per dimension")
                .defineInRange("discoveryChunkBudget", 8, 1, 128);

        resolveUnloadedStructureStarts = builder
                .comment("Allow loading a structure's origin chunk when it is out of view distance",
                        "Needed for structures larger than the view distance (large dungeon and town mods),",
                        "otherwise those structures are never discovered when approached from an edge",
                        "Disabling this removes all chunk loading from discovery at the cost of missed structures")
                .define("resolveUnloadedStructureStarts", true);

        unloadedStartResolvesPerTick = builder
                .comment("Maximum origin-chunk loads permitted per tick when the above is enabled")
                .defineInRange("unloadedStartResolvesPerTick", 2, 1, 16);

        maxColumnScanHeight = builder
                .comment("Maximum vertical blocks scanned per column when looking for a floor",
                        "Tall structures otherwise cost hundreds of block reads per spawn attempt")
                .defineInRange("maxColumnScanHeight", 48, 8, 384);

        maxFloorsPerColumn = builder
                .comment("Stop scanning a column after this many valid floors have been found")
                .defineInRange("maxFloorsPerColumn", 8, 1, 64);

        initialPopulationScanAttempts = builder
                .comment("Column scan attempts used to build the initial population candidate pool")
                .defineInRange("initialPopulationScanAttempts", 50, 1, 200);

        nearbyFloorRetries = builder
                .comment("Attempts to find a floor near the pack leader for each additional pack member")
                .defineInRange("nearbyFloorRetries", 8, 1, 32);

        packSearchRadius = builder
                .comment("Horizontal radius searched for pack member positions")
                .defineInRange("packSearchRadius", 4, 1, 16);

        builder.pop();

        builder.comment("Armor",
                "Equip hostile mobs spawned by this mod with randomized armor",
                "Applies to both periodic spawns and event-intercepted spawns").push("armor");

        armorEnabled = builder
                .comment("Equip hostile mobs spawned by this mod with randomized armor")
                .define("armorEnabled", true);

        armorChance = builder
                .comment("Chance (0.0 to 1.0) that a given mob receives any armor at all",
                        "1.0 reproduces the pre-1.2.0 behaviour where every mob was equipped")
                .defineInRange("armorChance", 1.0, 0.0, 1.0);

        armorPiecesMin = builder
                .comment("Minimum number of armor pieces to equip (of 4)")
                .defineInRange("armorPiecesMin", 4, 0, 4);

        armorPiecesMax = builder
                .comment("Maximum number of armor pieces to equip (of 4)")
                .defineInRange("armorPiecesMax", 4, 0, 4);

        armorOverwriteExisting = builder
                .comment("Replace equipment the mob already has",
                        "Leaving this false preserves vanilla hard-difficulty enchanted gear and any",
                        "equipment applied by other mods; only empty slots are filled",
                        "Changed default in 1.2.0: previously always overwrote")
                .define("armorOverwriteExisting", false);

        armorDropChance = builder
                .comment("Chance (0.0 to 1.0) for each armor piece to drop on death",
                        "Vanilla default is ~0.085 (8.5%). Set to 0.0 to prevent drops.")
                .defineInRange("armorDropChance", 0.085, 0.0, 1.0);

        allowLeather = builder.comment("Include leather armor in the random pool").define("allowLeather", true);
        allowChainmail = builder.comment("Include chainmail armor in the random pool").define("allowChainmail", true);
        allowIron = builder.comment("Include iron armor in the random pool").define("allowIron", true);
        allowGold = builder.comment("Include gold armor in the random pool").define("allowGold", true);
        allowDiamond = builder.comment("Include diamond armor in the random pool").define("allowDiamond", true);
        allowNetherite = builder.comment("Include netherite armor in the random pool").define("allowNetherite", false);

        builder.comment("Relative selection weight for each armor tier.",
                "All weights are 1 by default, which makes every enabled tier equally likely --",
                "the pre-1.2.0 behaviour. For a gentler curve try leather 8 / chainmail 4 /",
                "iron 3 / gold 2 / diamond 1.").push("tierWeights");

        weightLeather = builder.defineInRange("leather", 1, 0, 1000);
        weightChainmail = builder.defineInRange("chainmail", 1, 0, 1000);
        weightIron = builder.defineInRange("iron", 1, 0, 1000);
        weightGold = builder.defineInRange("gold", 1, 0, 1000);
        weightDiamond = builder.defineInRange("diamond", 1, 0, 1000);
        weightNetherite = builder.defineInRange("netherite", 1, 0, 1000);

        builder.pop();
        builder.pop();

        builder.comment("Environmental Effects",
                "Atmospheric effects applied to players inside dangerous structures").push("environmentalEffects");

        applyDarknessEffect = builder
                .comment("Apply the Darkness effect (like the Warden) to players inside dangerous structures")
                .define("applyDarknessEffect", false);

        darknessAmplifier = builder
                .comment("Amplifier level for the Darkness effect (0 = level I, 1 = level II, etc.)")
                .defineInRange("darknessAmplifier", 0, 0, 4);

        playAmbientSounds = builder
                .comment("Play ominous ambient sounds to players inside dangerous structures")
                .define("playAmbientSounds", false);

        ambientSoundInterval = builder
                .comment("Ticks between ambient sound plays (20 ticks = 1 second)")
                .defineInRange("ambientSoundInterval", 400, 40, 2400);

        builder.pop();

        builder.comment("Elite Mob Spawns",
                "Rare enhanced mobs with boosted stats and optional affixes").push("eliteSpawns");

        eliteSpawnsEnabled = builder
                .comment("Enable rare elite mob spawns with enhanced stats")
                .define("enabled", false);

        eliteCompatMode = builder
                .comment("What to do when another mod already provides elite/affix mobs",
                        "AUTO      - stand down when Apotheosis is installed (recommended)",
                        "FORCE_ON  - always run this mod's elite system",
                        "FORCE_OFF - never run this mod's elite system")
                .defineEnum("compatMode", EliteCompatMode.AUTO);

        eliteSpawnChance = builder
                .comment("Chance (0.0 to 1.0) for each spawn to be an elite")
                .defineInRange("spawnChance", 0.02, 0.0, 1.0);

        eliteHealthMultiplier = builder
                .comment("Health multiplier for elite mobs",
                        "Applied as an attribute modifier, so it composes with other mods",
                        "instead of overwriting the base value")
                .defineInRange("healthMultiplier", 2.0, 1.0, 10.0);

        eliteDamageMultiplier = builder
                .comment("Damage multiplier for elite mobs",
                        "Applied to outgoing damage, so it also affects mobs with no melee",
                        "attack attribute such as skeletons and creepers")
                .defineInRange("damageMultiplier", 1.5, 1.0, 10.0);

        eliteGlowingEffect = builder
                .comment("Give elite mobs the glowing effect (visible through walls)")
                .define("glowingEffect", true);

        eliteNamePrefix = builder
                .comment("Name prefix for elite mobs (empty = no prefix)")
                .define("namePrefix", "Elite");

        eliteNameMode = builder
                .comment("How elite names are composed",
                        "NONE, PREFIX (e.g. 'Elite Zombie'), AFFIX (e.g. 'Blazing Zombie'),",
                        "or AFFIX_AND_PREFIX (e.g. 'Elite Blazing Zombie')")
                .defineEnum("nameMode", EliteNameMode.PREFIX);

        eliteNameVisible = builder
                .comment("Show the elite name tag through walls at a distance")
                .define("nameVisible", true);

        eliteBonusXP = builder
                .comment("Bonus XP dropped by elite mobs when killed by a player")
                .defineInRange("bonusXP", 20, 0, 500);

        eliteAffixesEnabled = builder
                .comment("Give elite mobs randomized affixes with distinct abilities")
                .define("affixesEnabled", false);

        eliteAffixCountMin = builder
                .comment("Minimum affixes per elite")
                .defineInRange("affixCountMin", 1, 0, 8);

        eliteAffixCountMax = builder
                .comment("Maximum affixes per elite")
                .defineInRange("affixCountMax", 2, 0, 8);

        eliteAffixBlacklist = builder
                .comment("Affix IDs to exclude, e.g. [\"dangerousstructures:volatile\"]",
                        "Run /ds affixes to list every available affix")
                .defineListAllowEmpty(List.of("affixBlacklist"),
                        Collections::emptyList, DSConfig::isResourceLocation);

        eliteLootTable = builder
                .comment("Loot table rolled when an elite is killed by a player",
                        "Leave empty to disable bonus loot. Override it with a datapack to",
                        "control elite rewards without touching this config.",
                        "The table is rolled with the chest parameter set, so it must not live",
                        "under loot_tables/entities/ - mods that inject mob drops key off that",
                        "path and would add pools this context cannot satisfy.")
                .define("lootTable", ELITE_LOOT_TABLE);

        builder.pop();

        builder.comment("Difficulty Scaling",
                "Scale spawn rates and caps based on game difficulty").push("difficultyScaling");

        difficultyScalingEnabled = builder
                .comment("Enable difficulty-based scaling of spawn cap and interval")
                .define("enabled", true);

        easyCapMultiplier = builder
                .comment("Spawn cap multiplier on Easy difficulty")
                .defineInRange("easyCapMultiplier", 0.5, 0.1, 4.0);

        normalCapMultiplier = builder
                .comment("Spawn cap multiplier on Normal difficulty")
                .defineInRange("normalCapMultiplier", 1.0, 0.1, 4.0);

        hardCapMultiplier = builder
                .comment("Spawn cap multiplier on Hard difficulty")
                .defineInRange("hardCapMultiplier", 1.5, 0.1, 4.0);

        easyIntervalMultiplier = builder
                .comment("Spawn interval multiplier on Easy difficulty (higher = slower spawns)")
                .defineInRange("easyIntervalMultiplier", 1.5, 0.25, 4.0);

        normalIntervalMultiplier = builder
                .comment("Spawn interval multiplier on Normal difficulty")
                .defineInRange("normalIntervalMultiplier", 1.0, 0.25, 4.0);

        hardIntervalMultiplier = builder
                .comment("Spawn interval multiplier on Hard difficulty (lower = faster spawns)")
                .defineInRange("hardIntervalMultiplier", 0.75, 0.25, 4.0);

        builder.pop();

        SPEC = builder.build();
    }

    private static boolean isResourceLocation(Object o) {
        return o instanceof String s && ResourceLocation.tryParse(s) != null;
    }

    /** Rebuild parsed caches from config values. Called on config load/reload. */
    public static void refresh() {
        parsedStructureWhitelist = parse(structureWhitelist.get(), "structureWhitelist");
        parsedStructureTagWhitelist = parse(structureTagWhitelist.get(), "structureTagWhitelist");
        parsedStructureBlacklist = parse(structureBlacklist.get(), "structureBlacklist");
        parsedStructureTagBlacklist = parse(structureTagBlacklist.get(), "structureTagBlacklist");
        parsedMobBlacklist = parse(mobBlacklist.get(), "mobBlacklist");
        parsedMobWhitelist = parse(mobWhitelist.get(), "mobWhitelist");
        parsedAllowedDimensions = parse(allowedDimensions.get(), "allowedDimensions");
        parsedDeniedDimensions = parse(deniedDimensions.get(), "deniedDimensions");
        parsedEliteAffixBlacklist = parse(eliteAffixBlacklist.get(), "eliteAffixBlacklist");
        parsedVillageKeywords = villageKeywords.get().stream()
                .map(String::trim)
                .filter(k -> !k.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        DIMENSION_CACHE.clear();
    }

    private static Set<ResourceLocation> parse(List<? extends String> list, String configKey) {
        return list.stream()
                .map(s -> {
                    ResourceLocation rl = ResourceLocation.tryParse(s);
                    if (rl == null) {
                        DangerousStructures.LOGGER.warn(
                                "[DangerousStructures] Invalid ResourceLocation '{}' in config key '{}', skipping",
                                s, configKey);
                    }
                    return rl;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static Set<ResourceLocation> getStructureWhitelist() { return parsedStructureWhitelist; }
    public static Set<ResourceLocation> getStructureTagWhitelist() { return parsedStructureTagWhitelist; }
    public static Set<ResourceLocation> getStructureBlacklist() { return parsedStructureBlacklist; }
    public static Set<ResourceLocation> getStructureTagBlacklist() { return parsedStructureTagBlacklist; }
    public static Set<ResourceLocation> getMobWhitelist() { return parsedMobWhitelist; }
    public static Set<ResourceLocation> getMobBlacklist() { return parsedMobBlacklist; }
    public static Set<ResourceLocation> getAllowedDimensions() { return parsedAllowedDimensions; }
    public static Set<ResourceLocation> getDeniedDimensions() { return parsedDeniedDimensions; }
    public static Set<ResourceLocation> getEliteAffixBlacklist() { return parsedEliteAffixBlacklist; }
    public static Set<String> getVillageKeywords() { return parsedVillageKeywords; }

    public static boolean isEntityAllowed(EntityType<?> type) {
        ResourceLocation id = EntityType.getKey(type);
        if (!parsedMobWhitelist.isEmpty()) {
            return parsedMobWhitelist.contains(id);
        }
        if (!parsedMobBlacklist.isEmpty()) {
            return !parsedMobBlacklist.contains(id);
        }
        return true;
    }

    public static boolean isDimensionAllowed(ResourceKey<Level> dimension) {
        Boolean cached = DIMENSION_CACHE.get(dimension);
        if (cached != null) return cached;
        boolean result = dimensionMatches(dimensionMode.get(), dimension.location(),
                parsedAllowedDimensions, parsedDeniedDimensions);
        DIMENSION_CACHE.put(dimension, result);
        return result;
    }

    /** Pure form of the dimension filter, extracted so it can be unit-tested. */
    public static boolean dimensionMatches(DimensionMode mode, ResourceLocation dimension,
                                           Set<ResourceLocation> allowed, Set<ResourceLocation> denied) {
        return switch (mode) {
            case ALL -> true;
            case ALLOWLIST -> allowed.contains(dimension);
            case DENYLIST -> !denied.contains(dimension);
        };
    }
}
