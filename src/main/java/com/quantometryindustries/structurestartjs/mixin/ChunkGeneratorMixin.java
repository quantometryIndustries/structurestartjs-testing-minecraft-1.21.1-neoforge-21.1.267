package com.quantometryindustries.structurestartjs.mixin;

import com.mojang.logging.LogUtils;
import com.quantometryindustries.structurestartjs.DimensionTagRegistry;
import com.quantometryindustries.structurestartjs.PendingStructureQueue;
import com.quantometryindustries.structurestartjs.PendingStructureQueue.QueuedTicket;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {

    private static final Logger LOGGER = LogUtils.getLogger();

    @Shadow
    @Final
    protected BiomeSource biomeSource;

    @Inject(method = "createStructures", at = @At("TAIL"))
    private void structurestartjs$injectQueuedStructure(
            RegistryAccess registryAccess,
            ChunkGeneratorStructureState structureState,
            StructureManager structureManager,
            ChunkAccess chunk,
            StructureTemplateManager structureTemplateManager,
            CallbackInfo ci
    ) {
        ChunkGenerator self = (ChunkGenerator) (Object) this;
        String dimId = DimensionTagRegistry.getDimensionId(self);

        ChunkPos chunkPos = chunk.getPos();
        QueuedTicket ticket = PendingStructureQueue.poll(dimId, chunkPos.x, chunkPos.z);
        if (ticket == null) return;

        ResourceLocation queuedId = ticket.structureId();
        Registry<Structure> structureRegistry = registryAccess.registryOrThrow(Registries.STRUCTURE);
        Optional<Holder.Reference<Structure>> structureHolder = structureRegistry.getHolder(queuedId);
        if (structureHolder.isEmpty()) {
            PendingStructureQueue.recordResult(dimId, chunkPos.x, chunkPos.z, false);
            LOGGER.warn("[StructureStartJS] Unknown structure {} in {} at [{}, {}]", queuedId, dimId, chunkPos.x, chunkPos.z);
            return;
        }

        Structure structure = structureHolder.get().value();
        LevelHeightAccessor heightAccessor = ticket.hasOverrideY()
                ? expandedHeightAccessor(chunk)
                : chunk;

        StructureStart start = structure.generate(
                registryAccess,
                self,
                this.biomeSource,
                structureState.randomState(),
                structureTemplateManager,
                structureState.getLevelSeed(),
                chunkPos,
                0,
                heightAccessor,
                biome -> true
        );

        boolean valid = start != null && start.isValid();
        PendingStructureQueue.recordResult(dimId, chunkPos.x, chunkPos.z, valid);

        if (valid) {
            if (ticket.hasOverrideY() && !start.getPieces().isEmpty()) {
                int currentMinY = start.getBoundingBox().minY();
                int deltaY = ticket.overrideY() - currentMinY;
                List<StructurePiece> shifted = new ArrayList<>(start.getPieces());
                for (StructurePiece piece : shifted) {
                    piece.move(0, deltaY, 0);
                }
                start = new StructureStart(structure, chunkPos, 0, new PiecesContainer(shifted));
            }

            LOGGER.info("[StructureStartJS] {} in {} at [{}, {}] -> valid=true, pieces={}, box={}",
                    queuedId, dimId, chunkPos.x, chunkPos.z, start.getPieces().size(), start.getBoundingBox());

            SectionPos sectionPos = SectionPos.bottomOf(chunk);
            structureManager.setStartForStructure(sectionPos, structure, start, chunk);
        } else {
            LOGGER.info("[StructureStartJS] {} in {} at [{}, {}] -> valid=false", queuedId, dimId, chunkPos.x, chunkPos.z);
        }
    }

    private static LevelHeightAccessor expandedHeightAccessor(LevelHeightAccessor delegate) {
        int minY = Math.min(delegate.getMinBuildHeight(), -256);
        int maxY = Math.max(delegate.getMaxBuildHeight(), 384);
        int totalHeight = maxY - minY;
        return new LevelHeightAccessor() {
            @Override
            public int getHeight() {
                return totalHeight;
            }

            @Override
            public int getMinBuildHeight() {
                return minY;
            }
        };
    }
}
