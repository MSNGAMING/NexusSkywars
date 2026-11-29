package dev.nexusdevs.nexusskywars.paper.arena.reset;

import dev.nexusdevs.nexusskywars.core.model.ChunkColumnKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks original BlockData per mutated arena block grouped by ChunkColumnKey
 * to enable ultra-fast Folia-safe DIFF rollbacks when arena destruction is below threshold.
 */
public final class BlockChangeTracker {
    public record BlockPos(int x, int y, int z) {}

    private final Map<ChunkColumnKey, Map<BlockPos, String>> originalStatesByChunk = new ConcurrentHashMap<>();
    private final AtomicLong totalChanged = new AtomicLong(0);

    public void recordOriginalIfAbsent(Block block) {
        recordOriginalIfAbsent(block.getX(), block.getY(), block.getZ(), block.getBlockData());
    }

    public void recordOriginalIfAbsent(int x, int y, int z, BlockData originalData) {
        ChunkColumnKey col = new ChunkColumnKey(x >> 4, z >> 4);
        BlockPos pos = new BlockPos(x, y, z);
        Map<BlockPos, String> chunkMap = originalStatesByChunk.computeIfAbsent(col, k -> new ConcurrentHashMap<>());
        if (chunkMap.putIfAbsent(pos, originalData.getAsString()) == null) {
            totalChanged.incrementAndGet();
        }
    }

    public long getTotalChangedBlocks() {
        return totalChanged.get();
    }

    public Map<ChunkColumnKey, Map<BlockPos, String>> snapshotAndClear() {
        Map<ChunkColumnKey, Map<BlockPos, String>> copy = new ConcurrentHashMap<>(originalStatesByChunk);
        originalStatesByChunk.clear();
        totalChanged.set(0);
        return copy;
    }

    public void clear() {
        originalStatesByChunk.clear();
        totalChanged.set(0);
    }
}
