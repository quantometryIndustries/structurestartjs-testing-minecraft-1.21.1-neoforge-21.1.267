StructureStartJS (NeoForge 21.1.267, Minecraft 1.21.1)

A small NeoForge 1.21.1 bridge mod that lets KubeJS inject structures directly into worldgen (STRUCTURE_STARTS) and check ungenerated terrain and biomes using the world seed.
This is an early test build (1.0.0) I put together for a KubeJS-driven dynamic worldgen setup. If you spot any mixin issues, edge cases with modded dimensions or custom chunk generators, or cleaner ways to expose this to KubeJS, feel free to open an Issue or PR.


What It Does

Normally, triggering /place structure on the fly during gameplay can choke or fail if players move faster than surrounding chunks generate. This mod solves that by handing control over to KubeJS before chunks finish generating.
WorldgenSampler checks surface height, ocean floor depth, and surface/cave biomes at ungenerated chunk coordinates straight from the world seed without loading chunks. PendingStructureQueue queues a structure at [dimension, chunkX, chunkZ] so it generates naturally during STRUCTURE_STARTS, meaning jigsaw expansion, Lootr chests, spawners, and AStages restrictions all work normally. KubeJS can then poll whether a queued chunk generated (pollClaimed), got rejected (pollFailed), or cancel it (cancel) if the player walks away.


KubeJS Usage
Both classes can be loaded via Java.loadClass:


com.quantometryindustries.structurestartjs.WorldgenSampler:

• sample(serverLevel, chunkX, chunkZ) returns surfaceY, oceanFloorY, surfaceBiome, and caveBiome (at Y = -40).

• hasBiomeTag(serverLevel, chunkX, chunkZ, y, '#namespace:tag') checks if the sampled biome matches a tag.


com.quantometryindustries.structurestartjs.PendingStructureQueue:

• queue(dimId, chunkX, chunkZ, structureId) queues a structure using its default JSON height rules.

• queue(dimId, chunkX, chunkZ, structureId, overrideY) is an optional overload that shifts jigsaw structures to a custom bottom Y (minY).

• cancel(dimId, chunkX, chunkZ), pollClaimed(dimId, chunkX, chunkZ), and pollFailed(dimId, chunkX, chunkZ) manage queued tickets and check results.


Debug Commands

All /sbridge commands require OP (level 2) and project along the direction you're looking:

• /sbridge probe [chunksAhead] prints sampled terrain heights and biomes ahead of you without generating chunks.

• /sbridge queue <structure> [chunksAhead] [overrideY] queues a test structure ahead of you.

• /sbridge status shows how many tickets are currently waiting in the queue.

• /sbridge clear wipes the queue and any unread receipts.


Current Limitations

Structures with hardcoded terrain or depth checks (like Cataclysm's sunken_city) or legacy surface-snapping pieces (like vanilla igloos) still enforce their own placement rules, so they need to be filtered by biome and depth in KubeJS rather than forced with overrideY.
So far this has been tested on standard noise-based dimensions (Overworld, Nether, End, Aether). I'm still looking for feedback on how it behaves with custom chunk generators like Twilight Forest or Bumblezone.
