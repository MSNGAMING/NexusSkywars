package dev.nexusdevs.nexusskywars.core.model;

import java.util.List;
import java.util.Map;

/**
 * Compact palette + run-length encoded snapshot of a single chunk column slice
 * inside an arena's Y bounds. Zero NMS; stores Paper BlockData strings cleanly.
 */
public record BlockSnapshotChunk(
        int chunkX,
        int chunkZ,
        int minLocalX,
        int maxLocalX,
        int minY,
        int maxY,
        int minLocalZ,
        int maxLocalZ,
        List<String> palette,
        int[] rlePaletteIndices,
        int[] rleRunLengths,
        Map<Integer, String> blockEntityHints
) {
    public int blockCount() {
        return (maxLocalX - minLocalX + 1) * (maxY - minY + 1) * (maxLocalZ - minLocalZ + 1);
    }
}
