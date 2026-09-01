package com.otectus.dangerousstructures.compat;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.config.DSEnums.EliteCompatMode;
import com.otectus.dangerousstructures.config.DSEnums.FireMode;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects mods this one is known to interact badly with, and reports what was done about it.
 *
 * <p>The policy is to log and stand down, never to fight. Raising event priority to beat a
 * spawn limiter, or re-adding a spawn another mod cancelled, is how a mod ends up blamed for
 * a server's tick time.
 *
 * <p>Mod IDs here were read from the jars themselves rather than guessed.
 */
public final class CompatReport {

    private CompatReport() {
    }

    public static final String APOTHEOSIS = "apotheosis";
    public static final String APTWEAKS_SPAWN = "adaptive_performance_tweaks_spawn";
    public static final String ANTI_MOB_FARM = "anti_mob_farm";
    public static final String RESPAWNING_STRUCTURES = "respawningstructures";
    public static final String MOB_SUNSCREEN = "mobsunscreen";
    public static final String STRUCTURE_ESSENTIALS = "structureessentials";

    private static volatile boolean detected = false;
    private static volatile boolean apotheosisLoaded = false;
    private static volatile List<String> notes = List.of();

    /** Run once the mod list is final. Safe from {@code ServerAboutToStartEvent} onwards. */
    public static void detect() {
        ModList mods = ModList.get();
        apotheosisLoaded = mods.isLoaded(APOTHEOSIS);

        List<String> found = new ArrayList<>();

        if (apotheosisLoaded) {
            found.add("Apotheosis detected: it already spawns named, glowing, geared elite mobs. "
                    + (elitesSuppressed()
                    ? "This mod's elite system has stood down (eliteSpawns.compatMode=AUTO). "
                      + "Set compatMode=FORCE_ON to run both."
                    : "Both elite systems are active; expect overlapping elites."));
        }

        if (mods.isLoaded(APTWEAKS_SPAWN)) {
            found.add("Adaptive Performance Tweaks (Spawn) detected: it caps and throttles spawns "
                    + "globally and will veto some of this mod's spawns. Watch the "
                    + "'blocked by another mod' counter in /ds spawns; if it is high, add the "
                    + "affected mobs to APTweaks' own allowList.");
        }

        if (mods.isLoaded(ANTI_MOB_FARM)) {
            found.add("Anti Mob Farm detected: it reduces loot and XP after repeated kills in one "
                    + "chunk, which is exactly the pattern this mod encourages. Players may see "
                    + "diminishing rewards when farming a single structure.");
        }

        if (mods.isLoaded(RESPAWNING_STRUCTURES)) {
            found.add("Respawning Structures detected: it also buffs mobs inside structures. "
                    + "Consider lowering this mod's armor settings to avoid stacking difficulty. "
                    + "Use /ds forget after a structure regenerates so it repopulates.");
        }

        if (mods.isLoaded(MOB_SUNSCREEN) && DSConfig.fireMode.get() != FireMode.NONE) {
            found.add("Mob Sunscreen detected: it already governs mob sun-burning, so "
                    + "periodicSpawning.fireMode is redundant. Consider fireMode=NONE.");
        }

        if (mods.isLoaded(STRUCTURE_ESSENTIALS)) {
            found.add("Structure Essentials detected: it rewrites structure placement and lookup. "
                    + "Structure detection here reads whatever it produces, so no action is needed.");
        }

        notes = List.copyOf(found);
        detected = true;
    }

    public static List<String> notes() {
        return notes;
    }

    public static boolean hasRun() {
        return detected;
    }

    public static boolean isApotheosisLoaded() {
        return apotheosisLoaded;
    }

    /** True when this mod's elite system deliberately stood down for another mod. */
    public static boolean elitesSuppressed() {
        return DSConfig.eliteCompatMode.get() == EliteCompatMode.AUTO && apotheosisLoaded;
    }

    /** The single decision point for whether elites run at all. */
    public static boolean elitesActive() {
        EliteCompatMode mode = DSConfig.eliteCompatMode.get();
        if (mode == EliteCompatMode.FORCE_OFF) return false;
        if (!DSConfig.eliteSpawnsEnabled.get()) return false;
        if (mode == EliteCompatMode.FORCE_ON) return true;
        return !apotheosisLoaded;
    }

    public static void reset() {
        detected = false;
        apotheosisLoaded = false;
        notes = List.of();
    }
}
