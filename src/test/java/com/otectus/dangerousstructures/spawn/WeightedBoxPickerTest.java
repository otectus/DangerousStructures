package com.otectus.dangerousstructures.spawn;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeightedBoxPickerTest {

    private static BoundingBox box(int size) {
        return new BoundingBox(0, 0, 0, size - 1, 4, size - 1);
    }

    @Test
    void emptyPickerReturnsNull() {
        WeightedBoxPicker picker = WeightedBoxPicker.of(List.of(), true);
        assertTrue(picker.isEmpty());
        assertNull(picker.pick(RandomSource.create(1L)));
    }

    @Test
    void singleBoxIsAlwaysReturned() {
        BoundingBox only = box(4);
        WeightedBoxPicker picker = WeightedBoxPicker.of(List.of(only), true);
        RandomSource random = RandomSource.create(1L);
        for (int i = 0; i < 100; i++) {
            assertEquals(only, picker.pick(random));
        }
    }

    @Test
    void areaWeightingFavoursLargerBoxes() {
        // Areas are 4 and 400, so the large box should win roughly 99% of the time.
        BoundingBox small = box(2);
        BoundingBox large = box(20);
        WeightedBoxPicker picker = WeightedBoxPicker.of(List.of(small, large), true);

        RandomSource random = RandomSource.create(42L);
        int largeHits = 0;
        int trials = 20000;
        for (int i = 0; i < trials; i++) {
            if (picker.pick(random) == large) largeHits++;
        }

        double ratio = (double) largeHits / trials;
        assertTrue(ratio > 0.95 && ratio < 1.0,
                "large box should dominate by area, got " + ratio);
    }

    @Test
    void unweightedPickingIsUniform() {
        BoundingBox small = box(2);
        BoundingBox large = box(20);
        WeightedBoxPicker picker = WeightedBoxPicker.of(List.of(small, large), false);

        RandomSource random = RandomSource.create(42L);
        Map<BoundingBox, Integer> counts = new HashMap<>();
        int trials = 20000;
        for (int i = 0; i < trials; i++) {
            counts.merge(picker.pick(random), 1, Integer::sum);
        }

        double ratio = (double) counts.getOrDefault(large, 0) / trials;
        assertTrue(ratio > 0.45 && ratio < 0.55,
                "unweighted picking should be roughly even, got " + ratio);
    }

    @Test
    void zeroAreaBoxesStillGetSelected() {
        // A one-block-wide corridor has span 1x1; it must not fall out of the distribution.
        BoundingBox flat = new BoundingBox(0, 0, 0, 0, 4, 0);
        WeightedBoxPicker picker = WeightedBoxPicker.of(List.of(flat), true);
        assertEquals(1, picker.size());
        assertNotNull(picker.pick(RandomSource.create(3L)));
    }

    @Test
    void everyBoxIsReachable() {
        List<BoundingBox> boxes = List.of(box(3), box(4), box(5));
        WeightedBoxPicker picker = WeightedBoxPicker.of(boxes, true);
        RandomSource random = RandomSource.create(9L);

        Map<BoundingBox, Integer> counts = new HashMap<>();
        for (int i = 0; i < 5000; i++) {
            counts.merge(picker.pick(random), 1, Integer::sum);
        }
        assertEquals(3, counts.size(), "every box should be selected at least once");
    }
}
