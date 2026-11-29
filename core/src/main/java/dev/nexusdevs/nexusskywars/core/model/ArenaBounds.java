package dev.nexusdevs.nexusskywars.core.model;

import java.util.ArrayList;
import java.util.List;

public record ArenaBounds(
        String worldKey,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
) {
    public ArenaBounds {
        int lx = Math.min(minX, maxX);
        int ux = Math.max(minX, maxX);
        int ly = Math.min(minY, maxY);
        int uy = Math.max(minY, maxY);
        int lz = Math.min(minZ, maxZ);
        int uz = Math.max(minZ, maxZ);
        minX = lx; maxX = ux;
        minY = ly; maxY = uy;
        minZ = lz; maxZ = uz;
    }

    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public List<ChunkColumnKey> chunkColumns() {
        List<ChunkColumnKey> columns = new ArrayList<>();
        int minCx = minX >> 4;
        int maxCx = maxX >> 4;
        int minCz = minZ >> 4;
        int maxCz = maxZ >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                columns.add(new ChunkColumnKey(cx, cz));
            }
        }
        return columns;
    }

    public double centerX() {
        return (minX + maxX) / 2.0 + 0.5;
    }

    public double centerZ() {
        return (minZ + maxZ) / 2.0 + 0.5;
    }

    public double spanDiameter() {
        return Math.max(maxX - minX + 1, maxZ - minZ + 1);
    }
}
