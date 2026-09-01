package com.otectus.dangerousstructures.spawn;

import net.minecraft.util.RandomSource;

/**
 * Pure spawn-timing and cap arithmetic.
 *
 * <p>Every method here takes primitives rather than reading {@code DSConfig} statics, which
 * is what makes this class unit-testable: Forge config values throw when read before the
 * spec is bound, so anything that touches them cannot run under JUnit.
 */
public final class SpawnMath {

    private SpawnMath() {
    }

    /** Floor for any computed spawn interval. */
    public static final int MIN_INTERVAL_TICKS = 20;

    /**
     * Base interval after difficulty scaling and the optional night boost.
     */
    public static int effectiveInterval(int base, double difficultyMultiplier,
                                        boolean night, double nightMultiplier) {
        int interval = Math.max(MIN_INTERVAL_TICKS, (int) (base * difficultyMultiplier));
        if (night && nightMultiplier > 1.0) {
            interval = Math.max(MIN_INTERVAL_TICKS, (int) (interval / nightMultiplier));
        }
        return interval;
    }

    /**
     * Apply symmetric +/-25% jitter so spawn cycles across structures do not synchronise.
     *
     * <p>v1.1.1 only ever produced a negative offset, so intervals could only ever lengthen
     * despite the config documenting a two-sided spread.
     */
    public static int applyJitter(int interval, RandomSource random) {
        int span = Math.max(1, interval / 4);
        int offset = random.nextInt(span * 2 + 1) - span;
        return Math.max(MIN_INTERVAL_TICKS, interval + offset);
    }

    /**
     * Spawn cap after difficulty scaling and optional structure-footprint scaling.
     */
    public static int effectiveCap(int base, double difficultyMultiplier, boolean scaleBySize,
                                   int xSpan, int zSpan, int mobsPerChunkArea, int maxScaledCap) {
        int cap = Math.max(1, (int) (base * difficultyMultiplier));
        if (scaleBySize) {
            int chunkArea = (xSpan / 16 + 1) * (zSpan / 16 + 1);
            int scaled = chunkArea * mobsPerChunkArea;
            cap = Math.min(maxScaledCap, Math.max(cap, scaled));
        }
        return cap;
    }
}
