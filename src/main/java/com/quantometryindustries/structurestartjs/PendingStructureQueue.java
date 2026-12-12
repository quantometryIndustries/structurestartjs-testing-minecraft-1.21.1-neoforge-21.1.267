package com.quantometryindustries.structurestartjs;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class PendingStructureQueue {
    public static final int DEFAULT_Y = Integer.MIN_VALUE;
    public static final ThreadLocal<Integer> CURRENT_OVERRIDE_Y = ThreadLocal.withInitial(() -> DEFAULT_Y);

    public record QueuedTicket(ResourceLocation structureId, int overrideY) {
        public boolean hasOverrideY() {
            return overrideY != DEFAULT_Y;
        }
    }

    private static final int MAX_ENTRIES = 10_000;
    private static final ConcurrentHashMap<String, QueuedTicket> QUEUE = new ConcurrentHashMap<>();
    private static final Set<String> CLAIMED = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private PendingStructureQueue() {}

    public static void queue(String dimensionId, int chunkX, int chunkZ, String structureId) {
        queue(dimensionId, chunkX, chunkZ, structureId, DEFAULT_Y);
    }

    public static void queue(String dimensionId, int chunkX, int chunkZ, String structureId, int overrideY) {
        ResourceLocation parsed = ResourceLocation.tryParse(structureId);
        if (parsed == null) return;

        String key = makeKey(dimensionId, chunkX, chunkZ);
        CLAIMED.remove(key);
        FAILED.remove(key);

        evictIfFull(QUEUE);
        QUEUE.put(key, new QueuedTicket(parsed, overrideY));
    }

    @Nullable
    public static QueuedTicket poll(String dimensionId, int chunkX, int chunkZ) {
        return QUEUE.remove(makeKey(dimensionId, chunkX, chunkZ));
    }

    public static boolean cancel(String dimensionId, int chunkX, int chunkZ) {
        String key = makeKey(dimensionId, chunkX, chunkZ);
        CLAIMED.remove(key);
        FAILED.remove(key);
        return QUEUE.remove(key) != null;
    }

    public static void recordResult(String dimensionId, int chunkX, int chunkZ, boolean valid) {
        String key = makeKey(dimensionId, chunkX, chunkZ);
        if (valid) {
            evictIfFull(CLAIMED);
            CLAIMED.add(key);
        } else {
            evictIfFull(FAILED);
            FAILED.add(key);
        }
    }

    public static boolean pollClaimed(String dimensionId, int chunkX, int chunkZ) {
        return CLAIMED.remove(makeKey(dimensionId, chunkX, chunkZ));
    }

    public static boolean pollFailed(String dimensionId, int chunkX, int chunkZ) {
        return FAILED.remove(makeKey(dimensionId, chunkX, chunkZ));
    }

    public static void clear() {
        QUEUE.clear();
        CLAIMED.clear();
        FAILED.clear();
    }

    public static int size() {
        return QUEUE.size();
    }

    private static void evictIfFull(ConcurrentHashMap<String, ?> map) {
        if (map.size() >= MAX_ENTRIES) {
            Iterator<String> it = map.keySet().iterator();
            if (it.hasNext()) map.remove(it.next());
        }
    }

    private static void evictIfFull(Set<String> set) {
        if (set.size() >= MAX_ENTRIES) {
            Iterator<String> it = set.iterator();
            if (it.hasNext()) set.remove(it.next());
        }
    }

    private static String makeKey(String dimensionId, int chunkX, int chunkZ) {
        return dimensionId + ":" + chunkX + "," + chunkZ;
    }
}
