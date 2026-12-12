package com.quantometryindustries.structurestartjs;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.quantometryindustries.structurestartjs.WorldgenSampler.SampleResult;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class BridgeDebugCommands {

    private BridgeDebugCommands() {}

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(
            Commands.literal("sbridge")
                .requires(source -> source.hasPermission(2))

                .then(Commands.literal("queue")
                    .then(Commands.argument("structure", ResourceLocationArgument.id())
                        .executes(ctx -> runQueue(ctx, 50, PendingStructureQueue.DEFAULT_Y))
                        .then(Commands.argument("chunksAhead", IntegerArgumentType.integer(1, 120))
                            .executes(ctx -> runQueue(
                                ctx,
                                IntegerArgumentType.getInteger(ctx, "chunksAhead"),
                                PendingStructureQueue.DEFAULT_Y
                            ))
                            .then(Commands.argument("overrideY", IntegerArgumentType.integer(-2032, 2032))
                                .executes(ctx -> runQueue(
                                    ctx,
                                    IntegerArgumentType.getInteger(ctx, "chunksAhead"),
                                    IntegerArgumentType.getInteger(ctx, "overrideY")
                                ))
                            )
                        )
                    )
                )

                .then(Commands.literal("probe")
                    .executes(ctx -> runProbe(ctx, 50))
                    .then(Commands.argument("chunksAhead", IntegerArgumentType.integer(0, 120))
                        .executes(ctx -> runProbe(ctx, IntegerArgumentType.getInteger(ctx, "chunksAhead")))
                    )
                )

                .then(Commands.literal("status")
                    .executes(ctx -> {
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("[StructureStartJS] Pending queue size: " + PendingStructureQueue.size()),
                            false
                        );
                        return 1;
                    })
                )

                .then(Commands.literal("clear")
                    .executes(ctx -> {
                        PendingStructureQueue.clear();
                        ctx.getSource().sendSuccess(
                            () -> Component.literal("[StructureStartJS] Cleared pending queue and receipts."),
                            false
                        );
                        return 1;
                    })
                )
        );
    }

    private static int runQueue(CommandContext<CommandSourceStack> ctx, int chunksAhead, int overrideY) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Player required."));
            return 0;
        }

        ResourceLocation structureId = ResourceLocationArgument.getId(ctx, "structure");
        ServerLevel level = player.serverLevel();
        int[] targetChunk = projectChunkAhead(player, chunksAhead);
        String dim = level.dimension().location().toString();

        PendingStructureQueue.queue(dim, targetChunk[0], targetChunk[1], structureId.toString(), overrideY);

        String yLabel = (overrideY == PendingStructureQueue.DEFAULT_Y) ? "default Y" : ("Y=" + overrideY);
        source.sendSuccess(() -> Component.literal(
            String.format("[StructureStartJS] Queued %s at chunk [%d, %d] (%d chunks ahead in %s, %s)",
                structureId, targetChunk[0], targetChunk[1], chunksAhead, dim, yLabel)
        ), false);
        return 1;
    }

    private static int runProbe(CommandContext<CommandSourceStack> ctx, int chunksAhead) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Player required."));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        int[] targetChunk = projectChunkAhead(player, chunksAhead);
        SampleResult sample = WorldgenSampler.sample(level, targetChunk[0], targetChunk[1]);

        source.sendSuccess(() -> Component.literal(
            String.format("[StructureStartJS] Probe [%d, %d] (%d ahead): surfaceY=%d, oceanFloorY=%d, surfaceBiome=%s, caveBiome(-40)=%s",
                sample.chunkX(), sample.chunkZ(), chunksAhead,
                sample.surfaceY(), sample.oceanFloorY(),
                sample.surfaceBiome(), sample.caveBiome())
        ), false);
        return 1;
    }

    private static int[] projectChunkAhead(ServerPlayer player, int chunksAhead) {
        float yawRad = (float) Math.toRadians(player.getYRot());
        Vec3 dir = new Vec3(-Math.sin(yawRad), 0, Math.cos(yawRad)).normalize();

        int playerChunkX = player.chunkPosition().x;
        int playerChunkZ = player.chunkPosition().z;

        int targetChunkX = (int) Math.round(playerChunkX + dir.x * chunksAhead);
        int targetChunkZ = (int) Math.round(playerChunkZ + dir.z * chunksAhead);
        return new int[]{targetChunkX, targetChunkZ};
    }
}
