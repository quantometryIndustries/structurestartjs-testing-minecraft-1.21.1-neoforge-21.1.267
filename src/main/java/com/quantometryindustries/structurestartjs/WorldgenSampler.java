package com.quantometryindustries.structurestartjs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

public final class WorldgenSampler {

    public record SampleResult(
            int chunkX,
            int chunkZ,
            int surfaceY,
            int oceanFloorY,
            String surfaceBiome,
            String caveBiome
    ) {}

    private WorldgenSampler() {}

    public static SampleResult sample(ServerLevel level, int chunkX, int chunkZ) {
        int blockX = (chunkX << 4) + 8;
        int blockZ = (chunkZ << 4) + 8;

        ServerChunkCache chunkSource = level.getChunkSource();
        ChunkGenerator generator = chunkSource.getGenerator();
        RandomState randomState = chunkSource.randomState();

        int surfaceY = generator.getBaseHeight(
                blockX, blockZ, Heightmap.Types.WORLD_SURFACE_WG, level, randomState
        );
        int oceanFloorY = generator.getBaseHeight(
                blockX, blockZ, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState
        );

        Holder<Biome> surfaceHolder = sampleBiomeHolder(generator, randomState, blockX, surfaceY, blockZ);
        Holder<Biome> caveHolder = sampleBiomeHolder(generator, randomState, blockX, -40, blockZ);

        String surfaceBiomeId = biomeId(surfaceHolder);
        String caveBiomeId = biomeId(caveHolder);

        return new SampleResult(chunkX, chunkZ, surfaceY, oceanFloorY, surfaceBiomeId, caveBiomeId);
    }

    public static boolean hasBiomeTag(ServerLevel level, int chunkX, int chunkZ, int y, String tagString) {
        String clean = tagString.startsWith("#") ? tagString.substring(1) : tagString;
        ResourceLocation tagLoc = ResourceLocation.tryParse(clean);
        if (tagLoc == null) return false;

        int blockX = (chunkX << 4) + 8;
        int blockZ = (chunkZ << 4) + 8;

        ServerChunkCache chunkSource = level.getChunkSource();
        Holder<Biome> holder = sampleBiomeHolder(
                chunkSource.getGenerator(), chunkSource.randomState(), blockX, y, blockZ
        );
        if (holder == null) return false;

        TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, tagLoc);
        return holder.is(tagKey);
    }

    private static Holder<Biome> sampleBiomeHolder(
            ChunkGenerator generator, RandomState randomState, int blockX, int y, int blockZ
    ) {
        BiomeSource source = generator.getBiomeSource();
        return source.getNoiseBiome(
                QuartPos.fromBlock(blockX),
                QuartPos.fromBlock(y),
                QuartPos.fromBlock(blockZ),
                randomState.sampler()
        );
    }

    private static String biomeId(Holder<Biome> holder) {
        if (holder == null) return "minecraft:unknown";
        return holder.unwrapKey()
                .map(key -> key.location().toString())
                .orElse("minecraft:unknown");
    }
}
