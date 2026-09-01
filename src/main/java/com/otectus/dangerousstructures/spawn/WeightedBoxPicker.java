package com.otectus.dangerousstructures.spawn;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/**
 * Picks a structure piece to spawn in, optionally weighted by floor area so rooms are
 * favoured over corridors.
 *
 * <p>Prefix sums are built once per structure instead of re-summing every piece on every
 * spawn attempt, which is what v1.1.1 did in two separate copy-pasted loops.
 */
public final class WeightedBoxPicker {

    private final BoundingBox[] boxes;
    private final int[] cumulative;
    private final int total;

    private WeightedBoxPicker(BoundingBox[] boxes, int[] cumulative, int total) {
        this.boxes = boxes;
        this.cumulative = cumulative;
        this.total = total;
    }

    public static WeightedBoxPicker of(List<BoundingBox> boxes, boolean weightByArea) {
        BoundingBox[] arr = boxes.toArray(new BoundingBox[0]);
        int[] cumulative = new int[arr.length];
        int running = 0;
        for (int i = 0; i < arr.length; i++) {
            int weight = weightByArea
                    ? Math.max(1, arr[i].getXSpan() * arr[i].getZSpan())
                    : 1;
            running += weight;
            cumulative[i] = running;
        }
        return new WeightedBoxPicker(arr, cumulative, running);
    }

    public int size() {
        return boxes.length;
    }

    public boolean isEmpty() {
        return boxes.length == 0;
    }

    /** Returns null only when there are no boxes at all. */
    public BoundingBox pick(RandomSource random) {
        if (boxes.length == 0) return null;
        if (boxes.length == 1 || total <= 0) return boxes[random.nextInt(boxes.length)];

        int roll = random.nextInt(total);
        int lo = 0;
        int hi = cumulative.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (roll < cumulative[mid]) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return boxes[lo];
    }
}
