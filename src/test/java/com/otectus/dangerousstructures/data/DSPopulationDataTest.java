package com.otectus.dangerousstructures.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DSPopulationDataTest {

    private static final ResourceLocation FORTRESS = new ResourceLocation("minecraft", "fortress");
    private static final ResourceLocation DUNGEON = new ResourceLocation("dungeons_arise", "keep");

    @Test
    void markPopulatedReturnsTrueOnlyTheFirstTime() {
        DSPopulationData data = new DSPopulationData();
        long pos = ChunkPos.asLong(10, -20);

        assertTrue(data.markPopulated(FORTRESS, pos));
        assertFalse(data.markPopulated(FORTRESS, pos));
        assertTrue(data.isPopulated(FORTRESS, pos));
    }

    @Test
    void differentStructuresAtTheSameChunkDoNotCollide() {
        DSPopulationData data = new DSPopulationData();
        long pos = ChunkPos.asLong(4, 4);

        assertTrue(data.markPopulated(FORTRESS, pos));
        assertTrue(data.markPopulated(DUNGEON, pos),
                "a different structure at the same chunk is a separate instance");
        assertTrue(data.isPopulated(FORTRESS, pos));
        assertTrue(data.isPopulated(DUNGEON, pos));
    }

    @Test
    void forgetRemovesOnlyTheTargetedEntry() {
        DSPopulationData data = new DSPopulationData();
        long a = ChunkPos.asLong(1, 1);
        long b = ChunkPos.asLong(2, 2);
        data.markPopulated(FORTRESS, a);
        data.markPopulated(FORTRESS, b);

        assertTrue(data.forget(FORTRESS, a));
        assertFalse(data.isPopulated(FORTRESS, a));
        assertTrue(data.isPopulated(FORTRESS, b));

        assertFalse(data.forget(FORTRESS, a), "forgetting twice is a no-op");
    }

    @Test
    void survivesAnNbtRoundTrip() {
        DSPopulationData original = new DSPopulationData();
        long a = ChunkPos.asLong(100, -100);
        long b = ChunkPos.asLong(-7, 42);
        original.markPopulated(FORTRESS, a);
        original.markPopulated(FORTRESS, b);
        original.markPopulated(DUNGEON, a);

        CompoundTag tag = original.save(new CompoundTag());
        DSPopulationData restored = DSPopulationData.load(tag);

        assertTrue(restored.isPopulated(FORTRESS, a));
        assertTrue(restored.isPopulated(FORTRESS, b));
        assertTrue(restored.isPopulated(DUNGEON, a));
        assertFalse(restored.isPopulated(DUNGEON, b));
        assertEquals(3, restored.totalTracked());
    }

    @Test
    void emptyDataRoundTripsToNothing() {
        DSPopulationData data = new DSPopulationData();
        CompoundTag tag = data.save(new CompoundTag());
        assertTrue(tag.isEmpty());
        assertEquals(0, DSPopulationData.load(tag).totalTracked());
    }

    @Test
    void negativeChunkCoordinatesRoundTripCorrectly() {
        // Chunk positions pack two signed ints into a long; sign handling is easy to get wrong.
        DSPopulationData data = new DSPopulationData();
        long packed = ChunkPos.asLong(-1500, -3000);
        data.markPopulated(FORTRESS, packed);

        DSPopulationData restored = DSPopulationData.load(data.save(new CompoundTag()));
        assertTrue(restored.isPopulated(FORTRESS, packed));
        assertEquals(-1500, ChunkPos.getX(packed));
        assertEquals(-3000, ChunkPos.getZ(packed));
    }
}
