package com.otectus.dangerousstructures.spawn;

/**
 * Counters backing {@code /ds spawns}.
 *
 * <p>All reads and writes happen on the server thread: Forge runs the server tick
 * single-threaded and commands execute synchronously on it.
 *
 * <p>{@link #externallyBlocked} is the one that matters in a heavily modded pack. Spawn
 * limiters such as Adaptive Performance Tweaks cancel spawns through the same event this mod
 * fires, and before 1.2.0 that was completely invisible -- the mod simply appeared not to
 * work. Counting it turns a support mystery into one command.
 */
public final class SpawnStats {

    private SpawnStats() {
    }

    private static int totalAttempts;
    private static int successfulSpawns;
    private static int capRejects;
    private static int positionFailures;
    private static int initialPopulations;
    private static int externallyBlocked;
    private static int bossRejects;

    public static void reset() {
        totalAttempts = 0;
        successfulSpawns = 0;
        capRejects = 0;
        positionFailures = 0;
        initialPopulations = 0;
        externallyBlocked = 0;
        bossRejects = 0;
    }

    public static void attempt() { totalAttempts++; }
    public static void success() { successfulSpawns++; }
    public static void capReject() { capRejects++; }
    public static void positionFailure() { positionFailures++; }
    public static void initialPopulation() { initialPopulations++; }
    public static void externalBlock() { externallyBlocked++; }
    public static void bossReject() { bossRejects++; }

    public static int totalAttempts() { return totalAttempts; }
    public static int successfulSpawns() { return successfulSpawns; }
    public static int capRejects() { return capRejects; }
    public static int positionFailures() { return positionFailures; }
    public static int initialPopulations() { return initialPopulations; }
    public static int externallyBlocked() { return externallyBlocked; }
    public static int bossRejects() { return bossRejects; }
}
