package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.config.DSConfig;
import com.otectus.dangerousstructures.profile.ResolvedProfile;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;

/**
 * One discovered structure instance that is currently near a player.
 *
 * <p>Holding these in an index is what removes the per-tick registry sweep: the spawner walks
 * a few hundred already-resolved instances instead of re-asking the structure manager about
 * every registered structure in every nearby chunk, twenty times a second.
 */
public final class ActiveStructure {

    public final ResourceLocation id;
    public final Structure structure;
    public final StructureStart start;
    public final BoundingBox bounds;
    public final long startChunkPos;

    /**
     * Datapack tuning for this structure, resolved once at index time. Profiles can only
     * change during a datapack reload, and that clears the whole index.
     */
    public final ResolvedProfile profile;

    /** Loaded chunks that reference this instance; the instance is dropped when this empties. */
    private final LongOpenHashSet referencingChunks = new LongOpenHashSet();

    private final WeightedBoxPicker pieces;

    /** Server tick at which this structure is next eligible for a periodic spawn. */
    private int nextSpawnTick;

    private boolean initialPopulationChecked;

    public ActiveStructure(ResourceLocation id, Structure structure, StructureStart start,
                           long startChunkPos, ResolvedProfile profile) {
        this.id = id;
        this.profile = profile;
        this.structure = structure;
        this.start = start;
        this.startChunkPos = startChunkPos;
        this.bounds = start.getBoundingBox();

        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            boxes.add(piece.getBoundingBox());
        }
        if (boxes.isEmpty()) {
            boxes.add(this.bounds);
        }
        this.pieces = WeightedBoxPicker.of(boxes, DSConfig.weightPiecesByArea.get());
    }

    /** Boxes to spawn within: individual pieces, or the whole bounding box. */
    public WeightedBoxPicker spawnBoxes() {
        return pieces;
    }

    public boolean hasPieces() {
        return !start.getPieces().isEmpty();
    }

    public void addReference(long chunkPos) {
        referencingChunks.add(chunkPos);
    }

    /** Returns true when the last referencing chunk has gone and this instance should be dropped. */
    public boolean removeReference(long chunkPos) {
        referencingChunks.remove(chunkPos);
        return referencingChunks.isEmpty();
    }

    public int referenceCount() {
        return referencingChunks.size();
    }

    public int nextSpawnTick() {
        return nextSpawnTick;
    }

    public void scheduleNextSpawn(int tick) {
        this.nextSpawnTick = tick;
    }

    public boolean initialPopulationChecked() {
        return initialPopulationChecked;
    }

    public void markInitialPopulationChecked() {
        this.initialPopulationChecked = true;
    }

    /** Allow the initial-population pass to run again, backing {@code /ds forget}. */
    public void resetInitialPopulation() {
        this.initialPopulationChecked = false;
    }
}
