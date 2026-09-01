package com.otectus.dangerousstructures.spawn;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnMathTest {

    /**
     * The v1.1.1 jitter could only ever produce a negative offset, so intervals only ever got
     * longer even though the config documented a two-sided spread. This is the regression test
     * for that; it is only possible because the maths no longer reads config statics.
     */
    @Test
    void applyJitter_isSymmetricAroundTheBaseInterval() {
        RandomSource random = RandomSource.create(1234L);
        int base = 200;

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        long sum = 0;
        int samples = 20000;

        for (int i = 0; i < samples; i++) {
            int value = SpawnMath.applyJitter(base, random);
            min = Math.min(min, value);
            max = Math.max(max, value);
            sum += value;
        }

        assertTrue(min >= 150, "jitter should not go below -25%, saw " + min);
        assertTrue(max <= 250, "jitter should not go above +25%, saw " + max);
        assertTrue(min < base, "jitter should sometimes shorten the interval, min was " + min);
        assertTrue(max > base, "jitter should sometimes lengthen the interval, max was " + max);

        double mean = (double) sum / samples;
        assertTrue(Math.abs(mean - base) < 4.0,
                "jitter should be centred on the base interval, mean was " + mean);
    }

    @Test
    void applyJitter_neverFallsBelowTheFloor() {
        RandomSource random = RandomSource.create(7L);
        for (int i = 0; i < 1000; i++) {
            assertTrue(SpawnMath.applyJitter(20, random) >= SpawnMath.MIN_INTERVAL_TICKS);
        }
    }

    @Test
    void effectiveInterval_appliesDifficultyThenNightBoost() {
        assertEquals(200, SpawnMath.effectiveInterval(200, 1.0, false, 1.0));
        assertEquals(300, SpawnMath.effectiveInterval(200, 1.5, false, 1.0));
        assertEquals(150, SpawnMath.effectiveInterval(200, 0.75, false, 1.0));
        // Night halves the already-scaled interval.
        assertEquals(100, SpawnMath.effectiveInterval(200, 1.0, true, 2.0));
        // A multiplier of 1.0 means no night boost at all.
        assertEquals(200, SpawnMath.effectiveInterval(200, 1.0, true, 1.0));
    }

    @Test
    void effectiveInterval_respectsTheFloor() {
        assertEquals(SpawnMath.MIN_INTERVAL_TICKS,
                SpawnMath.effectiveInterval(20, 0.25, true, 4.0));
    }

    @Test
    void effectiveCap_scalesWithDifficulty() {
        assertEquals(8, SpawnMath.effectiveCap(8, 1.0, false, 0, 0, 3, 32));
        assertEquals(4, SpawnMath.effectiveCap(8, 0.5, false, 0, 0, 3, 32));
        assertEquals(12, SpawnMath.effectiveCap(8, 1.5, false, 0, 0, 3, 32));
        assertEquals(1, SpawnMath.effectiveCap(1, 0.1, false, 0, 0, 3, 32),
                "cap must never scale below 1");
    }

    @Test
    void effectiveCap_scalesWithFootprintButNeverBelowBaseOrAboveMax() {
        // A 64x64 structure is 5x5 chunk-areas by this formula: (64/16+1) squared = 25.
        assertEquals(25 * 3, SpawnMath.effectiveCap(8, 1.0, true, 64, 64, 3, 128));

        // Small structures keep the base cap rather than being scaled down.
        assertEquals(8, SpawnMath.effectiveCap(8, 1.0, true, 8, 8, 1, 128));

        // The absolute maximum wins.
        assertEquals(32, SpawnMath.effectiveCap(8, 1.0, true, 512, 512, 16, 32));
    }
}
