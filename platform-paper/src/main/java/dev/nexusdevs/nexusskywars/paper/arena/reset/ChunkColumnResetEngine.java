package dev.nexusdevs.nexusskywars.paper.arena.reset;

import dev.nexusdevs.nexusskywars.api.event.ArenaResetCompleteEvent;
import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.core.model.BlockSnapshotChunk;
import dev.nexusdevs.nexusskywars.core.model.ChunkColumnKey;
import dev.nexusdevs.nexusskywars.core.reset.ResetStrategy;
import dev.nexusdevs.nexusskywars.core.reset.RleBlockCodec;
import dev.nexusdevs.nexusskywars.core.reset.SnapshotSerializer;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Zero-dependency Folia-native arena restoration engine.
 * - Captures ZSTD-compressed palette + RLE chunk-column snapshots.
 * - Auto-selects DIFF rollback (<30% mutated) vs FULL_SNAPSHOT restore (>=30%).
 * - Dispatches every slice per chunk column on RegionScheduler with applyPhysics=false.
 * - Cleans stray dropped items/projectiles, writes crash-recovery journals, and monitors stuck chunks.
 */
public final class ChunkColumnResetEngine {
    private final NexusSkywarsPlugin plugin;
    private final Path snapshotsDir;
    private final ResetJournal journal;
    private final Map<String, List<BlockSnapshotChunk>> snapshotCache = new ConcurrentHashMap<>();

    // Profiling metrics for /sw perf
    private final AtomicInteger activeResets = new AtomicInteger(0);
    private final AtomicLong totalResetsCompleted = new AtomicLong(0);
    private final AtomicLong cumulativeResetMillis = new AtomicLong(0);

    public ChunkColumnResetEngine(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
        this.snapshotsDir = plugin.getDataFolder().toPath().resolve("snapshots");
        this.journal = new ResetJournal(plugin.getDataFolder().toPath());
        try { Files.createDirectories(snapshotsDir); } catch (IOException ignored) {}
    }

    public ResetJournal getJournal() { return journal; }
    public boolean hasSnapshot(String arenaId) {
        return snapshotCache.containsKey(arenaId) || Files.exists(snapshotPath(arenaId));
    }

    private Path snapshotPath(String arenaId) {
        return snapshotsDir.resolve(arenaId + ".nsw");
    }

