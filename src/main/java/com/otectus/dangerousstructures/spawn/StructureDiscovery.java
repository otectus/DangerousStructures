package com.otectus.dangerousstructures.spawn;

import com.otectus.dangerousstructures.DangerousStructures;
import com.otectus.dangerousstructures.config.DSConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Feeds the {@link StructureIndex} discovery queue from chunk and player events.
 *
 * <p>Every handler here only enqueues a chunk position. Nothing touches neighbouring chunks
 * or resolves anything, because {@code ChunkEvent.Load} in particular fires part-way through
 * chunk promotion and doing real work there risks re-entrancy.
 */
@Mod.EventBusSubscriber(modid = DangerousStructures.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StructureDiscovery {

    private StructureDiscovery() {
    }

    /**
     * Primary trigger: fires once per player per chunk as it enters tracking range, including
     * for chunks that were already loaded before the player arrived.
     */
    @SubscribeEvent
    public static void onChunkWatch(ChunkWatchEvent.Watch event) {
        ServerLevel level = event.getLevel();
        if (!DSConfig.enabled.get()) return;
        if (!DSConfig.isDimensionAllowed(level.dimension())) return;
        StructureIndex.get(level).enqueue(event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        StructureIndex.get(level).forgetChunk(event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            seedAround(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            seedAround(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            seedAround(player);
        }
    }

    /**
     * Queue the chunks already loaded around a player.
     *
     * <p>Chunk-watch events have usually already fired for these by the time a player joins,
     * so without this sweep a relogging player sits in an unindexed area until they move.
     */
    public static void seedAround(ServerPlayer player) {
        if (!DSConfig.enabled.get()) return;
        ServerLevel level = player.serverLevel();
        if (!DSConfig.isDimensionAllowed(level.dimension())) return;

        StructureIndex.LevelIndex index = StructureIndex.get(level);
        BlockPos pos = player.blockPosition();
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        int viewDistance = Math.max(1, level.getServer().getPlayerList().getViewDistance() + 1);
        int radius = Math.min(DSConfig.chunkSearchRadius.get(), viewDistance);

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                index.enqueue(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz));
            }
        }
    }
}
