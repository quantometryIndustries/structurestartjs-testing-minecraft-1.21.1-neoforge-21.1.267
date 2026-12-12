package com.quantometryindustries.structurestartjs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class DimensionTagRegistry {

    private static final Map<ChunkGenerator, String> GENERATOR_TO_DIM =
            Collections.synchronizedMap(new WeakHashMap<>());

    private DimensionTagRegistry() {}

    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            ChunkGenerator generator = serverLevel.getChunkSource().getGenerator();
            String dimId = serverLevel.dimension().location().toString();
            GENERATOR_TO_DIM.put(generator, dimId);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        GENERATOR_TO_DIM.clear();
        PendingStructureQueue.clear();
    }

    public static String getDimensionId(ChunkGenerator generator) {
        return GENERATOR_TO_DIM.getOrDefault(generator, "minecraft:overworld");
    }
}