    public void captureSnapshot(Arena arena, Player feedbackPlayer) {
        World world = arena.resolveWorld();
        ArenaBounds bounds = arena.getBounds();
        if (world == null || bounds == null) return;

        List<ChunkColumnKey> columns = bounds.chunkColumns();
        if (columns.isEmpty()) return;
        List<BlockSnapshotChunk> collected = new CopyOnWriteArrayList<>();
        AtomicInteger remaining = new AtomicInteger(columns.size());

        for (ChunkColumnKey col : columns) {
            plugin.getScheduler().runAtChunk(world, col.chunkX(), col.chunkZ(), () -> {
                int minLx = Math.max(0, bounds.minX() - (col.chunkX() << 4));
                int maxLx = Math.min(15, bounds.maxX() - (col.chunkX() << 4));
                int minLz = Math.max(0, bounds.minZ() - (col.chunkZ() << 4));
                int maxLz = Math.min(15, bounds.maxZ() - (col.chunkZ() << 4));

                List<String> blockOrder = new ArrayList<>();
                for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                    for (int lx = minLx; lx <= maxLx; lx++) {
                        int wx = (col.chunkX() << 4) + lx;
                        for (int lz = minLz; lz <= maxLz; lz++) {
                            int wz = (col.chunkZ() << 4) + lz;
                            blockOrder.add(world.getBlockAt(wx, y, wz).getBlockData().getAsString());
                        }
                    }
                }
                RleBlockCodec.EncodedBlocks encoded = RleBlockCodec.encode(blockOrder);
                collected.add(new BlockSnapshotChunk(
                        col.chunkX(), col.chunkZ(), minLx, maxLx, bounds.minY(), bounds.maxY(), minLz, maxLz,
                        encoded.palette(), encoded.indices(), encoded.lengths(), Map.of()
                ));

                if (remaining.decrementAndGet() == 0) {
                    plugin.getScheduler().runAsync(() -> {
                        try {
                            SnapshotSerializer.writeSnapshot(snapshotPath(arena.getId()), collected);
                            snapshotCache.put(arena.getId(), List.copyOf(collected));
                            journal.markClean(arena.getId());
                            if (feedbackPlayer != null && feedbackPlayer.isOnline()) {
                                plugin.getScheduler().runForEntity(feedbackPlayer, () ->
                                        plugin.getTextEngine().send(feedbackPlayer, "snapshot-saved", Map.of(
                                                "arena", arena.getId(),
                                                "chunks", String.valueOf(collected.size())
                                        )));
                            }
                        } catch (IOException ex) {
                            plugin.getLogger().severe("Snapshot write failed for " + arena.getId() + ": " + ex.getMessage());
                        }
                    });
                }
            });
        }
    }

    public void resetArena(Arena arena, BlockChangeTracker tracker, boolean forceFull, Runnable onComplete) {
        World world = arena.resolveWorld();
        ArenaBounds bounds = arena.getBounds();
        if (world == null || bounds == null) {
            onComplete.run();
            return;
        }

        long startMs = System.currentTimeMillis();
        activeResets.incrementAndGet();
        double diffThreshold = plugin.getConfigManager().getMainConfig().getDouble("reset-engine.diff-threshold-percent", 30.0);
        long changed = tracker != null ? tracker.getTotalChangedBlocks() : 0;
        double changePercent = (bounds.volume() > 0) ? (changed * 100.0 / bounds.volume()) : 100.0;

        ResetStrategy strategy = (!forceFull && tracker != null && changed > 0 && changePercent < diffThreshold)
                ? ResetStrategy.DIFF : ResetStrategy.FULL_SNAPSHOT;

        AtomicBoolean completed = new AtomicBoolean(false);
        Runnable finishCallback = () -> {
            if (!completed.compareAndSet(false, true)) return;
            long elapsed = System.currentTimeMillis() - startMs;
            activeResets.decrementAndGet();
            totalResetsCompleted.incrementAndGet();
            cumulativeResetMillis.addAndGet(elapsed);
            journal.markClean(arena.getId());
            plugin.getScheduler().runGlobal(() -> {
                Bukkit.getPluginManager().callEvent(
                        new ArenaResetCompleteEvent(arena.getId(), strategy.name(), elapsed, bounds.chunkColumns().size()));
                onComplete.run();
            });
        };

        if (strategy == ResetStrategy.DIFF) {
            runDiffReset(world, tracker, finishCallback);
        } else {
            runFullSnapshotReset(arena, world, finishCallback);
        }
    }

    private void runDiffReset(World world, BlockChangeTracker tracker, Runnable onComplete) {
        Map<ChunkColumnKey, Map<BlockChangeTracker.BlockPos, String>> diffByChunk = tracker.snapshotAndClear();
        if (diffByChunk.isEmpty()) {
            onComplete.run();
            return;
        }
        AtomicInteger remaining = new AtomicInteger(diffByChunk.size());
        long delay = 1L;
        for (var entry : diffByChunk.entrySet()) {
            ChunkColumnKey col = entry.getKey();
            Map<BlockChangeTracker.BlockPos, String> blocks = entry.getValue();
            plugin.getScheduler().runAtChunkDelayed(world, col.chunkX(), col.chunkZ(), () -> {
                cleanupChunkEntities(world, col.chunkX(), col.chunkZ());
                for (var b : blocks.entrySet()) {
                    Block block = world.getBlockAt(b.getKey().x(), b.getKey().y(), b.getKey().z());
                    BlockData data = Bukkit.createBlockData(b.getValue());
                    block.setBlockData(data, false);
                }
                if (remaining.decrementAndGet() == 0) {
                    onComplete.run();
                }
            }, delay);
            delay = (delay % 20) + 1;
        }
    }

    private void runFullSnapshotReset(Arena arena, World world, Runnable onComplete) {
        plugin.getScheduler().runAsync(() -> {
            List<BlockSnapshotChunk> chunks = snapshotCache.get(arena.getId());
            if (chunks == null) {
                Path path = snapshotPath(arena.getId());
                if (!Files.exists(path)) {
                    onComplete.run();
                    return;
                }
                try {
                    chunks = SnapshotSerializer.readSnapshot(path);
                    snapshotCache.put(arena.getId(), chunks);
                } catch (IOException ex) {
                    plugin.getLogger().severe("Failed reading snapshot for " + arena.getId() + ": " + ex.getMessage());
                    onComplete.run();
                    return;
                }
            }

            if (chunks.isEmpty()) {
                onComplete.run();
                return;
            }

            AtomicInteger remaining = new AtomicInteger(chunks.size());
            long watchdogSeconds = plugin.getConfigManager().getMainConfig().getLong("reset-engine.watchdog-timeout-seconds", 45);
            AtomicBoolean completedFlag = new AtomicBoolean(false);

            plugin.getScheduler().runAsyncDelayed(() -> {
                if (completedFlag.compareAndSet(false, true)) {
                    plugin.getLogger().warning("Stuck-chunk watchdog forced reset completion for arena " + arena.getId());
                    onComplete.run();
                }
            }, watchdogSeconds, TimeUnit.SECONDS);

            long delay = 1L;
            for (BlockSnapshotChunk chunk : chunks) {
                plugin.getScheduler().runAtChunkDelayed(world, chunk.chunkX(), chunk.chunkZ(), () -> {
                    cleanupChunkEntities(world, chunk.chunkX(), chunk.chunkZ());
                    restoreChunkSlice(world, chunk);
                    if (remaining.decrementAndGet() == 0 && completedFlag.compareAndSet(false, true)) {
                        onComplete.run();
                    }
                }, delay);
                delay = (delay % 20) + 1;
            }
        });
    }

    private void restoreChunkSlice(World world, BlockSnapshotChunk chunk) {
        BlockData[] parsedPalette = new BlockData[chunk.palette().size()];
        for (int i = 0; i < parsedPalette.length; i++) {
            parsedPalette[i] = Bukkit.createBlockData(chunk.palette().get(i));
        }

        int runIdx = 0;
        int runRemaining = chunk.rleRunLengths().length > 0 ? chunk.rleRunLengths()[0] : 0;

        for (int y = chunk.minY(); y <= chunk.maxY(); y++) {
            for (int lx = chunk.minLocalX(); lx <= chunk.maxLocalX(); lx++) {
                int wx = (chunk.chunkX() << 4) + lx;
                for (int lz = chunk.minLocalZ(); lz <= chunk.maxLocalZ(); lz++) {
                    int wz = (chunk.chunkZ() << 4) + lz;
                    if (runIdx >= chunk.rlePaletteIndices().length) return;
                    BlockData desired = parsedPalette[chunk.rlePaletteIndices()[runIdx]];
                    Block block = world.getBlockAt(wx, y, wz);
                    if (!block.getBlockData().equals(desired)) {
                        block.setBlockData(desired, false);
                    }
                    runRemaining--;
                    if (runRemaining <= 0) {
                        runIdx++;
                        if (runIdx < chunk.rleRunLengths().length) {
                            runRemaining = chunk.rleRunLengths()[runIdx];
                        }
                    }
                }
            }
        }
    }

    private void cleanupChunkEntities(World world, int cx, int cz) {
        if (!world.isChunkLoaded(cx, cz)) return;
        for (Entity e : world.getChunkAt(cx, cz).getEntities()) {
            if (e instanceof Item || e instanceof Projectile) {
                e.remove();
            }
        }
    }

    public int getActiveResets() { return activeResets.get(); }
    public long getTotalResetsCompleted() { return totalResetsCompleted.get(); }
    public double getAverageResetMs() {
        long count = totalResetsCompleted.get();
        return count == 0 ? 0.0 : (cumulativeResetMillis.get() / (double) count);
    }
}
